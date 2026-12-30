package com.howlingwerewolf.trial;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.ModAttachments;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.AlphaMinionEntity;
import com.howlingwerewolf.entity.AlphaWerewolfEntity;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket.TrialCue;
import com.howlingwerewolf.network.SkillVisualPacket.TrialMoment;
import com.howlingwerewolf.trial.stage.StageTrialController;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AlphaTrialManager {
    public static final double BARRIER_RADIUS = 18.0D;
    public static final int MIN_LEVEL = 15;
    public static final BlockPos[] OUTER_OFFSETS = MoonOathRitual.OUTER_OFFSETS.toArray(BlockPos[]::new);
    public static final int ACTIVATION_TICKS = 20 * 12;
    public static final int HUNTER_COUNT = 7;
    public static final double HUNTER_SPAWN_RADIUS = 8.0;
    private static final String PENDING_FAILURE_TAG = "HowlingWerewolfAlphaTrialFailed";
    private static final String PENDING_STAGE_FAILURE_TAG = "HowlingWerewolfStageTrialFailed";
    private static final Map<UUID, TrialLocation> ACTIVE_TRIALS = new ConcurrentHashMap<>();

    public enum FailureReason { OWNER_MISSING, OWNER_LEFT, ALTAR_BROKEN, PEACEFUL, SPAWN_REJECTED, IDENTITY_LOST }

    public static void tryStart(ServerPlayer player, BlockPos center) {
        ServerLevel level = player.level();
        RitualAltarBlockEntity central = validateSite(player, center);
        if (central == null) return;

        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data != null && data.isWerewolf() && !data.hasClearedAllStageTrials() && !data.hasDefeatedAlpha()) {
            reject(player, "message.howlingwerewolf.trial.alpha_prereq_required", data.getTrialStage());
            return;
        }
        if (data == null || !data.isWerewolf() || data.getLevel() < MIN_LEVEL) {
            reject(player, "message.howlingwerewolf.trial.level_required");
            return;
        }
        if (data.getForm() != WerewolfForm.WEREWOLF) {
            reject(player, "message.howlingwerewolf.trial.form_required");
            return;
        }
        if (hasOtherPlayerInside(level, center, player)) {
            reject(player, "message.howlingwerewolf.trial.single_player");
            return;
        }

        List<RitualAltarBlockEntity> outerAltars = MoonOathRitual.findOuterAltars(level, center);
        if (!central.hasExpectedOffering() || !MoonOathRitual.ALPHA_TRIAL.matchesOuterAltars(outerAltars)) {
            reject(player, "message.howlingwerewolf.trial.structure_invalid");
            return;
        }

        central.consumeOffering();
        outerAltars.forEach(RitualAltarBlockEntity::consumeOffering);
        central.startTrial(player.getUUID());
        trackTrial(level, central);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.trial.begin")
                .withStyle(ChatFormatting.DARK_PURPLE));
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE,
                SoundSource.BLOCKS, 1.4F, 0.62F);
        showCue(level, central, TrialMoment.ACTIVATION, Vec3.atBottomCenterOf(center));
    }

    public static RitualAltarBlockEntity validateSite(ServerPlayer player, BlockPos center) {
        ServerLevel level = player.level();
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            reject(player, "message.howlingwerewolf.trial.peaceful");
        } else if (level.dimension() != Level.OVERWORLD) {
            reject(player, "message.howlingwerewolf.trial.overworld_only");
        } else if (time < 13000L || time >= 23000L) {
            reject(player, "message.howlingwerewolf.trial.night_only");
        } else if (level.getBlockEntity(center) instanceof RitualAltarBlockEntity altar && altar.isCentral()) {
            if (altar.isTrialActive() || altar.isCompanionRitualActive() || PlayerActivities.busy(player)) {
                reject(player, "message.howlingwerewolf.trial.already_active");
            } else {
                return altar;
            }
        }
        return null;
    }

    public static boolean hasActiveTrial(UUID playerId) { return ACTIVE_TRIALS.containsKey(playerId); }

    public static void cancelForDeath(ServerPlayer player) { cancel(player, FailureReason.OWNER_MISSING); }
    public static void cancelForIdentityChange(ServerPlayer player) { cancel(player, FailureReason.IDENTITY_LOST); }

    private static void cancel(ServerPlayer player, FailureReason reason) {
        TrialLocation location = ACTIVE_TRIALS.remove(player.getUUID());
        if (location == null) return;
        ServerLevel level = player.level().getServer().getLevel(location.dimension());
        if (level != null && level.getBlockEntity(location.center()) instanceof RitualAltarBlockEntity altar
                && player.getUUID().equals(altar.getTrialOwner())) {
            fail(altar, reason);
        }
    }

    private static boolean eligible(ServerPlayer owner, ServerLevel level, RitualAltarBlockEntity altar) {
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != level) return false;
        WerewolfData data = WerewolfApi.get(owner).orElseThrow();
        if (!data.isWerewolf()) return false;
        var stage = altar.getStageType();
        return stage == null
                ? data.getLevel() >= MIN_LEVEL && (data.hasClearedAllStageTrials() || data.hasDefeatedAlpha())
                : data.getLevel() >= stage.requiredLevel() && data.getTrialStage() >= stage.requiredPreviousStage();
    }

    public static void trackTrial(ServerLevel level, RitualAltarBlockEntity altar) {
        if (altar.getTrialOwner() != null) {
            ACTIVE_TRIALS.put(altar.getTrialOwner(), new TrialLocation(level.dimension(), altar.getBlockPos()));
        }
    }

    public static void stopTracking(ServerLevel level, RitualAltarBlockEntity altar) {
        if (altar.getTrialOwner() != null) {
            ACTIVE_TRIALS.remove(altar.getTrialOwner(), new TrialLocation(level.dimension(), altar.getBlockPos()));
        }
    }

    public static boolean hasActiveStageTrialInChunk(ServerLevel level, ChunkPos chunk) {
        for (TrialLocation location : ACTIVE_TRIALS.values()) {
            if (location.dimension() == level.dimension() && ChunkPos.containing(location.center()).equals(chunk)
                    && level.getBlockEntity(location.center()) instanceof RitualAltarBlockEntity altar
                    && altar.isTrialActive() && altar.getStageType() != null) return true;
        }
        return false;
    }

    public static void tick(RitualAltarBlockEntity altar) {
        if (!(altar.getLevel() instanceof ServerLevel level)) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            fail(altar, FailureReason.PEACEFUL);
            return;
        }
        UUID ownerId = altar.getTrialOwner();
        if (ownerId == null) {
            fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        var location = new TrialLocation(level.dimension(), altar.getBlockPos());
        var previous = ACTIVE_TRIALS.putIfAbsent(ownerId, location);
        if (previous != null && !previous.equals(location)) {
            fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        if (!eligible(owner, level, altar)) {
            fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        BlockPos center = altar.getBlockPos();
        if (!isStructureIntact(level, center)) {
            fail(altar, FailureReason.ALTAR_BROKEN);
            return;
        }
        double distance = horizontalDistance(owner.position(), Vec3.atCenterOf(center));
        if (distance > BARRIER_RADIUS + 0.5D) {
            fail(altar, FailureReason.OWNER_LEFT);
            return;
        }

        maintainBarrier(level, center, owner, altar);
        if (altar.getStageType() != null) {
            StageTrialController.tick(level, altar, owner, altar.getStageType());
        } else if (altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION) {
            altar.advanceRitualTick();
            if (altar.getRitualTicks() >= ACTIVATION_TICKS) spawnHunters(altar, owner);
        } else if (altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_HUNTERS) {
            boolean anyAlive = false;
            for (UUID id : altar.getHunterIds()) {
                Entity entity = level.getEntity(id);
                if (entity instanceof HunterEntity hunter && hunter.isAlive()) {
                    anyAlive = true;
                    break;
                }
            }
            if (!anyAlive) spawnAlpha(altar, owner);
        } else if (!altar.isAlphaRevived() && altar.getAlphaId() != null
                && level.getEntity(altar.getAlphaId()) instanceof AlphaWerewolfEntity alpha
                && alpha.hasRevived()) {
            // Restore the correct palette for a stage-two Alpha saved before the altar tracked this bit.
            altar.markAlphaRevived();
        }
    }

    private static boolean isStructureIntact(ServerLevel level, BlockPos center) {
        if (!level.getBlockState(center).is(ModBlocks.CENTRAL_RITUAL_ALTAR.get())) return false;
        for (BlockPos offset : OUTER_OFFSETS) {
            if (!level.getBlockState(center.offset(offset)).is(ModBlocks.RITUAL_ALTAR.get())) {
                return false;
            }
        }
        return true;
    }

    public static boolean hasOtherPlayerInside(ServerLevel level, BlockPos center, ServerPlayer owner) {
        Vec3 middle = Vec3.atCenterOf(center);
        AABB arena = new AABB(center).inflate(BARRIER_RADIUS, 8.0D, BARRIER_RADIUS);
        return level.getEntitiesOfClass(ServerPlayer.class, arena, player -> player != owner
                && !player.isSpectator()
                && horizontalDistance(player.position(), middle) < BARRIER_RADIUS).size() > 0;
    }

    private static void spawnHunters(RitualAltarBlockEntity altar, ServerPlayer owner) {
        ServerLevel level = (ServerLevel)altar.getLevel();
        BlockPos center = altar.getBlockPos();
        List<HunterEntity> spawned = new ArrayList<>();
        for (int i = 0; i < HUNTER_COUNT; i++) {
            HunterEntity hunter = ModEntities.HUNTER.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (hunter == null) {
                spawned.forEach(Entity::discard);
                fail(altar, FailureReason.SPAWN_REJECTED);
                return;
            }
            double angle = Math.PI * 2.0D * i / HUNTER_COUNT;
            double x = center.getX() + 0.5D + Math.cos(angle) * HUNTER_SPAWN_RADIUS;
            double z = center.getZ() + 0.5D + Math.sin(angle) * HUNTER_SPAWN_RADIUS;
            hunter.snapTo(x, center.getY() + 1.0D, z,
                    (float)Math.toDegrees(angle + Math.PI), 0.0F);
            hunter.configureForTrial();
            hunter.setTarget(owner);
            if (!level.addFreshEntity(hunter)) {
                spawned.forEach(Entity::discard);
                fail(altar, FailureReason.SPAWN_REJECTED);
                return;
            }
            spawned.add(hunter);
        }
        altar.beginHunterPhase(spawned.stream().map(Entity::getUUID).toList());
        showCue(level, altar, TrialMoment.HUNTERS_ARRIVE, Vec3.atBottomCenterOf(center));
        level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.7F, 0.52F);
        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.trial.hunters_arrive")
                .withStyle(ChatFormatting.DARK_RED));
        level.playSound(null, center, SoundEvents.ILLUSIONER_PREPARE_MIRROR,
                SoundSource.HOSTILE, 1.5F, 0.65F);
    }

    private static void spawnAlpha(RitualAltarBlockEntity altar, ServerPlayer owner) {
        ServerLevel level = (ServerLevel)altar.getLevel();
        BlockPos center = altar.getBlockPos();
        AlphaWerewolfEntity alpha = ModEntities.ALPHA_WEREWOLF.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (alpha == null) {
            fail(altar, FailureReason.SPAWN_REJECTED);
            return;
        }
        alpha.snapTo(center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() + 0.5D,
                owner.getYRot() + 180.0F, 0.0F);
        alpha.configureForTrial(owner.getUUID(), center);
        alpha.setTarget(owner);
        if (!level.addFreshEntity(alpha)) {
            fail(altar, FailureReason.SPAWN_REJECTED);
            return;
        }
        altar.beginAlphaPhase(alpha.getUUID());
        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.trial.alpha_arrives")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        showCue(level, altar, TrialMoment.ALPHA_ARRIVES, alpha.position());
        level.playSound(null, center, SoundEvents.RAVAGER_ROAR,
                SoundSource.HOSTILE, 2.0F, 0.52F);
    }

    private static void maintainBarrier(ServerLevel level, BlockPos center, ServerPlayer owner,
                                        RitualAltarBlockEntity altar) {
        Vec3 middle = Vec3.atCenterOf(center);
        double ownerDistance = horizontalDistance(owner.position(), middle);
        if (ownerDistance > BARRIER_RADIUS - 1.25D) pushRadially(level, altar, owner, middle, false, 1.1D);

        AABB boundaryArea = new AABB(center).inflate(BARRIER_RADIUS + 3.0D, 8.0D,
                BARRIER_RADIUS + 3.0D);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, boundaryArea,
                player -> player != owner && !player.isSpectator())) {
            double distance = horizontalDistance(player.position(), middle);
            if (distance < BARRIER_RADIUS + 1.5D) pushRadially(level, altar, player, middle, true, 1.25D);
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, boundaryArea,
                entity -> belongsToTrial(altar, entity))) {
            if (horizontalDistance(entity.position(), middle) > BARRIER_RADIUS - 1.0D) {
                pushRadially(level, altar, entity, middle, false, 1.0D);
            }
        }
    }

    private static boolean belongsToTrial(RitualAltarBlockEntity altar, LivingEntity entity) {
        UUID alphaId = altar.getAlphaId();
        if (altar.tracksStageMob(entity.getUUID()) || altar.getHunterIds().contains(entity.getUUID())) return true;
        if (alphaId == null) return false;
        if (alphaId.equals(entity.getUUID())) return true;
        return entity instanceof AlphaMinionEntity minion && alphaId.equals(minion.getAlphaOwner())
                || entity instanceof WerewolfEntity werewolf && alphaId.equals(werewolf.getAlphaOwner());
    }

    private static void pushRadially(ServerLevel level, RitualAltarBlockEntity altar,
                                     LivingEntity entity, Vec3 center, boolean outward, double strength) {
        Vec3 radial = entity.position().subtract(center).multiply(1.0D, 0.0D, 1.0D);
        if (radial.lengthSqr() < 0.01D) radial = new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 normal = radial.normalize();
        Vec3 push = normal.scale(outward ? strength : -strength);
        entity.setDeltaMovement(push.x, 0.35D, push.z);
        entity.syncVelocity = true;
        if (altar.allowBarrierRipple(entity.getId(), level.getGameTime())) {
            double height = net.minecraft.util.Mth.clamp(entity.getY() + entity.getBbHeight() * 0.5 - center.y, 0.5, 8.0);
            showCue(level, altar, TrialMoment.BARRIER_IMPACT, center.add(normal.scale(BARRIER_RADIUS)).add(0, height, 0));
        }
    }

    public static void showCue(ServerLevel level, RitualAltarBlockEntity altar, TrialMoment moment, Vec3 focus) {
        ModNetwork.showTrial(level, new TrialCue(moment, Vec3.atBottomCenterOf(altar.getBlockPos()),
                focus, altar.getTrialPhase(), altar.isAlphaRevived(), altar.getTrialKind()));
    }

    public static boolean onAlphaRevived(AlphaWerewolfEntity alpha) {
        if (!(alpha.level() instanceof ServerLevel level) || alpha.getTrialCenter() == null
                || !(level.getBlockEntity(alpha.getTrialCenter()) instanceof RitualAltarBlockEntity altar)
                || altar.getTrialPhase() != RitualAltarBlockEntity.PHASE_ALPHA
                || !alpha.getUUID().equals(altar.getAlphaId())) return false;
        altar.markAlphaRevived();
        showCue(level, altar, TrialMoment.ALPHA_REVIVES, alpha.position());
        return true;
    }

    public static void fail(RitualAltarBlockEntity altar, FailureReason reason) {
        if (!(altar.getLevel() instanceof ServerLevel level) || !altar.isTrialActive()) return;
        UUID ownerId = altar.getTrialOwner();
        if (altar.getStageType() != null) {
            StageTrialController.fail(level, altar, reason);
            return;
        }
        stopTracking(level, altar);
        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable(reason == FailureReason.SPAWN_REJECTED
                            ? "message.howlingwerewolf.trial.spawn_rejected" : "message.howlingwerewolf.trial.failed")
                    .withStyle(ChatFormatting.DARK_RED));
        }
        if (reason == FailureReason.SPAWN_REJECTED) {
            Block.popResource(level, altar.getBlockPos().above(), new ItemStack(ModItems.MOONBANE_PEARL.get(), 4));
        }
        // Identity loss (e.g. curing mid-trial) forfeits the consolation badge to prevent cure-farming.
        if (reason != FailureReason.IDENTITY_LOST) {
            Block.popResource(level, altar.getBlockPos().above(), new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get()));
        }
        discardTrialEntities(level, altar);
        level.playSound(null, altar.getBlockPos(), SoundEvents.BEACON_DEACTIVATE,
                SoundSource.BLOCKS, 1.2F, 0.55F);
        altar.resetTrial();
    }

    private static void discardTrialEntities(ServerLevel level, RitualAltarBlockEntity altar) {
        for (UUID id : altar.getHunterIds()) {
            Entity entity = level.getEntity(id);
            if (entity != null) entity.discard();
        }
        if (altar.getAlphaId() != null) {
            Entity alpha = level.getEntity(altar.getAlphaId());
            if (alpha != null) alpha.discard();
        }
        AABB arena = new AABB(altar.getBlockPos()).inflate(BARRIER_RADIUS + 4.0D);
        for (LivingEntity minion : level.getEntitiesOfClass(LivingEntity.class, arena,
                entity -> belongsToTrial(altar, entity))) {
            minion.discard();
        }
    }

    public static void onAlphaDefeated(AlphaWerewolfEntity alpha) {
        if (!(alpha.level() instanceof ServerLevel level) || alpha.getTrialCenter() == null) return;
        if (!(level.getBlockEntity(alpha.getTrialCenter()) instanceof RitualAltarBlockEntity altar)
                || altar.getTrialPhase() != RitualAltarBlockEntity.PHASE_ALPHA
                || !alpha.getUUID().equals(altar.getAlphaId())) return;
        UUID ownerId = altar.getTrialOwner();
        stopTracking(level, altar);
        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        if (!eligible(owner, level, altar) || !ownerId.equals(alpha.getTrialOwner())
                || level.getDifficulty() == Difficulty.PEACEFUL
                || horizontalDistance(owner.position(), Vec3.atCenterOf(altar.getBlockPos())) > BARRIER_RADIUS + 0.5D) {
            fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        WerewolfApi.get(owner).ifPresent(data -> {
            if (!data.hasDefeatedAlpha()) {
                data.setAlphaDefeated(true);
                giveOrDrop(owner, new ItemStack(ModItems.WEREWOLF_POTION.get()));
                giveOrDrop(owner, new ItemStack(ModItems.MOONBANE_PEARL.get()));
                giveOrDrop(owner, new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get()));
                WerewolfGuide.defeatAlpha(owner);
                owner.sendSystemMessage(Component.translatable(
                                "message.howlingwerewolf.trial.victory_first")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                com.howlingwerewolf.moonfall.MoonfallHints.onFirstAlphaVictory(owner);
            } else {
                if (level.getDifficulty() == Difficulty.HARD) {
                    data.addBonusSkillPoints(1);
                    data.addBonusTreePoints(1);
                    giveOrDrop(owner, new ItemStack(ModItems.MOONBANE_PEARL.get(), 2));
                    owner.sendSystemMessage(Component.translatable(
                                    "message.howlingwerewolf.trial.victory_repeat_hard")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                } else {
                    giveOrDrop(owner, new ItemStack(ModItems.MOONBANE_PEARL.get()));
                    owner.sendSystemMessage(Component.translatable(
                                    "message.howlingwerewolf.trial.victory_repeat_standard")
                            .withStyle(ChatFormatting.GOLD));
                }
            }
            WerewolfGuide.checkLastAlpha(owner, data);
            ModNetwork.sync(owner, data);
        });
        showCue(level, altar, TrialMoment.VICTORY, alpha.position());
        altar.resetTrial();
        level.playSound(null, altar.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 1.3F, 0.82F);
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    private static double horizontalDistance(Vec3 first, Vec3 second) {
        double x = first.x - second.x;
        double z = first.z - second.z;
        return Math.sqrt(x * x + z * z);
    }

    public static void reject(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }

    /** Marks a running oath as failed before the owner leaves the server player list. */
    public static void onPlayerLogout(ServerPlayer player) {
        TrialLocation location = ACTIVE_TRIALS.get(player.getUUID());
        if (location == null) return;
        ServerLevel level = player.level().getServer().getLevel(location.dimension());
        if (level == null
                || !(level.getBlockEntity(location.center()) instanceof RitualAltarBlockEntity altar)
                || !altar.isTrialActive()
                || !player.getUUID().equals(altar.getTrialOwner())) {
            ACTIVE_TRIALS.remove(player.getUUID());
            return;
        }
        if (altar.getTrialKind() == 0) {
            player.getAttachedOrCreate(ModAttachments.LEGACY).putBoolean(PENDING_FAILURE_TAG, true);
        } else {
            player.getAttachedOrCreate(ModAttachments.LEGACY).putByte(PENDING_STAGE_FAILURE_TAG, altar.getTrialKind());
        }
        fail(altar, FailureReason.OWNER_MISSING);
    }

    /** A closed connection cannot display chat, so repeat the unified failure line on login. */
    public static void deliverPendingFailureMessage(ServerPlayer player) {
        var root = player.getAttachedOrCreate(ModAttachments.LEGACY);
        StageTrialType stage = StageTrialType.byNumber(root.getByteOr(PENDING_STAGE_FAILURE_TAG, (byte) 0));
        root.remove(PENDING_STAGE_FAILURE_TAG);
        if (stage != null) {
            player.sendSystemMessage(StageTrialController.failureMessage(stage, FailureReason.OWNER_MISSING));
        }
        if (!root.getBooleanOr(PENDING_FAILURE_TAG, false)) return;
        root.remove(PENDING_FAILURE_TAG);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.trial.failed")
                .withStyle(ChatFormatting.DARK_RED));
    }

    private record TrialLocation(ResourceKey<Level> dimension, BlockPos center) {}

    private AlphaTrialManager() {}
}

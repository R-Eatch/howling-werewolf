/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.trial;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.AlphaWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.hunter.HunterAdvancements;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterService;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative runtime for the Hunter Alpha Trial ignited on a Silver-Oath Tempering Anvil
 * using 4 Eclipse Silver Cores + 1 Alpha Werewolf Badge.
 *
 * - Strictly requires a Tier 3 Silver-Oath Hunter (Overworld, night, non-Peaceful, solo within 20m barrier)
 * - Runs a 10-second (200-tick) summoning ceremony with a live 20-block Silver-Eclipse Barrier
 * - Spawns the real AlphaWerewolfEntity inside the barrier, keeping challenger, boss, and pack contained
 * - Consumes offerings at ignition. Victory loot is independent of the cost.
 * - Crowns victorious hunters as Grand Silver Inquisitor and unlocks Tier 4 Weapon ascension!
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterAlphaTrialManager {
    public static final double BARRIER_RADIUS = 20.0D;
    public static final int ACTIVATION_TICKS = 20 * 10;
    private static final int MAX_MISSING_TICKS = 100;
    public static final int CONVERGENCE_START = 70;
    public static final String HUNTER_ALPHA_TAG = "howlingwerewolf.hunter_alpha_trial";

    public enum FailureReason { OWNER_MISSING, OWNER_LEFT, ANVIL_BROKEN, PEACEFUL, SPAWN_REJECTED }

    private record TrialLocation(ResourceKey<Level> dimension, BlockPos center) {}

    private static final Map<UUID, TrialLocation> ACTIVE_TRIALS = new ConcurrentHashMap<>();

    /** A boss or pack member can reload after the anvil has already ended its trial.
     * Avoid loading chunks from entity callbacks. Recheck once the anvil is available. */
    public static boolean isOrphaned(ServerLevel level, BlockPos center, UUID alphaId) {
        if (center == null || alphaId == null || level.dimension() != Level.OVERWORLD) return true;
        if (!level.hasChunkAt(center)) return false;
        return !(level.getBlockEntity(center) instanceof SilverForgeBlockEntity anvil)
                || anvil.getTrialPhase() != SilverForgeBlockEntity.PHASE_ALPHA
                || !alphaId.equals(anvil.getAlphaId());
    }

    public static boolean hasActiveTrial(UUID playerId) {
        return ACTIVE_TRIALS.containsKey(playerId);
    }

    /** Shared active-trial and victory eligibility check (P2-03): requires Tier 3 Hunter and enabled config. */
    public static boolean isEligibleOwner(ServerPlayer owner, ServerLevel level) {
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!com.howlingwerewolf.HWConfig.isHunterTrialsEnabled()
                || !com.howlingwerewolf.HWConfig.isTier4WeaponsEnabled()
                || com.howlingwerewolf.HWConfig.maxHunterTier() < HunterTier.MAX_TIER) {
            return false;
        }
        if (!HunterApi.canParticipate(owner) || owner.serverLevel() != level) return false;
        HunterData data = HunterApi.get(owner).orElse(null);
        return data != null && data.isHunter() && data.getTierLevel() >= HunterTier.MAX_TIER;
    }

    public static void cancelFor(ServerPlayer player) {
        if (player == null) return;
        TrialLocation loc = ACTIVE_TRIALS.remove(player.getUUID());
        if (loc == null) return;
        ServerLevel level = player.getServer().getLevel(loc.dimension());
        if (level != null && level.hasChunkAt(loc.center())
                && level.getBlockEntity(loc.center()) instanceof SilverForgeBlockEntity anvil
                && anvil.isAlphaTrialActive() && player.getUUID().equals(anvil.getTrialOwner())) {
            fail(anvil, FailureReason.OWNER_MISSING);
        }
    }

    public static boolean tryStart(ServerPlayer player, SilverForgeBlockEntity anvil) {
        return tryStart(player, anvil, false);
    }

    /** Check before an admin command places a block or changes the target's progression. */
    public static boolean canStartHere(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!com.howlingwerewolf.HWConfig.isHunterPathEnabled()) {
            reject(player, "message.howlingwerewolf.hunter.path_disabled");
            return false;
        }
        if (!com.howlingwerewolf.HWConfig.isHunterTrialsEnabled()
                || !com.howlingwerewolf.HWConfig.isTier4WeaponsEnabled()
                || com.howlingwerewolf.HWConfig.maxHunterTier() < HunterTier.MAX_TIER) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.disabled");
            return false;
        }
        if (!HunterApi.canParticipate(player) || !com.howlingwerewolf.identity.IdentityTransitions.canJoinHunters(player)) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.not_hunter");
            return false;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.peaceful");
            return false;
        }
        if (level.dimension() != Level.OVERWORLD) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.overworld_only");
            return false;
        }
        if (com.howlingwerewolf.trial.PlayerActivities.busy(player)) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.already_active");
            return false;
        }
        return true;
    }

    public static boolean tryStart(ServerPlayer player, SilverForgeBlockEntity anvil, boolean adminForced) {
        if (!canStartHere(player)) return false;
        ServerLevel level = player.serverLevel();
        BlockPos center = anvil.getBlockPos();
        if (anvil.getLevel() != level || level.getBlockEntity(center) != anvil) return false;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return false;
        if (!adminForced && !data.isHunter()) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.not_hunter");
            return false;
        }
        if (!adminForced && data.getTierLevel() < HunterTier.MAX_TIER) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.tier_required");
            return false;
        }
        long tod = Math.floorMod(level.getDayTime(), 24000L);
        if (!adminForced && (tod < 13000L || tod >= 23000L)) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.night_only");
            return false;
        }
        if (anvil.isTrialActive()) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.already_active");
            return false;
        }
        if (!adminForced && !anvil.hasAllOfferings()) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.missing_offerings");
            return false;
        }
        if (!adminForced && hasOtherPlayerInside(level, center, player)) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.single_player");
            return false;
        }

        if (adminForced) {
            if (!data.isHunter()) HunterService.ensureHunter(player);
            if (data.getTierLevel() < HunterTier.MAX_TIER) {
                data.setTier(HunterTier.MAX_TIER);
                HunterNetwork.sync(player, data);
            }
        } else {
            anvil.consumeOfferingsForTrial();
        }
        anvil.startTrial(player.getUUID());
        ACTIVE_TRIALS.put(player.getUUID(), new TrialLocation(level.dimension(), center.immutable()));

        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.begin")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 0.72F);
        level.playSound(null, center, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.2F, 0.78F);
        level.playSound(null, center, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.4F, 0.92F);
        broadcastVisual(level, center, player.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_IGNITE,
                Vec3.atBottomCenterOf(center), Vec3.atBottomCenterOf(center), (float) BARRIER_RADIUS, 3, 0, 36);
        return true;
    }

    public static void tick(SilverForgeBlockEntity anvil) {
        if (!(anvil.getLevel() instanceof ServerLevel level)) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            fail(anvil, FailureReason.PEACEFUL);
            return;
        }
        UUID ownerId = anvil.getTrialOwner();
        if (ownerId == null) {
            anvil.resetTrial();
            return;
        }
        TrialLocation location = new TrialLocation(level.dimension(), anvil.getBlockPos());
        TrialLocation existing = ACTIVE_TRIALS.putIfAbsent(ownerId, location);
        if (existing != null && !existing.equals(location)) {
            fail(anvil, FailureReason.OWNER_MISSING);
            return;
        }

        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (!isEligibleOwner(owner, level)) {
            fail(anvil, FailureReason.OWNER_MISSING);
            return;
        }
        BlockPos center = anvil.getBlockPos();
        if (!level.getBlockState(center).is(HunterBlocks.SILVER_FORGE_ANVIL.get())) {
            fail(anvil, FailureReason.ANVIL_BROKEN);
            return;
        }
        double dist = horizontalDistance(owner.position(), Vec3.atCenterOf(center));
        double vertDist = Math.abs(owner.getY() - center.getY());
        if (dist > BARRIER_RADIUS + 1.5D || vertDist > BARRIER_RADIUS + 1.5D) {
            fail(anvil, FailureReason.OWNER_LEFT);
            return;
        }

        maintainBarrier(level, center, owner, anvil);

        if (anvil.getTrialPhase() == SilverForgeBlockEntity.PHASE_ACTIVATION) {
            anvil.advanceRitualTick();
            int ticks = anvil.getRitualTicks();
            if (ticks == CONVERGENCE_START) {
                level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.4F, 0.85F);
                level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.90F);
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.converging")
                        .withStyle(ChatFormatting.AQUA));
            } else if (ticks == 140) {
                level.playSound(null, center, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.8F, 0.65F);
            } else if (ticks == 175) {
                level.playSound(null, center, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.1F, 0.60F);
            }
            if (ticks >= ACTIVATION_TICKS) {
                spawnAlpha(anvil, owner);
            }
        } else if (anvil.getTrialPhase() == SilverForgeBlockEntity.PHASE_ALPHA) {
            UUID alphaId = anvil.getAlphaId();
            Entity alphaEnt = alphaId == null ? null : level.getEntity(alphaId);
            // Entity sections can arrive after the block entity during world load.
            if (alphaEnt instanceof AlphaWerewolfEntity alpha && alpha.isAlive()
                    && ownerId.equals(alpha.getTrialOwner()) && center.equals(alpha.getTrialCenter())) {
                anvil.resetMissingAlphaTicks();
                if (alpha.getTarget() != owner) alpha.setTarget(owner);
                if (alpha.hasRevived()) anvil.markAlphaRevived();
            } else if (anvil.incrementMissingAlphaTicks() >= MAX_MISSING_TICKS) {
                fail(anvil, FailureReason.SPAWN_REJECTED);
            }
        }
    }

    private static void spawnAlpha(SilverForgeBlockEntity anvil, ServerPlayer owner) {
        ServerLevel level = (ServerLevel) anvil.getLevel();
        if (level == null) return;
        BlockPos center = anvil.getBlockPos();
        AlphaWerewolfEntity alpha = ModEntities.ALPHA_WEREWOLF.get().create(level);
        if (alpha == null) {
            fail(anvil, FailureReason.SPAWN_REJECTED);
            return;
        }
        alpha.moveTo(center.getX() + 0.5D, center.getY() + 1.15D, center.getZ() + 0.5D,
                owner.getYRot() + 180.0F, 0.0F);
        alpha.configureForHunterTrial(owner.getUUID(), center,
                Component.translatable("entity.howlingwerewolf.hunter_alpha_boss").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        alpha.addTag(HUNTER_ALPHA_TAG);
        alpha.addTag(AlphaIntimidationService.EXEMPT_TAG);
        alpha.setTarget(owner);
        if (!level.addFreshEntity(alpha)) {
            fail(anvil, FailureReason.SPAWN_REJECTED);
            return;
        }
        anvil.beginAlphaPhase(alpha.getUUID());
        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.alpha_arrives")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        level.playSound(null, center, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.56F);
        level.playSound(null, center, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.9F, 0.62F);
        level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.6F, 0.72F);
        broadcastVisual(level, center, owner.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_ARRIVE,
                Vec3.atBottomCenterOf(center), alpha.position(), (float) BARRIER_RADIUS, 3, 0, 44);
    }

    public static boolean onAlphaRevived(AlphaWerewolfEntity alpha) {
        if (!(alpha.level() instanceof ServerLevel level) || alpha.getTrialCenter() == null) return false;
        if (!(level.getBlockEntity(alpha.getTrialCenter()) instanceof SilverForgeBlockEntity anvil)
                || anvil.getTrialPhase() != SilverForgeBlockEntity.PHASE_ALPHA
                || !alpha.getUUID().equals(anvil.getAlphaId())) {
            return false;
        }
        anvil.markAlphaRevived();
        UUID ownerId = anvil.getTrialOwner();
        int casterId = -1;
        if (ownerId != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
            if (owner != null) casterId = owner.getId();
        }
        broadcastVisual(level, anvil.getBlockPos(), casterId, HunterSkillVisualPacket.Kind.ALPHA_TRIAL_REVIVE,
                Vec3.atBottomCenterOf(anvil.getBlockPos()), alpha.position(), (float) BARRIER_RADIUS, 4, 1, 46);
        return true;
    }

    public static void onAlphaDefeated(AlphaWerewolfEntity alpha) {
        if (!(alpha.level() instanceof ServerLevel level) || alpha.getTrialCenter() == null) return;
        if (!(level.getBlockEntity(alpha.getTrialCenter()) instanceof SilverForgeBlockEntity anvil)
                || anvil.getTrialPhase() != SilverForgeBlockEntity.PHASE_ALPHA
                || !alpha.getUUID().equals(anvil.getAlphaId())) {
            return;
        }
        UUID ownerId = anvil.getTrialOwner();
        if (ownerId != null) ACTIVE_TRIALS.remove(ownerId, new TrialLocation(level.dimension(), anvil.getBlockPos()));

        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        if (!isEligibleOwner(owner, level) || !ownerId.equals(alpha.getTrialOwner())) {
            fail(anvil, FailureReason.OWNER_MISSING);
            return;
        }
        if (horizontalDistance(owner.position(), Vec3.atCenterOf(anvil.getBlockPos())) > BARRIER_RADIUS + 1.5D) {
            fail(anvil, FailureReason.OWNER_LEFT);
            return;
        }

        HunterData data = HunterApi.get(owner).orElse(null);
        if (data == null) return;
        boolean firstClear = !data.hasDefeatedHunterAlpha();
        data.setHunterAlphaDefeated(true);
        HunterAdvancements.alphaDefeated(owner);
        HunterNetwork.sync(owner, data);

        if (firstClear) {
            give(owner, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), 2));
            give(owner, new ItemStack(ModItems.MOONBANE_PEARL.get(), 2));
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.victory_first")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else if (level.getDifficulty() == Difficulty.HARD) {
            give(owner, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), 3));
            give(owner, new ItemStack(ModItems.MOONBANE_PEARL.get(), 1));
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.victory_repeat_hard")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else {
            give(owner, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), 2));
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.victory_repeat")
                    .withStyle(ChatFormatting.GOLD));
        }

        broadcastVisual(level, anvil.getBlockPos(), owner.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_VICTORY,
                Vec3.atBottomCenterOf(anvil.getBlockPos()), alpha.position(), (float) BARRIER_RADIUS, 4, 0, 90);
        anvil.resetTrial();
        level.playSound(null, anvil.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.4F, 0.92F);
        level.playSound(null, anvil.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.3F, 1.25F);
    }

    public static void fail(SilverForgeBlockEntity anvil, FailureReason reason) {
        if (!(anvil.getLevel() instanceof ServerLevel level) || !anvil.isAlphaTrialActive()) return;
        UUID ownerId = anvil.getTrialOwner();
        if (ownerId != null) ACTIVE_TRIALS.remove(ownerId, new TrialLocation(level.dimension(), anvil.getBlockPos()));

        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            String key = switch (reason) {
                case OWNER_LEFT -> "message.howlingwerewolf.hunter.alpha_trial.failed_left";
                case ANVIL_BROKEN -> "message.howlingwerewolf.hunter.alpha_trial.failed_broken";
                case SPAWN_REJECTED -> "message.howlingwerewolf.hunter.alpha_trial.failed_spawn";
                default -> "message.howlingwerewolf.hunter.alpha_trial.failed";
            };
            owner.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.DARK_RED));
        }

        discardTrialEntities(level, anvil);
        level.playSound(null, anvil.getBlockPos(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.58F);
        anvil.resetTrial();
    }

    private static void maintainBarrier(ServerLevel level, BlockPos center, ServerPlayer owner, SilverForgeBlockEntity anvil) {
        Vec3 middle = Vec3.atCenterOf(center);
        double ownerDist = horizontalDistance(owner.position(), middle);
        if (ownerDist > BARRIER_RADIUS - 1.25D) {
            pushRadially(level, anvil, owner, middle, false, 1.05D);
        }

        AABB boundaryArea = new AABB(center).inflate(BARRIER_RADIUS + 3.0D, BARRIER_RADIUS + 4.0D, BARRIER_RADIUS + 3.0D);
        for (ServerPlayer other : level.getEntitiesOfClass(ServerPlayer.class, boundaryArea,
                p -> p != owner && !p.isSpectator())) {
            if (horizontalDistance(other.position(), middle) < BARRIER_RADIUS + 1.5D) {
                pushRadially(level, anvil, other, middle, true, 1.20D);
            }
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, boundaryArea,
                e -> belongsToTrial(anvil, e))) {
            if (horizontalDistance(entity.position(), middle) > BARRIER_RADIUS - 1.0D) {
                pushRadially(level, anvil, entity, middle, false, 1.0D);
            }
        }
    }

    private static boolean belongsToTrial(SilverForgeBlockEntity anvil, LivingEntity entity) {
        UUID alphaId = anvil.getAlphaId();
        if (alphaId == null) return false;
        if (alphaId.equals(entity.getUUID())) return true;
        return entity instanceof WerewolfEntity w && alphaId.equals(w.getAlphaOwner());
    }

    private static void pushRadially(ServerLevel level, SilverForgeBlockEntity anvil,
                                     LivingEntity entity, Vec3 center, boolean outward, double strength) {
        Vec3 radial = entity.position().subtract(center).multiply(1.0D, 0.0D, 1.0D);
        if (radial.lengthSqr() < 0.01D) radial = new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 normal = radial.normalize();
        Vec3 push = normal.scale(outward ? strength : -strength);
        entity.setDeltaMovement(push.x, 0.34D, push.z);
        entity.hurtMarked = true;
        if (anvil.allowBarrierRipple(entity.getId(), level.getGameTime())) {
            double h = Mth.clamp(entity.getY() + entity.getBbHeight() * 0.5D - center.y, 0.6D, 8.0D);
            Vec3 hitPos = Vec3.atBottomCenterOf(anvil.getBlockPos()).add(normal.scale(BARRIER_RADIUS)).add(0.0D, h, 0.0D);
            int phase = anvil.isAlphaRevived() ? 2 : (anvil.getTrialPhase() == SilverForgeBlockEntity.PHASE_ALPHA ? 1 : 0);
            broadcastVisual(level, anvil.getBlockPos(), -1, HunterSkillVisualPacket.Kind.ALPHA_TRIAL_BARRIER_HIT,
                    Vec3.atBottomCenterOf(anvil.getBlockPos()), hitPos, (float) BARRIER_RADIUS, 3, phase, 16);
            level.playSound(null, BlockPos.containing(hitPos), SoundEvents.AMETHYST_CLUSTER_HIT,
                    SoundSource.BLOCKS, 0.9F, 1.25F);
        }
    }

    private static void discardTrialEntities(ServerLevel level, SilverForgeBlockEntity anvil) {
        UUID alphaId = anvil.getAlphaId();
        if (alphaId != null) {
            Entity alpha = level.getEntity(alphaId);
            if (alpha instanceof AlphaWerewolfEntity boss && boss.isHunterTrialAlpha()
                    && anvil.getBlockPos().equals(boss.getTrialCenter())) boss.discard();
            AABB arena = new AABB(anvil.getBlockPos()).inflate(BARRIER_RADIUS + 8.0D);
            for (WerewolfEntity minion : level.getEntitiesOfClass(WerewolfEntity.class, arena,
                    w -> alphaId.equals(w.getAlphaOwner()))) {
                minion.discard();
            }
        }
    }

    private static boolean hasOtherPlayerInside(ServerLevel level, BlockPos center, ServerPlayer owner) {
        Vec3 middle = Vec3.atCenterOf(center);
        AABB arena = new AABB(center).inflate(BARRIER_RADIUS, BARRIER_RADIUS + 4.0D, BARRIER_RADIUS);
        return !level.getEntitiesOfClass(ServerPlayer.class, arena,
                p -> p != owner && !p.isSpectator() && horizontalDistance(p.position(), middle) < BARRIER_RADIUS).isEmpty();
    }

    private static double horizontalDistance(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void broadcastVisual(ServerLevel level, BlockPos center, int casterId,
                                        HunterSkillVisualPacket.Kind kind, Vec3 origin, Vec3 target,
                                        float radius, int tier, int comboStep, int durationTicks) {
        HunterNetwork.sendWorldVisual(level, center, new HunterSkillVisualPacket(
                casterId, kind, origin, target, radius, tier, comboStep, durationTicks));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static void reject(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }

    @SubscribeEvent
    public static void blockTrialPortals(EntityTravelToDimensionEvent event) {
        if (event.getEntity().getTags().contains(HUNTER_ALPHA_TAG)) {
            event.setCanceled(true);
        }
    }

    /** Sweeps ACTIVE_TRIALS so chunk-unloaded anvils or teleported/dead owners never soft-lock the player. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ACTIVE_TRIALS.isEmpty()) return;
        var server = event.getServer();
        for (var entry : new java.util.ArrayList<>(ACTIVE_TRIALS.entrySet())) {
            UUID ownerId = entry.getKey();
            TrialLocation loc = entry.getValue();
            ServerLevel level = server.getLevel(loc.dimension());
            ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
            boolean ownerValid = isEligibleOwner(owner, level);
            boolean inside = ownerValid
                    && horizontalDistance(owner.position(), Vec3.atCenterOf(loc.center())) <= BARRIER_RADIUS + 1.5D
                    && Math.abs(owner.getY() - loc.center().getY()) <= BARRIER_RADIUS + 1.5D;
            if (!ownerValid || !inside) {
                FailureReason reason = ownerValid ? FailureReason.OWNER_LEFT : FailureReason.OWNER_MISSING;
                if (level != null && level.hasChunkAt(loc.center())
                        && level.getBlockEntity(loc.center()) instanceof SilverForgeBlockEntity anvil
                        && anvil.isAlphaTrialActive() && ownerId.equals(anvil.getTrialOwner())) {
                    fail(anvil, reason);
                } else {
                    ACTIVE_TRIALS.remove(ownerId);
                    if (owner != null && reason == FailureReason.OWNER_LEFT) {
                        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.failed_left")
                                .withStyle(ChatFormatting.DARK_RED));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TrialLocation loc = ACTIVE_TRIALS.remove(player.getUUID());
        if (loc == null) return;
        ServerLevel level = player.getServer().getLevel(loc.dimension());
        if (level != null && level.hasChunkAt(loc.center())
                && level.getBlockEntity(loc.center()) instanceof SilverForgeBlockEntity anvil
                && anvil.isAlphaTrialActive() && player.getUUID().equals(anvil.getTrialOwner())) {
            fail(anvil, FailureReason.OWNER_MISSING);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        var server = event.getServer();
        for (var entry : new java.util.ArrayList<>(ACTIVE_TRIALS.entrySet())) {
            ServerLevel level = server.getLevel(entry.getValue().dimension());
            if (level != null && level.hasChunkAt(entry.getValue().center())
                    && level.getBlockEntity(entry.getValue().center()) instanceof SilverForgeBlockEntity anvil
                    && anvil.isAlphaTrialActive() && entry.getKey().equals(anvil.getTrialOwner())) {
                fail(anvil, FailureReason.OWNER_MISSING);
            }
        }
        ACTIVE_TRIALS.clear();
    }

    private HunterAlphaTrialManager() {}
}

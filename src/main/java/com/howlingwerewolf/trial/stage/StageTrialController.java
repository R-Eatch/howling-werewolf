package com.howlingwerewolf.trial.stage;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket.TrialCue;
import com.howlingwerewolf.network.SkillVisualPacket.TrialMoment;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.AlphaTrialManager.FailureReason;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public final class StageTrialController {
    private static final String MESSAGE = "message.howlingwerewolf.trial.";
    // Keep the ward's chunks ticking while active, including when its challenger changes dimension.
    private static final DeferredRegister<TicketType> TICKET_TYPES =
            DeferredRegister.create(Registries.TICKET_TYPE, HowlingWerewolf.MOD_ID);
    private static final Supplier<TicketType> WARD_TICKET = TICKET_TYPES.register("stage_trial",
            () -> new TicketType(60, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION
                    | TicketType.FLAG_KEEP_DIMENSION_ACTIVE | TicketType.FLAG_CAN_EXPIRE_IF_UNLOADED));
    private static final int TICKET_DISTANCE = 4;

    public static void registerTickets(IEventBus modBus) {
        TICKET_TYPES.register(modBus);
    }

    public static void tryStart(ServerPlayer player, BlockPos center, StageTrialType stage) {
        RitualAltarBlockEntity altar = AlphaTrialManager.validateSite(player, center);
        if (altar == null) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.isWerewolf() || !data.isTransformed()) {
            reject(player, "transformed_required");
            return;
        }
        if (data.getTrialStage() < stage.requiredPreviousStage()) {
            StageTrialType prerequisite = StageTrialType.byNumber(stage.requiredPreviousStage());
            reject(player, "stage_prereq_required", prerequisite.displayName());
            return;
        }
        if (data.getLevel() < stage.requiredLevel()) {
            reject(player, "stage_level_required", stage.displayName(), stage.requiredLevel());
            return;
        }

        ServerLevel level = player.level();
        if (AlphaTrialManager.hasOtherPlayerInside(level, center, player)) {
            reject(player, "single_player");
            return;
        }
        MoonOathRitual ritual = stage.ritual();
        List<RitualAltarBlockEntity> outer = MoonOathRitual.findOuterAltars(level, center);
        if (!ritual.matchesOffering(altar.getOffering(), true) || !ritual.matchesOuterAltars(outer)) {
            reject(player, "structure_invalid");
            return;
        }

        List<ItemStack> offerings = new ArrayList<>(5);
        offerings.add(altar.getOffering());
        for (RitualAltarBlockEntity other : outer) offerings.add(other.getOffering());
        altar.consumeOffering();
        outer.forEach(RitualAltarBlockEntity::consumeOffering);
        altar.startTrial(player.getUUID(), stage, offerings);
        AlphaTrialManager.trackTrial(level, altar);
        keepArenaLoaded(level, center);
        send(player, stage, "begin", ChatFormatting.DARK_PURPLE);
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.4F, 0.62F);
        AlphaTrialManager.showCue(level, altar, TrialMoment.ACTIVATION, Vec3.atBottomCenterOf(center));
    }

    public static void tick(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner, StageTrialType stage) {
        if (level.getGameTime() % 20 == 0) keepArenaLoaded(level, altar.getBlockPos());
        if (altar.getStageStartedAt() < 0) {
            // Prototypes used a different roster and advanced when a wave died.
            AlphaTrialManager.fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        long elapsed = level.getGameTime() - altar.getStageStartedAt();
        if (elapsed >= StageTrialType.IGNITION_TICKS
                && altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION) altar.finishStageIgnition();
        int nextWave = altar.getStageWave() + 1;
        if (nextWave <= StageTrialType.WAVES && elapsed >= StageTrialType.waveTick(nextWave)
                && !spawnWave(level, altar, owner, stage, nextWave)) return;

        boolean missing = false;
        for (UUID id : altar.getStageMobIds()) {
            Entity entity = level.getEntity(id);
            if (entity instanceof Mob mob && StageTrialEncounters.belongsTo(mob, altar)) {
                // A dying Magma Cube stays tracked until the removal that spawns its tracked children.
                if (mob.isAlive() && !StageTrialEncounters.tick(level, altar, owner, mob)) {
                    AlphaTrialManager.fail(altar, FailureReason.OWNER_LEFT);
                    return;
                }
            } else {
                missing = true;
            }
        }
        if (altar.updateMissingStageMobTicks(missing) >= 100) {
            AlphaTrialManager.fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        if (altar.getStageWave() == StageTrialType.WAVES && altar.getStageMobIds().isEmpty()) {
            victory(level, altar, owner, stage);
        }
    }

    private static boolean spawnWave(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner,
                                  StageTrialType stage, int wave) {
        List<Mob> spawned = StageTrialEncounters.spawnWave(level, altar, owner, stage, wave);
        if (spawned.isEmpty()) {
            AlphaTrialManager.fail(altar, FailureReason.SPAWN_REJECTED);
            return false;
        }
        altar.beginStageWave(wave, spawned.stream().map(Entity::getUUID).toList());
        send(owner, stage, "wave" + wave, ChatFormatting.DARK_RED);
        Vec3 center = Vec3.atBottomCenterOf(altar.getBlockPos());
        ModNetwork.showTrial(level, new TrialCue(TrialMoment.REALM_WAVE, center, center.add(0, 8, 0),
                altar.getTrialPhase(), false, altar.getTrialKind(), spawned.stream().map(Entity::position).toList()));
        level.playSound(null, altar.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 0.7F);
        return true;
    }

    private static void victory(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner, StageTrialType stage) {
        WerewolfData data = WerewolfApi.get(owner).orElse(null);
        if (data == null || !data.isWerewolf() || data.getTrialStage() < stage.requiredPreviousStage()) {
            AlphaTrialManager.fail(altar, FailureReason.OWNER_MISSING);
            return;
        }
        if (!data.hasClearedTrial(stage)) {
            data.setTrialStage(stage.stageNumber());
            data.addBonusSkillPoints(stage.skillReward());
            data.addBonusTreePoints(stage.treeReward());
            ModNetwork.sync(owner, data);
            WerewolfGuide.clearTrial(owner, stage);
            send(owner, stage, "victory", ChatFormatting.GOLD);
        } else {
            owner.sendSystemMessage(Component.translatable(MESSAGE + "stage_repeat_victory", stage.displayName())
                    .withStyle(ChatFormatting.GOLD));
        }
        AlphaTrialManager.showCue(level, altar, TrialMoment.VICTORY, Vec3.atBottomCenterOf(altar.getBlockPos()));
        level.playSound(null, altar.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 1.3F, 0.82F);
        finish(level, altar);
    }

    public static void fail(ServerLevel level, RitualAltarBlockEntity altar, FailureReason reason) {
        UUID ownerId = altar.getTrialOwner();
        ServerPlayer owner = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        StageTrialType stage = altar.getStageType();
        if (owner != null && stage != null) owner.sendSystemMessage(failureMessage(stage, reason));
        for (UUID id : altar.getStageMobIds()) {
            Entity entity = level.getEntity(id);
            if (entity != null) entity.discard();
        }
        BlockPos center = altar.getBlockPos();
        if (reason == FailureReason.SPAWN_REJECTED) {
            for (ItemStack stack : altar.getStageOfferings()) {
                ItemEntity refund = new ItemEntity(level, center.getX() + 0.5, center.getY() + 1.25,
                        center.getZ() + 0.5, stack.copy());
                refund.setDefaultPickUpDelay();
                level.addFreshEntity(refund);
            }
        }
        level.playSound(null, center, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.55F);
        finish(level, altar);
    }

    public static Component failureMessage(StageTrialType stage, FailureReason reason) {
        return (reason == FailureReason.SPAWN_REJECTED ? Component.translatable(MESSAGE + "stage_spawn_rejected")
                : Component.translatable(MESSAGE + "stage_failed", stage.displayName())).withStyle(ChatFormatting.DARK_RED);
    }

    private static void keepArenaLoaded(ServerLevel level, BlockPos center) {
        level.getChunkSource().addTicketWithRadius(WARD_TICKET.get(), ChunkPos.containing(center), TICKET_DISTANCE);
    }

    private static void finish(ServerLevel level, RitualAltarBlockEntity altar) {
        AlphaTrialManager.stopTracking(level, altar);
        BlockPos center = altar.getBlockPos();
        ChunkPos chunk = ChunkPos.containing(center);
        if (!AlphaTrialManager.hasActiveStageTrialInChunk(level, chunk)) {
            level.getChunkSource().removeTicketWithRadius(WARD_TICKET.get(), chunk, TICKET_DISTANCE);
        }
        altar.resetTrial();
    }

    private static void reject(ServerPlayer player, String key, Object... args) {
        AlphaTrialManager.reject(player, MESSAGE + key, args);
    }

    private static void send(ServerPlayer player, StageTrialType stage, String moment, ChatFormatting color) {
        player.sendSystemMessage(Component.translatable(stage.messageKey(moment)).withStyle(color));
    }

    private StageTrialController() {}
}

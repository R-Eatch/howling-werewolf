package com.howlingwerewolf.network;

import com.howlingwerewolf.moonfall.MoonfallPacket;

import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModNetwork {
    private static final String PROTOCOL = "48";

    /** Registers all gameplay payloads; handlers run on the main game thread by default. */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToClient(PerceptionPacket.TYPE, PerceptionPacket.STREAM_CODEC, PerceptionPacket::handle);
        registrar.playToServer(CompanionActionPacket.TYPE, CompanionActionPacket.STREAM_CODEC, CompanionActionPacket::handle);
        registrar.playToClient(CompanionViewPacket.TYPE, CompanionViewPacket.STREAM_CODEC, CompanionViewPacket::handle);
        registrar.playToClient(SyncWerewolfDataPacket.TYPE, SyncWerewolfDataPacket.STREAM_CODEC,
                SyncWerewolfDataPacket::handle);
        registrar.playToClient(FeralPursuitPacket.TYPE, FeralPursuitPacket.STREAM_CODEC, FeralPursuitPacket::handle);
        registrar.playToClient(InstinctSyncPacket.TYPE, InstinctSyncPacket.STREAM_CODEC, InstinctSyncPacket::handle);
        registrar.playToClient(MoonfallPacket.TYPE, MoonfallPacket.STREAM_CODEC, MoonfallPacket::handle);
        registrar.playToClient(BadgeActivationPacket.TYPE, BadgeActivationPacket.STREAM_CODEC,
                BadgeActivationPacket::handle);
        registrar.playToClient(PounceMotionPacket.TYPE, PounceMotionPacket.STREAM_CODEC, PounceMotionPacket::handle);
        registrar.playToClient(SkillVisualPacket.TYPE, SkillVisualPacket.STREAM_CODEC, SkillVisualPacket::handle);
        registrar.playToServer(TransformRequestPacket.TYPE, TransformRequestPacket.STREAM_CODEC,
                TransformRequestPacket::handle);
        registrar.playToServer(UpgradeTreeSkillPacket.TYPE, UpgradeTreeSkillPacket.STREAM_CODEC,
                UpgradeTreeSkillPacket::handle);
        registrar.playToServer(UnlockAbilityPacket.TYPE, UnlockAbilityPacket.STREAM_CODEC,
                UnlockAbilityPacket::handle);
        registrar.playToServer(ToggleAbilityPacket.TYPE, ToggleAbilityPacket.STREAM_CODEC,
                ToggleAbilityPacket::handle);
        registrar.playToServer(ToggleBeastModePacket.TYPE, ToggleBeastModePacket.STREAM_CODEC,
                ToggleBeastModePacket::handle);
        registrar.playToServer(ToggleQuadrupedModePacket.TYPE, ToggleQuadrupedModePacket.STREAM_CODEC,
                ToggleQuadrupedModePacket::handle);
        registrar.playToServer(ToggleNightVisionPacket.TYPE, ToggleNightVisionPacket.STREAM_CODEC,
                ToggleNightVisionPacket::handle);
        registrar.playToServer(UseAbilityPacket.TYPE, UseAbilityPacket.STREAM_CODEC,
                UseAbilityPacket::handle);
        registrar.playToServer(PounceTargetPacket.TYPE, PounceTargetPacket.STREAM_CODEC, PounceTargetPacket::handle);
        registrar.playToServer(ScentTrackingPacket.TYPE, ScentTrackingPacket.STREAM_CODEC, ScentTrackingPacket::handle);
        registrar.playToServer(SetClawSlotPacket.TYPE, SetClawSlotPacket.STREAM_CODEC,
                SetClawSlotPacket::handle);
        registrar.playToServer(ResetProgressionPacket.TYPE, ResetProgressionPacket.STREAM_CODEC,
                ResetProgressionPacket::handle);
        registrar.playToServer(RequestWerewolfSyncPacket.TYPE, RequestWerewolfSyncPacket.STREAM_CODEC,
                RequestWerewolfSyncPacket::handle);
        registrar.playToServer(SetWerewolfSkinPacket.TYPE, SetWerewolfSkinPacket.STREAM_CODEC,
                SetWerewolfSkinPacket::handle);
        com.howlingwerewolf.hunter.network.HunterNetwork.register(registrar);
    }

    public static void syncToSelf(ServerPlayer player, WerewolfData data) {
        PacketDistributor.sendToPlayer(player, createSyncPacket(player.getId(), data));
    }

    private static final java.util.Map<ServerPlayer, CompoundTag> LAST_APPEARANCE = new java.util.WeakHashMap<>();

    public static SyncWerewolfDataPacket publicPacket(int entityId, WerewolfData data) {
        return new SyncWerewolfDataPacket(entityId, data.presentation());
    }

    public static void sync(ServerPlayer player, WerewolfData data) {
        CompoundTag snapshot = data.serializeNBT();
        WerewolfPersistence.writeSnapshot(player, snapshot);
        PacketDistributor.sendToPlayer(player, personalPacket(player.getId(), data, snapshot));
        var visible = publicPacket(player.getId(), data);
        if (!visible.data().equals(LAST_APPEARANCE.put(player, visible.data()))) {
            PacketDistributor.sendToPlayersTrackingEntity(player, visible);
        }
    }

    public static SyncWerewolfDataPacket createSyncPacket(int entityId, WerewolfData data) {
        return personalPacket(entityId, data, data.serializeNBT());
    }

    private static SyncWerewolfDataPacket personalPacket(int entityId, WerewolfData data, CompoundTag syncData) {
        if (data.isSuspended()) syncData.putBoolean("NetworkConflict", true);
        syncData.putInt("NetworkMaxLevel", WerewolfData.getMaxLevel());
        syncData.putString("NetworkBadgeXpRate", com.howlingwerewolf.HWConfig.alphaBadgeXpRate()
                .stripTrailingZeros().toPlainString());
        syncData.putBoolean("NetworkInstinct", data.instinctEnabled());
        syncData.putBoolean("NetworkMoonBlessing", data.moonBlessingEnabled());
        syncData.putBoolean("NetworkMoonfall", data.moonfallEnabled());
        return new SyncWerewolfDataPacket(entityId, syncData);
    }

    public static void showBadgeActivation(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new BadgeActivationPacket());
    }

    public static void showPounce(ServerPlayer player, PounceAbility.Motion motion) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new PounceMotionPacket(player.getId(), motion, player.getDeltaMovement()));
    }

    public static void showSkill(LivingEntity anchor, SkillVisualPacket.Effect effect) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(anchor,
                new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect));
    }

    /** Linked cues are visible to players tracking either endpoint. */
    public static void showSkill(ServerPlayer caster, LivingEntity subject, SkillVisualPacket.Effect effect) {
        showSkill(caster, List.of(subject), effect);
    }

    public static void showSkill(ServerPlayer caster, Collection<? extends LivingEntity> subjects,
                                 SkillVisualPacket.Effect effect) {
        var chunks = caster.level().getChunkSource().chunkMap;
        Set<ServerPlayer> viewers = new HashSet<>(chunks.getPlayersWatching(caster));
        viewers.add(caster);
        for (LivingEntity subject : subjects) {
            viewers.addAll(chunks.getPlayersWatching(subject));
            if (subject instanceof ServerPlayer player) viewers.add(player);
        }
        SkillVisualPacket packet = new SkillVisualPacket(caster.getId(), caster.level().getGameTime(), effect);
        for (ServerPlayer viewer : viewers) PacketDistributor.sendToPlayer(viewer, packet);
    }

    /** World cues reach the players watching either the altar or the effect's origin. */
    public static void showTrial(ServerLevel level, SkillVisualPacket.TrialCue cue) {
        var chunks = level.getChunkSource().chunkMap;
        var center = BlockPos.containing(cue.center());
        var focus = BlockPos.containing(cue.focus());
        Set<ServerPlayer> viewers = new HashSet<>(chunks.getPlayers(ChunkPos.containing(center), false));
        viewers.addAll(chunks.getPlayers(ChunkPos.containing(focus), false));
        SkillVisualPacket packet = new SkillVisualPacket(-1, level.getGameTime(), cue);
        for (ServerPlayer viewer : viewers) PacketDistributor.sendToPlayer(viewer, packet);
    }

    public static void showSkillTo(ServerPlayer viewer, LivingEntity anchor, SkillVisualPacket.Effect effect) {
        PacketDistributor.sendToPlayer(viewer, new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect));
    }

    private ModNetwork() {}
}

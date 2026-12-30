package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.moonfall.MoonfallPacket;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModNetwork {
    private static final String PROTOCOL = "48";
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(HowlingWerewolf.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();
    private static int nextId;
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;
        CHANNEL.messageBuilder(PerceptionPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PerceptionPacket::encode).decoder(PerceptionPacket::decode)
                .consumerMainThread(PerceptionPacket::handle).add();
        CHANNEL.messageBuilder(SyncWerewolfDataPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncWerewolfDataPacket::encode).decoder(SyncWerewolfDataPacket::decode)
                .consumerMainThread(SyncWerewolfDataPacket::handle).add();
        CHANNEL.messageBuilder(TransformRequestPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TransformRequestPacket::encode).decoder(TransformRequestPacket::decode)
                .consumerMainThread(TransformRequestPacket::handle).add();
        CHANNEL.messageBuilder(UpgradeTreeSkillPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpgradeTreeSkillPacket::encode).decoder(UpgradeTreeSkillPacket::decode)
                .consumerMainThread(UpgradeTreeSkillPacket::handle).add();
        CHANNEL.messageBuilder(UnlockAbilityPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UnlockAbilityPacket::encode).decoder(UnlockAbilityPacket::decode)
                .consumerMainThread(UnlockAbilityPacket::handle).add();
        CHANNEL.messageBuilder(ToggleBeastModePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleBeastModePacket::encode).decoder(ToggleBeastModePacket::decode)
                .consumerMainThread(ToggleBeastModePacket::handle).add();
        CHANNEL.messageBuilder(ToggleQuadrupedModePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleQuadrupedModePacket::encode).decoder(ToggleQuadrupedModePacket::decode)
                .consumerMainThread(ToggleQuadrupedModePacket::handle).add();
        CHANNEL.messageBuilder(ToggleNightVisionPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleNightVisionPacket::encode).decoder(ToggleNightVisionPacket::decode)
                .consumerMainThread(ToggleNightVisionPacket::handle).add();
        CHANNEL.messageBuilder(UseAbilityPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UseAbilityPacket::encode).decoder(UseAbilityPacket::decode)
                .consumerMainThread(UseAbilityPacket::handle).add();
        CHANNEL.messageBuilder(SetClawSlotPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetClawSlotPacket::encode).decoder(SetClawSlotPacket::decode)
                .consumerMainThread(SetClawSlotPacket::handle).add();
        CHANNEL.messageBuilder(ResetProgressionPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ResetProgressionPacket::encode).decoder(ResetProgressionPacket::decode)
                .consumerMainThread(ResetProgressionPacket::handle).add();
        CHANNEL.messageBuilder(BadgeActivationPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BadgeActivationPacket::encode).decoder(BadgeActivationPacket::decode)
                .consumerMainThread(BadgeActivationPacket::handle).add();
        CHANNEL.messageBuilder(RequestWerewolfSyncPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RequestWerewolfSyncPacket::encode).decoder(RequestWerewolfSyncPacket::decode)
                .consumerMainThread(RequestWerewolfSyncPacket::handle).add();
        CHANNEL.messageBuilder(SetWerewolfSkinPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetWerewolfSkinPacket::encode).decoder(SetWerewolfSkinPacket::decode)
                .consumerMainThread(SetWerewolfSkinPacket::handle).add();
        CHANNEL.messageBuilder(CompanionActionPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CompanionActionPacket::encode).decoder(CompanionActionPacket::decode)
                .consumerMainThread(CompanionActionPacket::handle).add();
        CHANNEL.messageBuilder(CompanionViewPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CompanionViewPacket::encode).decoder(CompanionViewPacket::decode)
                .consumerMainThread(CompanionViewPacket::handle).add();
        CHANNEL.messageBuilder(PounceMotionPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PounceMotionPacket::encode).decoder(PounceMotionPacket::decode)
                .consumerMainThread(PounceMotionPacket::handle).add();
        CHANNEL.messageBuilder(PounceTargetPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PounceTargetPacket::encode).decoder(PounceTargetPacket::decode)
                .consumerMainThread(PounceTargetPacket::handle).add();
        CHANNEL.messageBuilder(ScentTrackingPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ScentTrackingPacket::encode).decoder(ScentTrackingPacket::decode)
                .consumerMainThread(ScentTrackingPacket::handle).add();
        CHANNEL.messageBuilder(ToggleAbilityPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleAbilityPacket::encode).decoder(ToggleAbilityPacket::decode)
                .consumerMainThread(ToggleAbilityPacket::handle).add();
        CHANNEL.messageBuilder(SkillVisualPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SkillVisualPacket::encode).decoder(SkillVisualPacket::decode)
                .consumerMainThread(SkillVisualPacket::handle).add();
        CHANNEL.messageBuilder(FeralPursuitPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FeralPursuitPacket::encode).decoder(FeralPursuitPacket::decode)
                .consumerMainThread(FeralPursuitPacket::handle).add();
        CHANNEL.messageBuilder(InstinctSyncPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(InstinctSyncPacket::encode).decoder(InstinctSyncPacket::decode)
                .consumerMainThread(InstinctSyncPacket::handle).add();
        CHANNEL.messageBuilder(MoonfallPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MoonfallPacket::encode).decoder(MoonfallPacket::decode)
                .consumerMainThread(MoonfallPacket::handle).add();
        com.howlingwerewolf.hunter.network.HunterNetwork.register(CHANNEL, () -> nextId++);
    }

    public static void syncToSelf(ServerPlayer player, WerewolfData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), createSyncPacket(player.getId(), data));
    }

    private static final java.util.Map<ServerPlayer, CompoundTag> LAST_APPEARANCE = new java.util.WeakHashMap<>();

    public static SyncWerewolfDataPacket publicPacket(int entityId, WerewolfData data) {
        return new SyncWerewolfDataPacket(entityId, data.presentation());
    }

    public static void sync(ServerPlayer player, WerewolfData data) {
        CompoundTag snapshot = data.serializeNBT();
        WerewolfPersistence.writeSnapshot(player, snapshot);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), personalPacket(player.getId(), data, snapshot));
        var visible = publicPacket(player.getId(), data);
        if (!visible.data().equals(LAST_APPEARANCE.put(player, visible.data()))) {
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), visible);
        }
    }

    /** Pure packet-payload builder isolated from SimpleChannel static init for offline unit tests. */
    public static final class Snapshots {
        public static SyncWerewolfDataPacket createSyncPacket(int entityId, WerewolfData data) {
            return personalPacket(entityId, data, data.serializeNBT());
        }

        public static SyncWerewolfDataPacket personalPacket(int entityId, WerewolfData data, CompoundTag syncData) {
            if (data.isSuspended()) syncData.putBoolean("NetworkConflict", true);
            syncData.putInt("NetworkMaxLevel", WerewolfData.getMaxLevel());
            syncData.putString("NetworkBadgeXpRate", com.howlingwerewolf.HWConfig.alphaBadgeXpRate()
                    .stripTrailingZeros().toPlainString());
            syncData.putBoolean("NetworkInstinct", data.instinctEnabled());
            syncData.putBoolean("NetworkMoonBlessing", data.moonBlessingEnabled());
            syncData.putBoolean("NetworkMoonfall", data.moonfallEnabled());
            return new SyncWerewolfDataPacket(entityId, syncData);
        }

        private Snapshots() {}
    }

    public static SyncWerewolfDataPacket createSyncPacket(int entityId, WerewolfData data) {
        return Snapshots.createSyncPacket(entityId, data);
    }

    private static SyncWerewolfDataPacket personalPacket(int entityId, WerewolfData data, CompoundTag syncData) {
        return Snapshots.personalPacket(entityId, data, syncData);
    }

    public static void showBadgeActivation(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BadgeActivationPacket());
    }

    public static void showPounce(ServerPlayer player, PounceAbility.Motion motion) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new PounceMotionPacket(player.getId(), motion, player.getDeltaMovement()));
    }

    public static void showSkill(LivingEntity anchor, SkillVisualPacket.Effect effect) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> anchor),
                new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect));
    }

    public static void showSkill(ServerPlayer caster, LivingEntity subject, SkillVisualPacket.Effect effect) {
        showSkill(caster, List.of(subject), effect);
    }

    /** Linked cues are visible to each player tracking any endpoint, once per cue. */
    public static void showSkill(ServerPlayer caster, Collection<? extends LivingEntity> subjects,
                                 SkillVisualPacket.Effect effect) {
        Set<ServerPlayer> viewers = new HashSet<>();
        addTrackingViewers(caster.serverLevel(), caster, viewers);
        for (LivingEntity subject : subjects) addTrackingViewers(caster.serverLevel(), subject, viewers);
        SkillVisualPacket packet = new SkillVisualPacket(caster.getId(), caster.level().getGameTime(), effect);
        for (ServerPlayer viewer : viewers) sendSkill(viewer, packet);
    }

    private static void addTrackingViewers(ServerLevel level, LivingEntity anchor, Set<ServerPlayer> viewers) {
        var entry = level.getChunkSource().chunkMap.entityMap.get(anchor.getId());
        if (entry != null) entry.seenBy.forEach(connection -> viewers.add(connection.getPlayer()));
        if (anchor instanceof ServerPlayer player) viewers.add(player);
    }

    public static void showTrial(ServerLevel level, SkillVisualPacket.TrialCue cue) {
        var chunks = level.getChunkSource().chunkMap;
        var center = new ChunkPos(BlockPos.containing(cue.center()));
        var focus = new ChunkPos(BlockPos.containing(cue.focus()));
        Set<ServerPlayer> viewers = new HashSet<>(chunks.getPlayers(center, false));
        if (!center.equals(focus)) viewers.addAll(chunks.getPlayers(focus, false));
        SkillVisualPacket packet = new SkillVisualPacket(-1, level.getGameTime(), cue);
        for (ServerPlayer viewer : viewers) sendSkill(viewer, packet);
    }

    public static void showSkillTo(ServerPlayer viewer, LivingEntity anchor, SkillVisualPacket.Effect effect) {
        sendSkill(viewer, new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect));
    }

    private static void sendSkill(ServerPlayer viewer, SkillVisualPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet);
    }

    private ModNetwork() {}
}

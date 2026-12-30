package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.moonfall.MoonfallPacket;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.content.ModRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModNetwork {
    public static final String PROTOCOL = "48";

    // Fabric advertises configuration channels before gameplay payloads can be sent.
    public record Protocol() implements CustomPacketPayload {
        public static final Type<Protocol> TYPE = new Type<>(ModRegistry.id("protocol_" + PROTOCOL));
        private static final StreamCodec<FriendlyByteBuf, Protocol> CODEC = StreamCodec.unit(new Protocol());

        @Override public Type<Protocol> type() { return TYPE; }
    }

    public static void register() {
        PayloadTypeRegistry.clientboundConfiguration().register(Protocol.TYPE, Protocol.CODEC);
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (ServerConfigurationNetworking.canSend(handler, Protocol.TYPE)) return;
            var metadata = FabricLoader.getInstance().getModContainer(HowlingWerewolf.MOD_ID).orElseThrow().getMetadata();
            handler.disconnect(Component.translatable("multiplayer.disconnect.incompatible",
                    metadata.getName() + " " + metadata.getVersion().getFriendlyString()));
        });
        PayloadTypeRegistry.clientboundPlay().register(InstinctSyncPacket.TYPE, InstinctSyncPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PerceptionPacket.TYPE, PerceptionPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MoonfallPacket.TYPE, MoonfallPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FeralPursuitPacket.TYPE, FeralPursuitPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkillVisualPacket.TYPE, SkillVisualPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BadgeActivationPacket.TYPE, BadgeActivationPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PounceMotionPacket.TYPE, PounceMotionPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ScentTrackingPacket.TYPE, ScentTrackingPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ScentTrackingPacket.TYPE, (packet, context) ->
                context.server().execute(() -> packet.handle(context.player())));
        PayloadTypeRegistry.serverboundPlay().register(PounceTargetPacket.TYPE, PounceTargetPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PounceTargetPacket.TYPE, (packet, context) -> context.server().execute(() -> PounceTargetPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(RequestWerewolfSyncPacket.TYPE, RequestWerewolfSyncPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestWerewolfSyncPacket.TYPE, (packet, context) -> context.server().execute(() -> RequestWerewolfSyncPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(ResetProgressionPacket.TYPE, ResetProgressionPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ResetProgressionPacket.TYPE, (packet, context) -> context.server().execute(() -> ResetProgressionPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(SetClawSlotPacket.TYPE, SetClawSlotPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetClawSlotPacket.TYPE, (packet, context) -> context.server().execute(() -> SetClawSlotPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(SetWerewolfSkinPacket.TYPE, SetWerewolfSkinPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetWerewolfSkinPacket.TYPE, (packet, context) -> context.server().execute(() -> SetWerewolfSkinPacket.handle(packet, context)));
        PayloadTypeRegistry.clientboundPlay().register(SyncWerewolfDataPacket.TYPE, SyncWerewolfDataPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleBeastModePacket.TYPE, ToggleBeastModePacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleBeastModePacket.TYPE, (packet, context) -> context.server().execute(() -> ToggleBeastModePacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(ToggleNightVisionPacket.TYPE, ToggleNightVisionPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleNightVisionPacket.TYPE, (packet, context) -> context.server().execute(() -> ToggleNightVisionPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(ToggleQuadrupedModePacket.TYPE, ToggleQuadrupedModePacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleQuadrupedModePacket.TYPE, (packet, context) -> context.server().execute(() -> ToggleQuadrupedModePacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(TransformRequestPacket.TYPE, TransformRequestPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TransformRequestPacket.TYPE, (packet, context) -> context.server().execute(() -> TransformRequestPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(UnlockAbilityPacket.TYPE, UnlockAbilityPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UnlockAbilityPacket.TYPE, (packet, context) -> context.server().execute(() -> UnlockAbilityPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(UpgradeTreeSkillPacket.TYPE, UpgradeTreeSkillPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UpgradeTreeSkillPacket.TYPE, (packet, context) -> context.server().execute(() -> UpgradeTreeSkillPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(UseAbilityPacket.TYPE, UseAbilityPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleAbilityPacket.TYPE, ToggleAbilityPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleAbilityPacket.TYPE, (packet, context) -> context.server().execute(() -> ToggleAbilityPacket.handle(packet, context)));
        PayloadTypeRegistry.serverboundPlay().register(CompanionActionPacket.TYPE, CompanionActionPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CompanionActionPacket.TYPE, (packet, context) -> context.server().execute(() -> CompanionActionPacket.handle(packet, context)));
        PayloadTypeRegistry.clientboundPlay().register(CompanionViewPacket.TYPE, CompanionViewPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UseAbilityPacket.TYPE, (packet, context) -> context.server().execute(() -> UseAbilityPacket.handle(packet, context)));
        com.howlingwerewolf.hunter.network.HunterNetwork.register();
    }

    public static void sendToPlayer(ServerPlayer player, net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        if (ServerPlayNetworking.canSend(player, packet.type())) ServerPlayNetworking.send(player, packet);
    }
    public static void syncToSelf(ServerPlayer player, WerewolfData data) {
        ServerPlayNetworking.send(player, createSyncPacket(player.getId(), data));
    }

    private static final java.util.Map<ServerPlayer, CompoundTag> LAST_APPEARANCE = new java.util.WeakHashMap<>();

    public static SyncWerewolfDataPacket publicPacket(int entityId, WerewolfData data) {
        return new SyncWerewolfDataPacket(entityId, data.presentation());
    }

    public static void sync(ServerPlayer player, WerewolfData data) {
        CompoundTag snapshot = data.serializeNBT();
        WerewolfPersistence.writeSnapshot(player, snapshot);
        sendToPlayer(player, personalPacket(player.getId(), data, snapshot));
        var visible = publicPacket(player.getId(), data);
        if (!visible.data().equals(LAST_APPEARANCE.put(player, visible.data()))) {
            for (ServerPlayer observer : PlayerLookup.tracking(player)) sendToPlayer(observer, visible);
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
        sendToPlayer(player, new BadgeActivationPacket());
    }

    public static void showPounce(ServerPlayer player, PounceAbility.Motion motion) {
        var packet = new PounceMotionPacket(player.getId(), motion, player.getDeltaMovement());
        sendToPlayer(player, packet);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) sendToPlayer(observer, packet);
    }

    public static void showSkill(LivingEntity anchor, SkillVisualPacket.Effect effect) {
        broadcastSkill(anchor, List.of(), effect);
    }

    public static void showSkill(ServerPlayer caster, LivingEntity subject, SkillVisualPacket.Effect effect) {
        showSkill(caster, List.of(subject), effect);
    }

    public static void showSkill(ServerPlayer caster, Collection<? extends LivingEntity> subjects,
                                 SkillVisualPacket.Effect effect) {
        broadcastSkill(caster, subjects, effect);
    }

    /** Linked cues reach the observers and player entities at both ends of each link. */
    private static void broadcastSkill(LivingEntity anchor, Collection<? extends LivingEntity> subjects,
                                       SkillVisualPacket.Effect effect) {
        Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(anchor));
        if (anchor instanceof ServerPlayer player) viewers.add(player);
        for (LivingEntity subject : subjects) {
            viewers.addAll(PlayerLookup.tracking(subject));
            if (subject instanceof ServerPlayer player) viewers.add(player);
        }
        var packet = new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect);
        for (ServerPlayer viewer : viewers) sendToPlayer(viewer, packet);
    }

    /** World cues reach the players watching either the altar or the effect's origin. */
    public static void showTrial(ServerLevel level, SkillVisualPacket.TrialCue cue) {
        Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(level, BlockPos.containing(cue.center())));
        viewers.addAll(PlayerLookup.tracking(level, BlockPos.containing(cue.focus())));
        var packet = new SkillVisualPacket(-1, level.getGameTime(), cue);
        for (ServerPlayer viewer : viewers) sendToPlayer(viewer, packet);
    }

    public static void showSkillTo(ServerPlayer viewer, LivingEntity anchor, SkillVisualPacket.Effect effect) {
        sendToPlayer(viewer, new SkillVisualPacket(anchor.getId(), anchor.level().getGameTime(), effect));
    }

    private ModNetwork() {}
}

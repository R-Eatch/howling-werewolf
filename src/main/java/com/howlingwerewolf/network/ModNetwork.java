package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import net.minecraft.nbt.CompoundTag;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;

public final class ModNetwork {
    public static void register() {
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
    }

    public static void sendToPlayer(ServerPlayer player, net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        if (ServerPlayNetworking.canSend(player, packet.type())) ServerPlayNetworking.send(player, packet);
    }
    public static void syncToSelf(ServerPlayer player, WerewolfData data) {
        ServerPlayNetworking.send(player, createSyncPacket(player.getId(), data));
    }

    public static void sync(ServerPlayer player, WerewolfData data) {
        WerewolfPersistence.save(player, data);
        var packet = createSyncPacket(player.getId(), data);
        sendToPlayer(player, packet);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) sendToPlayer(observer, packet);
    }

    /** Every recipient, including new observers, needs the authoritative progression limit. */
    public static SyncWerewolfDataPacket createSyncPacket(int entityId, WerewolfData data) {
        CompoundTag syncData = data.serializeNBT();
        syncData.putInt("NetworkMaxLevel", WerewolfData.getMaxLevel());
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

    private ModNetwork() {}
}

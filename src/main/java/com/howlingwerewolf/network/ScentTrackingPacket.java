package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.ScentTracking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** C2S request for Scent Tracking: trigger/record scent or cycle between Sense All and Track Target modes. */
public record ScentTrackingPacket(Action action, int targetEntityId) implements CustomPacketPayload {
    public enum Action { TRIGGER, CYCLE_MODE }

    public static final Type<ScentTrackingPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "scent_tracking"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScentTrackingPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeEnum(packet.action());
                buf.writeVarInt(packet.targetEntityId());
            },
            buf -> new ScentTrackingPacket(buf.readEnum(Action.class), buf.readVarInt()));

    public ScentTrackingPacket(Action action) {
        this(action, -1);
    }

    @Override
    public Type<ScentTrackingPacket> type() {
        return TYPE;
    }

    public static void handle(ScentTrackingPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender)) return;
        if (packet.action() == Action.CYCLE_MODE) ScentTracking.cycleMode(sender);
        else ScentTracking.triggerOrRecord(sender, packet.targetEntityId());
    }
}

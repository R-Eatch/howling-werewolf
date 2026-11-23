package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.ScentTracking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ScentTrackingPacket(Action action, int targetEntityId) {
    public enum Action { TRIGGER, CYCLE_MODE }

    public ScentTrackingPacket(Action action) { this(action, -1); }

    public static void encode(ScentTrackingPacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.action());
        buf.writeVarInt(packet.targetEntityId());
    }

    public static ScentTrackingPacket decode(FriendlyByteBuf buf) {
        return new ScentTrackingPacket(buf.readEnum(Action.class), buf.readVarInt());
    }

    public static void handle(ScentTrackingPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ServerPlayer player = ctx.getSender();
        if (player != null) {
            if (packet.action() == Action.CYCLE_MODE) ScentTracking.cycleMode(player);
            else ScentTracking.triggerOrRecord(player, packet.targetEntityId());
        }
        ctx.setPacketHandled(true);
    }
}

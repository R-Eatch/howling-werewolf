/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.client.ClientPacketHandlers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Frequent personal updates avoid re-sending the skill tree and refreshing entity dimensions. */
public record InstinctSyncPacket(int playerId, double value, long end, long protection, boolean fury, boolean howl)
        implements CustomPacketPayload {
    public static final Type<InstinctSyncPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "sync_instinct"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InstinctSyncPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarInt(packet.playerId);
                buf.writeDouble(packet.value);
                buf.writeVarLong(packet.end);
                buf.writeVarLong(packet.protection);
                buf.writeBoolean(packet.fury);
                buf.writeBoolean(packet.howl);
            },
            buf -> new InstinctSyncPacket(buf.readVarInt(), buf.readDouble(), buf.readVarLong(),
                    buf.readVarLong(), buf.readBoolean(), buf.readBoolean()));

    @Override public Type<InstinctSyncPacket> type() { return TYPE; }

    public static void send(ServerPlayer player, InstinctState state, boolean howl, boolean updateObservers) {
        long now = player.level().getGameTime();
        var stage = state.stageAt(now);
        var packet = new InstinctSyncPacket(player.getId(), state.valueAt(now), stage.timed() ? state.end() : 0,
                state.protectionEndAt(now), stage == InstinctState.Stage.PRIMAL_FURY, howl);
        PacketDistributor.sendToPlayer(player, packet);
        if (howl || updateObservers) {
            PacketDistributor.sendToPlayersTrackingEntity(player, new InstinctSyncPacket(
                    player.getId(), 0, packet.end(), 0, packet.fury(), howl));
        }
    }

    /** Sends active Feral/Primal Fury visual state to a newly tracking observer without leaking private instinct values. */
    public static void sendPublicTo(ServerPlayer observer, ServerPlayer target, InstinctState state) {
        long now = target.level().getGameTime();
        var stage = state.stageAt(now);
        if (!stage.timed()) return;
        PacketDistributor.sendToPlayer(observer, new InstinctSyncPacket(
                target.getId(), 0, state.end(), 0, stage == InstinctState.Stage.PRIMAL_FURY, false));
    }

    public static void handle(InstinctSyncPacket packet, IPayloadContext context) {
        ClientPacketHandlers.applyInstinct(packet);
    }
}

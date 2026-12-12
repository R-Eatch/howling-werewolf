/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Frequent personal updates avoid re-sending the skill tree and refreshing entity dimensions. */
public record InstinctSyncPacket(int playerId, double value, long end, long protection, boolean fury, boolean howl) {
    public static void encode(InstinctSyncPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.playerId);
        buf.writeDouble(packet.value);
        buf.writeVarLong(packet.end);
        buf.writeVarLong(packet.protection);
        buf.writeBoolean(packet.fury);
        buf.writeBoolean(packet.howl);
    }

    public static InstinctSyncPacket decode(FriendlyByteBuf buf) {
        return new InstinctSyncPacket(buf.readVarInt(), buf.readDouble(), buf.readVarLong(),
                buf.readVarLong(), buf.readBoolean(), buf.readBoolean());
    }

    public static void send(ServerPlayer player, InstinctState state, boolean howl, boolean updateObservers) {
        long now = player.level().getGameTime();
        var stage = state.stageAt(now);
        var packet = new InstinctSyncPacket(player.getId(), state.valueAt(now), stage.timed() ? state.end() : 0,
                state.protectionEndAt(now), stage == InstinctState.Stage.PRIMAL_FURY, howl);
        if (howl || updateObservers) {
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
        } else {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    public static void handle(InstinctSyncPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.applyInstinct(packet));
        context.get().setPacketHandled(true);
    }
}

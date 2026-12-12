/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Keep looking at this entity through melee contact. A negative ID releases the target immediately. */
public record FeralPursuitPacket(int targetId) {
    public static void encode(FeralPursuitPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.targetId);
    }

    public static FeralPursuitPacket decode(FriendlyByteBuf buf) {
        return new FeralPursuitPacket(buf.readVarInt());
    }

    public static void handle(FeralPursuitPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.pursue(packet.targetId()));
        context.get().setPacketHandled(true);
    }
}

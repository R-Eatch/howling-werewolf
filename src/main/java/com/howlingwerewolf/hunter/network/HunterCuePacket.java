/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record HunterCuePacket(int entityId, HunterNetwork.Cue cue) {
    public static void encode(HunterCuePacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId());
        buf.writeEnum(packet.cue());
    }

    public static HunterCuePacket decode(FriendlyByteBuf buf) {
        return new HunterCuePacket(buf.readVarInt(), buf.readEnum(HunterNetwork.Cue.class));
    }

    public static void handle(HunterCuePacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.applyCue(packet));
        context.get().setPacketHandled(true);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterApi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RequestHunterSyncPacket() {
    public static void encode(RequestHunterSyncPacket packet, FriendlyByteBuf buf) {
    }

    public static RequestHunterSyncPacket decode(FriendlyByteBuf buf) {
        return new RequestHunterSyncPacket();
    }

    public static void handle(RequestHunterSyncPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null) {
            HunterApi.get(sender).ifPresent(data -> HunterNetwork.syncToSelf(sender, data));
        }
        context.get().setPacketHandled(true);
    }
}

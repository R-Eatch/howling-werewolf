/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterApi;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RequestHunterSyncPacket() implements CustomPacketPayload {
    public static final Type<RequestHunterSyncPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "request_hunter_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestHunterSyncPacket> STREAM_CODEC =
            StreamCodec.unit(new RequestHunterSyncPacket());

    @Override
    public Type<RequestHunterSyncPacket> type() {
        return TYPE;
    }

    public static void handle(RequestHunterSyncPacket packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) {
            HunterApi.get(sender).ifPresent(data -> HunterNetwork.syncToSelf(sender, data));
        }
    }
}

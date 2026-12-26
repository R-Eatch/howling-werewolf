/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SyncHunterDataPacket(int entityId, CompoundTag data) {
    public static void encode(SyncHunterDataPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId());
        buf.writeNbt(packet.data());
    }

    public static SyncHunterDataPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        CompoundTag nbt = buf.readNbt();
        return new SyncHunterDataPacket(id, nbt == null ? new CompoundTag() : nbt);
    }

    public static void handle(SyncHunterDataPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.applySync(packet));
        context.get().setPacketHandled(true);
    }
}

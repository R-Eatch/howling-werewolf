/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncHunterDataPacket(int entityId, CompoundTag data) implements CustomPacketPayload {
    public static final Type<SyncHunterDataPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "sync_hunter_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncHunterDataPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarInt(packet.entityId());
                buf.writeNbt(packet.data());
            },
            buf -> {
                int id = buf.readVarInt();
                CompoundTag nbt = buf.readNbt();
                return new SyncHunterDataPacket(id, nbt == null ? new CompoundTag() : nbt);
            });

    @Override
    public Type<SyncHunterDataPacket> type() {
        return TYPE;
    }

    public static void handle(SyncHunterDataPacket packet, IPayloadContext context) {
        com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.applySync(packet);
    }
}

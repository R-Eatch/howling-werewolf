/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.moonfall.client.ClientMoonfall;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Replayed periodically so a late witness sees the same sky, even outside altar tracking range. */
public record MoonfallPacket(BlockPos center, MoonfallClock clock, UUID caster, boolean ended) implements CustomPacketPayload {
    public static final Type<MoonfallPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "moonfall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MoonfallPacket> STREAM_CODEC = StreamCodec.of(
            (buf, call) -> {
                buf.writeBlockPos(call.center);
                buf.writeVarLong(call.clock.startedAt());
                buf.writeVarLong(call.clock.startDay());
                buf.writeUUID(call.caster);
                buf.writeBoolean(call.ended);
            },
            buf -> new MoonfallPacket(buf.readBlockPos(), new MoonfallClock(buf.readVarLong(), buf.readVarLong()),
                    buf.readUUID(), buf.readBoolean()));

    @Override public Type<MoonfallPacket> type() { return TYPE; }

    public static void handle(MoonfallPacket packet, IPayloadContext context) {
        ClientMoonfall.accept(packet);
    }
}

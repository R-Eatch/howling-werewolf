/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import com.howlingwerewolf.moonfall.client.ClientMoonfall;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Replayed periodically so a late witness sees the same sky, even outside altar tracking range. */
public record MoonfallPacket(BlockPos center, MoonfallClock clock, UUID caster, boolean ended) {
    public static void encode(MoonfallPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.center);
        buf.writeVarLong(packet.clock.startedAt());
        buf.writeVarLong(packet.clock.startDay());
        buf.writeUUID(packet.caster);
        buf.writeBoolean(packet.ended);
    }

    public static MoonfallPacket decode(FriendlyByteBuf buf) {
        return new MoonfallPacket(buf.readBlockPos(), new MoonfallClock(buf.readVarLong(), buf.readVarLong()),
                buf.readUUID(), buf.readBoolean());
    }

    public static void handle(MoonfallPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientMoonfall.accept(packet));
        context.get().setPacketHandled(true);
    }
}

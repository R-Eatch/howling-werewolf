/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HunterCuePacket(int entityId, HunterNetwork.Cue cue) implements CustomPacketPayload {
    public static final Type<HunterCuePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_cue"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HunterCuePacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarInt(packet.entityId());
                buf.writeEnum(packet.cue());
            },
            buf -> new HunterCuePacket(buf.readVarInt(), buf.readEnum(HunterNetwork.Cue.class)));

    @Override
    public Type<HunterCuePacket> type() {
        return TYPE;
    }
}

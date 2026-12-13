/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.ClientPacketHandlers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Keep looking at this entity through melee contact. A negative ID releases the target immediately. */
public record FeralPursuitPacket(int targetId) implements CustomPacketPayload {
    public static final Type<FeralPursuitPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "feral_pursuit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FeralPursuitPacket> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FeralPursuitPacket::targetId, FeralPursuitPacket::new);

    @Override public Type<FeralPursuitPacket> type() { return TYPE; }

    public static void handle(FeralPursuitPacket packet, IPayloadContext context) {
        ClientPacketHandlers.pursue(packet.targetId());
    }
}

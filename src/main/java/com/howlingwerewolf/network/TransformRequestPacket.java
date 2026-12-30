package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.form.WerewolfFormService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public record TransformRequestPacket() implements CustomPacketPayload {
    public static final Type<TransformRequestPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "transform_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransformRequestPacket> STREAM_CODEC =
            StreamCodec.unit(new TransformRequestPacket());

    @Override
    public Type<TransformRequestPacket> type() {
        return TYPE;
    }

    public static void handle(TransformRequestPacket packet, ServerPlayNetworking.Context context) {
        var sender = context.player();
        if (SkillUse.canAct(sender)) WerewolfFormService.requestTransform(sender);
    }
}

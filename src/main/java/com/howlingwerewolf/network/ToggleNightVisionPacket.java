package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.form.WerewolfFormService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public record ToggleNightVisionPacket() implements CustomPacketPayload {
    public static final Type<ToggleNightVisionPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "toggle_night_vision"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleNightVisionPacket> STREAM_CODEC =
            StreamCodec.unit(new ToggleNightVisionPacket());

    @Override
    public Type<ToggleNightVisionPacket> type() {
        return TYPE;
    }

    public static void handle(ToggleNightVisionPacket packet, ServerPlayNetworking.Context context) {
        var sender = context.player();
        if (SkillUse.canAct(sender)) WerewolfFormService.toggleNightVision(sender);
    }
}

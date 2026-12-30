package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.form.WerewolfFormService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public record ToggleBeastModePacket() implements CustomPacketPayload {
    public static final Type<ToggleBeastModePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "toggle_beast_mode"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleBeastModePacket> STREAM_CODEC =
            StreamCodec.unit(new ToggleBeastModePacket());

    @Override
    public Type<ToggleBeastModePacket> type() {
        return TYPE;
    }

    public static void handle(ToggleBeastModePacket packet, ServerPlayNetworking.Context context) {
        var sender = context.player();
        if (SkillUse.canAct(sender)) WerewolfFormService.toggleBeastMode(sender);
    }
}

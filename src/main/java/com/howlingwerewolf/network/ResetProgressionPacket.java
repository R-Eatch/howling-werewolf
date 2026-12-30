package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfFormService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public record ResetProgressionPacket() implements CustomPacketPayload {
    public static final Type<ResetProgressionPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "reset_progression"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ResetProgressionPacket> STREAM_CODEC =
            StreamCodec.unit(new ResetProgressionPacket());

    @Override
    public Type<ResetProgressionPacket> type() {
        return TYPE;
    }

    public static void handle(ResetProgressionPacket packet, ServerPlayNetworking.Context context) {
        if (context.player() instanceof ServerPlayer sender && SkillUse.canAct(sender)) {
            WerewolfApi.get(sender).ifPresent(data -> WerewolfFormService.resetProgression(sender, data));
        }
    }
}

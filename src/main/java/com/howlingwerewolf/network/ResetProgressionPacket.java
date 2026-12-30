package com.howlingwerewolf.network;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfFormService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ResetProgressionPacket() {
    public static void encode(ResetProgressionPacket packet, FriendlyByteBuf buf) {}
    public static ResetProgressionPacket decode(FriendlyByteBuf buf) { return new ResetProgressionPacket(); }

    public static void handle(ResetProgressionPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null && com.howlingwerewolf.ability.SkillUse.canAct(sender) && com.howlingwerewolf.ability.SkillUse.canAct(sender)) WerewolfApi.get(sender).ifPresent(data -> WerewolfFormService.resetProgression(sender, data));
        context.get().setPacketHandled(true);
    }
}

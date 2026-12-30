package com.howlingwerewolf.network;

import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.event.WerewolfGuide;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UpgradeTreeSkillPacket(WerewolfTreeSkill skill) {
    public static void encode(UpgradeTreeSkillPacket packet, FriendlyByteBuf buf) { buf.writeEnum(packet.skill); }
    public static UpgradeTreeSkillPacket decode(FriendlyByteBuf buf) {
        return new UpgradeTreeSkillPacket(buf.readEnum(WerewolfTreeSkill.class));
    }
    public static void handle(UpgradeTreeSkillPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null && com.howlingwerewolf.ability.SkillUse.canAct(sender) && com.howlingwerewolf.ability.SkillUse.canAct(sender)) WerewolfApi.get(sender).ifPresent(data -> {
            if (packet.skill == WerewolfTreeSkill.PACK_OATH && !com.howlingwerewolf.HWConfig.ENABLE_COMPANIONS.get()) {
                com.howlingwerewolf.companion.CompanionManager.message(sender, "disabled");
                return;
            }
            if (data.upgradeTreeSkill(packet.skill)) {
                WerewolfAttributeModifiers.refresh(sender, data);
                WerewolfGuide.firstPoint(sender);
                ModNetwork.sync(sender, data);
            }
        });
        context.get().setPacketHandled(true);
    }
}

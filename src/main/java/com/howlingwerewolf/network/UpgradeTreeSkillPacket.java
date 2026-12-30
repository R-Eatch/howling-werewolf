package com.howlingwerewolf.network;

import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.event.WerewolfGuide;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public record UpgradeTreeSkillPacket(WerewolfTreeSkill skill) implements CustomPacketPayload {
    public static final Type<UpgradeTreeSkillPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "upgrade_tree_skill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeTreeSkillPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeEnum(packet.skill()),
            buf -> new UpgradeTreeSkillPacket(buf.readEnum(WerewolfTreeSkill.class)));

    @Override
    public Type<UpgradeTreeSkillPacket> type() {
        return TYPE;
    }

    public static void handle(UpgradeTreeSkillPacket packet, ServerPlayNetworking.Context context) {
        ServerPlayer sender = context.player();
        if (!SkillUse.canAct(sender)) return;
        WerewolfApi.get(sender).ifPresent(data -> {
            if (packet.skill() == WerewolfTreeSkill.PACK_OATH && !com.howlingwerewolf.HWConfig.ENABLE_COMPANIONS.get()) {
                com.howlingwerewolf.companion.CompanionManager.message(sender, "disabled");
                return;
            }
            if (data.upgradeTreeSkill(packet.skill())) {
                WerewolfAttributeModifiers.refresh(sender, data);
                WerewolfGuide.firstPoint(sender);
                ModNetwork.sync(sender, data);
            }
        });
    }
}

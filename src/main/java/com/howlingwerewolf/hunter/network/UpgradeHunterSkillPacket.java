/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterSkillUpgrade;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** C2S request from the Hunter Handbook to upgrade an unlocked active skill (Lv.1 -> Lv.2 -> Lv.3). */
public record UpgradeHunterSkillPacket(HunterSkill skill, int expectedLevel) implements CustomPacketPayload {
    public static final Type<UpgradeHunterSkillPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "upgrade_hunter_skill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeHunterSkillPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeEnum(packet.skill());
                buf.writeVarInt(packet.expectedLevel());
            },
            buf -> new UpgradeHunterSkillPacket(buf.readEnum(HunterSkill.class), buf.readVarInt()));

    @Override
    public Type<UpgradeHunterSkillPacket> type() {
        return TYPE;
    }

    public static void handle(UpgradeHunterSkillPacket packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) {
            if (!HunterSkillUpgrade.upgradeSkill(sender, packet.skill(), packet.expectedLevel())) {
                com.howlingwerewolf.hunter.HunterApi.get(sender).ifPresent(data -> HunterNetwork.syncToSelf(sender, data));
            }
        }
    }
}

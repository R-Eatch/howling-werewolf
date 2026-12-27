/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterSkillUpgrade;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** C2S request from the Hunter Handbook to upgrade an unlocked active skill (Lv.1 -> Lv.2 -> Lv.3). */
public record UpgradeHunterSkillPacket(HunterSkill skill, int expectedLevel) {
    public static void encode(UpgradeHunterSkillPacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.skill());
        buf.writeVarInt(packet.expectedLevel());
    }

    public static UpgradeHunterSkillPacket decode(FriendlyByteBuf buf) {
        return new UpgradeHunterSkillPacket(buf.readEnum(HunterSkill.class), buf.readVarInt());
    }

    public static void handle(UpgradeHunterSkillPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null) {
            if (!HunterSkillUpgrade.upgradeSkill(sender, packet.skill(), packet.expectedLevel())) {
                com.howlingwerewolf.hunter.HunterApi.get(sender).ifPresent(data -> HunterNetwork.syncToSelf(sender, data));
            }
        }
        context.get().setPacketHandled(true);
    }
}

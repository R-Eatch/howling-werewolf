/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.ModAttachments;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Entry point for reading the decoupled Silver-Oath Hunter attachment on any player. */
public final class HunterApi {
    public static Optional<HunterData> get(Player player) {
        if (player == null) return Optional.empty();
        return Optional.of(player.getData(ModAttachments.HUNTER));
    }

    public static boolean isHunter(Player player) {
        return get(player).map(HunterData::isHunter).orElse(false);
    }

    public static int tierLevel(Player player) {
        return get(player).map(HunterData::getTierLevel).orElse(0);
    }

    public static int reputation(Player player) {
        return get(player).map(HunterData::getReputationLevel).orElse(0);
    }

    public static boolean canUseEquipmentTier(Player player, int equipmentTier) {
        if (equipmentTier <= 0) return true;
        return get(player).map(data -> data.canUseEquipmentTier(equipmentTier)).orElse(false);
    }

    private HunterApi() {}
}

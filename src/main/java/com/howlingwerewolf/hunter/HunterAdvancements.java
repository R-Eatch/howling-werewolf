/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Grants Silver-Oath Hunter guide advancements cleanly inside the mod's advancement tab. */
public final class HunterAdvancements {
    private static final String CRITERION = "complete";

    public static void awakened(ServerPlayer player) {
        award(player, "guide/hunter_awaken");
    }

    public static void firstTemper(ServerPlayer player) {
        awakened(player);
        award(player, "guide/hunter_forge_anvil", "has_anvil");
        award(player, "guide/hunter_first_temper");
    }

    public static void firstAscend(ServerPlayer player) {
        firstTemper(player);
        award(player, "guide/hunter_first_ascend");
    }

    public static void tier3Masterwork(ServerPlayer player) {
        firstAscend(player);
        award(player, "guide/hunter_tier3_gear");
    }

    public static void alphaDefeated(ServerPlayer player) {
        trialCleared(player, HunterTrialType.MOON_RECKONING);
        award(player, "guide/hunter_alpha_slayer");
    }

    public static void tier4Weapon(ServerPlayer player) {
        alphaDefeated(player);
        tier3Masterwork(player);
        award(player, "guide/hunter_tier4_weapon");
    }

    public static void villageSavior(ServerPlayer player) {
        awakened(player);
        award(player, "guide/hunter_village_savior");
    }

    public static void trialCleared(ServerPlayer player, HunterTrialType trial) {
        awakened(player);
        switch (trial) {
            case FOREST_PURGE -> award(player, "guide/hunter_tier1");
            case TRIBE_CRACKDOWN -> {
                award(player, "guide/hunter_tier1");
                award(player, "guide/hunter_tier2");
            }
            case MOON_RECKONING -> {
                award(player, "guide/hunter_tier1");
                award(player, "guide/hunter_tier2");
                award(player, "guide/hunter_tier3");
            }
        }
    }

    /** Backfills Hunter progression advancements for players upgrading from pre-1.8.0 saves. */
    public static void backfill(ServerPlayer player, HunterData data) {
        if (!data.isHunter()) return;
        awakened(player);
        if (data.getVillageSiegeWins() > 0) villageSavior(player);
        if (data.hasClearedTrial(HunterTrialType.FOREST_PURGE) || data.getTierLevel() >= 1) {
            award(player, "guide/hunter_tier1");
        }
        if (data.hasClearedTrial(HunterTrialType.TRIBE_CRACKDOWN) || data.getTierLevel() >= 2) {
            award(player, "guide/hunter_tier2");
        }
        if (data.hasClearedTrial(HunterTrialType.MOON_RECKONING) || data.getTierLevel() >= 3) {
            award(player, "guide/hunter_tier3");
        }
        if (data.hasDefeatedHunterAlpha()) {
            award(player, "guide/hunter_alpha_slayer");
        }
    }

    private static void award(ServerPlayer player, String path) {
        award(player, path, CRITERION);
    }

    private static void award(ServerPlayer player, String path, String criterion) {
        if (player.getServer() == null) return;
        Advancement advancement = player.getServer().getAdvancements()
                .getAdvancement(new ResourceLocation(HowlingWerewolf.MOD_ID, path));
        if (advancement == null) {
            HowlingWerewolf.LOGGER.warn("Missing hunter guide advancement {}", path);
            return;
        }
        player.getAdvancements().award(advancement, criterion);
    }

    private HunterAdvancements() {}
}

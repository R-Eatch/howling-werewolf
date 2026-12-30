/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.common.HunterProgression;

/** Player/NPC rank. The Alpha distinction is a title on rank three, never a fourth rank. */
public enum HunterRank {
    INITIATE(0, "initiate"),
    SILVER_HUNTER(1, "silver_hunter"),
    MOONSLAYER(2, "moonslayer"),
    GRAND_INQUISITOR(3, "grand_inquisitor");

    private final int level;
    private final String key;

    HunterRank(int level, String id) {
        this.level = level;
        key = "hunter.howlingwerewolf.tier." + id;
    }

    public static HunterRank byLevel(int level) {
        return switch (net.minecraft.util.Mth.clamp(level, 0, HunterProgression.MAX_TIER)) {
            case 1 -> SILVER_HUNTER;
            case 2 -> MOONSLAYER;
            case 3 -> GRAND_INQUISITOR;
            default -> INITIATE;
        };
    }

    public int level() { return level; }
    public String translationKey() { return key; }
    public String titleKey(boolean crowned) { return crowned && this == GRAND_INQUISITOR ? key + "_alpha" : key; }
    public float passiveHostileDamageBonus() { return HunterApi.tierHostileDamageBonus(level); }
    public double naturalDamageReduction() { return HunterApi.tierNaturalDamageReduction(level); }
}

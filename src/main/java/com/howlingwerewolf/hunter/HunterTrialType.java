/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import net.minecraft.network.chat.Component;

/** The three Silver-Oath Hunter promotion trials unlocking tiers 1, 2, and 3. */
public enum HunterTrialType {
    FOREST_PURGE(1, "forest_purge", 0, 0, 2, 18.0D),
    TRIBE_CRACKDOWN(2, "tribe_crackdown", 1, 1, 2, 20.0D),
    MOON_RECKONING(3, "moon_reckoning", 2, 3, 2, 22.0D);

    private final int targetTier;
    private final String id;
    private final int requiredTier;
    private final int requiredSiegeWins;
    private final int waveCount;
    private final double arenaRadius;

    HunterTrialType(int targetTier, String id, int requiredTier, int requiredSiegeWins,
                    int waveCount, double arenaRadius) {
        this.targetTier = targetTier;
        this.id = id;
        this.requiredTier = requiredTier;
        this.requiredSiegeWins = requiredSiegeWins;
        this.waveCount = waveCount;
        this.arenaRadius = arenaRadius;
    }

    public int targetTier() { return targetTier; }
    public String id() { return id; }
    public int requiredTier() { return requiredTier; }
    public int requiredSiegeWins() { return requiredSiegeWins; }
    public boolean requiresVillageSiegeWin() { return requiredSiegeWins > 0; }
    public int waveCount() { return waveCount; }
    public double arenaRadius() { return arenaRadius; }
    public int bitMask() { return 1 << (targetTier - 1); }

    public Component displayName() {
        return Component.translatable("hunter.howlingwerewolf.trial." + id);
    }

    public static HunterTrialType byTargetTier(int tier) {
        return switch (tier) {
            case 1 -> FOREST_PURGE;
            case 2 -> TRIBE_CRACKDOWN;
            case 3 -> MOON_RECKONING;
            default -> null;
        };
    }

    public static HunterTrialType byId(String id) {
        for (HunterTrialType type : values()) {
            if (type.id.equals(id)) return type;
        }
        return null;
    }
}

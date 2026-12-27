/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.common;

/**
 * Pure progression decisions. Callers supply the effective tier and feature flags,
 * keeping saved (possibly frozen) progress separate from current permissions.
 */
public final class HunterProgression {
    private static final int[] WINS = {0, 1, 3, 5};
    public static final int MAX_REPUTATION = WINS.length - 1;

    private HunterProgression() {}

    public static int winsForRank(int rank) {
        return WINS[Math.max(0, Math.min(rank, MAX_REPUTATION))];
    }

    public static int reputation(int wins) {
        int rank = 0;
        while (rank < MAX_REPUTATION && wins >= WINS[rank + 1]) rank++;
        return rank;
    }

    public static int winsRemaining(int rank, int wins) {
        return rank >= MAX_REPUTATION ? 0 : Math.max(0, winsForRank(rank + 1) - wins);
    }

    public static boolean canEquip(int gearTier, boolean active, int playerTier, boolean alphaUnlocked) {
        if (gearTier <= 0) return true;
        if (!active) return false;
        return gearTier >= MAX_WEAPON_TIER ? alphaUnlocked : playerTier >= gearTier;
    }

    public static final int MAX_TIER = 3;
    public static final int MAX_WEAPON_TIER = 4;

    public static float villagerDiscountRate(int rank) {
        return switch (rank) {
            case 1 -> 0.06F;
            case 2 -> 0.18F;
            case 3 -> 0.30F;
            default -> 0.0F;
        };
    }

    public static float wardenDiscountRate(int rank) {
        return switch (rank) {
            case 1 -> 0.08F;
            case 2 -> 0.24F;
            case 3 -> 0.40F;
            default -> 0.0F;
        };
    }
}

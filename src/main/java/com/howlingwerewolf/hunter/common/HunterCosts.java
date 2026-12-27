/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.common;

import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;

import java.util.ArrayList;
import java.util.List;

/** Shared prices. Platform code resolves item identities and server-configured forge XP. */
public final class HunterCosts {
    private HunterCosts() {}

    public enum Material {
        SILVER_INGOT,
        WOLF_FANG,
        AMETHYST_SHARD,
        GLOWSTONE_DUST,
        DIAMOND,
        MOONBANE_PEARL,
        SPYGLASS,
        WOLFSBANE,
        CHAIN,
        LUNAR_QUENCH_DUST,
        ECLIPSE_SILVER_CORE,
        GLISTERING_MELON_SLICE,
        WEREWOLF_PELT,
        NETHER_STAR,
        SILVER_REPAIR_KIT
    }

    public record Ingredient(Material material, int count) {}
    public record Price(List<Ingredient> materials, int xpLevels) {}

    /** Material + vanilla XP level cost to upgrade an unlocked skill from {@code currentLevel} (1 or 2) to the next rank. */
    public static Price upgradeCost(HunterSkill skill, int currentLevel) {
        if (currentLevel < HunterSkillRules.MIN_LEVEL || currentLevel >= HunterSkillRules.MAX_LEVEL) {
            return new Price(List.of(), 0);
        }
        return switch (skill) {
            case HAWKEYE -> currentLevel == 1
                    ? new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 5),
                            new Ingredient(Material.WOLFSBANE, 6),
                            new Ingredient(Material.WOLF_FANG, 4),
                            new Ingredient(Material.AMETHYST_SHARD, 8),
                            new Ingredient(Material.GLOWSTONE_DUST, 8)), 5)
                    : new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 9),
                            new Ingredient(Material.WOLF_FANG, 8),
                            new Ingredient(Material.DIAMOND, 2),
                            new Ingredient(Material.MOONBANE_PEARL, 1),
                            new Ingredient(Material.SPYGLASS, 1)), 10);
            case SILVER_SNARE -> currentLevel == 1
                    ? new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 6),
                            new Ingredient(Material.WOLFSBANE, 12),
                            new Ingredient(Material.WOLF_FANG, 6),
                            new Ingredient(Material.CHAIN, 8)), 8)
                    : new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 10),
                            new Ingredient(Material.WOLFSBANE, 14),
                            new Ingredient(Material.WOLF_FANG, 8),
                            new Ingredient(Material.LUNAR_QUENCH_DUST, 4),
                            new Ingredient(Material.MOONBANE_PEARL, 2)), 12);
            case MOON_JUDGMENT -> currentLevel == 1
                    ? new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 10),
                            new Ingredient(Material.WOLF_FANG, 8),
                            new Ingredient(Material.MOONBANE_PEARL, 2),
                            new Ingredient(Material.ECLIPSE_SILVER_CORE, 1),
                            new Ingredient(Material.DIAMOND, 4)), 12)
                    : new Price(List.of(
                            new Ingredient(Material.SILVER_INGOT, 15),
                            new Ingredient(Material.WOLF_FANG, 12),
                            new Ingredient(Material.ECLIPSE_SILVER_CORE, 3),
                            new Ingredient(Material.DIAMOND, 6),
                            new Ingredient(Material.GLISTERING_MELON_SLICE, 8)), 18);
        };
    }

    public static List<Ingredient> enhancement(int tier, int step) {
        List<Ingredient> mats = new ArrayList<>();
        switch (tier) {
            case 0 -> {
                mats.add(new Ingredient(Material.SILVER_INGOT, 1 + (step - 1) / 2));
                mats.add(new Ingredient(Material.WEREWOLF_PELT, Math.max(1, (step + 1) / 2)));
                mats.add(new Ingredient(Material.WOLFSBANE, 2 + step / 2));
            }
            case 1 -> {
                mats.add(new Ingredient(Material.SILVER_INGOT, 1 + (step + 1) / 2));
                mats.add(new Ingredient(Material.WEREWOLF_PELT, 1 + step / 2));
                mats.add(new Ingredient(Material.WOLFSBANE, 1 + (step + 1) / 2));
                if (step >= 4) mats.add(new Ingredient(Material.WOLF_FANG, step >= 6 ? 2 : 1));
            }
            case 2 -> {
                mats.add(new Ingredient(Material.SILVER_INGOT, 2 + step / 2));
                if (step <= 5) mats.add(new Ingredient(Material.WOLFSBANE, 2 + step / 2));
                mats.add(new Ingredient(Material.WOLF_FANG, 1 + step / 3));
                if (step >= 4) mats.add(new Ingredient(Material.DIAMOND, step >= 7 ? 2 : 1));
                if (step >= 6) mats.add(new Ingredient(Material.MOONBANE_PEARL, 1));
            }
            default -> {}
        }
        return List.copyOf(mats);
    }

    public static List<Ingredient> ascension(int next) {
        return switch (next) {
            case 1 -> List.of(
                    new Ingredient(Material.SILVER_INGOT, 4),
                    new Ingredient(Material.WEREWOLF_PELT, 4),
                    new Ingredient(Material.WOLFSBANE, 6));
            case 2 -> List.of(
                    new Ingredient(Material.SILVER_INGOT, 7),
                    new Ingredient(Material.WOLFSBANE, 6),
                    new Ingredient(Material.WOLF_FANG, 4),
                    new Ingredient(Material.DIAMOND, 2),
                    new Ingredient(Material.MOONBANE_PEARL, 1));
            case 3 -> List.of(
                    new Ingredient(Material.SILVER_INGOT, 11),
                    new Ingredient(Material.WOLF_FANG, 6),
                    new Ingredient(Material.DIAMOND, 4),
                    new Ingredient(Material.MOONBANE_PEARL, 2),
                    new Ingredient(Material.ECLIPSE_SILVER_CORE, 2));
            default -> List.of(
                    new Ingredient(Material.ECLIPSE_SILVER_CORE, 4),
                    new Ingredient(Material.NETHER_STAR, 1));
        };
    }

    public static int rerollDustCount(int tier) {
        return 1 + Math.max(0, Math.min(tier, 2));
    }

    public static int repairKitCount(int tier, float damageRatio) {
        int clampedTier = Math.max(1, Math.min(tier, HunterProgression.MAX_WEAPON_TIER));
        float clampedRatio = Math.max(0.01F, Math.min(damageRatio, 1.0F));
        return Math.max(1, (int) Math.ceil(clampedRatio * (clampedTier + 1)));
    }

    public static List<Ingredient> repair(int tier, float damageRatio) {
        int kits = repairKitCount(tier, damageRatio);
        int ingots = Math.max(1, (int) Math.ceil(damageRatio * (tier + 1)));
        List<Ingredient> mats = new ArrayList<>();
        mats.add(new Ingredient(Material.SILVER_REPAIR_KIT, kits));
        mats.add(new Ingredient(Material.SILVER_INGOT, ingots));
        if (tier >= 2 && damageRatio > 0.35F) {
            mats.add(new Ingredient(Material.WOLF_FANG, Math.min(3, tier - 1)));
        }
        if (tier >= 3 && damageRatio > 0.55F) {
            mats.add(new Ingredient(Material.DIAMOND, tier >= 4 && damageRatio > 0.80F ? 2 : 1));
        }
        return List.copyOf(mats);
    }
}

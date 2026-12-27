/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.common.HunterProgression;

/**
 * Progression tiers for the Silver-Oath Hunter path (Hunter ranks 0..3; Weapons ascend to Tier 4 after
 * conquering the Tempering Anvil Alpha Trial, while Silverhide Armor caps at Tier 3).
 *
 * Enhancement steps per gear tier:
 * - Tier 0: 5 rolls -> ascend to Tier 1
 * - Tier 1: 7 rolls -> ascend to Tier 2
 * - Tier 2: 8 rolls -> ascend to Tier 3 (20 total tempered affixes)
 * - Tier 3: 0 rolls (Armor maxed; Weapons ready for Tier 4 Eclipse Ascension once Alpha Trial is cleared)
 * - Tier 4: 0 rolls (Weapons only; stats rival maxed Beast Form)
 */
public enum HunterTier {
    INITIATE(0, "initiate", 0, 5, 1.0F, 6.0D, 1.60D, 1.30F, 1.00F, 25, 1.30F, 0.00D, 0.00D, 15, 0.0F, 0.015F, 250, 465, 1, 0),
    SILVER_HUNTER(1, "silver_hunter", 1, 7, 2.0F, 8.0D, 1.65D, 1.33F, 1.15F, 22, 1.33F, 0.00D, 0.00D, 17, 3.0F, 0.020F, 650, 900, 2, 6),
    MOONSLAYER(2, "moonslayer", 2, 8, 3.8F, 10.0D, 1.72D, 1.36F, 1.35F, 19, 1.36F, 0.00D, 0.00D, 19, 7.0F, 0.025F, 1350, 1600, 3, 12),
    GRAND_INQUISITOR(3, "grand_inquisitor", 3, 0, 6.5F, 12.5D, 1.82D, 1.40F, 1.60F, 16, 1.40F, 0.00D, 0.00D, 20, 12.0F, 0.030F, 2400, 2600, 0, 18),
    SOVEREIGN_ECLIPSE(4, "sovereign_eclipse", 4, 0, 6.5F, 16.5D, 2.18D, 1.45F, 2.15F, 12, 1.45F, 0.18D, 0.08D, 20, 12.0F, 0.030F, 4096, 4096, 0, 30);

    /** Maximum Hunter rank tier and Silverhide armor tier. */
    public static final int MAX_TIER = HunterProgression.MAX_TIER;
    /** Maximum Weapon ascension tier (unlocked by defeating the Hunter Alpha Trial on the Tempering Anvil). */
    public static final int MAX_WEAPON_TIER = HunterProgression.MAX_WEAPON_TIER;
    /** Legacy constant retained for maximum enhancement count across any single tier (Tier 2 = 8). */
    public static final int MAX_ENHANCE_PER_TIER = 8;

    private final int level;
    private final String id;
    private final int requiredHunterTier;
    private final int maxEnhanceSteps;
    private final float armorDurabilityMultiplier;
    private final double swordBaseDamage;
    private final double swordAttackSpeed;
    private final float swordWerewolfMultiplier;
    private final float crossbowDamageMultiplier;
    private final int crossbowChargeTicks;
    private final float crossbowWerewolfMultiplier;
    private final double weaponInnateHeldSpeed;
    private final double weaponInnateLifesteal;
    private final int armorTotalDefense;
    private final float armorTotalToughness;
    private final float armorWerewolfDrPerPiece;
    private final int swordDurability;
    private final int crossbowDurability;
    private final int enhanceXpLevelCost;
    private final int ascendXpLevelCost;

    HunterTier(int level, String id, int requiredHunterTier, int maxEnhanceSteps, float armorDurabilityMultiplier,
               double swordBaseDamage, double swordAttackSpeed, float swordWerewolfMultiplier,
               float crossbowDamageMultiplier, int crossbowChargeTicks, float crossbowWerewolfMultiplier,
               double weaponInnateHeldSpeed, double weaponInnateLifesteal,
               int armorTotalDefense, float armorTotalToughness, float armorWerewolfDrPerPiece,
               int swordDurability, int crossbowDurability, int enhanceXpLevelCost, int ascendXpLevelCost) {
        this.level = level;
        this.id = id;
        this.requiredHunterTier = requiredHunterTier;
        this.maxEnhanceSteps = maxEnhanceSteps;
        this.armorDurabilityMultiplier = armorDurabilityMultiplier;
        this.swordBaseDamage = swordBaseDamage;
        this.swordAttackSpeed = swordAttackSpeed;
        this.swordWerewolfMultiplier = swordWerewolfMultiplier;
        this.crossbowDamageMultiplier = crossbowDamageMultiplier;
        this.crossbowChargeTicks = crossbowChargeTicks;
        this.crossbowWerewolfMultiplier = crossbowWerewolfMultiplier;
        this.weaponInnateHeldSpeed = weaponInnateHeldSpeed;
        this.weaponInnateLifesteal = weaponInnateLifesteal;
        this.armorTotalDefense = armorTotalDefense;
        this.armorTotalToughness = armorTotalToughness;
        this.armorWerewolfDrPerPiece = armorWerewolfDrPerPiece;
        this.swordDurability = swordDurability;
        this.crossbowDurability = crossbowDurability;
        this.enhanceXpLevelCost = enhanceXpLevelCost;
        this.ascendXpLevelCost = ascendXpLevelCost;
    }

    public int level() { return level; }
    public String id() { return id; }
    public int requiredHunterTier() { return requiredHunterTier; }
    public int maxEnhanceSteps() { return maxEnhanceSteps; }
    public float armorDurabilityMultiplier() { return armorDurabilityMultiplier; }
    public double swordBaseDamage() { return swordBaseDamage; }
    public double swordAttackSpeed() { return swordAttackSpeed; }
    public float swordWerewolfMultiplier() { return swordWerewolfMultiplier; }
    public float crossbowDamageMultiplier() { return crossbowDamageMultiplier; }
    public int crossbowChargeTicks() { return crossbowChargeTicks; }
    public float crossbowWerewolfMultiplier() { return crossbowWerewolfMultiplier; }
    public double weaponInnateHeldSpeed() { return weaponInnateHeldSpeed; }
    public double weaponInnateLifesteal() { return weaponInnateLifesteal; }
    public int armorTotalDefense() { return armorTotalDefense; }
    public float armorTotalToughness() { return armorTotalToughness; }
    public float armorWerewolfDrPerPiece() { return armorWerewolfDrPerPiece; }
    public int swordDurability() { return swordDurability; }
    public int crossbowDurability() { return crossbowDurability; }
    public int defaultEnhanceXpLevelCost() { return enhanceXpLevelCost; }
    public int defaultAscendXpLevelCost() { return ascendXpLevelCost; }
    public int enhanceXpLevelCost() { return HunterApi.enhanceXpLevels(level); }
    public int ascendXpLevelCost() { return HunterApi.ascendXpLevels(level); }

    /** Exact number of tempering rolls allowed inside the given gear tier (5 / 7 / 8 / 0 / 0). */
    public static int maxEnhanceForTier(int gearTier) {
        return byGearTier(gearTier).maxEnhanceSteps();
    }

    /** Cumulative tempering rolls completed strictly before entering {@code gearTier} (0 / 5 / 12 / 20 / 20). */
    public static int cumulativeEnhanceBefore(int gearTier) {
        int sum = 0;
        int clamped = Math.clamp(gearTier, 0, MAX_WEAPON_TIER);
        for (int t = 0; t < clamped; t++) {
            sum += maxEnhanceForTier(t);
        }
        return sum;
    }

    /** Passive damage bonus granted to all hostile mobs while wielding silver weapons (default 0% / +5% / +10% / +15%). */
    public float passiveHostileDamageBonus() {
        return HunterApi.tierHostileDamageBonus(Math.min(MAX_TIER, level));
    }

    /** Werewolf-style innate natural damage reduction (default 0% / 2% / 4% / 6%). */
    public double naturalDamageReduction() {
        return HunterApi.tierNaturalDamageReduction(Math.min(MAX_TIER, level));
    }

    public String translationKey() {
        return "hunter.howlingwerewolf.tier." + id;
    }

    /** Returns the player's authoritative Hunter rank title key, crowning Tier 3 Alpha slayers as Grand Inquisitor. */
    public static String playerTitleKey(int tierLevel, boolean alphaDefeated) {
        if (tierLevel >= MAX_TIER && alphaDefeated) {
            return "hunter.howlingwerewolf.tier.grand_inquisitor_alpha";
        }
        return byLevel(tierLevel).translationKey();
    }

    public boolean hasNext() {
        return level < MAX_TIER;
    }

    public HunterTier next() {
        return byLevel(Math.min(MAX_TIER, level + 1));
    }

    /** Resolves a Hunter player rank (0..3). */
    public static HunterTier byLevel(int level) {
        return switch (Math.clamp(level, 0, MAX_TIER)) {
            case 1 -> SILVER_HUNTER;
            case 2 -> MOONSLAYER;
            case 3 -> GRAND_INQUISITOR;
            default -> INITIATE;
        };
    }

    /** Resolves a Hunter gear tier (0..3 for armor, 0..4 for weapons). */
    public static HunterTier byGearTier(int gearTier) {
        return switch (Math.clamp(gearTier, 0, MAX_WEAPON_TIER)) {
            case 1 -> SILVER_HUNTER;
            case 2 -> MOONSLAYER;
            case 3 -> GRAND_INQUISITOR;
            case 4 -> SOVEREIGN_ECLIPSE;
            default -> INITIATE;
        };
    }

    /** Per-piece base armor defense for a given slot at this tier (15 / 17 / 19 / 20 total; T0 matches Vanilla Iron). */
    public int armorDefenseForSlot(net.minecraft.world.item.equipment.ArmorType type) {
        return switch (this) {
            case INITIATE -> switch (type) {
                case HELMET -> 2; case CHESTPLATE -> 6; case LEGGINGS -> 5; case BOOTS -> 2; default -> 0;
            };
            case SILVER_HUNTER -> switch (type) {
                case HELMET -> 3; case CHESTPLATE -> 6; case LEGGINGS -> 5; case BOOTS -> 3; default -> 0;
            };
            case MOONSLAYER -> switch (type) {
                case HELMET -> 3; case CHESTPLATE -> 7; case LEGGINGS -> 6; case BOOTS -> 3; default -> 0;
            };
            case GRAND_INQUISITOR, SOVEREIGN_ECLIPSE -> switch (type) {
                case HELMET -> 3; case CHESTPLATE -> 8; case LEGGINGS -> 6; case BOOTS -> 3; default -> 0;
            };
        };
    }

    public float armorToughnessPerPiece() {
        return armorTotalToughness / 4.0F;
    }

    public int armorDurabilityForSlot(net.minecraft.world.item.equipment.ArmorType type) {
        int base = type.getDurability(15);
        return Math.max(base, Math.round(base * armorDurabilityMultiplier));
    }
}

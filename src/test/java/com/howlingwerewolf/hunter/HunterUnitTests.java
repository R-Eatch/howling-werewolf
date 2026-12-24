/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.hunter.gear.HunterAffix;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearData;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Map;

/** Offline unit tests for v1.7.1: XP 0.7x scaling, Alpha intimidation flags, Hunter state & gear forging. */
public final class HunterUnitTests {
    public static void run() {
        xpScalingBaseline();
        alphaAuraPersistenceAndRadii();
        hunterLifecycleAndOathBreak();
        affixRollAndAscensionMath();
        reputationThresholdsAndDiscounts();
        deferredBadgeRefundAndDefaultState();
        v180BalanceForgeAndDiscountCharges();
    }

    private static void xpScalingBaseline() {
        if (Math.abs(WerewolfData.BASE_EXPERIENCE_SCALE - 0.7D) > 1e-9) {
            throw new AssertionError("Expected base XP scale 0.7D");
        }
        // Verify pure math: 100 base XP * 0.7 = 70 XP (without requiring loaded ModConfigSpec).
        double scaled = 100 * WerewolfData.BASE_EXPERIENCE_SCALE;
        if (Math.round(scaled) != 70L) {
            throw new AssertionError("100 base XP must scale to 70");
        }
    }

    private static void alphaAuraPersistenceAndRadii() {
        WerewolfData data = new WerewolfData();
        CompoundTag oldSave = new CompoundTag();
        oldSave.putInt("NetworkMaxLevel", 20);
        data.deserializeNBT(oldSave);
        data.setWerewolf(true);
        data.setAlphaDefeated(true);
        data.setForm(com.howlingwerewolf.WerewolfForm.HUMAN);
        if (AlphaIntimidationService.radiusFor(data) != 0.0D) {
            throw new AssertionError("Human form must not radiate Alpha intimidation");
        }
        data.setForm(com.howlingwerewolf.WerewolfForm.WEREWOLF);
        if (AlphaIntimidationService.radiusFor(data) != AlphaIntimidationService.NORMAL_RADIUS) {
            throw new AssertionError("Werewolf form should use 10-block Alpha aura");
        }
        data.setForm(com.howlingwerewolf.WerewolfForm.BEAST);
        if (AlphaIntimidationService.radiusFor(data) != AlphaIntimidationService.BEAST_RADIUS) {
            throw new AssertionError("Beast form should use 16-block Alpha aura");
        }
        data.setAlphaDefeated(false);
        if (AlphaIntimidationService.radiusFor(data) != 0.0D) {
            throw new AssertionError("Non-Alpha werewolf must return radius 0");
        }
    }

    private static void hunterLifecycleAndOathBreak() {
        HunterData data = new HunterData();
        if (data.isHunter() || !data.canUseEquipmentTier(0) || data.canUseEquipmentTier(1)) {
            throw new AssertionError("Non-hunters may use tier 0 gear only");
        }
        data.awaken();
        if (!data.isHunter() || data.getTierLevel() != 0 || data.hasSkill(HunterSkill.HAWKEYE)) {
            throw new AssertionError("Fresh hunter must start at Tier 0 with no skills unlocked");
        }
        data.markTrialCleared(HunterTrialType.FOREST_PURGE);
        if (data.getTierLevel() != 1 || !data.hasSkill(HunterSkill.HAWKEYE) || !data.canUseEquipmentTier(1) || data.canUseEquipmentTier(2)) {
            throw new AssertionError("Clearing Forest Purge must promote to Tier 1");
        }
        data.recordVillageSiegeVictory();
        data.recordVillageSiegeVictory();
        if (data.getReputationLevel() != 2 || data.getVillageSiegeWins() != 2) {
            throw new AssertionError("2 siege wins should yield Reputation Rank 2");
        }
        CompoundTag saved = data.serializeNBT();
        HunterData loaded = new HunterData();
        loaded.deserializeNBT(saved);
        if (!loaded.isHunter() || loaded.getTierLevel() != 1 || loaded.getReputationLevel() != 2) {
            throw new AssertionError("HunterData NBT round-trip failed");
        }
        // Breaking oath via Werewolf Potion must wipe all tier, trial, and reputation progress.
        loaded.clearAllOnOathBreak();
        if (loaded.isHunter() || loaded.getTierLevel() != 0 || loaded.getClearedTrialsMask() != 0
                || loaded.getVillageSiegeWins() != 0 || loaded.getReputationLevel() != 0) {
            throw new AssertionError("Oath break must wipe all Hunter progress without retention");
        }
    }

    private static void affixRollAndAscensionMath() {
        RandomSource random = RandomSource.create(42L);
        for (HunterGearKind kind : HunterGearKind.values()) {
            List<HunterAffix> pool = HunterAffix.poolFor(kind);
            if (pool.size() != 6) {
                throw new AssertionError("Expected 6 affixes for " + kind + ", found " + pool.size());
            }
            List<HunterAffix> rolled = HunterForgeRules.rollChoices(pool, random);
            if (rolled.size() != 3 || rolled.stream().distinct().count() != 3) {
                throw new AssertionError("Rolled choices must contain 3 unique affixes for " + kind);
            }
        }
        // Verify 5 / 7 / 8 / 0 tempering caps across tiers and armor T3 vs weapon T4 ascension.
        int[] expectedCaps = {5, 7, 8, 0, 0};
        for (int t = 0; t <= HunterTier.MAX_WEAPON_TIER; t++) {
            if (HunterTier.maxEnhanceForTier(t) != expectedCaps[t]) {
                throw new AssertionError("Tier " + t + " max enhance cap expected " + expectedCaps[t]
                        + ", got " + HunterTier.maxEnhanceForTier(t));
            }
        }
        HunterGearData g = HunterGearData.EMPTY;
        for (int i = 0; i < 5; i++) {
            g = g.withEnhancement(HunterAffix.ATTACK_DAMAGE, List.of());
        }
        if (!g.isMaxLevelInTier() || g.rank(HunterAffix.ATTACK_DAMAGE) != 5 || !g.canAscend(HunterGearKind.SWORD)) {
            throw new AssertionError("5 enhancements at Tier 0 should reach max level and be ascendable");
        }
        HunterGearData t1 = g.ascended(List.of(HunterAffix.SWORD_LIFESTEAL));
        if (t1.tier() != 1 || t1.level() != 0 || t1.rank(HunterAffix.ATTACK_DAMAGE) != 5 || t1.isMaxLevelInTier()) {
            throw new AssertionError("Ascension to Tier 1 must bump tier, reset level to 0, retain affixes, and need 7 rolls");
        }
        for (int i = 0; i < 7; i++) {
            t1 = t1.withEnhancement(HunterAffix.ATTACK_SPEED, List.of());
        }
        if (!t1.isMaxLevelInTier() || !t1.canAscend(HunterGearKind.SWORD)) {
            throw new AssertionError("7 enhancements at Tier 1 should reach max level");
        }
        HunterGearData t2 = t1.ascended(List.of());
        for (int i = 0; i < 8; i++) {
            t2 = t2.withEnhancement(HunterAffix.SWORD_CRIT, List.of());
        }
        if (!t2.isMaxLevelInTier() || !t2.canAscend(HunterGearKind.SWORD)) {
            throw new AssertionError("8 enhancements at Tier 2 should reach max level");
        }
        HunterGearData t3 = t2.ascended(List.of());
        if (t3.tier() != 3 || t3.level() != 0 || !t3.isMaxLevelInTier()) {
            throw new AssertionError("Tier 3 has 0 further temper rolls and must immediately be max level in tier");
        }
        if (t3.canAscend(HunterGearKind.ARMOR) || !t3.isFullyMaxed(HunterGearKind.ARMOR)) {
            throw new AssertionError("Silverhide Armor must cap at Tier 3 with no Tier 4 ascension");
        }
        if (!t3.canAscend(HunterGearKind.SWORD) || t3.isFullyMaxed(HunterGearKind.SWORD)) {
            throw new AssertionError("Tier 3 Weapons must be eligible to ascend to Tier 4 Sovereign Eclipse");
        }
        HunterGearData t4 = t3.ascended(List.of());
        if (t4.tier() != 4 || t4.level() != 0 || !t4.isFullyMaxed(HunterGearKind.SWORD) || t4.canAscend(HunterGearKind.SWORD)) {
            throw new AssertionError("Tier 4 Weapon must be fully maxed with 0 further rolls");
        }
        // Crossbow reload ticks must tighten across tiers (T0..T4) and stay bounded >= 8.
        int t0Reload = HunterTier.INITIATE.crossbowChargeTicks();
        int t3Reload = HunterTier.GRAND_INQUISITOR.crossbowChargeTicks();
        int t4Reload = HunterTier.SOVEREIGN_ECLIPSE.crossbowChargeTicks();
        if (!(t0Reload > t3Reload && t3Reload > t4Reload && t4Reload >= 8)) {
            throw new AssertionError("Crossbow charge ticks must strictly decrease T0 -> T3 -> T4");
        }
    }

    private static void reputationThresholdsAndDiscounts() {
        int[] expected = {0, 1, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5};
        for (int wins = 0; wins < expected.length; wins++) {
            int got = HunterData.computeReputationForWins(wins);
            if (got != expected[wins]) {
                throw new AssertionError("Wins " + wins + " expected rep " + expected[wins] + " got " + got);
            }
        }
        HunterData d = new HunterData();
        d.awaken();
        d.setReputationLevel(5);
        if (Math.abs(d.villagerDiscountRate() - 0.30F) > 1e-4 || Math.abs(d.wardenDiscountRate() - 0.40F) > 1e-4) {
            throw new AssertionError("Max reputation discounts must be 30% villager / 40% warden");
        }
    }

    private static void deferredBadgeRefundAndDefaultState() {
        WerewolfData fresh = new WerewolfData();
        if (!fresh.isDefaultState()) {
            throw new AssertionError("Fresh WerewolfData must be default state");
        }
        HunterData hd = new HunterData();
        hd.awaken();
        hd.addPendingBadgeRefund(1);
        CompoundTag tag = hd.serializeNBT();
        HunterData restored = new HunterData();
        restored.deserializeNBT(tag);
        if (restored.getPendingBadgeRefund() != 1 || restored.takePendingBadgeRefund() != 1 || restored.getPendingBadgeRefund() != 0) {
            throw new AssertionError("Deferred badge refund must survive NBT round-trip and drain once");
        }
        // Verify non-inflated anti-werewolf multiplier math (Tier 3 + max sword affix = 1.75 + 0.48 = 2.23).
        float expectedT3SwordMax = HunterTier.GRAND_INQUISITOR.swordWerewolfMultiplier()
                + (float) (HunterAffix.SWORD_WEREWOLF_DMG.maxRanks() * HunterAffix.SWORD_WEREWOLF_DMG.perRank());
        if (Math.abs(expectedT3SwordMax - 2.23F) > 1e-4F) {
            throw new AssertionError("Expected Tier 3 max sword wolf multiplier 2.23, got " + expectedT3SwordMax);
        }
    }

    private static void v180BalanceForgeAndDiscountCharges() {
        // 1. Rebalanced armor defense (11/14/17/20), anti-werewolf DR (3% -> 5% -> 7% -> 9%),
        //    and innate werewolf-style natural DR (0% -> 6% -> 12% -> 18%).
        int[] expectedDef = {11, 14, 17, 20};
        float[] expectedDr = {0.03F, 0.05F, 0.07F, 0.09F};
        double[] expectedNatDr = {0.00D, 0.06D, 0.12D, 0.18D};
        for (int t = 0; t <= HunterTier.MAX_TIER; t++) {
            HunterTier tier = HunterTier.byLevel(t);
            if (tier.armorTotalDefense() != expectedDef[t]) {
                throw new AssertionError("Tier " + t + " defense expected " + expectedDef[t] + ", got " + tier.armorTotalDefense());
            }
            float got = tier.armorWerewolfDrPerPiece();
            if (Math.abs(got - expectedDr[t]) > 1e-5F) {
                throw new AssertionError("Tier " + t + " werewolf DR expected " + expectedDr[t] + ", got " + got);
            }
            double gotNat = tier.naturalDamageReduction();
            if (Math.abs(gotNat - expectedNatDr[t]) > 1e-6D) {
                throw new AssertionError("Tier " + t + " natural DR expected " + expectedNatDr[t] + ", got " + gotNat);
            }
        }
        // Tier 4 Sovereign Eclipse weapons must rival maxed Beast Form.
        if (HunterTier.SOVEREIGN_ECLIPSE.swordBaseDamage() < 24.0D
                || HunterTier.SOVEREIGN_ECLIPSE.swordAttackSpeed() < 2.35D
                || HunterTier.SOVEREIGN_ECLIPSE.weaponInnateHeldSpeed() < 0.20D
                || HunterTier.SOVEREIGN_ECLIPSE.weaponInnateLifesteal() < 0.10D) {
            throw new AssertionError("Tier 4 Sovereign Eclipse weapon stats fell below Beast-rivaling baseline");
        }

        // 2. Hunter Alpha Trial gating, crowned title, NBT persistence, and oath-break wipe.
        HunterData hd = new HunterData();
        hd.awaken();
        hd.setTier(3);
        if (hd.canUseEquipmentTier(4) || hd.canAscendEquipmentTo(4, HunterGearKind.SWORD)) {
            throw new AssertionError("Tier 4 weapons must remain locked before Hunter Alpha Trial victory");
        }
        hd.setHunterAlphaDefeated(true);
        if (!hd.canUseEquipmentTier(4) || !hd.canAscendEquipmentTo(4, HunterGearKind.SWORD)
                || !hd.canAscendEquipmentTo(4, HunterGearKind.CROSSBOW)
                || hd.canAscendEquipmentTo(4, HunterGearKind.ARMOR)) {
            throw new AssertionError("Post-Alpha Tier 3 Hunter must unlock Tier 4 Weapons only (never Tier 4 Armor)");
        }
        if (!"hunter.howlingwerewolf.tier.grand_inquisitor_alpha".equals(hd.titleTranslationKey())) {
            throw new AssertionError("Post-Alpha Tier 3 Hunter must carry the Grand Silver Inquisitor crowned title");
        }
        CompoundTag alphaTag = hd.serializeNBT();
        HunterData alphaLoaded = new HunterData();
        alphaLoaded.deserializeNBT(alphaTag);
        if (!alphaLoaded.hasDefeatedHunterAlpha()) {
            throw new AssertionError("HunterAlphaDefeated flag must survive NBT round-trip");
        }
        alphaLoaded.clearAllOnOathBreak();
        if (alphaLoaded.hasDefeatedHunterAlpha()) {
            throw new AssertionError("Breaking Hunter oath must wipe HunterAlphaDefeated");
        }

        // 3. Siege 3-use discount charge refill, consumption, NBT persistence of 0, and exhaustion.
        hd = new HunterData();
        hd.awaken();
        if (hd.getDiscountCharges() != 0 || hd.hasDiscountCharges()) {
            throw new AssertionError("Fresh hunter must have 0 discount charges");
        }
        hd.recordVillageSiegeVictory();
        if (hd.getDiscountCharges() != HunterData.MAX_DISCOUNT_CHARGES || !hd.hasDiscountCharges()) {
            throw new AssertionError("Siege victory must refill discount charges to 3");
        }
        for (int i = 0; i < HunterData.MAX_DISCOUNT_CHARGES; i++) {
            if (!hd.consumeDiscountCharge()) {
                throw new AssertionError("Failed to consume charge " + i);
            }
        }
        if (hd.getDiscountCharges() != 0 || hd.hasDiscountCharges()
                || hd.villagerDiscountRate() != 0.0F || hd.wardenDiscountRate() != 0.0F) {
            throw new AssertionError("After 3 uses, active discount rate must drop to 0");
        }
        if (hd.baseVillagerDiscountRate() <= 0.0F || hd.baseWardenDiscountRate() <= 0.0F) {
            throw new AssertionError("Base reputation discount tier must remain visible even when charges are 0");
        }
        CompoundTag zeroChargesTag = hd.serializeNBT();
        HunterData reloaded = new HunterData();
        reloaded.deserializeNBT(zeroChargesTag);
        if (reloaded.getDiscountCharges() != 0 || reloaded.hasDiscountCharges()) {
            throw new AssertionError("Depleted 0 discount charges must persist across NBT reload without refilling");
        }
        reloaded.recordVillageSiegeVictory();
        if (reloaded.getDiscountCharges() != 3 || !reloaded.hasDiscountCharges()) {
            throw new AssertionError("Second siege victory must refill discount charges to 3");
        }

        // 4. Verify Lunar Quench Dust reroll cost scaling (1 / 2 / 3 for T0..T2) & Repair Kit scaling (T1..T4).
        for (int t = 0; t <= 2; t++) {
            int expectedDust = t + 1;
            int gotDust = HunterForgeRules.rerollDustCount(t);
            if (gotDust != expectedDust) {
                throw new AssertionError("Tier " + t + " reroll dust expected " + expectedDust + ", got " + gotDust);
            }
        }
        if (HunterForgeRules.repairKitCount(1, 0.25F) != 1 || HunterForgeRules.repairKitCount(1, 0.90F) != 2
                || HunterForgeRules.repairKitCount(2, 0.95F) != 3 || HunterForgeRules.repairKitCount(3, 0.95F) != 4
                || HunterForgeRules.repairKitCount(4, 0.95F) != 5) {
            throw new AssertionError("Repair kit scaling mismatch across tiers 1..4");
        }

        // 5. Verify Trial siege win gates (0 / 1 / 3) & unified 1-day cooldown math.
        if (HunterTrialType.FOREST_PURGE.requiredSiegeWins() != 0
                || HunterTrialType.TRIBE_CRACKDOWN.requiredSiegeWins() != 1
                || HunterTrialType.MOON_RECKONING.requiredSiegeWins() != 3) {
            throw new AssertionError("Expected trial siege win requirements 0/1/3");
        }
        reloaded.setLastManualSiegeDay(10L);
        reloaded.setLastContractUseDay(10L);
        if (reloaded.remainingManualSiegeCooldownDays(10L, 1) != 1L
                || reloaded.remainingManualSiegeCooldownDays(11L, 1) != 0L) {
            throw new AssertionError("1-day manual siege cooldown math failed");
        }
        if (reloaded.remainingContractCooldownDays(10L, 1) != 1L
                || reloaded.remainingContractCooldownDays(11L, 1) != 0L) {
            throw new AssertionError("1-day shared contract cooldown math failed");
        }
        CompoundTag cdTag = reloaded.serializeNBT();
        HunterData cdLoaded = new HunterData();
        cdLoaded.deserializeNBT(cdTag);
        if (cdLoaded.getLastManualSiegeDay() != 10L || cdLoaded.getLastContractUseDay() != 10L) {
            throw new AssertionError("Siege & contract cooldown days must survive NBT round-trip");
        }
        cdLoaded.resetManualSiegeCooldown();
        cdLoaded.resetContractCooldown();
        if (cdLoaded.remainingManualSiegeCooldownDays(10L, 1) != 0L
                || cdLoaded.remainingContractCooldownDays(10L, 1) != 0L) {
            throw new AssertionError("Resetting siege & contract cooldowns must clear remaining days");
        }
    }

    private HunterUnitTests() {}
}

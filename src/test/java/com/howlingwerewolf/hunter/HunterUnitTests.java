/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.common.HunterCosts;
import com.howlingwerewolf.hunter.gear.HunterAffix;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearData;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.nio.file.Files;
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
        ignoreObsoleteRefundAndCheckDefaultState();
        v180BalanceForgeAndDiscountCharges();
        v180RebalanceSkillsVoidAndGuard();
        v180ConfigDisableAndGatingRules();
        sharedPriceTables();
        skillWheelGeometryMath();
        unifiedCommandTreeRegistration();
        configVersionMigration();
        configFileRoundTrip();
        spawnPlacerSectorDistribution();
        settlementLeaderWolfTierDialogues();
        v184CombatAndContractTrialRules();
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
        data.recordVillageSiegeVictory();
        if (data.getReputationLevel() != 2 || data.getVillageSiegeWins() != 3) {
            throw new AssertionError("3 siege wins should yield Reputation Rank 2");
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
        // Simplified 3-rank permanent reputation: 1 / 3 / 5 siege wins -> Ranks 1 / 2 / 3.
        int[] expected = {0, 1, 1, 2, 2, 3, 3, 3};
        for (int wins = 0; wins < expected.length; wins++) {
            int got = HunterData.computeReputationForWins(wins);
            if (got != expected[wins]) {
                throw new AssertionError("Wins " + wins + " expected rep " + expected[wins] + " got " + got);
            }
        }
        HunterData d = new HunterData();
        d.awaken();
        d.setReputationLevel(1);
        if (Math.abs(d.villagerDiscountRate() - 0.05F) > 1e-4 || Math.abs(d.wardenDiscountRate() - 0.05F) > 1e-4) {
            throw new AssertionError("Rank 1 permanent discounts must be 5% villager / 5% warden");
        }
        d.setReputationLevel(2);
        if (Math.abs(d.villagerDiscountRate() - 0.10F) > 1e-4 || Math.abs(d.wardenDiscountRate() - 0.12F) > 1e-4) {
            throw new AssertionError("Rank 2 permanent discounts must be 10% villager / 12% warden");
        }
        d.setReputationLevel(3);
        if (Math.abs(d.villagerDiscountRate() - 0.15F) > 1e-4 || Math.abs(d.wardenDiscountRate() - 0.20F) > 1e-4) {
            throw new AssertionError("Rank 3 permanent discounts must be 15% villager / 20% warden");
        }
        // Verify snare parabolic throw flight ticks scale cleanly across short/mid/max distances.
        var origin = new net.minecraft.world.phys.Vec3(0, 64, 0);
        int shortT = com.howlingwerewolf.hunter.ability.SnareTargeting.flightTicks(origin, new net.minecraft.world.phys.Vec3(1, 64, 0));
        int midT = com.howlingwerewolf.hunter.ability.SnareTargeting.flightTicks(origin, new net.minecraft.world.phys.Vec3(8, 64, 0));
        int farT = com.howlingwerewolf.hunter.ability.SnareTargeting.flightTicks(origin, new net.minecraft.world.phys.Vec3(18, 64, 0));
        if (shortT < 5 || !(shortT < midT && midT < farT) || farT > 15) {
            throw new AssertionError("Snare flight ticks out of expected range: " + shortT + "/" + midT + "/" + farT);
        }
        var midArc = com.howlingwerewolf.hunter.ability.SnareTargeting.arcPoint(origin, new net.minecraft.world.phys.Vec3(10, 64, 0), 0.5D);
        if (midArc.y <= 65.5D) {
            throw new AssertionError("Snare parabolic arc must rise visibly above ground at midpoint: " + midArc.y);
        }
    }

    private static void ignoreObsoleteRefundAndCheckDefaultState() {
        WerewolfData fresh = new WerewolfData();
        if (!fresh.isDefaultState()) {
            throw new AssertionError("Fresh WerewolfData must be default state");
        }
        HunterData hd = new HunterData();
        hd.awaken();
        CompoundTag tag = hd.serializeNBT();
        tag.putInt("PendingBadgeRefund", 1);
        HunterData restored = new HunterData();
        restored.deserializeNBT(tag);
        if (!restored.isHunter() || restored.serializeNBT().contains("PendingBadgeRefund")) {
            throw new AssertionError("Old trial refunds must be ignored without losing hunter progress");
        }
        // Verify non-inflated anti-werewolf multiplier math (Tier 3 + max sword affix = 1.40 + 0.15 = 1.55).
        float expectedT3SwordMax = HunterTier.GRAND_INQUISITOR.swordWerewolfMultiplier()
                + (float) (HunterAffix.SWORD_WEREWOLF_DMG.maxRanks() * HunterAffix.SWORD_WEREWOLF_DMG.perRank());
        if (Math.abs(expectedT3SwordMax - 1.55F) > 1e-4F) {
            throw new AssertionError("Expected Tier 3 max sword wolf multiplier 1.55, got " + expectedT3SwordMax);
        }
    }

    private static void v180BalanceForgeAndDiscountCharges() {
        // 1. Rebalanced armor defense (15/17/19/20 — T0 = Iron, T3 maxed ~= 2x Netherite),
        //    anti-werewolf DR (1.5% -> 2.0% -> 2.5% -> 3.0%, hard cap 20%),
        //    and innate werewolf-style natural DR (0% -> 2% -> 4% -> 6%).
        int[] expectedDef = {15, 17, 19, 20};
        float[] expectedTgh = {0.0F, 3.0F, 7.0F, 12.0F};
        float[] expectedDr = {0.015F, 0.020F, 0.025F, 0.030F};
        double[] expectedNatDr = {0.00D, 0.02D, 0.04D, 0.06D};
        for (int t = 0; t <= HunterTier.MAX_TIER; t++) {
            HunterTier tier = HunterTier.byLevel(t);
            if (tier.armorTotalDefense() != expectedDef[t]) {
                throw new AssertionError("Tier " + t + " defense expected " + expectedDef[t] + ", got " + tier.armorTotalDefense());
            }
            if (Math.abs(tier.armorTotalToughness() - expectedTgh[t]) > 1e-4F) {
                throw new AssertionError("Tier " + t + " toughness expected " + expectedTgh[t] + ", got " + tier.armorTotalToughness());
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
        // Tier 4 Sovereign Eclipse weapons must hit calibrated PvP/PvE endgame baseline (v1.8.4).
        if (HunterTier.SOVEREIGN_ECLIPSE.swordBaseDamage() < 16.5D
                || HunterTier.SOVEREIGN_ECLIPSE.swordAttackSpeed() < 1.85D
                || HunterTier.SOVEREIGN_ECLIPSE.swordAttackSpeed() > 1.95D
                || HunterTier.SOVEREIGN_ECLIPSE.weaponInnateHeldSpeed() < 0.18D
                || HunterTier.SOVEREIGN_ECLIPSE.weaponInnateLifesteal() < 0.08D) {
            throw new AssertionError("Tier 4 Sovereign Eclipse weapon stats fell outside calibrated v1.8.4 baseline");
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

        // 3. Permanent 3-rank siege reputation progression (1/3/5 wins), no demotion, and NBT persistence.
        hd = new HunterData();
        hd.awaken();
        if (hd.getReputationLevel() != 0 || hd.villagerDiscountRate() != 0.0F || hd.wardenDiscountRate() != 0.0F) {
            throw new AssertionError("Fresh hunter must have 0 reputation and 0% discount");
        }
        hd.recordVillageSiegeVictory(); // 1 win -> Rank 1
        if (hd.getReputationLevel() != 1 || Math.abs(hd.villagerDiscountRate() - 0.05F) > 1e-4F
                || Math.abs(hd.wardenDiscountRate() - 0.05F) > 1e-4F) {
            throw new AssertionError("1st siege win must unlock Rank 1 permanent discount (5% / 5%)");
        }
        hd.recordVillageSiegeVictory(); // 2 wins -> still Rank 1
        hd.recordVillageSiegeVictory(); // 3 wins -> Rank 2
        if (hd.getReputationLevel() != 2 || Math.abs(hd.villagerDiscountRate() - 0.10F) > 1e-4F
                || Math.abs(hd.wardenDiscountRate() - 0.12F) > 1e-4F) {
            throw new AssertionError("3rd siege win must unlock Rank 2 permanent discount (10% / 12%)");
        }
        hd.setVillageSiegeWins(1); // Demotion must be ignored
        hd.setReputationLevel(1);  // Demotion must be ignored
        if (hd.getVillageSiegeWins() != 3 || hd.getReputationLevel() != 2) {
            throw new AssertionError("Manual siege win / reputation demotion must be rejected");
        }
        CompoundTag repTag = hd.serializeNBT();
        HunterData reloaded = new HunterData();
        reloaded.deserializeNBT(repTag);
        if (reloaded.getVillageSiegeWins() != 3 || reloaded.getReputationLevel() != 2
                || Math.abs(reloaded.wardenDiscountRate() - 0.12F) > 1e-4F) {
            throw new AssertionError("Permanent reputation and discounts must persist across NBT reload");
        }
        reloaded.recordVillageSiegeVictory(); // 4 wins -> still Rank 2
        reloaded.recordVillageSiegeVictory(); // 5 wins -> Rank 3 (MAX)
        if (reloaded.getReputationLevel() != 3 || Math.abs(reloaded.villagerDiscountRate() - 0.15F) > 1e-4F
                || Math.abs(reloaded.wardenDiscountRate() - 0.20F) > 1e-4F) {
            throw new AssertionError("5th siege win must unlock Rank 3 permanent discount (15% / 20%)");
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

    private static void v180RebalanceSkillsVoidAndGuard() {
        // 1. Base anti-wolf multipliers (1.30x unified across Silver Sword & Hunter Crossbow) & 20% werewolf armor DR cap.
        if (Math.abs(HunterTier.INITIATE.swordWerewolfMultiplier() - 1.30F) > 1e-4F) {
            throw new AssertionError("Base Silver Sword anti-wolf multiplier must be 1.30x");
        }
        if (Math.abs(HunterTier.INITIATE.crossbowWerewolfMultiplier() - 1.30F) > 1e-4F
                || Math.abs(HunterTier.SOVEREIGN_ECLIPSE.crossbowWerewolfMultiplier() - 1.45F) > 1e-4F) {
            throw new AssertionError("Silver Crossbow anti-wolf multiplier must align with Silver Sword (1.30x -> 1.45x)");
        }
        if (Math.abs(HunterCombatEvents.MAX_TOTAL_WEREWOLF_DR - 0.20F) > 1e-4F) {
            throw new AssertionError("Armor specific werewolf DR cap must be 20%");
        }
        // Manual demotion via setTier / setSkillLevel / setHunterAlphaDefeated(false) must be rejected,
        // and setHunterAlphaDefeated(true) must never silently promote a sub-Tier-3 Hunter (P2-03).
        HunterData tierCheck = new HunterData();
        tierCheck.awaken();
        tierCheck.setHunterAlphaDefeated(true);
        if (tierCheck.getRawTierLevel() != 0 || tierCheck.hasRawDefeatedHunterAlpha()) {
            throw new AssertionError("setHunterAlphaDefeated(true) must not silently promote Tier 0 to Tier 3");
        }
        tierCheck.setTier(3);
        tierCheck.setSkillLevel(HunterSkill.MOON_JUDGMENT, 3);
        tierCheck.setHunterAlphaDefeated(true);
        tierCheck.setTier(1);
        tierCheck.setSkillLevel(HunterSkill.MOON_JUDGMENT, 1);
        tierCheck.setHunterAlphaDefeated(false);
        if (tierCheck.getRawTierLevel() != 3 || tierCheck.getRawSkillLevel(HunterSkill.MOON_JUDGMENT) != 3
                || !tierCheck.hasRawDefeatedHunterAlpha()) {
            throw new AssertionError("Manual tier, skill, and Alpha demotion must be rejected");
        }
        // P3-01: Void strike tracker must expire entries after 10 ticks and drop empty attacker maps.
        java.util.UUID fakeAttacker = java.util.UUID.randomUUID();
        for (int i = 0; i < 64; i++) {
            HunterCombatEvents.recordVoidStrikeTick(fakeAttacker, java.util.UUID.randomUUID(), 100L);
        }
        if (HunterCombatEvents.voidStrikeTrackerSize() < 64) {
            throw new AssertionError("Expected 64 recorded void strike ticks");
        }
        HunterCombatEvents.pruneExpiredVoidStrikeTicks(115L);
        if (HunterCombatEvents.voidStrikeTrackerSize() != 0) {
            throw new AssertionError("Expired void strike ticks must be pruned cleanly to 0, got "
                    + HunterCombatEvents.voidStrikeTrackerSize());
        }
        int armorRankSum = 0;
        for (HunterAffix a : HunterAffix.poolFor(HunterGearKind.ARMOR)) armorRankSum += a.maxRanks();
        if (armorRankSum < 20) {
            throw new AssertionError("Armor affix pool maxRanks sum must support 20 tempering rolls, got " + armorRankSum);
        }

        // 2. Lv.1-Lv.3 skill upgrade progression, NBT persistence, legacy save backfill & oath-break wipe.
        HunterData hd = new HunterData();
        hd.awaken();
        if (hd.getSkillLevel(HunterSkill.HAWKEYE) != 0 || hd.canUpgradeSkill(HunterSkill.HAWKEYE)) {
            throw new AssertionError("Locked skills must report level 0 and cannot be upgraded");
        }
        hd.setTier(3);
        for (HunterSkill s : HunterSkill.values()) {
            if (hd.getSkillLevel(s) != 1 || !hd.canUpgradeSkill(s)) {
                throw new AssertionError("Unlocked skill " + s + " must initialize at Lv.1");
            }
        }
        hd.upgradeSkillLevel(HunterSkill.HAWKEYE);
        hd.upgradeSkillLevel(HunterSkill.HAWKEYE);
        hd.upgradeSkillLevel(HunterSkill.HAWKEYE); // clamp at Lv.3
        hd.setSkillLevel(HunterSkill.MOON_JUDGMENT, 2);
        if (hd.getSkillLevel(HunterSkill.HAWKEYE) != 3 || hd.canUpgradeSkill(HunterSkill.HAWKEYE)
                || hd.getSkillLevel(HunterSkill.MOON_JUDGMENT) != 2) {
            throw new AssertionError("Skill upgrade levels failed to advance or clamp at Lv.3");
        }
        CompoundTag saved = hd.serializeNBT();
        HunterData restored = new HunterData();
        restored.deserializeNBT(saved);
        if (restored.getSkillLevel(HunterSkill.HAWKEYE) != 3
                || restored.getSkillLevel(HunterSkill.SILVER_SNARE) != 1
                || restored.getSkillLevel(HunterSkill.MOON_JUDGMENT) != 2) {
            throw new AssertionError("Skill levels must persist cleanly across NBT round-trip");
        }
        // Legacy save (Tier 2 without skill-level tags) must backfill unlocked skills to Lv.1.
        CompoundTag legacy = new CompoundTag();
        legacy.putBoolean("Hunter", true);
        legacy.putInt("Tier", 2);
        HunterData fromLegacy = new HunterData();
        fromLegacy.deserializeNBT(legacy);
        if (fromLegacy.getSkillLevel(HunterSkill.HAWKEYE) != 1
                || fromLegacy.getSkillLevel(HunterSkill.SILVER_SNARE) != 1
                || fromLegacy.getSkillLevel(HunterSkill.MOON_JUDGMENT) != 0) {
            throw new AssertionError("Legacy saves must backfill unlocked skills to Lv.1 and keep locked skills at 0");
        }
        restored.clearAllOnOathBreak();
        for (HunterSkill s : HunterSkill.values()) {
            if (restored.getSkillLevel(s) != 0) {
                throw new AssertionError("Oath break must reset skill level for " + s);
            }
        }

        // 3. Calibrated Lv.1-Lv.3 skill stats (Hawkeye nerf, Snare partial anti-heal, Judgment Counter-Beast Aegis).
        var h1 = HunterSkillRules.hawkeye(1);
        var h3 = HunterSkillRules.hawkeye(3);
        if (h1.charges() != 2 || h3.charges() != 3
                || Math.abs(h1.naturalDrStripCap() - 0.08F) > 1e-4F
                || Math.abs(h3.naturalDrStripCap() - 0.16F) > 1e-4F) {
            throw new AssertionError("Hawkeye Lv.1/Lv.3 stat calibration mismatch");
        }
        // Without a Hawkeye container, natural DR must stay untouched (and Lv.20 Beast 1.0 immunity is always preserved).
        if (HunterAbilityService.applyHawkeyeNaturalDrPierce(null, 1.0D) != 1.0D) {
            throw new AssertionError("Lv.20 Beast 100% immunity must never be reduced by Hawkeye");
        }
        var s1 = HunterSkillRules.snare(1);
        var s3 = HunterSkillRules.snare(3);
        if (Math.abs(s1.healReduction() - 0.50F) > 1e-4F || Math.abs(s3.healReduction() - 0.85F) > 1e-4F
                || s1.radius() >= s3.radius()) {
            throw new AssertionError("Silver Snare Lv.1/Lv.3 partial anti-heal or radius scaling mismatch");
        }
        var j1 = HunterSkillRules.judgment(1);
        var j3 = HunterSkillRules.judgment(3);
        if (Math.abs(j1.werewolfDr() - 0.20F) > 1e-4F || Math.abs(j3.werewolfDr() - 0.35F) > 1e-4F
                || Math.abs(j1.beastVoidDr() - 0.30F) > 1e-4F || Math.abs(j3.beastVoidDr() - 0.55F) > 1e-4F
                || Math.abs(j3.detonateHeal() - 3.5F) > 1e-4F) {
            throw new AssertionError("Moon Judgment Counter-Werewolf/Beast Aegis or heal scaling mismatch");
        }
    }

    private static void v180ConfigDisableAndGatingRules() {
        // 1. Setup a fully progressed Tier 3 post-Alpha Hunter with Lv.3 skills and reputation.
        HunterData hd = new HunterData();
        hd.awaken();
        hd.setTier(3);
        hd.setHunterAlphaDefeated(true);
        hd.setSkillLevel(HunterSkill.HAWKEYE, 3);
        hd.setSkillLevel(HunterSkill.SILVER_SNARE, 2);
        hd.setSkillLevel(HunterSkill.MOON_JUDGMENT, 3);
        hd.recordVillageSiegeVictory();
        hd.startHawkeye(100L);
        hd.startJudgment(100L);

        // 2. Simulate hunter.disableHunterPath = true (hunterEnabled = false): everything active suspends cleanly.
        hd.setSyncedRules(false, true, true, true, true, true, true, true, 3);
        if (hd.hunterPathEnabled() || hd.isHunter() || hd.getTierLevel() != 0 || hd.hasDefeatedHunterAlpha()
                || hd.hasSkill(HunterSkill.HAWKEYE) || hd.getSkillLevel(HunterSkill.HAWKEYE) != 0
                || hd.isHawkeyeActive(120L) || hd.isJudgmentActive(120L)
                || hd.canUseEquipmentTier(1) || hd.canUseEquipmentTier(4)
                || hd.canAscendEquipmentTo(1) || hd.canAscendEquipmentTo(4, HunterGearKind.SWORD)
                || hd.villagerDiscountRate() != 0.0F || hd.wardenDiscountRate() != 0.0F
                || hd.villageSiegeEnabled() || hd.skillsEnabled() || hd.forgingEnabled()
                || hd.trialsEnabled() || hd.tier4WeaponsEnabled() || hd.tier4SwordVoidEnabled() || hd.tier4SwordBlockEnabled()) {
            throw new AssertionError("disableHunterPath = true must suspend every active Hunter feature");
        }
        // Saved progress MUST remain intact and survive NBT round-trip even while disabled!
        if (!hd.hasHunterOath() || hd.getRawTierLevel() != 3 || !hd.hasRawDefeatedHunterAlpha()
                || hd.getRawSkillLevel(HunterSkill.HAWKEYE) != 3 || hd.getRawSkillLevel(HunterSkill.MOON_JUDGMENT) != 3) {
            throw new AssertionError("disableHunterPath = true must preserve saved Hunter progress");
        }
        CompoundTag savedWhileDisabled = hd.serializeNBT();
        HunterData reloaded = new HunterData();
        reloaded.setSyncedRules(false, true, true, true, true, true, true, true, 3);
        reloaded.deserializeNBT(savedWhileDisabled);
        if (!reloaded.hasHunterOath() || reloaded.getRawTierLevel() != 3 || !reloaded.hasRawDefeatedHunterAlpha()
                || reloaded.getRawSkillLevel(HunterSkill.HAWKEYE) != 3
                || reloaded.getRawSkillLevel(HunterSkill.SILVER_SNARE) != 2
                || reloaded.getRawSkillLevel(HunterSkill.MOON_JUDGMENT) != 3) {
            throw new AssertionError("Reloading NBT while disableHunterPath = true must never wipe saved ranks or skill levels");
        }

        // 3. Re-enabling hunterPath (disableHunterPath = false) must seamlessly restore full progression!
        reloaded.setSyncedRules(true, true, true, true, true, true, true, true, 3);
        if (!reloaded.isHunter() || reloaded.getTierLevel() != 3 || !reloaded.hasDefeatedHunterAlpha()
                || reloaded.getSkillLevel(HunterSkill.HAWKEYE) != 3
                || !reloaded.canUseEquipmentTier(4) || reloaded.villagerDiscountRate() <= 0.0F) {
            throw new AssertionError("Re-enabling Hunter path must seamlessly restore saved progression");
        }

        // 4. Granular switches & P2-01 active skill gating when maxHunterTier caps below skill requirement.
        reloaded.startHawkeye(100L);
        reloaded.startJudgment(100L);
        reloaded.setSyncedRules(true, true, true, true, true, true, true, true, 1);
        if (reloaded.getTierLevel() != 1 || !reloaded.hasSkill(HunterSkill.HAWKEYE) || reloaded.hasSkill(HunterSkill.SILVER_SNARE)
                || !reloaded.isHawkeyeActive(120L) || reloaded.isJudgmentActive(120L)
                || !reloaded.canUseEquipmentTier(1) || reloaded.canUseEquipmentTier(2) || reloaded.canUseEquipmentTier(4)) {
            throw new AssertionError("maxHunterTier = 1 must clamp active tier, skills, active judgment state, and gear eligibility");
        }
        reloaded.clearLockedSkillBuffs();
        reloaded.setSyncedRules(true, true, true, true, true, true, true, true, 3);
        if (reloaded.isJudgmentActive(120L) || !reloaded.isHawkeyeActive(120L)) {
            throw new AssertionError("clearLockedSkillBuffs must clear locked judgment without clearing unlocked hawkeye");
        }
        reloaded.setSyncedRules(true, true, false, true, true, true, true, true, 3);
        if (reloaded.hasSkill(HunterSkill.HAWKEYE) || reloaded.getSkillLevel(HunterSkill.HAWKEYE) != 0
                || reloaded.isHawkeyeActive(120L) || reloaded.getRawSkillLevel(HunterSkill.HAWKEYE) != 3) {
            throw new AssertionError("enableHunterSkills = false must suspend skills without wiping saved ranks");
        }
        reloaded.setSyncedRules(true, true, true, false, true, true, true, true, 3);
        if (reloaded.forgingEnabled() || reloaded.canAscendEquipmentTo(1, HunterGearKind.SWORD)) {
            throw new AssertionError("enableHunterGearForging = false must block equipment ascension");
        }
        reloaded.setSyncedRules(true, true, true, true, true, false, true, true, 3);
        if (reloaded.tier4WeaponsEnabled() || reloaded.tier4SwordVoidEnabled() || reloaded.tier4SwordBlockEnabled()
                || reloaded.canUseEquipmentTier(4) || reloaded.canAscendEquipmentTo(4, HunterGearKind.SWORD)
                || !reloaded.canUseEquipmentTier(3)) {
            throw new AssertionError("enableTier4Weapons = false must gate Tier 4 weapons without affecting Tier 3");
        }

        // 5. Verify synced tuning overrides for single affixes, forge/ascension XP costs, and Hunter tier passives.
        double[] customAffixes = new double[HunterAffix.values().length];
        for (HunterAffix a : HunterAffix.values()) customAffixes[a.ordinal()] = a.defaultPerRank();
        customAffixes[HunterAffix.ATTACK_DAMAGE.ordinal()] = 1.25D;
        HunterApi.setClientSyncedTuning(new HunterApi.SyncedTuning(
                customAffixes,
                new int[]{1, 3, 5, 0, 0},
                new int[]{0, 8, 14, 22, 25},
                new float[]{0.0F, 0.08F, 0.16F, 0.24F},
                new double[]{0.0D, 0.03D, 0.06D, 0.09D}));
        try {
            if (Math.abs(HunterAffix.ATTACK_DAMAGE.perRank() - 1.25D) > 1e-6D
                    || !"+2.5".equals(HunterAffix.ATTACK_DAMAGE.formatValue(2))) {
                throw new AssertionError("Synced affix per-rank override failed");
            }
            if (HunterTier.INITIATE.enhanceXpLevelCost() != 1 || HunterTier.MOONSLAYER.enhanceXpLevelCost() != 5
                    || HunterTier.GRAND_INQUISITOR.ascendXpLevelCost() != 22
                    || HunterTier.SOVEREIGN_ECLIPSE.ascendXpLevelCost() != 25) {
                throw new AssertionError("Synced forge/ascension XP override failed");
            }
            if (Math.abs(HunterTier.GRAND_INQUISITOR.passiveHostileDamageBonus() - 0.24F) > 1e-5F
                    || Math.abs(HunterTier.GRAND_INQUISITOR.naturalDamageReduction() - 0.09D) > 1e-6D) {
                throw new AssertionError("Synced tier passive override failed");
            }
        } finally {
            HunterApi.clearClientSyncedToggles();
        }
        if (Math.abs(HunterAffix.ATTACK_DAMAGE.perRank() - 0.55D) > 1e-6D
                || HunterTier.GRAND_INQUISITOR.ascendXpLevelCost() != 18
                || HunterTier.SOVEREIGN_ECLIPSE.ascendXpLevelCost() != 30
                || Math.abs(HunterTier.GRAND_INQUISITOR.passiveHostileDamageBonus() - 0.15F) > 1e-5F) {
            throw new AssertionError("Clearing synced tuning must restore default values");
        }
    }

    private static void spawnPlacerSectorDistribution() {
        double base = 0.75D;
        int slots = 5;
        double step = (Math.PI * 2.0D) / slots;
        for (int i = 0; i < slots; i++) {
            double a = HunterSpawnPlacer.sectorAngle(base, i, slots);
            if (a < 0.0D || a >= Math.PI * 2.0D) {
                throw new AssertionError("sectorAngle out of [0, 2pi): " + a);
            }
            if (i > 0) {
                double prev = HunterSpawnPlacer.sectorAngle(base, i - 1, slots);
                double diff = a - prev;
                if (diff < 0.0D) diff += Math.PI * 2.0D;
                if (Math.abs(diff - step) > 1e-5D) {
                    throw new AssertionError("Expected uniform sector spacing " + step + ", got " + diff);
                }
            }
        }
        double wrapped = HunterSpawnPlacer.sectorAngle(-1.0D, -1, 4);
        if (wrapped < 0.0D || wrapped >= Math.PI * 2.0D) {
            throw new AssertionError("Negative angle/index must normalize into [0, 2pi), got " + wrapped);
        }
    }

    private static void sharedPriceTables() {
        int[][] xp = {{5, 10}, {8, 12}, {12, 18}};
        for (HunterSkill skill : HunterSkill.values()) {
            for (int level = 1; level <= 2; level++) {
                var price = HunterCosts.upgradeCost(skill, level);
                if (price.xpLevels() != xp[skill.ordinal()][level - 1] || price.materials().isEmpty()
                        || price.materials().size() > 5) {
                    throw new AssertionError("Wrong upgrade quote for " + skill + " at " + level);
                }
            }
            if (!HunterCosts.upgradeCost(skill, 3).materials().isEmpty()) {
                throw new AssertionError("Max-level skill quoted a fourth rank");
            }
        }
        int totalSilver = 0;
        int totalWolfsbane = 0;
        for (int tier = 0; tier <= 2; tier++) {
            int maxStep = HunterTier.maxEnhanceForTier(tier);
            for (int step = 1; step <= maxStep; step++) {
                var mats = HunterCosts.enhancement(tier, step);
                if (mats.size() > 4) {
                    throw new AssertionError("Base enhancement ingredients must stay <= 4 for forge strip: T" + tier + " step " + step);
                }
                for (var ing : mats) {
                    if (ing.material() == HunterCosts.Material.SILVER_INGOT) totalSilver += ing.count();
                    if (ing.material() == HunterCosts.Material.WOLFSBANE) totalWolfsbane += ing.count();
                }
            }
            for (var ing : HunterCosts.ascension(tier + 1)) {
                if (ing.material() == HunterCosts.Material.SILVER_INGOT) totalSilver += ing.count();
                if (ing.material() == HunterCosts.Material.WOLFSBANE) totalWolfsbane += ing.count();
            }
        }
        if (totalSilver != 86 || totalWolfsbane != 67) {
            throw new AssertionError("Expected T0->T3 totals 86 silver / 67 wolfsbane, got " + totalSilver + " / " + totalWolfsbane);
        }
        if (HunterCosts.enhancement(1, 3).get(2).material() != HunterCosts.Material.WOLFSBANE
                || HunterCosts.enhancement(1, 4).get(3).material() != HunterCosts.Material.WOLF_FANG
                || HunterCosts.enhancement(2, 7).get(2).count() != 2
                || HunterCosts.ascension(4).get(0).count() != 4
                || HunterCosts.repair(4, 0.81F).get(3).count() != 2) {
            throw new AssertionError("Forge price boundary changed");
        }
    }

    private static void skillWheelGeometryMath() {
        // Deadzone returns -1 (cancel).
        if (com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(10.0F, 10.0F, 25.0F, 8) != -1) {
            throw new AssertionError("Cursor inside deadzone must return -1");
        }
        // 8-sector Werewolf wheel: 0=Top(-Y), 2=Right(+X), 4=Bottom(+Y), 6=Left(-X).
        if (com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(0.0F, -60.0F, 25.0F, 8) != 0
                || com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(60.0F, 0.0F, 25.0F, 8) != 2
                || com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(0.0F, 60.0F, 25.0F, 8) != 4
                || com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(-60.0F, 0.0F, 25.0F, 8) != 6) {
            throw new AssertionError("8-sector cardinal angle mapping mismatch");
        }
        // 3-sector Hunter Astrolabe Triad: 0=Top(12:00), 1=Bottom-Right(4:00), 2=Bottom-Left(8:00).
        if (com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(0.0F, -60.0F, 25.0F, 3) != 0
                || com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(52.0F, 30.0F, 25.0F, 3) != 1
                || com.howlingwerewolf.client.wheel.SkillWheelMath.pickSector(-52.0F, 30.0F, 25.0F, 3) != 2) {
            throw new AssertionError("3-sector Hunter triad mapping mismatch");
        }
        // Shortest-arc angle lerp across the -PI/+PI seam must not spin the long way around.
        float lerped = com.howlingwerewolf.client.wheel.SkillWheelMath.lerpAngle(3.05F, -3.05F, 0.5F);
        if (Math.abs(Math.abs(lerped) - (float) Math.PI) > 0.05F) {
            throw new AssertionError("lerpAngle did not take shortest arc across +/-PI seam: " + lerped);
        }
    }

    private static void unifiedCommandTreeRegistration() {
        // Minecraft 26 initializes registered permission codecs with Commands.
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        com.howlingwerewolf.command.WerewolfCommands.register(dispatcher);
        var root = dispatcher.getRoot();
        if (root.getChild("werewolf") != null || root.getChild("hunter") != null) {
            throw new AssertionError("Legacy /werewolf and /hunter root commands must not be registered");
        }
        for (String alias : new String[]{"howlingwerewolf", "hw"}) {
            var top = root.getChild(alias);
            if (top == null) {
                throw new AssertionError("Missing unified root command: /" + alias);
            }
            var wolf = top.getChild("werewolf");
            var hunter = top.getChild("hunter");
            if (wolf == null || wolf.getChild("status") == null || wolf.getChild("nocooldown") == null) {
                throw new AssertionError("Missing werewolf subcommands under /" + alias);
            }
            if (hunter == null || hunter.getChild("join") == null || hunter.getChild("leave") == null
                    || hunter.getChild("status") == null || hunter.getChild("settier") == null) {
                throw new AssertionError("Missing hunter subcommands under /" + alias);
            }
        }
    }

    private static void configVersionMigration() {
        // 1. Legacy v0 defaults must migrate cleanly to v1.8.2 defaults.
        int[] enh = {2, 4, 6};
        int[] asc = {10, 18, 28, 30};
        if (!com.howlingwerewolf.HWConfig.migrateForgeXpValues(0, enh, asc)
                || enh[0] != 1 || enh[1] != 2 || enh[2] != 3
                || asc[0] != 6 || asc[1] != 12 || asc[2] != 18 || asc[3] != 30) {
            throw new AssertionError("Legacy v0 defaults failed to migrate cleanly");
        }
        // 2. Admin-customized values must be preserved while untouched defaults migrate.
        int[] customEnh = {0, 4, 9};
        int[] customAsc = {10, 25, 28, 40};
        if (!com.howlingwerewolf.HWConfig.migrateForgeXpValues(0, customEnh, customAsc)
                || customEnh[0] != 0 || customEnh[1] != 2 || customEnh[2] != 9
                || customAsc[0] != 6 || customAsc[1] != 25 || customAsc[2] != 18 || customAsc[3] != 40) {
            throw new AssertionError("Migration must preserve admin-customized values");
        }
        // 3. Already-migrated v2 configs must never be touched again even if an admin sets old numbers.
        int[] v2Enh = {2, 4, 6};
        int[] v2Asc = {10, 18, 28, 30};
        if (com.howlingwerewolf.HWConfig.migrateForgeXpValues(com.howlingwerewolf.HWConfig.CURRENT_CONFIG_VERSION, v2Enh, v2Asc)
                || v2Enh[0] != 2 || v2Asc[0] != 10) {
            throw new AssertionError("Already-current configVersion must not re-run migration");
        }
    }

    private static void configFileRoundTrip() {
        var spec = com.howlingwerewolf.HWConfig.SPEC;
        String enhance = "hunter.forgeXp.tier0EnhanceXpLevels";
        String ascend = "hunter.forgeXp.ascendToTier3XpLevels";
        try {
            var path = Files.createTempFile("hunter-xp", ".json");
            try {
                Files.writeString(path, "{}");
                spec.load(path);
                var json = com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                if (json.get("configVersion").getAsInt() != 3 || json.get(enhance).getAsInt() != 1
                        || json.get(ascend).getAsInt() != 18) throw new AssertionError("Fresh config defaults");
                json.remove("configVersion");
                json.addProperty(enhance, 2);
                json.addProperty(ascend, 42);
                Files.writeString(path, json.toString());
                spec.load(path);
                json = com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                if (json.get("configVersion").getAsInt() != 3 || json.get(enhance).getAsInt() != 1
                        || json.get(ascend).getAsInt() != 42) throw new AssertionError("Legacy config migration");
                json.addProperty(enhance, 2);
                Files.writeString(path, json.toString());
                spec.load(path);
                if (com.howlingwerewolf.HWConfig.hunterEnhanceXpLevels(0) != 2) {
                    throw new AssertionError("Migration ran twice");
                }
            } finally {
                Files.deleteIfExists(path);
                spec.reset();
            }
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        }
    }

    private static void settlementLeaderWolfTierDialogues() {
        WerewolfData wolf = new WerewolfData();
        // Infected human
        wolf.setInfected(true);
        if (!"infected".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(true, wolf, null, false))
                || !"infected".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(false, wolf, null, false))) {
            throw new AssertionError("Infected players must trigger infected greetings for both leaders");
        }
        // Awakened wolf stages: Omega -> Gamma -> Beta -> Prime -> Alpha (even in human disguise)
        wolf.setInfected(false);
        wolf.setWerewolf(true);
        wolf.setForm(com.howlingwerewolf.WerewolfForm.HUMAN);
        String[] stages = {"wolf_omega", "wolf_gamma", "wolf_beta", "wolf_prime"};
        for (int stage = 0; stage <= 3; stage++) {
            wolf.setTrialStage(stage);
            String wCtx = com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(true, wolf, null, false);
            String cCtx = com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(false, wolf, null, false);
            if (!stages[stage].equals(wCtx) || !stages[stage].equals(cCtx)) {
                throw new AssertionError("Stage " + stage + " dialogue mismatch: warden=" + wCtx + " chief=" + cCtx);
            }
        }
        if (!"combat.spot_prime".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveWardenCombatCategory(wolf))) {
            throw new AssertionError("Prime werewolf must trigger combat.spot_prime");
        }
        // Non-Alpha quadruped retains quadruped greeting from Chief
        wolf.setTrialStage(1);
        wolf.setAbility(com.howlingwerewolf.WerewolfAbility.QUADRUPED_FORM, true);
        wolf.setForm(com.howlingwerewolf.WerewolfForm.QUADRUPED);
        if (!"quadruped".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(false, wolf, null, false))) {
            throw new AssertionError("Non-Alpha quadruped should trigger chief quadruped greeting");
        }
        // Alpha (even in human disguise) triggers wolf_alpha for Warden, alpha for Chief, and spot_alpha in combat
        wolf.setForm(com.howlingwerewolf.WerewolfForm.HUMAN);
        wolf.setAlphaDefeated(true);
        if (!"wolf_alpha".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(true, wolf, null, false))
                || !"alpha".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveGreetingContext(false, wolf, null, false))
                || !"combat.spot_alpha".equals(com.howlingwerewolf.entity.SettlementDialogue.resolveWardenCombatCategory(wolf))) {
            throw new AssertionError("Alpha werewolf dialogue routing mismatch");
        }
        // All 4 Alpha-defeated dialogue pools must have 5 variants.
        if (com.howlingwerewolf.entity.SettlementDialogue.greetingAlternatives(true, "hunter_alpha") != 5
                || com.howlingwerewolf.entity.SettlementDialogue.greetingAlternatives(false, "hunter_alpha") != 5
                || com.howlingwerewolf.entity.SettlementDialogue.greetingAlternatives(false, "alpha") != 5
                || com.howlingwerewolf.entity.SettlementDialogue.greetingAlternatives(true, "wolf_alpha") != 5) {
            throw new AssertionError("All Alpha-victory dialogue pools must offer 5 variants");
        }
        // Alpha pack-summon dialogue must route Hunter vs Wolf trials to distinct keys.
        if (!"message.howlingwerewolf.trial.alpha_says_summon".equals(com.howlingwerewolf.entity.SettlementDialogue.alphaSummonDialogueKey(false))
                || !"message.howlingwerewolf.hunter.alpha_trial.alpha_says_summon".equals(com.howlingwerewolf.entity.SettlementDialogue.alphaSummonDialogueKey(true))) {
            throw new AssertionError("Alpha summon dialogue key routing mismatch between wolf and hunter trials");
        }
    }

    private static void v184CombatAndContractTrialRules() {
        // 1. Tier 4 Eclipse Void ratios (20% vs Werewolves, 10% vs non-Werewolves).
        if (Math.abs(HunterCombatEvents.TIER4_VOID_RATIO_WEREWOLF - 0.20F) > 1e-5F
                || Math.abs(HunterCombatEvents.TIER4_VOID_RATIO_NORMAL - 0.10F) > 1e-5F) {
            throw new AssertionError("v1.8.4 Tier 4 Eclipse Void ratios must be 0.20F (werewolf) / 0.10F (normal)");
        }
        // 2. Rebalanced crossbow damage multipliers (reload speeds untouched).
        float[] expectedXbow = {1.00F, 1.10F, 1.22F, 1.35F, 1.55F};
        int[] expectedCharge = {25, 22, 19, 16, 12};
        for (int t = 0; t <= HunterTier.MAX_WEAPON_TIER; t++) {
            HunterTier ht = HunterTier.byGearTier(t);
            if (Math.abs(ht.crossbowDamageMultiplier() - expectedXbow[t]) > 1e-5F
                    || ht.crossbowChargeTicks() != expectedCharge[t]) {
                throw new AssertionError("Tier " + t + " crossbow scaling mismatch");
            }
        }
        if (com.howlingwerewolf.hunter.trial.HunterTrialManager.ACTIVATION_TICKS != 60
                || HunterTrialType.FOREST_PURGE.arenaRadius() != 18.0D
                || HunterTrialType.TRIBE_CRACKDOWN.arenaRadius() != 20.0D
                || HunterTrialType.MOON_RECKONING.arenaRadius() != 22.0D) {
            throw new AssertionError("Contract activation and arena radius mismatch");
        }
        // 3. Tier II & III Contract Boss natural damage reduction (HP unchanged).
        if (Math.abs(com.howlingwerewolf.hunter.trial.HunterTrialManager.contractBossNaturalDr(HunterTrialType.FOREST_PURGE) - 0.0F) > 1e-5F
                || Math.abs(com.howlingwerewolf.hunter.trial.HunterTrialManager.contractBossNaturalDr(HunterTrialType.TRIBE_CRACKDOWN) - 0.20F) > 1e-5F
                || Math.abs(com.howlingwerewolf.hunter.trial.HunterTrialManager.contractBossNaturalDr(HunterTrialType.MOON_RECKONING) - 0.30F) > 1e-5F) {
            throw new AssertionError("Contract Trial Boss natural DR must be 0% / 20% / 30%");
        }
        // 4. Tribe Chief siege trade ban defaults to false (cold-truce trade open unless server enables lockout).
        if (com.howlingwerewolf.HWConfig.isTribeChiefSiegeBanEnabled()
                || com.howlingwerewolf.HWConfig.CURRENT_CONFIG_VERSION < 3) {
            throw new AssertionError("enableTribeChiefSiegeBan must default to false with configVersion >= 3");
        }
        // 5. Summoned Werewolf Merchant dialogue must adapt address & tone by visitor identity (Werewolf / Hunter / Hunter Alpha / Human).
        WerewolfData wolf = new WerewolfData();
        HunterData hunter = new HunterData();
        if (!"dialogue.howlingwerewolf.merchant.human.greeting.0".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("greeting", wolf, hunter, 0))
                || !"dialogue.howlingwerewolf.merchant.human.stay_notice".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("stay_notice", wolf, hunter, 1))) {
            throw new AssertionError("Ordinary humans must receive human-addressed merchant dialogue");
        }
        hunter.awaken();
        if (!"dialogue.howlingwerewolf.merchant.hunter.greeting.1".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("greeting", wolf, hunter, 1))
                || !"dialogue.howlingwerewolf.merchant.hunter.stay_notice".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("stay_notice", wolf, hunter, 0))) {
            throw new AssertionError("Silver-Oath Hunters must receive hunter-addressed merchant dialogue");
        }
        hunter.setTier(3);
        hunter.setHunterAlphaDefeated(true);
        if (!"dialogue.howlingwerewolf.merchant.hunter_alpha.greeting.0".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("greeting", wolf, hunter, 0))
                || !"dialogue.howlingwerewolf.merchant.hunter.farewell.1".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("farewell", wolf, hunter, 1))) {
            throw new AssertionError("Grand Silver Inquisitor must receive hunter_alpha greeting and hunter farewell");
        }
        wolf.setWerewolf(true);
        if (!"dialogue.howlingwerewolf.merchant.greeting.0".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("greeting", wolf, null, 0))
                || !"dialogue.howlingwerewolf.merchant.stay_notice".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("stay_notice", wolf, null, 0))) {
            throw new AssertionError("Non-Alpha werewolves must retain kin/brother merchant dialogue");
        }
        // Alpha Werewolf must receive wolf_alpha merchant dialogue regardless of current form (e.g. human disguise).
        wolf.setForm(com.howlingwerewolf.WerewolfForm.HUMAN);
        wolf.setAlphaDefeated(true);
        if (!"dialogue.howlingwerewolf.merchant.wolf_alpha.greeting.1".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("greeting", wolf, null, 1))
                || !"dialogue.howlingwerewolf.merchant.wolf_alpha.stay_notice".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("stay_notice", wolf, null, 0))
                || !"dialogue.howlingwerewolf.merchant.wolf_alpha.farewell.0".equals(
                com.howlingwerewolf.companion.CompanionDialogue.resolveMerchantKey("farewell", wolf, null, 0))) {
            throw new AssertionError("Alpha werewolves must receive wolf_alpha merchant dialogue in any form");
        }
    }

    private HunterUnitTests() {}
}

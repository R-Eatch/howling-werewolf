/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.ability.SkillUse;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterRank;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.identity.SkillEffects;
import com.howlingwerewolf.network.PerceptionPacket;
import com.howlingwerewolf.trial.WerewolfTitle;
import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** Offline regression tests for the refactored player state, sync whitelist, identity and perception contracts. */
public final class RefactorArchitectureTests {
    private RefactorArchitectureTests() {}

    public static void run() {
        werewolfStateRoundTripAndIdentityFlag();
        publicPresentationWhitelistAndReset();
        instinctObserverPublicSnapshot();
        hunterStateRankRulesAndConflict();
        identityInvariantsAndFromProjection();
        skillEffectsAndSkillUseMath();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void werewolfStateRoundTripAndIdentityFlag() {
        WerewolfData fresh = new WerewolfData();
        check(fresh.isDefaultState(), "Fresh WerewolfData must be default");
        check(!fresh.hasStoredIdentity(), "Fresh WerewolfData must not report stored identity");

        WerewolfData data = new WerewolfData();
        data.setWerewolf(true);
        data.setLevel(18);
        data.setExperience(123);
        data.setAlphaDefeated(true);
        data.setTrialStage(3);
        data.setAbility(WerewolfAbility.QUADRUPED_FORM, true);
        data.setAbility(WerewolfAbility.ARMORED_INSTINCT, true);
        data.setAbility(WerewolfAbility.LONG_CLAWS, true);
        check(data.toggleAbility(WerewolfAbility.LONG_CLAWS), "Switchable ability should toggle");
        data.setTreeSkillRank(WerewolfTreeSkill.DAMAGE, 4);
        data.setForm(WerewolfForm.BEAST);
        data.setAppearance(WerewolfModelSet.CLASSIC, WerewolfSkin.WOODS.skinId());
        data.setGlowingEyes(false);
        data.setEquipmentShown(false);
        data.setScentMode(ScentTracking.Mode.TARGET);
        data.setScentTrackedEntityId("minecraft:warden");
        data.setSeismicHowlCooldownEnd(999L);
        UUID spiritId = UUID.randomUUID();
        data.getSpiritWolfIds().add(spiritId);

        CompoundTag saved = data.serializeNBT();
        WerewolfData restored = new WerewolfData();
        restored.deserializeNBT(saved);

        check(restored.hasStoredIdentity(), "Deserialized data must report stored identity");
        check(!restored.isDefaultState(), "Populated state must not be default");
        check(restored.isWerewolf() && restored.getForm() == WerewolfForm.BEAST, "Beast form must round-trip");
        check(restored.getRawLevel() == 18 && restored.getExperience() == 123, "Level/XP must round-trip");
        check(restored.getTrialStage() == 3 && restored.hasDefeatedAlpha(), "Trial stage & alpha must round-trip");
        check(restored.getTreeSkillRank(WerewolfTreeSkill.DAMAGE) == 4, "Tree skill rank must round-trip");
        check(restored.hasAbility(WerewolfAbility.LONG_CLAWS) && restored.isAbilityDisabled(WerewolfAbility.LONG_CLAWS),
                "Disabled ability toggle must round-trip");
        check(restored.getModelSet() == WerewolfModelSet.CLASSIC && WerewolfSkin.WOODS.skinId().equals(restored.getSkinId()),
                "Appearance must round-trip");
        check(!restored.glowsEyes() && !restored.showsEquipment(), "Cosmetic booleans must round-trip");
        check(restored.getScentMode() == ScentTracking.Mode.TARGET
                && "minecraft:warden".equals(restored.getScentTrackedEntityId()), "Scent state must round-trip");
        check(restored.getSeismicHowlCooldownEnd() == 999L, "Cooldowns must round-trip");
        check(restored.getSpiritWolfIds().equals(java.util.List.of(spiritId)), "Spirit wolf UUIDs must round-trip");

        // Explicit cure keeps stored identity true so stale legacy mirrors cannot resurrect a cured human.
        restored.reset();
        check(!restored.hasWolfBlood() && restored.hasStoredIdentity(),
                "Explicit reset must preserve hasStoredIdentity to block legacy mirror resurrection");
    }

    private static void publicPresentationWhitelistAndReset() {
        WerewolfData owner = new WerewolfData();
        owner.setWerewolf(true);
        owner.setLevel(20);
        owner.setExperience(456);
        owner.setAlphaDefeated(true);
        owner.setAbility(WerewolfAbility.ARMORED_INSTINCT, true);
        owner.setAbility(WerewolfAbility.POUNCE, true);
        owner.setForm(WerewolfForm.BEAST);
        owner.setAppearance(WerewolfModelSet.MODERN, ModernSkin.BLACK.skinId());
        owner.setNightVisionEnabled(false);
        owner.setMoonbloodCrashTime(500L);
        owner.setMoonbloodCrashVisualEnd(560L);
        owner.setScentTrackedEntityId("minecraft:creeper");
        owner.setPounceCooldownEnd(800L);

        CompoundTag pub = owner.presentation();
        check(pub.getBooleanOr("Public", false), "Public presentation must carry Public=true");
        check(!pub.contains("Level") && !pub.contains("Experience") && !pub.contains("Abilities")
                && !pub.contains("ScentTrackedEntity") && !pub.contains("PounceCooldownEnd")
                && !pub.contains("Infected"), "Public presentation must not leak private progression or targeting");

        WerewolfData observerView = new WerewolfData();
        observerView.applyPresentation(pub);
        check(observerView.isWerewolf() && observerView.getForm() == WerewolfForm.BEAST,
                "Observer must see transformed Beast form");
        check(observerView.getModelSet() == WerewolfModelSet.MODERN && ModernSkin.BLACK.skinId().equals(observerView.getSkinId()),
                "Observer must see coat and model set");
        check(observerView.hasAbility(WerewolfAbility.ARMORED_INSTINCT) && !observerView.hasAbility(WerewolfAbility.POUNCE),
                "Observer should see only ARMORED_INSTINCT visibility flag");
        check(!observerView.isNightVisionEnabled(), "Observer must see night vision visual flag");
        check(observerView.getMoonbloodCrashTime() == 500L && observerView.getMoonbloodCrashVisualEnd() == 560L,
                "Observer must see Moonblood burst/crash timestamps");

        // Reverting to human must clear observer view cleanly, including active instinct visual state.
        observerView.instinct().applyPublicSnapshot(1000L, true);
        owner.setForm(WerewolfForm.HUMAN);
        observerView.applyPresentation(owner.presentation());
        check(!observerView.isWerewolf() && observerView.getForm() == WerewolfForm.HUMAN,
                "Human presentation must clear remote werewolf state");
        check(!observerView.hasAbility(WerewolfAbility.ARMORED_INSTINCT), "Human presentation must clear armor flag");
        check(observerView.instinct().empty(), "Human presentation must clear remote instinct state");

        // Suspended owner must present as human to observers.
        owner.setForm(WerewolfForm.BEAST);
        owner.suspendForConflict(true);
        CompoundTag suspendedPub = owner.presentation();
        check("human".equals(suspendedPub.getStringOr("Form", "")), "Suspended owner must present as human");
    }

    private static void instinctObserverPublicSnapshot() {
        InstinctState observer = new InstinctState();
        observer.applyPublicSnapshot(500L, false);
        check(observer.stageAt(400L) == Stage.FERAL && observer.activeAt(400L),
                "Observer public snapshot must activate FERAL stage");
        check(observer.protectedUntil() == 0L, "Observer public snapshot must not expose protection timer");

        observer.applyPublicSnapshot(600L, true);
        check(observer.stageAt(550L) == Stage.PRIMAL_FURY,
                "Observer public snapshot must activate PRIMAL_FURY stage for Beast mode");

        observer.applyPublicSnapshot(0L, false);
        check(observer.stageAt(550L) == Stage.COMPOSED && observer.value() == 0.0D && !observer.activeAt(550L),
                "Clearing public snapshot with end=0 must reset observer instinct cleanly");
    }

    private static void hunterStateRankRulesAndConflict() {
        HunterData data = new HunterData();
        data.setSyncedRules(true, true, true, true, true, true, true, true, 3);
        data.awaken();
        data.markTrialCleared(HunterTrialType.FOREST_PURGE);
        data.markTrialCleared(HunterTrialType.TRIBE_CRACKDOWN);
        data.markTrialCleared(HunterTrialType.MOON_RECKONING);
        data.setHunterAlphaDefeated(true);
        data.setVillageSiegeWins(5);
        data.upgradeSkillLevel(HunterSkill.HAWKEYE);

        check(data.rank() == HunterRank.GRAND_INQUISITOR, "Tier 3 should map to GRAND_INQUISITOR");
        check(data.titleTranslationKey().endsWith("_alpha"), "Crowned Tier 3 hunter must use alpha title key");
        check(data.getSkillLevel(HunterSkill.HAWKEYE) == 2, "Upgraded Hawkeye should be rank 2");

        CompoundTag saved = data.serializeNBT();
        HunterData restored = new HunterData();
        restored.setSyncedRules(true, true, true, true, true, true, true, true, 3);
        restored.deserializeNBT(saved);
        check(restored.isHunter() && restored.getTierLevel() == 3 && restored.hasDefeatedHunterAlpha(),
                "HunterData core progression must round-trip");
        check(restored.getSkillLevel(HunterSkill.HAWKEYE) == 2 && restored.getVillageSiegeWins() == 5,
                "HunterSkillState ranks and siege wins must round-trip");

        // Conflict suspension disables active Hunter queries while preserving raw oath.
        restored.suspendForConflict(true);
        check(restored.hasHunterOath() && !restored.isHunter() && restored.getTierLevel() == 0,
                "Suspended hunter must retain raw oath while disabling active tier/status");

        // Legacy v3 save without explicit VillageSiegeWins migrates from Reputation.
        CompoundTag legacyV3 = new CompoundTag();
        legacyV3.putInt("DataVersion", 3);
        legacyV3.putBoolean("Hunter", true);
        legacyV3.putInt("Tier", 2);
        legacyV3.putInt("Reputation", 2);
        HunterData migrated = new HunterData();
        migrated.setSyncedRules(true, true, true, true, true, true, true, true, 3);
        migrated.deserializeNBT(legacyV3);
        check(migrated.getReputationLevel() == 2 && migrated.getVillageSiegeWins() > 0,
                "Legacy v3 Reputation without VillageSiegeWins must migrate to siege wins");
    }

    private static void identityInvariantsAndFromProjection() {
        Identity sanitized = new Identity(false, true, false, false, WerewolfTitle.ALPHA, HunterRank.MOONSLAYER, true);
        check(!sanitized.transformed() && sanitized.wolfRank() == null
                && sanitized.hunterRank() == null && !sanitized.crownedHunter(),
                "Identity compact constructor must enforce blood/hunter invariants");

        WerewolfData wolf = new WerewolfData();
        wolf.setWerewolf(true);
        wolf.setAlphaDefeated(true);
        wolf.setForm(WerewolfForm.WEREWOLF);
        HunterData hunter = new HunterData();
        hunter.setSyncedRules(true, true, true, true, true, true, true, true, 3);

        Identity wolfId = Identity.from(wolf, hunter);
        check(wolfId.wolfBlood() && wolfId.transformed() && !wolfId.hunter()
                && wolfId.wolfRank() == WerewolfTitle.ALPHA, "Identity.from must project active wolf state");

        wolf.suspendForConflict(true);
        Identity suspendedId = Identity.from(wolf, hunter);
        check(suspendedId == Identity.NONE, "Suspended conflict must project to Identity.NONE");
    }

    private static void skillEffectsAndSkillUseMath() {
        check(SkillEffects.sanitizeCode(SkillEffects.Path.WOLF.code()) == SkillEffects.Path.WOLF.code(),
                "Wolf path code must pass sanitization");
        check(SkillEffects.sanitizeCode(SkillEffects.Path.HUNTER.code()) == SkillEffects.Path.HUNTER.code(),
                "Hunter path code must pass sanitization");
        check(SkillEffects.sanitizeCode((byte) 99) == SkillEffects.NONE,
                "Unknown path code must sanitize to NONE");

        check(SkillUse.remainingSeconds(100L, 100L, false) == 0L, "Expired cooldown must be 0s");
        check(SkillUse.remainingSeconds(101L, 100L, false) == 1L, "1 tick remaining must round up to 1s");
        check(SkillUse.remainingSeconds(120L, 100L, false) == 1L, "20 ticks remaining must be 1s");
        check(SkillUse.remainingSeconds(121L, 100L, false) == 2L, "21 ticks remaining must round up to 2s");
        check(SkillUse.remainingSeconds(500L, 100L, true) == 0L, "NoCooldown bypass must return 0s");
        check(PerceptionPacket.DEFAULT_TTL_TICKS >= 12,
                "PerceptionPacket relative TTL must exceed the 5-tick update cadence with jitter headroom");
    }
}

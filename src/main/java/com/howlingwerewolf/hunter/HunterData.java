/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.common.HunterProgression;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Decoupled per-player state for the Silver-Oath Hunter path.
 * Breaking the oath via a Werewolf Potion wipes all progress (tier, cleared trials, skill ranks,
 * siege wins, reputation, and cooldowns) as requested.
 */
public final class HunterData implements ValueIOSerializable {
    private static final MapCodec<CompoundTag> PERSISTENCE_CODEC = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
    public static final int CURRENT_DATA_VERSION = 4;
    public static final int MAX_REPUTATION = HunterProgression.MAX_REPUTATION;
    public static final int HAWKEYE_MAX_CHARGES = 3;

    private boolean hunter;
    private int tier;
    private boolean hunterAlphaDefeated;
    private int clearedTrialsMask;
    private int villageSiegeWins;
    private HunterSkillState skills = new HunterSkillState();
    private final transient HunterRuleView rules = new HunterRuleView();
    private transient boolean suspended;
    private transient long visibleJudgmentEnd;

    public void setVisibleJudgmentEnd(long end) { visibleJudgmentEnd = end; }
    public boolean showJudgment(long now) { return now < visibleJudgmentEnd || isJudgmentActive(now); }
    private long lastManualSiegeDay = -1L;
    private long lastContractUseDay = -1L;
    private boolean noCooldown;

    public void suspendForConflict(boolean value) { suspended = value; }
    public boolean isSuspended() { return suspended; }

    /** Raw saved Hunter oath membership (unaffected by disableHunterPath; used for persistence and oath-clearing). */
    public boolean hasHunterOath() { return hunter; }
    /** True only when the player holds the Silver Oath AND the Hunter path is active in server config. */
    public boolean isHunter() { return hunter && !suspended && hunterPathEnabled(); }
    public int getRawTierLevel() { return hunter ? tier : 0; }
    public int getTierLevel() { return isHunter() ? Math.min(tier, maxHunterTier()) : 0; }
    public HunterRank rank() { return HunterRank.byLevel(getTierLevel()); }
    /** Legacy API. Use rank() for player rules. */
    public HunterTier getTier() { return HunterTier.byLevel(getTierLevel()); }
    public boolean hasRawDefeatedHunterAlpha() { return hunter && tier >= HunterTier.MAX_TIER && hunterAlphaDefeated; }
    public boolean hasDefeatedHunterAlpha() {
        return isHunter() && tier4WeaponsEnabled() && getTierLevel() >= HunterTier.MAX_TIER && hunterAlphaDefeated;
    }
    public String titleTranslationKey() { return rank().titleKey(hasDefeatedHunterAlpha()); }
    public int getClearedTrialsMask() { return clearedTrialsMask; }
    public int getVillageSiegeWins() { return villageSiegeWins; }
    public int getReputationLevel() { return isHunter() ? computeReputationForWins(villageSiegeWins) : 0; }
    public boolean isNoCooldown() { return noCooldown; }

    public long getHawkeyeCooldownEnd() { return skills.hawkeyeCooldownEnd; }
    public long getHawkeyeExpireTime() { return skills.hawkeyeExpireTime; }
    public int getHawkeyeCharges() { return skills.hawkeyeCharges; }
    public long getSnareCooldownEnd() { return skills.snareCooldownEnd; }
    public long getJudgmentCooldownEnd() { return skills.judgmentCooldownEnd; }
    public long getJudgmentExpireTime() { return skills.judgmentExpireTime; }
    public long getLastManualSiegeDay() { return lastManualSiegeDay; }
    public long getLastContractUseDay() { return lastContractUseDay; }
    public void setLastManualSiegeDay(long day) { lastManualSiegeDay = Math.max(-1L, day); }
    public void setLastContractUseDay(long day) { lastContractUseDay = Math.max(-1L, day); }
    public void resetManualSiegeCooldown() { lastManualSiegeDay = -1L; }
    public void resetContractCooldown() { lastContractUseDay = -1L; }

    public long remainingManualSiegeCooldownDays(long currentDay, int cooldownDays) {
        if (noCooldown || cooldownDays <= 0 || lastManualSiegeDay < 0L || currentDay < lastManualSiegeDay) return 0L;
        return Math.max(0L, (lastManualSiegeDay + cooldownDays) - currentDay);
    }

    public long remainingContractCooldownDays(long currentDay, int cooldownDays) {
        if (noCooldown || cooldownDays <= 0 || lastContractUseDay < 0L || currentDay < lastContractUseDay) return 0L;
        return Math.max(0L, (lastContractUseDay + cooldownDays) - currentDay);
    }

    public boolean isHawkeyeActive(long gameTime) {
        return hasSkill(HunterSkill.HAWKEYE) && gameTime < skills.hawkeyeExpireTime && skills.hawkeyeCharges > 0;
    }

    public boolean isJudgmentActive(long gameTime) {
        return hasSkill(HunterSkill.MOON_JUDGMENT) && gameTime < skills.judgmentExpireTime;
    }

    public long cooldownEnd(HunterSkill skill) {
        return switch (skill) {
            case HAWKEYE -> skills.hawkeyeCooldownEnd;
            case SILVER_SNARE -> skills.snareCooldownEnd;
            case MOON_JUDGMENT -> skills.judgmentCooldownEnd;
        };
    }

    public boolean hasSkill(HunterSkill skill) {
        return isHunter() && skillsEnabled() && getTierLevel() >= skill.requiredTier();
    }

    public int getRawSkillLevel(HunterSkill skill) { return skills.rank(skill); }

    public int getSkillLevel(HunterSkill skill) {
        if (!hasSkill(skill)) return 0;
        return getRawSkillLevel(skill);
    }

    public void setSkillLevel(HunterSkill skill, int level) {
        if (!hunter || tier < skill.requiredTier()) return;
        skills.promote(skill, level);
    }

    public boolean canUpgradeSkill(HunterSkill skill) {
        return hasSkill(skill) && getSkillLevel(skill) < HunterSkillRules.MAX_LEVEL;
    }

    public int upgradeSkillLevel(HunterSkill skill) {
        if (!hasSkill(skill)) return 0;
        int next = Math.min(HunterSkillRules.MAX_LEVEL, getSkillLevel(skill) + 1);
        setSkillLevel(skill, next);
        return next;
    }

    public boolean canChallenge(HunterTrialType trial) {
        return isHunter() && trialsEnabled() && trial.targetTier() <= maxHunterTier()
                && getTierLevel() >= trial.requiredTier() && villageSiegeWins >= trial.requiredSiegeWins();
    }

    public boolean hasClearedTrial(HunterTrialType trial) {
        return (clearedTrialsMask & trial.bitMask()) != 0;
    }

    public boolean canUseEquipmentTier(int equipmentTier) {
        return HunterProgression.canEquip(equipmentTier, isHunter(), getTierLevel(), hasDefeatedHunterAlpha());
    }

    public boolean canAscendEquipmentTo(int nextTier) {
        return nextTier >= 1 && nextTier <= HunterTier.MAX_WEAPON_TIER
                && forgingEnabled() && canUseEquipmentTier(nextTier);
    }

    public boolean canAscendEquipmentTo(int nextTier, com.howlingwerewolf.hunter.gear.HunterGearKind kind) {
        if (kind == null || nextTier > kind.maxTier()) return false;
        return canAscendEquipmentTo(nextTier);
    }

    /** Permanent while sworn. The three ranks preserve the former 1/3/5 discount rates. */
    public float villagerDiscountRate() {
        return HunterProgression.villagerDiscountRate(getReputationLevel());
    }

    public float wardenDiscountRate() {
        return HunterProgression.wardenDiscountRate(getReputationLevel());
    }

    public int nextReputationWinsRequired() {
        return HunterProgression.winsRemaining(getReputationLevel(), villageSiegeWins);
    }

    public void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled) {
        rules.setSyncedRules(hunterEnabled, siegeEnabled);
    }

    public void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled, boolean skillsEnabled,
                               boolean forgingEnabled, boolean trialsEnabled, boolean tier4Enabled,
                               boolean tier4VoidEnabled, boolean tier4BlockEnabled,
                               int maxTier) {
        rules.setSyncedRules(hunterEnabled, siegeEnabled, skillsEnabled, forgingEnabled, trialsEnabled,
                tier4Enabled, tier4VoidEnabled, tier4BlockEnabled, maxTier);
    }

    public boolean hunterPathEnabled() { return rules.hunterPathEnabled(); }
    public boolean villageSiegeEnabled() { return rules.villageSiegeEnabled(); }
    public boolean skillsEnabled() { return rules.skillsEnabled(); }
    public boolean forgingEnabled() { return rules.forgingEnabled(); }
    public boolean trialsEnabled() { return rules.trialsEnabled(); }
    public boolean tier4WeaponsEnabled() { return rules.tier4WeaponsEnabled(); }
    public boolean tier4SwordVoidEnabled() { return rules.tier4SwordVoidEnabled(); }
    public boolean tier4SwordBlockEnabled() { return rules.tier4SwordBlockEnabled(); }
    public int maxHunterTier() { return rules.maxHunterTier(); }

    public void clearLockedSkillBuffs() {
        if (!hasSkill(HunterSkill.HAWKEYE)) {
            skills.hawkeyeExpireTime = 0L;
            skills.hawkeyeCharges = 0;
        }
        if (!hasSkill(HunterSkill.MOON_JUDGMENT)) skills.judgmentExpireTime = 0L;
    }

    public void clearActiveSkillBuffs() {
        skills.clearActiveSkillBuffs();
    }

    public void awaken() {
        if (hunter) return;
        resetOath(true);
    }

    /** Shared by potion and administrative removal. */
    void clearAllOnOathBreak() {
        resetOath(false);
    }

    private void resetOath(boolean sworn) {
        hunter = sworn;
        tier = 0;
        hunterAlphaDefeated = false;
        clearedTrialsMask = 0;
        villageSiegeWins = 0;
        skills = new HunterSkillState();
        suspended = false;
        if (!sworn) noCooldown = false;
        lastManualSiegeDay = lastContractUseDay = -1L;
    }

    public void clearTransientBuffsAndCooldowns() {
        skills.clearSkillCooldowns();
        skills.clearActiveSkillBuffs();
        lastManualSiegeDay = -1L;
        lastContractUseDay = -1L;
    }

    public void clearSkillCooldowns() {
        skills.clearSkillCooldowns();
    }

    public void clearCooldowns() {
        clearSkillCooldowns();
        lastManualSiegeDay = -1L;
        lastContractUseDay = -1L;
    }

    public void setNoCooldown(boolean value) {
        noCooldown = value;
        if (value) clearCooldowns();
    }

    public void setTier(int value) {
        if (!hunter || value < tier) return;
        tier = Math.clamp(value, 0, HunterTier.MAX_TIER);
        for (HunterTrialType trial : HunterTrialType.values()) {
            if (trial.targetTier() <= tier) clearedTrialsMask |= trial.bitMask();
        }
        skills.unlockThrough(tier);
    }

    public void setHunterAlphaDefeated(boolean defeated) {
        if (!hunter || !defeated || tier < HunterTier.MAX_TIER) return;
        hunterAlphaDefeated = true;
    }

    public boolean markTrialCleared(HunterTrialType trial) {
        if (!hunter) return false;
        boolean first = !hasClearedTrial(trial);
        clearedTrialsMask |= trial.bitMask();
        if (trial.targetTier() > tier) {
            tier = trial.targetTier();
        }
        skills.unlockThrough(tier);
        return first;
    }

    public int recordVillageSiegeVictory() {
        if (!hunter) return 0;
        villageSiegeWins = Math.min(9999, villageSiegeWins + 1);
        return getReputationLevel();
    }

    public void setVillageSiegeWins(int wins) {
        if (hunter) villageSiegeWins = Math.clamp(wins, villageSiegeWins, 9999);
    }

    public void setReputationLevel(int level) {
        setVillageSiegeWins(HunterProgression.winsForRank(level));
    }

    public static int computeReputationForWins(int wins) {
        return HunterProgression.reputation(wins);
    }

    public void startHawkeye(long now) {
        skills.startHawkeye(now, getSkillLevel(HunterSkill.HAWKEYE), noCooldown);
    }

    public boolean consumeHawkeyeCharge(long now) {
        return hasSkill(HunterSkill.HAWKEYE) && skills.consumeHawkeyeCharge(now);
    }

    public void startSnare(long now) {
        skills.startSnare(now, getSkillLevel(HunterSkill.SILVER_SNARE), noCooldown);
    }

    public void startJudgment(long now) {
        skills.startJudgment(now, getSkillLevel(HunterSkill.MOON_JUDGMENT), noCooldown);
    }

    public void copyFrom(HunterData other) {
        hunter = other.hunter;
        tier = other.tier;
        hunterAlphaDefeated = other.hunterAlphaDefeated;
        clearedTrialsMask = other.clearedTrialsMask;
        villageSiegeWins = other.villageSiegeWins;
        skills.copyFrom(other.skills);
        suspended = other.suspended;
        lastManualSiegeDay = other.lastManualSiegeDay;
        lastContractUseDay = other.lastContractUseDay;
        noCooldown = other.noCooldown;
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", CURRENT_DATA_VERSION);
        tag.putBoolean("Hunter", hunter);
        if (tier != 0) tag.putInt("Tier", tier);
        if (hunterAlphaDefeated) tag.putBoolean("HunterAlphaDefeated", true);
        if (clearedTrialsMask != 0) tag.putInt("ClearedTrials", clearedTrialsMask);
        if (villageSiegeWins != 0) tag.putInt("VillageSiegeWins", villageSiegeWins);
        // Victories are the source of truth, including while the path is disabled.
        if (villageSiegeWins > 0) tag.putInt("Reputation", computeReputationForWins(villageSiegeWins));
        skills.save(tag);
        if (lastManualSiegeDay >= 0L) tag.putLong("LastManualSiegeDay", lastManualSiegeDay);
        if (lastContractUseDay >= 0L) tag.putLong("LastContractUseDay", lastContractUseDay);
        if (noCooldown) tag.putBoolean("NoCooldown", true);
        return tag;
    }

    @Override
    public void serialize(ValueOutput output) {
        output.store(PERSISTENCE_CODEC, serializeNBT());
    }

    public void deserializeNBT(CompoundTag tag) {
        hunter = tag.getBooleanOr("Hunter", false);
        tier = hunter ? Math.clamp(tag.getIntOr("Tier", 0), 0, HunterTier.MAX_TIER) : 0;
        hunterAlphaDefeated = hunter && tier >= HunterTier.MAX_TIER && tag.getBooleanOr("HunterAlphaDefeated", false);
        clearedTrialsMask = hunter ? (tag.getIntOr("ClearedTrials", 0) & 0x7) : 0;
        villageSiegeWins = hunter ? Math.clamp(tag.getIntOr("VillageSiegeWins", 0), 0, 9999) : 0;
        // v2 had no individual ranks. v3 and v4 use the same keys.
        // Before v4 rank could be saved independently. An explicit win count is authoritative.
        if (hunter && tag.getIntOr("DataVersion", 0) < 4 && !tag.contains("VillageSiegeWins") && tag.contains("Reputation")) {
            villageSiegeWins = HunterProgression.winsForRank(tag.getIntOr("Reputation", 0));
        }
        skills.load(tag, hunter, tier);
        suspended = tag.getBooleanOr("NetworkConflict", false);
        lastManualSiegeDay = hunter && tag.contains("LastManualSiegeDay")
                ? Math.max(-1L, tag.getLongOr("LastManualSiegeDay", 0L)) : -1L;
        lastContractUseDay = hunter && tag.contains("LastContractUseDay")
                ? Math.max(-1L, tag.getLongOr("LastContractUseDay", 0L)) : -1L;
        noCooldown = hunter && tag.getBooleanOr("NoCooldown", false);
    }

    @Override
    public void deserialize(ValueInput input) {
        deserializeNBT(input.read(PERSISTENCE_CODEC).orElseGet(CompoundTag::new));
    }
}

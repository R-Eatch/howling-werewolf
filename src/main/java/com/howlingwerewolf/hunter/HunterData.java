/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Decoupled per-player state for the Silver-Oath Hunter path.
 * Breaking the oath via a Werewolf Potion wipes all progress (tier, cleared trials, skill ranks,
 * siege wins, reputation, and cooldowns) as requested.
 */
public final class HunterData implements INBTSerializable<CompoundTag> {
    public static final int CURRENT_DATA_VERSION = 3;
    public static final int MAX_REPUTATION = 5;
    public static final int MAX_DISCOUNT_CHARGES = 3;
    public static final int HAWKEYE_MAX_CHARGES = 3;
    private static final int[] REPUTATION_THRESHOLDS = {0, 1, 2, 4, 7, 10};

    private boolean hunter;
    private int tier;
    private boolean hunterAlphaDefeated;
    private int clearedTrialsMask;
    private int villageSiegeWins;
    private int reputationLevel;
    private int discountCharges;
    private int hawkeyeLevel;
    private int snareLevel;
    private int judgmentLevel;
    private long hawkeyeCooldownEnd;
    private long hawkeyeExpireTime;
    private int hawkeyeCharges;
    private long snareCooldownEnd;
    private long judgmentCooldownEnd;
    private long judgmentExpireTime;
    private long lastManualSiegeDay = -1L;
    private long lastContractUseDay = -1L;
    private boolean noCooldown;

    // Client-side only mirror of server config rules.
    private Boolean syncedHunterEnabled;
    private Boolean syncedSiegeEnabled;
    private Boolean syncedSkillsEnabled;
    private Boolean syncedForgingEnabled;
    private Boolean syncedTrialsEnabled;
    private Boolean syncedTier4Enabled;
    private Boolean syncedTier4VoidEnabled;
    private Boolean syncedTier4BlockEnabled;
    private Integer syncedMaxTier;
    private Integer syncedMaxDiscountCharges;

    /** Raw saved Hunter oath membership (unaffected by disableHunterPath; used for persistence and oath-clearing). */
    public boolean hasHunterOath() { return hunter; }
    /** True only when the player holds the Silver Oath AND the Hunter path is active in server config. */
    public boolean isHunter() { return hunter && hunterPathEnabled(); }
    public int getRawTierLevel() { return hunter ? tier : 0; }
    public int getTierLevel() { return isHunter() ? Math.min(tier, maxHunterTier()) : 0; }
    public HunterTier getTier() { return HunterTier.byLevel(getTierLevel()); }
    public boolean hasRawDefeatedHunterAlpha() { return hunter && tier >= HunterTier.MAX_TIER && hunterAlphaDefeated; }
    public boolean hasDefeatedHunterAlpha() {
        return isHunter() && tier4WeaponsEnabled() && getTierLevel() >= HunterTier.MAX_TIER && hunterAlphaDefeated;
    }
    public String titleTranslationKey() { return HunterTier.playerTitleKey(getTierLevel(), hasDefeatedHunterAlpha()); }
    public int getClearedTrialsMask() { return clearedTrialsMask; }
    public int getVillageSiegeWins() { return villageSiegeWins; }
    public int getReputationLevel() { return isHunter() ? reputationLevel : 0; }
    public int getDiscountCharges() {
        int cap = maxDiscountCharges();
        return isHunter() && reputationLevel > 0 && cap > 0 ? Math.min(discountCharges, cap) : 0;
    }
    public boolean hasDiscountCharges() { return getDiscountCharges() > 0; }
    public boolean isNoCooldown() { return noCooldown; }

    public long getHawkeyeCooldownEnd() { return hawkeyeCooldownEnd; }
    public long getHawkeyeExpireTime() { return hawkeyeExpireTime; }
    public int getHawkeyeCharges() { return hawkeyeCharges; }
    public long getSnareCooldownEnd() { return snareCooldownEnd; }
    public long getJudgmentCooldownEnd() { return judgmentCooldownEnd; }
    public long getJudgmentExpireTime() { return judgmentExpireTime; }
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
        return isHunter() && skillsEnabled() && gameTime < hawkeyeExpireTime && hawkeyeCharges > 0;
    }

    public boolean isJudgmentActive(long gameTime) {
        return isHunter() && skillsEnabled() && gameTime < judgmentExpireTime;
    }

    public long cooldownEnd(HunterSkill skill) {
        return switch (skill) {
            case HAWKEYE -> hawkeyeCooldownEnd;
            case SILVER_SNARE -> snareCooldownEnd;
            case MOON_JUDGMENT -> judgmentCooldownEnd;
        };
    }

    public boolean hasSkill(HunterSkill skill) {
        return isHunter() && skillsEnabled() && getTierLevel() >= skill.requiredTier();
    }

    public int getRawSkillLevel(HunterSkill skill) {
        if (!hunter || tier < skill.requiredTier()) return 0;
        int raw = switch (skill) {
            case HAWKEYE -> hawkeyeLevel;
            case SILVER_SNARE -> snareLevel;
            case MOON_JUDGMENT -> judgmentLevel;
        };
        return Math.clamp(raw <= 0 ? HunterSkillRules.MIN_LEVEL : raw,
                HunterSkillRules.MIN_LEVEL, HunterSkillRules.MAX_LEVEL);
    }

    public int getSkillLevel(HunterSkill skill) {
        if (!hasSkill(skill)) return 0;
        return getRawSkillLevel(skill);
    }

    public void setSkillLevel(HunterSkill skill, int level) {
        if (!hunter || tier < skill.requiredTier()) return;
        int clamped = Math.clamp(level, HunterSkillRules.MIN_LEVEL, HunterSkillRules.MAX_LEVEL);
        switch (skill) {
            case HAWKEYE -> hawkeyeLevel = clamped;
            case SILVER_SNARE -> snareLevel = clamped;
            case MOON_JUDGMENT -> judgmentLevel = clamped;
        }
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

    private void syncSkillLevelsToTier() {
        hawkeyeLevel = hunter && tier >= HunterSkill.HAWKEYE.requiredTier()
                ? Math.clamp(hawkeyeLevel <= 0 ? 1 : hawkeyeLevel, 1, HunterSkillRules.MAX_LEVEL) : 0;
        snareLevel = hunter && tier >= HunterSkill.SILVER_SNARE.requiredTier()
                ? Math.clamp(snareLevel <= 0 ? 1 : snareLevel, 1, HunterSkillRules.MAX_LEVEL) : 0;
        judgmentLevel = hunter && tier >= HunterSkill.MOON_JUDGMENT.requiredTier()
                ? Math.clamp(judgmentLevel <= 0 ? 1 : judgmentLevel, 1, HunterSkillRules.MAX_LEVEL) : 0;
    }

    public boolean hasClearedTrial(HunterTrialType trial) {
        return (clearedTrialsMask & trial.bitMask()) != 0;
    }

    public boolean canUseEquipmentTier(int equipmentTier) {
        if (equipmentTier <= 0) return true;
        if (!isHunter()) return false;
        if (equipmentTier >= HunterTier.MAX_WEAPON_TIER) {
            return tier4WeaponsEnabled() && getTierLevel() >= HunterTier.MAX_TIER && hunterAlphaDefeated;
        }
        return getTierLevel() >= equipmentTier;
    }

    public boolean canAscendEquipmentTo(int nextTier) {
        if (!isHunter() || !forgingEnabled() || nextTier < 1 || nextTier > HunterTier.MAX_WEAPON_TIER) return false;
        if (nextTier >= HunterTier.MAX_WEAPON_TIER) {
            return tier4WeaponsEnabled() && getTierLevel() >= HunterTier.MAX_TIER && hunterAlphaDefeated;
        }
        return getTierLevel() >= nextTier;
    }

    public boolean canAscendEquipmentTo(int nextTier, com.howlingwerewolf.hunter.gear.HunterGearKind kind) {
        if (kind == null || nextTier > kind.maxTier()) return false;
        return canAscendEquipmentTo(nextTier);
    }

    /** Base Villager discount fraction unlocked by reputation rank: 6% per rank, up to 30%. */
    public float baseVillagerDiscountRate() {
        return isHunter() ? Math.min(0.30F, reputationLevel * 0.06F) : 0.0F;
    }

    /** Base Silver-Oath Moonwarden discount fraction unlocked by reputation rank: 8% per rank, up to 40%. */
    public float baseWardenDiscountRate() {
        return isHunter() ? Math.min(0.40F, reputationLevel * 0.08F) : 0.0F;
    }

    /** Active Villager discount fraction (0 when siege discount charges are depleted). */
    public float villagerDiscountRate() {
        return hasDiscountCharges() ? baseVillagerDiscountRate() : 0.0F;
    }

    /** Active Silver-Oath Moonwarden discount fraction (0 when siege discount charges are depleted). */
    public float wardenDiscountRate() {
        return hasDiscountCharges() ? baseWardenDiscountRate() : 0.0F;
    }

    public boolean consumeDiscountCharge() {
        if (!hasDiscountCharges()) return false;
        discountCharges = Math.max(0, Math.min(discountCharges, maxDiscountCharges()) - 1);
        return true;
    }

    public void refillDiscountCharges() {
        int cap = maxDiscountCharges();
        if (hunter && reputationLevel > 0) {
            discountCharges = cap;
        }
    }

    public void setDiscountCharges(int charges) {
        int cap = maxDiscountCharges();
        discountCharges = hunter && reputationLevel > 0 && cap > 0 ? Math.clamp(charges, 0, cap) : 0;
    }

    public int nextReputationWinsRequired() {
        if (reputationLevel >= MAX_REPUTATION) return 0;
        return Math.max(0, REPUTATION_THRESHOLDS[reputationLevel + 1] - villageSiegeWins);
    }

    public void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled) {
        this.syncedHunterEnabled = hunterEnabled;
        this.syncedSiegeEnabled = siegeEnabled;
    }

    public void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled, boolean skillsEnabled,
                               boolean forgingEnabled, boolean trialsEnabled, boolean tier4Enabled,
                               boolean tier4VoidEnabled, boolean tier4BlockEnabled,
                               int maxTier, int maxDiscountCharges) {
        this.syncedHunterEnabled = hunterEnabled;
        this.syncedSiegeEnabled = siegeEnabled;
        this.syncedSkillsEnabled = skillsEnabled;
        this.syncedForgingEnabled = forgingEnabled;
        this.syncedTrialsEnabled = trialsEnabled;
        this.syncedTier4Enabled = tier4Enabled;
        this.syncedTier4VoidEnabled = tier4VoidEnabled;
        this.syncedTier4BlockEnabled = tier4BlockEnabled;
        this.syncedMaxTier = Math.clamp(maxTier, 0, HunterTier.MAX_TIER);
        this.syncedMaxDiscountCharges = Math.clamp(maxDiscountCharges, 0, 10);
    }

    public boolean hunterPathEnabled() {
        return syncedHunterEnabled != null
                ? syncedHunterEnabled
                : com.howlingwerewolf.HWConfig.isHunterPathEnabled();
    }

    public boolean villageSiegeEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedSiegeEnabled != null
                ? syncedSiegeEnabled
                : com.howlingwerewolf.HWConfig.isVillageWolfSiegeEnabled();
    }

    public boolean skillsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedSkillsEnabled != null
                ? syncedSkillsEnabled
                : com.howlingwerewolf.HWConfig.isHunterSkillsEnabled();
    }

    public boolean forgingEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedForgingEnabled != null
                ? syncedForgingEnabled
                : com.howlingwerewolf.HWConfig.isHunterGearForgingEnabled();
    }

    public boolean trialsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedTrialsEnabled != null
                ? syncedTrialsEnabled
                : com.howlingwerewolf.HWConfig.isHunterTrialsEnabled();
    }

    public boolean tier4WeaponsEnabled() {
        if (!hunterPathEnabled()) return false;
        return syncedTier4Enabled != null
                ? syncedTier4Enabled
                : com.howlingwerewolf.HWConfig.isTier4WeaponsEnabled();
    }

    public boolean tier4SwordVoidEnabled() {
        if (!tier4WeaponsEnabled()) return false;
        return syncedTier4VoidEnabled != null
                ? syncedTier4VoidEnabled
                : com.howlingwerewolf.HWConfig.isTier4SwordVoidDamageEnabled();
    }

    public boolean tier4SwordBlockEnabled() {
        if (!tier4WeaponsEnabled()) return false;
        return syncedTier4BlockEnabled != null
                ? syncedTier4BlockEnabled
                : com.howlingwerewolf.HWConfig.isTier4SwordBlockEnabled();
    }

    public int maxHunterTier() {
        return syncedMaxTier != null
                ? syncedMaxTier
                : com.howlingwerewolf.HWConfig.maxHunterTier();
    }

    public int maxDiscountCharges() {
        return syncedMaxDiscountCharges != null
                ? syncedMaxDiscountCharges
                : com.howlingwerewolf.HWConfig.villageSiegeMaxDiscountCharges();
    }

    public void clearActiveSkillBuffs() {
        hawkeyeExpireTime = 0L;
        hawkeyeCharges = 0;
        judgmentExpireTime = 0L;
    }

    public void awaken() {
        hunter = true;
        tier = 0;
        hunterAlphaDefeated = false;
        clearedTrialsMask = 0;
        villageSiegeWins = 0;
        reputationLevel = 0;
        discountCharges = 0;
        hawkeyeLevel = 0;
        snareLevel = 0;
        judgmentLevel = 0;
        clearTransientBuffsAndCooldowns();
    }

    /** Completely clears Hunter membership and progression (used on oath breaking or admin leave). */
    public void clearAllOnOathBreak() {
        hunter = false;
        tier = 0;
        hunterAlphaDefeated = false;
        clearedTrialsMask = 0;
        villageSiegeWins = 0;
        reputationLevel = 0;
        discountCharges = 0;
        hawkeyeLevel = 0;
        snareLevel = 0;
        judgmentLevel = 0;
        noCooldown = false;
        clearTransientBuffsAndCooldowns();
    }

    public void clearTransientBuffsAndCooldowns() {
        hawkeyeCooldownEnd = 0L;
        hawkeyeExpireTime = 0L;
        hawkeyeCharges = 0;
        snareCooldownEnd = 0L;
        judgmentCooldownEnd = 0L;
        judgmentExpireTime = 0L;
        lastManualSiegeDay = -1L;
        lastContractUseDay = -1L;
    }

    public void clearSkillCooldowns() {
        hawkeyeCooldownEnd = 0L;
        snareCooldownEnd = 0L;
        judgmentCooldownEnd = 0L;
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
        if (!hunter) return;
        tier = Math.clamp(value, 0, HunterTier.MAX_TIER);
        if (tier < HunterTier.MAX_TIER) hunterAlphaDefeated = false;
        clearedTrialsMask = 0;
        for (HunterTrialType trial : HunterTrialType.values()) {
            if (trial.targetTier() <= tier) clearedTrialsMask |= trial.bitMask();
        }
        syncSkillLevelsToTier();
    }

    public void setHunterAlphaDefeated(boolean defeated) {
        if (!hunter) return;
        hunterAlphaDefeated = defeated;
        if (defeated && tier < HunterTier.MAX_TIER) {
            setTier(HunterTier.MAX_TIER);
        }
    }

    public boolean markTrialCleared(HunterTrialType trial) {
        if (!hunter) return false;
        boolean first = !hasClearedTrial(trial);
        clearedTrialsMask |= trial.bitMask();
        if (trial.targetTier() > tier) {
            tier = trial.targetTier();
        }
        syncSkillLevelsToTier();
        return first;
    }

    public int recordVillageSiegeVictory() {
        if (!hunter) return 0;
        villageSiegeWins = Math.min(9999, villageSiegeWins + 1);
        int computed = computeReputationForWins(villageSiegeWins);
        if (computed > reputationLevel) reputationLevel = computed;
        discountCharges = maxDiscountCharges();
        return reputationLevel;
    }

    public void setVillageSiegeWins(int wins) {
        if (!hunter) return;
        villageSiegeWins = Math.clamp(wins, 0, 9999);
        reputationLevel = Math.max(reputationLevel, computeReputationForWins(villageSiegeWins));
        int cap = maxDiscountCharges();
        if (reputationLevel > 0 && discountCharges <= 0 && cap > 0) {
            discountCharges = cap;
        }
    }

    public void setReputationLevel(int level) {
        if (!hunter) return;
        reputationLevel = Math.clamp(level, 0, MAX_REPUTATION);
        if (villageSiegeWins < REPUTATION_THRESHOLDS[reputationLevel]) {
            villageSiegeWins = REPUTATION_THRESHOLDS[reputationLevel];
        }
        discountCharges = reputationLevel > 0 ? maxDiscountCharges() : 0;
    }

    public static int computeReputationForWins(int wins) {
        int rank = 0;
        for (int i = 1; i <= MAX_REPUTATION; i++) {
            if (wins >= REPUTATION_THRESHOLDS[i]) rank = i;
        }
        return rank;
    }

    private long scaledCooldownTicks(int baseTicks) {
        if (noCooldown || baseTicks <= 0) return 0L;
        double mult = com.howlingwerewolf.HWConfig.hunterSkillCooldownMultiplier();
        if (mult <= 0.0D) return 0L;
        return Math.max(1L, Math.round(baseTicks * mult));
    }

    public void startHawkeye(long now) {
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(getSkillLevel(HunterSkill.HAWKEYE));
        hawkeyeExpireTime = now + stats.durationTicks();
        hawkeyeCharges = stats.charges();
        long cd = scaledCooldownTicks(stats.cooldownTicks());
        hawkeyeCooldownEnd = cd <= 0L ? 0L : now + cd;
    }

    public boolean consumeHawkeyeCharge(long now) {
        if (!isHawkeyeActive(now)) return false;
        hawkeyeCharges = Math.max(0, hawkeyeCharges - 1);
        if (hawkeyeCharges == 0) hawkeyeExpireTime = 0L;
        return true;
    }

    public void startSnare(long now) {
        HunterSkillRules.SnareStats stats = HunterSkillRules.snare(getSkillLevel(HunterSkill.SILVER_SNARE));
        long cd = scaledCooldownTicks(stats.cooldownTicks());
        snareCooldownEnd = cd <= 0L ? 0L : now + cd;
    }

    public void startJudgment(long now) {
        HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(getSkillLevel(HunterSkill.MOON_JUDGMENT));
        judgmentExpireTime = now + stats.durationTicks();
        long cd = scaledCooldownTicks(stats.cooldownTicks());
        judgmentCooldownEnd = cd <= 0L ? 0L : now + cd;
    }

    public void copyFrom(HunterData other) {
        hunter = other.hunter;
        tier = other.tier;
        hunterAlphaDefeated = other.hunterAlphaDefeated;
        clearedTrialsMask = other.clearedTrialsMask;
        villageSiegeWins = other.villageSiegeWins;
        reputationLevel = other.reputationLevel;
        discountCharges = other.discountCharges;
        hawkeyeLevel = other.hawkeyeLevel;
        snareLevel = other.snareLevel;
        judgmentLevel = other.judgmentLevel;
        hawkeyeCooldownEnd = other.hawkeyeCooldownEnd;
        hawkeyeExpireTime = other.hawkeyeExpireTime;
        hawkeyeCharges = other.hawkeyeCharges;
        snareCooldownEnd = other.snareCooldownEnd;
        judgmentCooldownEnd = other.judgmentCooldownEnd;
        judgmentExpireTime = other.judgmentExpireTime;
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
        if (reputationLevel != 0) {
            tag.putInt("Reputation", reputationLevel);
            tag.putInt("DiscountCharges", discountCharges);
        }
        if (hawkeyeLevel != 0) tag.putInt("HawkeyeLevel", hawkeyeLevel);
        if (snareLevel != 0) tag.putInt("SnareLevel", snareLevel);
        if (judgmentLevel != 0) tag.putInt("JudgmentLevel", judgmentLevel);
        if (hawkeyeCooldownEnd != 0L) tag.putLong("HawkeyeCooldownEnd", hawkeyeCooldownEnd);
        if (hawkeyeExpireTime != 0L) tag.putLong("HawkeyeExpireTime", hawkeyeExpireTime);
        if (hawkeyeCharges != 0) tag.putInt("HawkeyeCharges", hawkeyeCharges);
        if (snareCooldownEnd != 0L) tag.putLong("SnareCooldownEnd", snareCooldownEnd);
        if (judgmentCooldownEnd != 0L) tag.putLong("JudgmentCooldownEnd", judgmentCooldownEnd);
        if (judgmentExpireTime != 0L) tag.putLong("JudgmentExpireTime", judgmentExpireTime);
        if (lastManualSiegeDay >= 0L) tag.putLong("LastManualSiegeDay", lastManualSiegeDay);
        if (lastContractUseDay >= 0L) tag.putLong("LastContractUseDay", lastContractUseDay);
        if (noCooldown) tag.putBoolean("NoCooldown", true);
        return tag;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return serializeNBT();
    }

    public void deserializeNBT(CompoundTag tag) {
        hunter = tag.getBoolean("Hunter");
        tier = hunter ? Math.clamp(tag.getInt("Tier"), 0, HunterTier.MAX_TIER) : 0;
        hunterAlphaDefeated = hunter && tier >= HunterTier.MAX_TIER && tag.getBoolean("HunterAlphaDefeated");
        clearedTrialsMask = hunter ? (tag.getInt("ClearedTrials") & 0x7) : 0;
        villageSiegeWins = hunter ? Math.clamp(tag.getInt("VillageSiegeWins"), 0, 9999) : 0;
        reputationLevel = hunter ? Math.clamp(tag.getInt("Reputation"), 0, MAX_REPUTATION) : 0;
        if (hunter && reputationLevel > 0) {
            int maxCap = Math.max(MAX_DISCOUNT_CHARGES, maxDiscountCharges());
            discountCharges = tag.contains("DiscountCharges")
                    ? Math.clamp(tag.getInt("DiscountCharges"), 0, Math.max(10, maxCap))
                    : maxDiscountCharges();
        } else {
            discountCharges = 0;
        }
        hawkeyeLevel = tag.contains("HawkeyeLevel") ? tag.getInt("HawkeyeLevel")
                : (hunter && tier >= HunterSkill.HAWKEYE.requiredTier() ? 1 : 0);
        snareLevel = tag.contains("SnareLevel") ? tag.getInt("SnareLevel")
                : (hunter && tier >= HunterSkill.SILVER_SNARE.requiredTier() ? 1 : 0);
        judgmentLevel = tag.contains("JudgmentLevel") ? tag.getInt("JudgmentLevel")
                : (hunter && tier >= HunterSkill.MOON_JUDGMENT.requiredTier() ? 1 : 0);
        syncSkillLevelsToTier();
        hawkeyeCooldownEnd = hunter ? Math.max(0L, tag.getLong("HawkeyeCooldownEnd")) : 0L;
        hawkeyeExpireTime = hunter ? Math.max(0L, tag.getLong("HawkeyeExpireTime")) : 0L;
        hawkeyeCharges = hunter ? Math.clamp(tag.getInt("HawkeyeCharges"), 0, HAWKEYE_MAX_CHARGES) : 0;
        snareCooldownEnd = hunter ? Math.max(0L, tag.getLong("SnareCooldownEnd")) : 0L;
        judgmentCooldownEnd = hunter ? Math.max(0L, tag.getLong("JudgmentCooldownEnd")) : 0L;
        judgmentExpireTime = hunter ? Math.max(0L, tag.getLong("JudgmentExpireTime")) : 0L;
        lastManualSiegeDay = hunter && tag.contains("LastManualSiegeDay")
                ? Math.max(-1L, tag.getLong("LastManualSiegeDay")) : -1L;
        lastContractUseDay = hunter && tag.contains("LastContractUseDay")
                ? Math.max(-1L, tag.getLong("LastContractUseDay")) : -1L;
        noCooldown = hunter && tag.getBoolean("NoCooldown");
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        deserializeNBT(tag);
    }
}

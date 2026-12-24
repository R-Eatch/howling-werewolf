/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Decoupled per-player state for the Silver-Oath Hunter path.
 * Breaking the oath via a Werewolf Potion wipes all progress (tier, cleared trials, siege wins,
 * reputation, and cooldowns) as requested.
 */
public final class HunterData implements INBTSerializable<CompoundTag> {
    public static final int CURRENT_DATA_VERSION = 2;
    public static final int MAX_REPUTATION = 5;
    public static final int MAX_DISCOUNT_CHARGES = 3;
    public static final int HAWKEYE_MAX_CHARGES = 4;
    private static final int[] REPUTATION_THRESHOLDS = {0, 1, 2, 4, 7, 10};

    private boolean hunter;
    private int tier;
    private boolean hunterAlphaDefeated;
    private int clearedTrialsMask;
    private int villageSiegeWins;
    private int reputationLevel;
    private int discountCharges;
    private long hawkeyeCooldownEnd;
    private long hawkeyeExpireTime;
    private int hawkeyeCharges;
    private long snareCooldownEnd;
    private long judgmentCooldownEnd;
    private long judgmentExpireTime;
    private long lastManualSiegeDay = -1L;
    private long lastContractUseDay = -1L;
    private boolean noCooldown;
    private int pendingBadgeRefund;

    // Client-side only mirror of server config rules.
    private Boolean syncedHunterEnabled;
    private Boolean syncedSiegeEnabled;

    public boolean isHunter() { return hunter; }
    public int getTierLevel() { return hunter ? tier : 0; }
    public HunterTier getTier() { return HunterTier.byLevel(getTierLevel()); }
    public boolean hasDefeatedHunterAlpha() { return hunter && tier >= HunterTier.MAX_TIER && hunterAlphaDefeated; }
    public String titleTranslationKey() { return HunterTier.playerTitleKey(getTierLevel(), hasDefeatedHunterAlpha()); }
    public int getClearedTrialsMask() { return clearedTrialsMask; }
    public int getVillageSiegeWins() { return villageSiegeWins; }
    public int getReputationLevel() { return hunter ? reputationLevel : 0; }
    public int getDiscountCharges() { return hunter && reputationLevel > 0 ? discountCharges : 0; }
    public boolean hasDiscountCharges() { return hunter && reputationLevel > 0 && discountCharges > 0; }
    public boolean isNoCooldown() { return noCooldown; }
    public int getPendingBadgeRefund() { return pendingBadgeRefund; }
    public void addPendingBadgeRefund(int count) { pendingBadgeRefund = Math.clamp(pendingBadgeRefund + count, 0, 16); }
    public int takePendingBadgeRefund() { int count = pendingBadgeRefund; pendingBadgeRefund = 0; return count; }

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
        return hunter && gameTime < hawkeyeExpireTime && hawkeyeCharges > 0;
    }

    public boolean isJudgmentActive(long gameTime) {
        return hunter && gameTime < judgmentExpireTime;
    }

    public long cooldownEnd(HunterSkill skill) {
        return switch (skill) {
            case HAWKEYE -> hawkeyeCooldownEnd;
            case SILVER_SNARE -> snareCooldownEnd;
            case MOON_JUDGMENT -> judgmentCooldownEnd;
        };
    }

    public boolean hasSkill(HunterSkill skill) {
        return hunter && tier >= skill.requiredTier();
    }

    public boolean hasClearedTrial(HunterTrialType trial) {
        return (clearedTrialsMask & trial.bitMask()) != 0;
    }

    public boolean canUseEquipmentTier(int equipmentTier) {
        if (equipmentTier <= 0) return true;
        if (!hunter) return false;
        if (equipmentTier >= HunterTier.MAX_WEAPON_TIER) {
            return tier >= HunterTier.MAX_TIER && hunterAlphaDefeated;
        }
        return tier >= equipmentTier;
    }

    public boolean canAscendEquipmentTo(int nextTier) {
        if (!hunter || nextTier < 1 || nextTier > HunterTier.MAX_WEAPON_TIER) return false;
        if (nextTier >= HunterTier.MAX_WEAPON_TIER) {
            return tier >= HunterTier.MAX_TIER && hunterAlphaDefeated;
        }
        return tier >= nextTier;
    }

    public boolean canAscendEquipmentTo(int nextTier, com.howlingwerewolf.hunter.gear.HunterGearKind kind) {
        if (kind == null || nextTier > kind.maxTier()) return false;
        return canAscendEquipmentTo(nextTier);
    }

    /** Base Villager discount fraction unlocked by reputation rank: 6% per rank, up to 30%. */
    public float baseVillagerDiscountRate() {
        return hunter ? Math.min(0.30F, reputationLevel * 0.06F) : 0.0F;
    }

    /** Base Silver-Oath Moonwarden discount fraction unlocked by reputation rank: 8% per rank, up to 40%. */
    public float baseWardenDiscountRate() {
        return hunter ? Math.min(0.40F, reputationLevel * 0.08F) : 0.0F;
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
        discountCharges = Math.max(0, discountCharges - 1);
        return true;
    }

    public void refillDiscountCharges() {
        if (hunter && reputationLevel > 0) {
            discountCharges = MAX_DISCOUNT_CHARGES;
        }
    }

    public void setDiscountCharges(int charges) {
        discountCharges = hunter && reputationLevel > 0 ? Math.clamp(charges, 0, MAX_DISCOUNT_CHARGES) : 0;
    }

    public int nextReputationWinsRequired() {
        if (reputationLevel >= MAX_REPUTATION) return 0;
        return Math.max(0, REPUTATION_THRESHOLDS[reputationLevel + 1] - villageSiegeWins);
    }

    public void setSyncedRules(boolean hunterEnabled, boolean siegeEnabled) {
        this.syncedHunterEnabled = hunterEnabled;
        this.syncedSiegeEnabled = siegeEnabled;
    }

    public boolean hunterPathEnabled() {
        return syncedHunterEnabled != null
                ? syncedHunterEnabled
                : com.howlingwerewolf.HWConfig.SPEC.isLoaded() && com.howlingwerewolf.HWConfig.ENABLE_HUNTER_PATH.get();
    }

    public boolean villageSiegeEnabled() {
        return syncedSiegeEnabled != null
                ? syncedSiegeEnabled
                : com.howlingwerewolf.HWConfig.SPEC.isLoaded() && com.howlingwerewolf.HWConfig.ENABLE_VILLAGE_WOLF_SIEGE.get();
    }

    public void awaken() {
        hunter = true;
        tier = 0;
        hunterAlphaDefeated = false;
        clearedTrialsMask = 0;
        villageSiegeWins = 0;
        reputationLevel = 0;
        discountCharges = 0;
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
        for (HunterTrialType trial : HunterTrialType.values()) {
            if (trial.targetTier() <= tier) clearedTrialsMask |= trial.bitMask();
        }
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
        return first;
    }

    public int recordVillageSiegeVictory() {
        if (!hunter) return 0;
        villageSiegeWins = Math.min(9999, villageSiegeWins + 1);
        int computed = computeReputationForWins(villageSiegeWins);
        if (computed > reputationLevel) reputationLevel = computed;
        discountCharges = MAX_DISCOUNT_CHARGES;
        return reputationLevel;
    }

    public void setVillageSiegeWins(int wins) {
        if (!hunter) return;
        villageSiegeWins = Math.clamp(wins, 0, 9999);
        reputationLevel = Math.max(reputationLevel, computeReputationForWins(villageSiegeWins));
        if (reputationLevel > 0 && discountCharges <= 0) {
            discountCharges = MAX_DISCOUNT_CHARGES;
        }
    }

    public void setReputationLevel(int level) {
        if (!hunter) return;
        reputationLevel = Math.clamp(level, 0, MAX_REPUTATION);
        if (villageSiegeWins < REPUTATION_THRESHOLDS[reputationLevel]) {
            villageSiegeWins = REPUTATION_THRESHOLDS[reputationLevel];
        }
        discountCharges = reputationLevel > 0 ? MAX_DISCOUNT_CHARGES : 0;
    }

    public static int computeReputationForWins(int wins) {
        int rank = 0;
        for (int i = 1; i <= MAX_REPUTATION; i++) {
            if (wins >= REPUTATION_THRESHOLDS[i]) rank = i;
        }
        return rank;
    }

    public void startHawkeye(long now) {
        hawkeyeExpireTime = now + HunterSkill.HAWKEYE.durationTicks();
        hawkeyeCharges = HAWKEYE_MAX_CHARGES;
        hawkeyeCooldownEnd = noCooldown ? 0L : now + HunterSkill.HAWKEYE.cooldownTicks();
    }

    public boolean consumeHawkeyeCharge(long now) {
        if (!isHawkeyeActive(now)) return false;
        hawkeyeCharges = Math.max(0, hawkeyeCharges - 1);
        if (hawkeyeCharges == 0) hawkeyeExpireTime = 0L;
        return true;
    }

    public void startSnare(long now) {
        snareCooldownEnd = noCooldown ? 0L : now + HunterSkill.SILVER_SNARE.cooldownTicks();
    }

    public void startJudgment(long now) {
        judgmentExpireTime = now + HunterSkill.MOON_JUDGMENT.durationTicks();
        judgmentCooldownEnd = noCooldown ? 0L : now + HunterSkill.MOON_JUDGMENT.cooldownTicks();
    }

    public void copyFrom(HunterData other) {
        hunter = other.hunter;
        tier = other.tier;
        hunterAlphaDefeated = other.hunterAlphaDefeated;
        clearedTrialsMask = other.clearedTrialsMask;
        villageSiegeWins = other.villageSiegeWins;
        reputationLevel = other.reputationLevel;
        discountCharges = other.discountCharges;
        hawkeyeCooldownEnd = other.hawkeyeCooldownEnd;
        hawkeyeExpireTime = other.hawkeyeExpireTime;
        hawkeyeCharges = other.hawkeyeCharges;
        snareCooldownEnd = other.snareCooldownEnd;
        judgmentCooldownEnd = other.judgmentCooldownEnd;
        judgmentExpireTime = other.judgmentExpireTime;
        lastManualSiegeDay = other.lastManualSiegeDay;
        lastContractUseDay = other.lastContractUseDay;
        noCooldown = other.noCooldown;
        pendingBadgeRefund = other.pendingBadgeRefund;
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
        if (hawkeyeCooldownEnd != 0L) tag.putLong("HawkeyeCooldownEnd", hawkeyeCooldownEnd);
        if (hawkeyeExpireTime != 0L) tag.putLong("HawkeyeExpireTime", hawkeyeExpireTime);
        if (hawkeyeCharges != 0) tag.putInt("HawkeyeCharges", hawkeyeCharges);
        if (snareCooldownEnd != 0L) tag.putLong("SnareCooldownEnd", snareCooldownEnd);
        if (judgmentCooldownEnd != 0L) tag.putLong("JudgmentCooldownEnd", judgmentCooldownEnd);
        if (judgmentExpireTime != 0L) tag.putLong("JudgmentExpireTime", judgmentExpireTime);
        if (lastManualSiegeDay >= 0L) tag.putLong("LastManualSiegeDay", lastManualSiegeDay);
        if (lastContractUseDay >= 0L) tag.putLong("LastContractUseDay", lastContractUseDay);
        if (noCooldown) tag.putBoolean("NoCooldown", true);
        if (pendingBadgeRefund > 0) tag.putInt("PendingBadgeRefund", pendingBadgeRefund);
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
            discountCharges = tag.contains("DiscountCharges")
                    ? Math.clamp(tag.getInt("DiscountCharges"), 0, MAX_DISCOUNT_CHARGES)
                    : MAX_DISCOUNT_CHARGES;
        } else {
            discountCharges = 0;
        }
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
        pendingBadgeRefund = Math.clamp(tag.getInt("PendingBadgeRefund"), 0, 16);
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        deserializeNBT(tag);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import net.minecraft.nbt.CompoundTag;
import java.util.EnumMap;

/** Raw skill ranks follow permanent tier, never the temporary configuration cap. */
final class HunterSkillState {
    private final EnumMap<HunterSkill, Integer> ranks = new EnumMap<>(HunterSkill.class);
    long hawkeyeCooldownEnd;
    long hawkeyeExpireTime;
    int hawkeyeCharges;
    long snareCooldownEnd;
    long judgmentCooldownEnd;
    long judgmentExpireTime;

    int rank(HunterSkill skill) { return ranks.getOrDefault(skill, 0); }

    void promote(HunterSkill skill, int level) {
        ranks.merge(skill, Math.clamp(level, HunterSkillRules.MIN_LEVEL, HunterSkillRules.MAX_LEVEL), Math::max);
    }

    void unlockThrough(int tier) {
        for (HunterSkill skill : HunterSkill.values()) {
            if (tier >= skill.requiredTier()) ranks.putIfAbsent(skill, HunterSkillRules.MIN_LEVEL);
        }
    }

    void save(CompoundTag tag) {
        ranks.forEach((skill, rank) -> tag.putInt(rankKey(skill), rank));
        if (hawkeyeCooldownEnd != 0L) tag.putLong("HawkeyeCooldownEnd", hawkeyeCooldownEnd);
        if (hawkeyeExpireTime != 0L) tag.putLong("HawkeyeExpireTime", hawkeyeExpireTime);
        if (hawkeyeCharges != 0) tag.putInt("HawkeyeCharges", hawkeyeCharges);
        if (snareCooldownEnd != 0L) tag.putLong("SnareCooldownEnd", snareCooldownEnd);
        if (judgmentCooldownEnd != 0L) tag.putLong("JudgmentCooldownEnd", judgmentCooldownEnd);
        if (judgmentExpireTime != 0L) tag.putLong("JudgmentExpireTime", judgmentExpireTime);
    }

    private static String rankKey(HunterSkill skill) {
        return switch (skill) {
            case HAWKEYE -> "HawkeyeLevel";
            case SILVER_SNARE -> "SnareLevel";
            case MOON_JUDGMENT -> "JudgmentLevel";
        };
    }

    void load(CompoundTag tag, boolean hunter, int tier) {
        ranks.clear();
        if (hunter) {
            for (HunterSkill skill : HunterSkill.values()) {
                if (tier >= skill.requiredTier()) promote(skill, tag.getIntOr(rankKey(skill), 0));
            }
        }
        hawkeyeCooldownEnd = hunter ? Math.max(0L, tag.getLongOr("HawkeyeCooldownEnd", 0L)) : 0L;
        hawkeyeExpireTime = hunter ? Math.max(0L, tag.getLongOr("HawkeyeExpireTime", 0L)) : 0L;
        hawkeyeCharges = hunter ? Math.clamp(tag.getIntOr("HawkeyeCharges", 0), 0, HunterData.HAWKEYE_MAX_CHARGES) : 0;
        snareCooldownEnd = hunter ? Math.max(0L, tag.getLongOr("SnareCooldownEnd", 0L)) : 0L;
        judgmentCooldownEnd = hunter ? Math.max(0L, tag.getLongOr("JudgmentCooldownEnd", 0L)) : 0L;
        judgmentExpireTime = hunter ? Math.max(0L, tag.getLongOr("JudgmentExpireTime", 0L)) : 0L;
    }

    void copyFrom(HunterSkillState other) {
        ranks.clear();
        ranks.putAll(other.ranks);
        hawkeyeCooldownEnd = other.hawkeyeCooldownEnd;
        hawkeyeExpireTime = other.hawkeyeExpireTime;
        hawkeyeCharges = other.hawkeyeCharges;
        snareCooldownEnd = other.snareCooldownEnd;
        judgmentCooldownEnd = other.judgmentCooldownEnd;
        judgmentExpireTime = other.judgmentExpireTime;
    }

    void clearActiveSkillBuffs() {
        hawkeyeExpireTime = 0L;
        hawkeyeCharges = 0;
        judgmentExpireTime = 0L;
    }
    void clearSkillCooldowns() {
        hawkeyeCooldownEnd = 0L;
        snareCooldownEnd = 0L;
        judgmentCooldownEnd = 0L;
    }

    private long scaledCooldownTicks(int baseTicks, boolean noCooldown) {
        if (noCooldown || baseTicks <= 0) return 0L;
        double mult = com.howlingwerewolf.HWConfig.hunterSkillCooldownMultiplier();
        if (mult <= 0.0D) return 0L;
        return Math.max(1L, Math.round(baseTicks * mult));
    }

    void startHawkeye(long now, int rank, boolean noCooldown) {
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(rank);
        hawkeyeExpireTime = now + stats.durationTicks();
        hawkeyeCharges = stats.charges();
        long cd = scaledCooldownTicks(stats.cooldownTicks(), noCooldown);
        hawkeyeCooldownEnd = cd <= 0L ? 0L : now + cd;
    }

    boolean consumeHawkeyeCharge(long now) {
        if (now >= hawkeyeExpireTime || hawkeyeCharges <= 0) return false;
        hawkeyeCharges = Math.max(0, hawkeyeCharges - 1);
        if (hawkeyeCharges == 0) hawkeyeExpireTime = 0L;
        return true;
    }

    void startSnare(long now, int rank, boolean noCooldown) {
        HunterSkillRules.SnareStats stats = HunterSkillRules.snare(rank);
        long cd = scaledCooldownTicks(stats.cooldownTicks(), noCooldown);
        snareCooldownEnd = cd <= 0L ? 0L : now + cd;
    }

    void startJudgment(long now, int rank, boolean noCooldown) {
        HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(rank);
        judgmentExpireTime = now + stats.durationTicks();
        long cd = scaledCooldownTicks(stats.cooldownTicks(), noCooldown);
        judgmentCooldownEnd = cd <= 0L ? 0L : now + cd;
    }
}

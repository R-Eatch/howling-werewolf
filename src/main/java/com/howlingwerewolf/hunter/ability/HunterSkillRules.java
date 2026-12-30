/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.hunter.HunterSkill;

/**
 * Authoritative Lv.1-Lv.3 scaling for the three active Silver-Oath Hunter skills:
 * - Hawkeye (U): recon highlight + modest damage boost + capped armor & werewolf natural-DR pierce
 * - Silver Snare (I): wolfsbane field with progressive slow/weakness, partial anti-heal (50%/70%/85%) and vulnerability
 * - Moon Judgment (O): Tier 3 anti-Werewolf & anti-Beast trump card (20-35% wolf DR, 30-55% Beast Void DR,
 *   3-stack Silver Etch detonation with self-heal on detonation)
 */
public final class HunterSkillRules {
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 3;

    public record HawkeyeStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            int charges,
            float damageBonus,
            float vanillaPierce,
            float naturalDrStripCap,
            float naturalDrStripRatio) {}

    public record SnareStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            double radius,
            int slowAmplifier,
            int weaknessAmplifier,
            float healReduction,
            float damageVulnerability) {}

    public record JudgmentStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            int speedAmplifier,
            float werewolfDr,
            float beastVoidDr,
            float nonWolfMinBurst,
            float nonWolfMaxBurst,
            float wolfMinBurst,
            float wolfMaxBurst,
            float detonateHeal) {}

    public static int clampLevel(int level) {
        return Math.max(MIN_LEVEL, Math.min(level, MAX_LEVEL));
    }

    public static HawkeyeStats hawkeye(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new HawkeyeStats(2, 11 * 20, 40 * 20, 3, 0.10F, 0.20F, 0.12F, 0.25F);
            case 3 -> new HawkeyeStats(3, 12 * 20, 35 * 20, 3, 0.12F, 0.25F, 0.16F, 0.30F);
            default -> new HawkeyeStats(1, 10 * 20, 45 * 20, 2, 0.08F, 0.15F, 0.08F, 0.20F);
        };
    }

    public static SnareStats snare(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new SnareStats(2, 7 * 20, 44 * 20, 4.5D, 1, 0, 0.70F, 0.12F);
            case 3 -> new SnareStats(3, 8 * 20, 40 * 20, 5.0D, 1, 1, 0.85F, 0.15F);
            default -> new SnareStats(1, 6 * 20, 48 * 20, 4.0D, 0, 0, 0.50F, 0.08F);
        };
    }

    public static JudgmentStats judgment(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new JudgmentStats(2, 16 * 20, 82 * 20, 0, 0.28F, 0.42F, 10.0F, 20.0F, 12.0F, 26.0F, 2.5F);
            case 3 -> new JudgmentStats(3, 18 * 20, 75 * 20, 1, 0.35F, 0.55F, 12.0F, 24.0F, 14.0F, 32.0F, 3.5F);
            default -> new JudgmentStats(1, 14 * 20, 90 * 20, 0, 0.20F, 0.30F, 8.0F, 16.0F, 10.0F, 20.0F, 1.5F);
        };
    }

    public static int durationTicks(HunterSkill skill, int level) {
        return switch (skill) {
            case HAWKEYE -> hawkeye(level).durationTicks();
            case SILVER_SNARE -> snare(level).durationTicks();
            case MOON_JUDGMENT -> judgment(level).durationTicks();
        };
    }

    public static int cooldownTicks(HunterSkill skill, int level) {
        return switch (skill) {
            case HAWKEYE -> hawkeye(level).cooldownTicks();
            case SILVER_SNARE -> snare(level).cooldownTicks();
            case MOON_JUDGMENT -> judgment(level).cooldownTicks();
        };
    }

    private HunterSkillRules() {}
}

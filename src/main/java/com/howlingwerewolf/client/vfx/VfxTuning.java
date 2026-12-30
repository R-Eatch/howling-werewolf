/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

/**
 * Centralized visual tuning table for Enhanced VFX.
 * Keeping durations, brightness caps, and light intensities in one platform-agnostic class
 * simplifies cross-version porting (Fabric / Forge / 26.x) and rapid art-direction iteration.
 */
public final class VfxTuning {
    // Combat (preserved as praised in Round 2; Moonblood Surge matched to moonblood_howl.ogg 5.5s envelope)
    public static final int HOWL_DURATION = 44;
    public static final int HOWL_WAVE_TICKS = 14;

    public static double howlRadius(double reach, double age) {
        double remaining = 1 - net.minecraft.util.Mth.clamp(age / HOWL_WAVE_TICKS, 0, 1);
        return reach - (reach - 0.45) * remaining * remaining;
    }

    public static final int CLAW_TICKS = 7;
    public static final int MOONBLOOD_BURST_DURATION = 104;
    public static final double MOONBLOOD_SHATTER_TICK = 74.0;

    // Transformation restrained light & accent budgets (zero light pollution)
    public static final double TRANSFORM_LIGHT_WOLF = 0.34;
    public static final double TRANSFORM_LIGHT_FULL_MOON = 0.44;
    public static final double TRANSFORM_LIGHT_BEAST = 0.48;
    public static final double TRANSFORM_LIGHT_QUADRUPED = 0.22;
    public static final double TRANSFORM_LIGHT_UNBEAST = 0.26;
    public static final double TRANSFORM_LIGHT_RISE = 0.20;
    public static final double TRANSFORM_LIGHT_HUMAN = 0.18;

    // Pounce converged dust-first impact budgets
    public static final double POUNCE_IMPACT_LIGHT_NORMAL = 0.30;
    public static final double POUNCE_IMPACT_LIGHT_BEAST = 0.44;
    public static final double POUNCE_IMPACT_FRACTURE_ALPHA = 0.36;
    public static final double POUNCE_IMPACT_FRACTURE_ALPHA_BEAST = 0.50;
    public static final double POUNCE_FLIGHT_OPACITY = 0.56;

    // Ritual & Trial balanced illumination caps (prevents summoning glare & white-out)
    public static final double BARRIER_OPACITY = 0.80;
    public static final double RITUAL_CORE_LIGHT = 0.56;
    public static final double RITUAL_CORE_LIGHT_ALPHA = 0.64;
    public static final double RITUAL_CORE_LIGHT_REVIVED = 0.68;
    public static final double RITUAL_GODRAY_IDLE = 0.24;
    public static final double RITUAL_SUMMON_LIGHT_WAVE = 0.44;
    public static final double RITUAL_SUMMON_LIGHT_HUNTERS = 0.50;
    public static final double RITUAL_SUMMON_LIGHT_PACK = 0.40;
    public static final double RITUAL_SUMMON_LIGHT_BOSS = 0.68;
    public static final double RITUAL_VICTORY_LIGHT = 0.78;
    public static final int RITUAL_VICTORY_DURATION = 88;

    private VfxTuning() {}
}

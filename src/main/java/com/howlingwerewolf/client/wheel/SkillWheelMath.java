/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.wheel;

import net.minecraft.util.Mth;

/**
 * Pure deterministic geometry & spring math for the Werewolf and Silver-Oath Hunter Skill Wheels.
 * Screen coordinate convention: +X right, +Y down, sector 0 centered at 12 o'clock (-PI / 2),
 * stepping clockwise around the ring.
 */
public final class SkillWheelMath {
    public static final float TOP_ANGLE = -Mth.HALF_PI;

    /** Wraps any radian angle into [0, 2*PI). */
    public static float wrapPositive(float radians) {
        float w = radians % Mth.TWO_PI;
        return w < 0.0F ? w + Mth.TWO_PI : w;
    }

    /** Returns the bisector angle (radians) of sector {@code index} among {@code count} equal slices, starting at top. */
    public static float sectorCenterAngle(int index, int count) {
        int n = Math.max(1, count);
        int idx = Math.floorMod(index, n);
        return TOP_ANGLE + idx * (Mth.TWO_PI / n);
    }

    /**
     * Resolves a virtual cursor offset {@code (dx, dy)} relative to wheel center into a sector index {@code 0..count-1},
     * or {@code -1} when inside the center cancel deadzone.
     */
    public static int pickSector(float dx, float dy, float deadzone, int count) {
        if (count <= 0) return -1;
        if (dx * dx + dy * dy < deadzone * deadzone) return -1;
        float angle = (float) Math.atan2(dy, dx);
        float slice = Mth.TWO_PI / count;
        float shifted = wrapPositive(angle - (TOP_ANGLE - slice * 0.5F));
        return Math.min(count - 1, (int) Math.floor(shifted / slice));
    }

    /** Shortest-arc angular interpolation from {@code current} toward {@code target} by {@code factor} in [0, 1]. */
    public static float lerpAngle(float current, float target, float factor) {
        float diff = wrapPositive(target - current + Mth.PI) - Mth.PI;
        return current + diff * Mth.clamp(factor, 0.0F, 1.0F);
    }

    /** Frame-rate independent exponential spring damping. */
    public static float damp(float current, float target, float lambda, float dtSeconds) {
        float alpha = 1.0F - (float) Math.exp(-Math.max(0.0F, lambda) * Math.max(0.0F, dtSeconds));
        return Mth.lerp(alpha, current, target);
    }

    /** Smooth overshoot arrival curve matching MoonUi/SilverUi feel. */
    public static float settle(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F) - 1.0F;
        return 1.0F + u * u * (2.2F * u + 1.2F);
    }

    private SkillWheelMath() {}
}

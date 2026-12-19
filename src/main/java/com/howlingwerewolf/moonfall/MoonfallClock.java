/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

/** One clock shared by the server, the sky and the score. Game time itself never accelerates. */
public record MoonfallClock(long startedAt, long startDay) {
    public static final int ASCENT = 600;
    public static final int ECHO = 140;
    private static final int MONTH = 8 * 24_000;
    private static final int MOONRISE = 13_000;

    public long remaining() {
        return MONTH - Math.floorMod(startDay - MOONRISE, MONTH);
    }

    public long target() {
        return startDay + remaining();
    }

    // If the full moon is already about to rise, play only the last part of the score.
    public int duration() {
        return (int) net.minecraft.util.Mth.clamp(remaining() / 2, 1, ASCENT);
    }

    /** First ticks on which cos(2 pi * DimensionType.timeOfDay) changes sign in the Overworld.
     * The daylight angle eases at noon, so the horizon is offset from 0 and 12000. */
    public long horizon(long age) {
        long day = dayAt(age);
        int phase = Math.floorMod(day, 24_000);
        return Math.floorDiv(day, 24_000) * 2 + (phase < 12_786 ? 0 : phase < 23_215 ? 1 : 2);
    }

    public double seconds(double age) {
        return (age + ASCENT - duration()) / 20.0;
    }

    public long dayAt(long age) {
        int ticks = duration();
        if (age <= 0) return startDay;
        if (age >= ticks) return target();
        // Integrate a rising speed. Pay for the normal daylight tick first, so even
        // short calls never stall or run backwards. Round the offset, not the world date.
        double u = (double) age / ticks;
        return startDay + age + Math.round((remaining() - ticks) * u * u);
    }
}

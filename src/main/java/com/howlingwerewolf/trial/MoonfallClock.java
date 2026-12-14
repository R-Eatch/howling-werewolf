/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial;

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
        return (int) Math.clamp(remaining() / 2, 1, ASCENT);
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

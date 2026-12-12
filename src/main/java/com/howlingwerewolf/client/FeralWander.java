/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Run in bursts along world headings, independent of mouse movement. */
final class FeralWander {
    private float heading;
    private int elapsed;
    private int duration;

    void reset() {
        duration = 0;
    }

    float nextHeading(RandomSource random, boolean blocked) {
        // Give the player four ticks to leave a wall before reacting to another collision.
        if (elapsed >= duration || (blocked && elapsed >= 4)) {
            if (duration == 0) {
                heading = random.nextInt(360) - 180;
            } else {
                int angle = blocked ? 145 + random.nextInt(36) : 65 + random.nextInt(71);
                heading = Mth.wrapDegrees(heading + (random.nextBoolean() ? angle : -angle));
            }
            duration = 12 + random.nextInt(13);
            elapsed = 0;
        }
        elapsed++;
        return heading;
    }
}

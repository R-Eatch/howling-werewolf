/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class FeralWanderTests {
    public static void run() {
        var random = RandomSource.create(167L);
        var wander = new FeralWander();
        float previous = wander.nextHeading(random, false);
        int turns = 0, lastTurn = 0;
        for (int tick = 1; tick < 300; tick++) {
            float heading = wander.nextHeading(random, false);
            if (heading != previous) {
                int duration = tick - lastTurn;
                float change = Math.abs(Mth.wrapDegrees(heading - previous));
                if (duration < 12 || duration > 24 || change < 65 || change > 135)
                    throw new AssertionError("Invalid burst: " + duration + " ticks, turn " + change);
                previous = heading;
                lastTurn = tick;
                turns++;
            }
        }
        if (turns < 12) throw new AssertionError("Insufficient changes of direction");
        wander.reset();
        random.setSeed(167L);
        float first = wander.nextHeading(random, false);
        if (first != new FeralWander().nextHeading(RandomSource.create(167L), false))
            throw new AssertionError("Old heading survived reset");
        for (int i = 1; i < 4; i++) {
            if (wander.nextHeading(random, true) != first) throw new AssertionError("Wall jitter");
        }
        float rebound = wander.nextHeading(random, true);
        if (Math.abs(Mth.wrapDegrees(rebound - first)) < 145) throw new AssertionError("Still running into a wall");
    }

    private FeralWanderTests() {}
}

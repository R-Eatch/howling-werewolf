/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial;

import net.minecraft.client.sounds.JOrbisAudioStream;

import java.io.IOException;
import java.util.Objects;

public final class MoonfallTests {
    public static void run() throws IOException {
        decode("moonfall", MoonfallClock.ASCENT);
        decode("moonrise", MoonfallClock.ECHO);
        for (long start : new long[]{0, 1, 12_000, 12_998, 12_999, 13_000, 22_999, 23_000, 24_000,
                96_000, 191_999, 192_000, 204_999, 205_000, 9_007_199_254_740_993L}) {
            var clock = new MoonfallClock(913, start);
            long target = clock.target();
            check(target > start && target - start <= 192000, "strictly next moon");
            check(target % 192000 == 13000, "start of the full moon night");
            check(clock.dayAt(-1) == start && clock.dayAt(0) == start, "before ignition");
            check(clock.dayAt(clock.duration()) == target, "exact landing");
            check(clock.dayAt(clock.duration() + 1) == target, "prediction ends at landing");
            check(clock.seconds(clock.duration()) == 30 && clock.seconds(clock.duration() + MoonfallClock.ECHO) == 37,
                    "sound and lighting cues");
            long lastSpeed = 0;
            for (int age = 1; age <= clock.duration(); age++) {
                long time = clock.dayAt(age);
                long speed = time - clock.dayAt(age - 1);
                check(speed > 0 && speed >= lastSpeed - 1 && time <= target, "accelerates up to tick rounding");
                lastSpeed = speed;
            }
        }
        for (int start = 0; start < 192000; start++) {
            var clock = new MoonfallClock(0, start);
            check(clock.target() == (start < 13000 ? 13000 : 205000), "every tick of a lunar month");
            check(clock.dayAt(clock.duration() - 1) < clock.target(), "never early");
        }
    }

    private static void decode(String name, int ticks) throws IOException {
        String path = "/assets/howlingwerewolf/sounds/" + name + ".ogg";
        try (var input = Objects.requireNonNull(MoonfallTests.class.getResourceAsStream(path), path);
             var audio = new JOrbisAudioStream(input)) {
            int bytes = 0;
            int chunk;
            while ((chunk = audio.read(65536).remaining()) > 0) bytes += chunk;
            var format = audio.getFormat();
            double duration = bytes / (double) format.getFrameSize() / format.getFrameRate();
            check(format.getChannels() == 2 && Math.abs(duration * 20 - ticks) < 1, "score timing for " + name);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private MoonfallTests() {}
}

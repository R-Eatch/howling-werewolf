/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import com.howlingwerewolf.moonfall.client.MoonfallClientHints;
import com.howlingwerewolf.moonfall.client.MoonfallPose;

import java.io.IOException;
import java.util.UUID;

import static com.howlingwerewolf.client.animation.AudioAssets.decode;

public final class MoonfallTests {
    public static void run() throws IOException {
        decode("moonfall", MoonfallClock.ASCENT, 2);
        decode("moonrise", MoonfallClock.ECHO, 2);
        decode("moonfall_dawn", 38, 1);
        decode("moonfall_dusk", 38, 1);
        check(MoonfallPose.at(.2, 1) == null && MoonfallPose.at(36, 1) == null, "no hands at rest");
        check(MoonfallPose.at(15, 16) == null, "leaving the altar");
        var open = MoonfallPose.at(22, 7);
        var draw = MoonfallPose.at(29.72, 7);
        var howl = MoonfallPose.at(31, 7);
        check(open != null && open.raise(1) < -1.8 && open.spread() > .4, "reach skyward");
        check(draw != null && draw.draw() == 1 && draw.spread() < 0 && draw.headPitch() > .3, "draw inward");
        check(howl != null && howl.howl() == 1 && howl.headPitch() < -.9, "release");
        for (int tick = 0; tick < 24000; ++tick) {
            double phase = (tick + 18000) % 24000 / 24000.;
            double angle = (2 * phase + .5 - .5 * Math.cos(phase * Math.PI)) * Math.PI * 2 / 3;
            boolean sunUp = Math.cos(angle) > 0;
            check(sunUp == (new MoonfallClock(0, tick).horizon(0) % 2 == 0), "astronomical dawn and dusk");
        }
        var example = new MoonfallClock(0, 24000);
        check(example.horizon(0) == 2 && example.horizon(600) == 17, "fifteen horizon crossings");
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
        hints();
    }

    private static void hints() {
        var queue = new MoonfallHints.NoticeQueue();
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        queue.schedule(a, 100L, MoonfallHints.FIRST_VICTORY_NOTICE_DELAY_TICKS);
        queue.schedule(b, 100L, MoonfallHints.FIRST_VICTORY_NOTICE_DELAY_TICKS);
        check(queue.pollDue(100L + MoonfallHints.FIRST_VICTORY_NOTICE_DELAY_TICKS - 1).isEmpty(), "notice waits full delay");
        queue.remove(b);
        var due = queue.pollDue(100L + MoonfallHints.FIRST_VICTORY_NOTICE_DELAY_TICKS);
        check(due.size() == 1 && due.get(0).equals(a), "due notice delivered once to remaining player");
        check(queue.isEmpty(), "queue drains after delivery");
        check(!MoonfallHints.allTrue(new boolean[]{}), "empty outer array not ready");
        check(!MoonfallHints.allTrue(new boolean[]{true, true, false, true}), "partial outer altars not ready");
        check(MoonfallHints.allTrue(new boolean[]{true, true, true, true}), "all four outer altars ready");

        var tracker = new MoonfallClientHints.ReadTracker();
        check(!tracker.isRead("sp:world1|" + a), "unread before opening beast chapter");
        check(tracker.markRead("sp:world1|" + a), "first markRead records state");
        check(!tracker.markRead("sp:world1|" + a), "second markRead is idempotent");
        check(tracker.isRead("sp:world1|" + a), "remains read in same world");
        check(!tracker.isRead("sp:world2|" + a), "fresh world starts unread");

        check(!MoonfallClientHints.isNightTick(0L), "morning is day");
        check(!MoonfallClientHints.isNightTick(12_999L), "tick before nightfall is day");
        check(MoonfallClientHints.isNightTick(13_000L), "night starts at 13000");
        check(MoonfallClientHints.isNightTick(18_000L + 24_000L * 7L), "midnight on later day is night");
        check(!MoonfallClientHints.isNightTick(23_000L), "dawn ends night");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private MoonfallTests() {}
}

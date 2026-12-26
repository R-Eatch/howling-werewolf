/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import com.howlingwerewolf.moonfall.MoonfallClock;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** One continuous score for both the physical mechanism and the distant sky. */
record MoonfallScene(double time, double turns, double sun, double radius, double height,
                     double depart, double brightness) {
    static MoonfallScene sample(MoonfallClock clock, double age, double daylightAngle) {
        double t = clock.seconds(age);
        double release = smooth(29.94, 30.55, t);
        double depart = smooth(33.75, 37, t);
        double height = 1.17 + 1.55 * smooth(0, 5, t) + .79 * smooth(5, 24, t)
                - .83 * smooth(26, 29.9, t) + 1.62 * release + depart * 11;
        double radius = (.15 + .61 * smooth(0, 5, t) + .44 * smooth(5, 26, t))
                * (1 - .93 * smooth(27, 29.85, t)) + release * 1.66 + depart * .88;
        long tick = (long) age;
        long from = clock.dayAt(tick);
        double days = (from - clock.startDay() + (clock.dayAt(tick + 1) - from) * (age - tick)) / 24000.;
        double brightness = smooth(0, .55, t) * (1 - smooth(34, 37, t));
        return new MoonfallScene(t, days, daylightAngle * Math.PI * 2, radius, height, depart, brightness);
    }

    double focalLength(double distance) {
        double pull = .065 * smooth(3, 23, time) - .13 * smooth(26, 29.7, time)
                + .16 * smooth(29.9, 30.42, time) - .095 * smooth(30.42, 33.7, time);
        return 1 + pull * (1 - smooth(9, 36, distance));
    }

    // Forge 1.20.1 dispatches AFTER_LEVEL with GameRenderer's projection PoseStack instead of the camera view pose.
    static Matrix4f viewProjection(Matrix4f projection, Matrix4f stagePose, boolean afterLevel,
                                   Matrix4f cachedFrameView, Matrix3f inverseViewRotation) {
        if (!afterLevel) {
            return new Matrix4f(projection).mul(stagePose);
        }
        if (cachedFrameView != null) {
            return new Matrix4f(cachedFrameView);
        }
        return new Matrix4f(projection).mul(new Matrix4f(inverseViewRotation).invert());
    }

    static double smooth(double from, double to, double x) {
        double t = net.minecraft.util.Mth.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import org.jetbrains.annotations.Nullable;

import static com.howlingwerewolf.moonfall.client.MoonfallScene.smooth;

/** Camera-independent gesture score. All angles are radians. */
public record MoonfallPose(float weight, float lift, float draw, float howl, float wave, float breath) {
    public static @Nullable MoonfallPose at(double t, double distance) {
        double envelope = smooth(.38, 2.26, t) * (1 - smooth(32.65, 35.22, t)) * (1 - smooth(9, 15, distance));
        if (envelope <= 0) return null;
        double reach = .27 + .47 * smooth(1.76, 5.35, t) + .26 * smooth(8, 24.3, t);
        double draw = smooth(25.15, 29.68, t) * (1 - smooth(29.92, 30.25, t));
        double call = smooth(29.95, 30.47, t) * (1 - smooth(32.53, 34.56, t));
        double beat = Math.sin(t * 1.39 + t * t * .051) * (1 - smooth(24, 29.63, t));
        return new MoonfallPose((float) envelope, (float) reach, (float) draw, (float) call, (float) beat,
                (float) Math.sin(t * 2.43 + Math.sin(t * .82)));
    }

    public float headPitch() { return .43F - .81F * lift + .84F * draw - .57F * howl + .035F * breath; }
    public float lean() { return .18F - .28F * lift + .4F * draw - .12F * howl; }
    public float raise(float side) { return -.79F - 1.37F * lift + .94F * draw + 1.31F * howl + .18F * side * wave; }
    public float spread() { return .11F + .43F * lift - .86F * draw + .42F * howl; }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.CinematicTransform.Shot;
import net.minecraft.util.Mth;

/** Camera keys in the actor's frame. The pivot can travel with the wrists and jaw, independently of the orbit. */
final class CinematicCamera {
    private record Key(float tick, float yaw, float pitch, float height, float distance,
                       float forward, float lateral, float roll, float lens) {}

    // Stay on the leading hand, follow the weight into the knees, cross the face only as the muzzle
    // comes forward. The pull back starts before the spine unfurls to leave headroom for the howl.
    private static final Key[] AWAKENING = {
            new Key(0,    46,   4, 1.02F, 3.24F, 0, 0, 0, 0),
            new Key(17,   22,  12, 1.32F, 1.80F, .23F, .15F, -1, -.095F),
            new Key(32,   14,   9, 1.21F, 1.91F, .28F, .14F, -2, -.08F),
            new Key(51,   56,   1, .63F, 2.06F, .12F, -.07F, 1, -.04F),
            new Key(66,   79,  -6, .91F, 2.79F, .16F, 0, 2, 0),
            new Key(77,   71,  -4, .65F, 2.50F, .43F, 0, 0, .035F),
            new Key(94,   45,   3, .90F, 1.96F, .62F, .04F, -1, -.07F),
            new Key(109,  17,   2, 1.01F, 1.74F, .70F, 0, 0, -.13F),
            new Key(119,  -8,   0, 1.18F, 2.06F, .55F, 0, 0, -.08F),
            new Key(134, -31, -14, 1.18F, 2.71F, .08F, 0, 1, .015F),
            new Key(153, -49,  -7, 1.14F, 2.62F, 0, 0, 0, 0),
            new Key(180, -30,  -2, 1.06F, 2.86F, 0, 0, 0, 0)
    };

    // Start behind the raised shoulder. Run down the back to the load-bearing arm, then
    // look up through the shoulders as the new mass drives the camera away.
    private static final Key[] BREAKOUT = {
            new Key(0,  -112,   5, 1.28F, 3.06F, 0, 0, 0, 0),
            new Key(16,  -91,   9, 1.43F, 2.12F, .07F, -.11F, 1, -.06F),
            new Key(35,  -49,  21, 1.04F, 2.56F, .32F, .08F, -2, -.05F),
            new Key(54,  -36,  -7, .74F, 2.45F, .55F, .06F, 0, .025F),
            new Key(69,  -19,   0, 1.03F, 2.12F, .54F, 0, 0, -.09F),
            new Key(82,    5,   7, 1.38F, 2.45F, .39F, 0, 1, -.10F),
            new Key(94,   19, -10, 1.55F, 3.13F, .23F, 0, 2, .01F),
            new Key(104,  27, -16, 1.62F, 3.52F, .15F, 0, -1, .035F),
            new Key(122,  43,  -9, 1.55F, 3.38F, .08F, 0, 0, .02F),
            new Key(144,  26,  -3, 1.42F, 3.64F, 0, 0, 0, 0)
    };

    // No reversed entrance. Follow the exhale down, wait at eye level, then find the human hands.
    private static final Key[] RETURN = {
            new Key(0,   -39, -5, 1.17F, 3.22F, .11F, 0, 0, 0),
            new Key(12,  -55, -3, 1.48F, 2.17F, .16F, 0, -1, -.07F),
            new Key(27,  -73,  8, 1.12F, 2.58F, .28F, 0, 0, -.02F),
            new Key(38,  -56,  3, .84F, 2.51F, .43F, 0, 1, 0),
            new Key(56,  -19,  2, .93F, 1.82F, .65F, 0, 0, -.10F),
            new Key(68,    6,  5, 1.00F, 1.76F, .59F, -.04F, 0, -.11F),
            new Key(84,   28,  7, 1.19F, 2.17F, .25F, .05F, 0, -.05F),
            new Key(98,   33, 14, 1.24F, 2.04F, .24F, .05F, 0, -.075F),
            new Key(116,  24,  4, 1.01F, 2.84F, 0, 0, 0, 0)
    };

    static Shot sample(CinematicTransform movie, float age) {
        Key[] keys = switch (movie) {
            case AWAKENING -> AWAKENING;
            case BREAKOUT -> BREAKOUT;
            case RETURN -> RETURN;
            default -> throw new IllegalArgumentException(movie.name());
        };
        int i = 0;
        while (i < keys.length - 2 && age > keys[i + 1].tick) i++;
        Key a = keys[Math.max(0, i - 1)], b = keys[i], c = keys[i + 1], d = keys[Math.min(keys.length - 1, i + 2)];
        var curve = new Curve(a, b, c, d, age);
        float impact = CinematicTransform.peak(age, movie.impact - 1, movie.impact, movie.impact + 6)
                * Mth.sin((age - movie.impact) * 1.89F);
        float height = curve.at(a.height, b.height, c.height, d.height);
        float distance = curve.at(a.distance, b.distance, c.distance, d.distance);
        float pitch = curve.at(a.pitch, b.pitch, c.pitch, d.pitch) + 1.18F * impact;
        return new Shot(curve.at(a.yaw, b.yaw, c.yaw, d.yaw), pitch, height, distance,
                curve.at(a.roll, b.roll, c.roll, d.roll), curve.at(a.forward, b.forward, c.forward, d.forward),
                curve.at(a.lateral, b.lateral, c.lateral, d.lateral), curve.at(a.lens, b.lens, c.lens, d.lens));
    }

    /** Time-aware Hermite interpolation. Stop only at extrema, and keep the lens inside the keyed limits. */
    private static final class Curve {
        final float before, span, after, t;
        Curve(Key a, Key b, Key c, Key d, float age) {
            before = b.tick - a.tick;
            span = c.tick - b.tick;
            after = d.tick - c.tick;
            t = Mth.clamp((age - b.tick) / span, 0, 1);
        }

        private static float tangent(float u, float v) {
            return u * v <= 0 ? 0 : 2 * u * v / (u + v);
        }

        float at(float a, float b, float c, float d) {
            float slope = (c - b) / span;
            float start = before == 0 ? 0 : tangent((b - a) / before, slope);
            float end = after == 0 ? 0 : tangent(slope, (d - c) / after);
            return b + (c - b) * t * t * (3 - 2 * t) + span * t * (1 - t) * ((1 - t) * start - t * end);
        }
    }

    private CinematicCamera() {}
}

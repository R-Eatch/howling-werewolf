/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.world.phys.Vec3;

import static com.howlingwerewolf.client.ClientMoonfall.smooth;
import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** The physical orrery. Every trail is sampled backwards in score time, independent of FPS. */
final class MoonfallGeometry {
    private static final int FIRE = 0xFF712D;
    private static final int PEARL = 0x6EDBFF;
    private static final int IVORY = 0xFFF1C9;

    static void draw(Layers layers, Vec3 origin, Vec3 core, Vec3 eye, double t, double strength, double sun) {
        var glow = layers.glow();
        double pull = smooth(24, 29.8, t);
        double burst = smooth(29.93, 30.35, t);
        double force = strength * (1 - smooth(29.42, 29.86, t));
        if (force > 0) {
            for (int i = 0; i < 4; i++) {
                double lift = smooth(i * 1.25, i * 1.25 + 1.8, t);
                double a = TAU * i / 4;
                Vec3 plinth = radial(origin, 3, a, .83);
                Vec3 point = pearl(origin, core, t, i);
                double launch = strength * lift * (1 - smooth(5, 8, t));
                if (launch > 0) {
                    beam(glow, plinth, plinth.add(0, 7 * lift, 0), .29, PEARL, launch * .66, 0);
                    ring(glow, plinth.add(0, lift * 1.34, 0), .55 - lift * .39, .045, ICE, launch);
                }
                orb(layers, point, .132, t * 20, 0x286BBD, PEARL, force, 1);
                glint(glow, point, .41, ICE, force);
                Vec3 prev = point;
                for (int j = 1; j <= 28; j++) {
                    double u = j / 28.;
                    Vec3 past = pearl(origin, core, Math.max(0, t - u * 1.04), i);
                    beam(glow, prev, past, .082 * (1 - u * .93), PEARL, force * (1 - u), force * (1 - u));
                    prev = past;
                }
                double bridge = force * (1 - smooth(5.5, 9, t) + pull);
                if (bridge > 0) helix(layers, point, core, .16, .13, t * 20, PEARL, IVORY, bridge * .72, 16);
            }

            double gears = force * smooth(4, 8, t) * (1 - pull);
            if (gears > 0) {
                for (int i = 0; i < 3; i++) {
                    double a = i * TAU / 3 + t * .23;
                    Vec3 x = radial(Vec3.ZERO, 1, a, 0);
                    Vec3 y = x.cross(UP).scale(.51).add(0, .86, 0);
                    double radius = 2.43 + i * .37;
                    double angle = i * TAU / 3 + t * (.62 + t * .027);
                    crescent(glow, core, x, y, radius, .043, angle, 4.3, IVORY, gears * .85, 52);
                    crescent(glow, core, x, y, radius + .095, .024, angle + .35, 3.8, FIRE, gears, 42);
                    glint(glow, core.add(x.scale(Math.cos(angle) * radius)).add(y.scale(Math.sin(angle) * radius)),
                            .21, IVORY, gears);
                }
                for (int i = 0; i < 8; i++) monolith(layers, origin, eye, i, t, gears);
            }
            // Fire pours from the actual sun into the mouth of the eclipse, even as it sets.
            Vec3 solar = new Vec3(-Math.sin(sun), Math.cos(sun), 0);
            double sunlight = force * smooth(.02, .36, solar.y) * smooth(4, 8, t);
            if (sunlight > 0) {
                Vec3 source = core.add(solar.scale(58));
                beam(glow, core, source, .24, IVORY, sunlight * .64, .01);
                beam(glow, core, source, 1.15, FIRE, sunlight * .26, .012);
            }
        }

        // Sand climbs into the escapement. At the downbeat it reverses into a falling silver shower.
        double energy = strength * (smooth(1, 7, t) * (1 - smooth(29.34, 29.77, t)) + burst);
        for (int i = 0; i < 184 && energy > 0; i++) {
            double rate = .11 + (i % 13) * .011;
            double phase = i * .618033989 + (t + t * t * .018) * rate;
            double u = phase - Math.floor(phase);
            double a = i * 2.39996 + u * 1.25;
            double r = (1.3 + (i % 37) * .172) * (1 - pull * .91 + burst * 1.3);
            double h = .32 + (u + burst * (1 - 2 * u)) * (3.9 + i % 9);
            Vec3 point = radial(origin, r, a, h);
            if (point.distanceToSqr(eye) < 1.5) continue;
            double alpha = energy * Math.sin(Math.PI * u) * .74;
            int color = t >= 30 || i % 3 == 0 ? PEARL : IVORY;
            beam(glow, point, point.add(0, (.13 + pull * 1.7 - burst * 1.55), 0), .031, color, alpha, 0);
            if (i % 4 == 0) glint(glow, point, .082, color, alpha);
        }
        if (t < 29.9) return;
        double echo = strength * burst * (1 - smooth(30.52, 33.4, t));
        if (echo > 0) {
            Vec3 apex = core.add(0, 68, 0);
            beam(glow, origin, apex, 1.9, PEARL, echo * .76, .025);
            beam(glow, origin, apex, .29, ICE, echo, .06);
            for (int i = 0; i < 3; i++) {
                double life = smooth(29.94 + .16 * i, 32.7 + .18 * i, t);
                ring(glow, origin.add(0, .34 + i * .21, 0), .7 + 24 * life,
                        .26 + life * .52, ICE, echo * (1 - life));
            }
        }
        double rise = strength * smooth(30.25, 31.83, t);
        for (int i = 0; i < 7; i++) {
            double angle = TAU * i / 7;
            Vec3 endpoint = core.add(32 * Math.sin(sun), -32 * Math.cos(sun), 0);
            Vec3 last = core;
            for (int j = 1; j <= 36; j++) {
                double u = j / 36.;
                double span = Math.sin(Math.PI * u);
                Vec3 next = radial(core.lerp(endpoint, u), span * 2.3, angle + u * 7 + t, span * (6 + i * .82));
                beam(glow, last, next, .087, i % 2 == 0 ? ICE : PEARL, span * rise * .5, span * rise * .5);
                last = next;
            }
        }
    }

    private static Vec3 pearl(Vec3 base, Vec3 core, double t, int i) {
        double lift = smooth(i * 1.25, i * 1.25 + 1.8, t);
        double flight = Math.max(0, t - 4);
        double a = TAU * i / 4 + flight * flight * .065;
        Vec3 p = radial(base, 3 + .51 * Math.sin(flight), a, 1.1 + lift * 1.3
                + smooth(4, 7, t) * (.8 + 1.59 * Math.sin(a * 2 + t * .61)));
        return p.lerp(core, smooth(24 + i * .41, 28.3 + i * .41, t));
    }

    private static void monolith(Layers layers, Vec3 base, Vec3 eye, int i, double t, double opacity) {
        double a = (i + .5) * TAU / 8 + .104 * t;
        double h = 1.61 + .55 * Math.sin(t * 1.43 + i);
        Vec3 p = radial(base, 5.34, a, h);
        double fade = opacity * smooth(1.2, 3.7, eye.distanceTo(p));
        if (fade <= 0) return;
        Vec3 side = radial(Vec3.ZERO, .21, a + TAU / 4, 0);
        Vec3 tip = p.add(0, 1.56, 0);
        Vec3 foot = p.add(0, -1.24, 0);
        for (int face = 0; face < 4; face++) {
            Vec3 b = p.add(side);
            side = side.cross(UP);
            Vec3 c = p.add(side);
            int dark = tint(0x0E112D, fade * .89), blue = tint(0x395480, fade * .87);
            layers.aura().quad(foot, b, tip, c, dark, blue, dark, dark);
            beam(layers.glow(), b, tip, .031, IVORY, fade * .22, fade * .9);
            beam(layers.glow(), b, c, .054, FIRE, fade, fade);
            // Gilded diamond cuts climb the four faces in turn.
            Vec3 ridge = b.lerp(c, .5);
            Vec3 crown = ridge.lerp(tip, .62);
            Vec3 notch = ridge.lerp(tip, .11);
            Vec3 cross = ridge.lerp(tip, .32);
            Vec3 step = b.subtract(c).scale(.18);
            double light = fade * (.7 + .3 * Math.sin(t * 2.8 + face + i));
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 shoulder = cross.add(step.scale(sign));
                beam(layers.glow(), notch, shoulder, .025, IVORY, light, light);
                beam(layers.glow(), shoulder, crown, .025, IVORY, light, light);
                beam(layers.glow(), shoulder, shoulder.lerp(foot, .71), .012, PEARL, light * .62, 0);
            }
        }
        glint(layers.glow(), tip, .16, IVORY, fade);
        beam(layers.glow(), tip, tip.add(0, 5.8, 0), .12, PEARL, fade * .42, 0);
    }

    private MoonfallGeometry() {}
}

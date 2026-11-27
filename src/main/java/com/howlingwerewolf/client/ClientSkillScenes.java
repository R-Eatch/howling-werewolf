/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** World-space choreography for transient player skills. */
final class ClientSkillScenes {
    static final int CRIMSON = 0xD6162B;
    static final int SCARLET = 0xFF3A4E;
    static final int BLOOD_WHITE = 0xFFE6EE;
    static final int SOUL_BLUE = 0x537CFF;
    static final int SOUL_WHITE = 0xC9F3FF;
    static final int BEAST_PURPLE = 0x811C91;
    static final int FROST = 0xD6E2EE;

    static int formColor(WerewolfForm form) {
        return switch (form) {
            case HUMAN -> SILVER;
            case WEREWOLF -> 0x6895DD;
            case QUADRUPED -> 0x5BDBC9;
            case BEAST -> BEAST_PURPLE;
        };
    }

    static int formLight(WerewolfForm form) {
        return switch (form) {
            case HUMAN -> 0xF3F8FF;
            case WEREWOLF -> SILVER;
            case QUADRUPED -> ICE;
            case BEAST -> 0xFF5270;
        };
    }

    static void moonblood(Layers layers, Vec3 feet, double age, boolean firstPerson) {
        double fade = fade(age, 28);
        Vec3 ground = feet.add(0, 0.075, 0);
        sigil(layers, ground, 5.2 * (0.30 + 0.70 * ease(age / 6)), 8, age * 1.8,
                CRIMSON, BLOOD_WHITE, fade * 0.90);
        sigil(layers, ground.add(0, 0.12, 0), 3.65 * (0.35 + 0.65 * ease(age / 7)), 8, -age * 1.45,
                0x9F102D, SCARLET, fade * 0.64);
        waves(layers, ground, age, 5.9, CRIMSON, SCARLET, 3, 2.6);
        column(layers, ground, 14, 0.77, age, CRIMSON, BLOOD_WHITE, fade(age, 20), firstPerson);
        Vec3 moon = feet.add(0, 3.5, 0);
        if (age < 12) {
            orb(layers, moon, 0.80 + 0.34 * ease(age / 5), age, CRIMSON, BLOOD_WHITE, fade(age, 13), 2);
        } else {
            shards(layers.glow(), moon, age - 12, 0.8, 3.1, SCARLET, 24, 13);
        }
    }

    static void resonance(Layers layers, MoonbloodResonance link, double age, boolean firstPerson) {
        double fade = fade(age, 22);
        sigil(layers, link.feet().add(0, 0.08, 0), 1.48, 6, age, CRIMSON, BLOOD_WHITE, fade * 0.84);
        Vec3 from = link.from();
        if (firstPerson) {
            double distance = from.distanceTo(link.to());
            from = from.lerp(link.to(), Math.min(0.5, 1.32 / Math.max(0.01, distance)));
        }
        helix(layers, from, link.to(), 0.32, 0.52, age, CRIMSON, BLOOD_WHITE, fade, 32);
    }

    static void moonbloodOrbits(Layers layers, Vec3 feet, double width, double height, double time) {
        Vec3 center = feet.add(0, height * 0.53, 0);
        double radius = Math.max(0.66, width * 0.80);
        orbit(layers.glow(), center, radius, time, 0, 0.71, SCARLET, 0.52);
        orbit(layers.glow(), center, radius * 1.14, -time * 1.28, 1.7, -0.62, 0xF95864, 0.40);
    }

    static void moonbloodCrash(Layers layers, MoonbloodCrash crash, double age) {
        Vec3 ground = crash.feet().add(0, 0.065, 0);
        double spread = ease(age / 16);
        dome(layers, ground, 0.4 + 2.6 * spread, 0.25 + spread * 0.6,
                0x626F82, FROST, fade(age, 16) * 0.64);
        Vec3 center = crash.feet().add(0, crash.height() * 0.52, 0);
        shards(layers.glow(), center, age, 0.57, 2.65, FROST, 18, 19);
    }

    static void bite(Layers layers, Vec3 center, Vec3 strike, double width, double height, double age) {
        double close = ease(age / 3);
        double opacity = fade(Math.max(0, age - 3), 7);
        double gap = 0.065 + height * 0.50 * (1 - close);
        Vec3 side = UP.cross(strike).normalize();
        Vec3 face = center.subtract(strike.scale(width * 0.55));
        for (int jaw : new int[]{-1, 1}) {
            Vec3 last = null;
            for (int i = -4; i <= 4; i++) {
                double curve = i / 4.0;
                double tooth = height * (Math.abs(i) == 2 ? 0.37 : 0.25) * (1 - 0.29 * Math.abs(curve));
                Vec3 root = face.add(side.scale(i * width * 0.155))
                        .add(strike.scale(width * 0.66 * curve * curve))
                        .add(0, jaw * (gap + height * (0.23 - 0.13 * curve * curve)), 0);
                if (last != null) {
                    beam(layers.aura(), last, root, width * 0.18, 0x690B29, opacity * 0.75, opacity * 0.75);
                    beam(layers.glow(), last, root, width * 0.055, CRIMSON, opacity * 0.52, opacity * 0.52);
                }
                fang(layers, root, side, strike, width * 0.071, -jaw * tooth, opacity);
                last = root;
            }
        }
        if (age < 3) return;
        double strikeAge = age - 3;
        double tearFade = fade(strikeAge, 7);
        Vec3 slash = face.subtract(strike.scale(0.09));
        for (int slope : new int[]{-1, 1}) {
            for (int claw = -1; claw <= 1; claw++) {
                Vec3 origin = slash.add(0, claw * height * 0.074, 0);
                Vec3 from = origin.add(side.scale(-width * 1.04)).add(0, -slope * height * 0.43, 0);
                Vec3 to = origin.add(side.scale(width * 1.04)).add(0, slope * height * 0.43, 0);
                Vec3 bend = origin.add(strike.scale(-0.12)).add(0, slope * 0.12, 0);
                beam(layers.aura(), from, bend, height * 0.19, CRIMSON, 0, tearFade * 0.71);
                beam(layers.aura(), bend, to, height * 0.19, CRIMSON, tearFade * 0.71, 0);
                beam(layers.glow(), from, bend, width * 0.12, SCARLET, 0, tearFade);
                beam(layers.glow(), bend, to, width * 0.12, BLOOD_WHITE, tearFade * 0.87, 0);
            }
        }
        ring(layers.glow(), slash, side, UP, width * (0.48 + ease(strikeAge / 7)),
                0.13, SCARLET, tearFade * 0.72, 32);
    }

    private static void fang(Layers layers, Vec3 root, Vec3 side, Vec3 strike, double width, double length, double opacity) {
        Vec3 left = root.subtract(side.scale(width)), right = root.add(side.scale(width));
        Vec3 front = root.subtract(strike.scale(width * 0.85)), back = root.add(strike.scale(width * 1.16));
        Vec3 tip = front.add(0, length, 0).add(strike.scale(width * 0.95));
        int red = tint(CRIMSON, opacity * 0.78), deep = tint(0x440D22, opacity * 0.76);
        int silver = tint(0xE8F4FF, opacity * 0.91), light = tint(0xF6F8FF, opacity);
        layers.aura().triangle(left, front, tip, red, red, silver);
        layers.aura().triangle(front, right, tip, red, red, silver);
        layers.aura().triangle(right, back, tip, red, deep, silver);
        layers.aura().triangle(back, left, tip, deep, red, silver);
        layers.glow().triangle(front, front.lerp(right, 0.32), tip, red, tint(CRIMSON, 0), light);
        layers.glow().triangle(front, front.lerp(left, 0.32), tip, silver, tint(CRIMSON, 0), light);
    }

    static void wound(Layers layers, Vec3 feet, double width, double time) {
        double radius = Math.max(0.35, width * 0.60);
        Vec3 ground = feet.add(0, 0.046, 0);
        double opacity = 0.31 + 0.13 * Math.sin(time * 0.18);
        ring(layers.aura(), ground, radius, 0.19, 0x660A23, opacity);
        fissures(layers.glow(), ground, radius * 1.05, 7, 0xBD1736, opacity * 0.75);
    }

    static void summon(Layers layers, WolfSpiritSummon summon, double age) {
        Vec3 ground = summon.feet().add(0, 0.08, 0);
        double fade = fade(age, 30);
        sigil(layers, ground, 4.5 * (0.40 + 0.60 * ease(age / 6)), 5, age, SOUL_BLUE, SOUL_WHITE, fade);
        for (int i = 0; i < summon.arrivals().size(); i++) {
            Vec3 arrival = summon.arrivals().get(i).add(0, 0.07, 0);
            double arrivalAge = age - (3 + i);
            Vec3 start = ground.add(0, 0.51, 0);
            Vec3 lead = start.lerp(arrival, ease(age / (4 + i)));
            helix(layers, start, lead, 0.20, 1.18, age + i * 1.6, SOUL_BLUE, SOUL_WHITE, fade, 24);
            if (arrivalAge < 0) continue;
            sigil(layers, arrival, 0.9, 5, -age, SOUL_BLUE, SOUL_WHITE, fade * 0.68);
            column(layers, arrival, 4, 0.21, age + i, SOUL_BLUE, SOUL_WHITE, fade(arrivalAge, 19), false);
        }
    }

    static void launch(Layers layers, PounceLaunch launch, double age) {
        Vec3 ground = launch.feet().add(0, 0.07, 0);
        int color = formColor(launch.form()), light = formLight(launch.form());
        waves(layers, ground, age, 3.4, color, light, 2, 2);
        Vec3 side = UP.cross(launch.direction()).normalize();
        for (int wing : new int[]{-1, 1}) {
            for (int plume = 1; plume <= 3; plume++) {
                Vec3 tip = ground.add(side.scale(wing * (0.6 + plume * 0.46)))
                        .add(launch.direction().scale(0.45 + plume * 0.17))
                        .add(0, (0.45 + plume * 0.34) * ease((age + 2) / 6), 0);
                helix(layers, ground, tip, 0.20, 0.18, age + plume, color, light, fade(age, 13) * 0.73, 12);
            }
        }
    }

    static void impact(Layers layers, PounceImpact impact, double age) {
        Vec3 ground = impact.feet().add(0, 0.077, 0);
        WerewolfForm form = impact.form();
        int color = formColor(form), light = formLight(form);
        double radius = impact.radius() * (form == WerewolfForm.BEAST ? 1.20 : 1.12);
        double fade = fade(age, 18), progress = ease((age + 1) / 14);
        waves(layers, ground, age, radius, color, light, 2, 2.6);
        if (form == WerewolfForm.QUADRUPED) {
            windCross(layers, ground, radius * progress, age, color, light, fade);
        } else {
            dome(layers, ground, radius * progress, radius * 0.48 * progress, color, light, fade);
            fissures(layers.glow(), ground, radius * ease((age + 2.0) / 9),
                    form == WerewolfForm.BEAST ? 12 : 9, light, fade(age, 24) * 0.78);
        }
    }

    static void transform(Layers layers, Vec3 feet, Transform transform, double age, boolean firstPerson) {
        Vec3 ground = feet.add(0, 0.07, 0);
        WerewolfForm form = transform.to();
        int color = formColor(form), light = formLight(form);
        double fade = fade(age, 24), growth = ease((age + 1) / 6);
        if (transform.cause() == TransformCause.FULL_MOON) {
            sigil(layers, ground, 5.7 * growth, 8, age, 0x667BE8, 0xFFE0EC, fade);
            orb(layers, ground.add(0, 5, 0), 1.85 * growth, age, 0xAA88C8, 0xFDE4F0, fade, 3);
            column(layers, ground, 8.5, 0.86, age, 0x7C95FF, 0xEFF5FF, fade, firstPerson);
            waves(layers, ground, age, 6.2, 0x6787EB, 0xE9EFFF, 2, 3);
            return;
        }
        switch (form) {
            case WEREWOLF -> {
                sigil(layers, ground, 3.6 * growth, 6, age, color, light, fade);
                helix(layers, feet, feet.add(0, 4.4, 0), firstPerson ? 1.65 : 0.94, 0,
                        age * 1.55, color, light, fade, 36);
                waves(layers, ground, age, 4, color, light, 2, 3);
            }
            case QUADRUPED -> {
                windCross(layers, ground, 3.8 * growth, age, color, light, fade);
                ring(layers.glow(), ground.add(0, 1.35 * fade, 0), 0.34 + 2.65 * fade,
                        0.23, light, fade * 0.78);
            }
            case BEAST -> {
                sigil(layers, ground, 5 * growth, 8, -age * 1.8, color, light, fade);
                column(layers, ground, 12, 0.82, age * 1.4, color, light, fade(age, 20), firstPerson);
                dome(layers, ground, 5.5 * growth, 1.50 * growth, color, light, fade(age, 17));
            }
            case HUMAN -> {
                ring(layers.aura(), ground.add(0, 1.24 * growth, 0), 0.19 + 2.4 * fade,
                        0.56 * fade, color, fade * 0.38);
                ring(layers.glow(), ground.add(0, 0.28 + 0.65 * growth, 0), 0.11 + 2.2 * fade,
                        0.23 * fade, light, fade * 0.74);
                helix(layers, ground, feet.add(0, 2.2, 0), 1.45 * fade, 0, -age, color, light, fade, 24);
            }
        }
    }

    private static void windCross(Layers layers, Vec3 ground, double radius, double age, int color, int light, double fade) {
        ring(layers.aura(), ground, radius, 0.60, color, fade * 0.33);
        for (int i = 0; i < 4; i++) {
            double heading = TAU * i / 4 + age * 0.09;
            Vec3 from = radial(ground, radius * 0.32, heading - 0.22, 0.03);
            Vec3 to = radial(ground, radius, heading + 0.25, 0.13);
            beam(layers.glow(), from, to, 0.22, light, 0, fade * 0.90);
            glint(layers.glow(), to, 0.24, light, fade);
        }
    }

    static void waves(Layers layers, Vec3 ground, double age, double radius,
                      int color, int light, int count, double spacing) {
        for (int i = 0; i < count; i++) {
            double time = age - i * spacing;
            if (time < 0 || time >= 17) continue;
            double spread = ease((1 + time) / 17);
            double fade = fade(time, 17);
            Vec3 center = ground.add(0, i * 0.065, 0);
            double waveRadius = Math.max(0.16, radius * spread * (1 - i * 0.11));
            ring(layers.aura(), center, waveRadius, 0.56 * fade, color, 0.33 * fade);
            ring(layers.glow(), center, waveRadius, 0.11 + 0.16 * fade, light, fade * 0.76);
        }
    }

    static void shards(Mesh glow, Vec3 center, double age, double radius, double spread, int light, int count, int duration) {
        double fade = fade(age, duration);
        for (int i = 0; i < count; i++) {
            double heading = i * 2.39996323;
            double height = -0.9 + 1.8 * ((i * 7) % count) / Math.max(1, count - 1);
            double distance = radius + spread * ease(age / duration) * (0.62 + 0.38 * Math.cos(i * 3.7));
            Vec3 point = radial(center, distance * Math.sqrt(1 - height * height), heading, height * distance);
            glint(glow, point, 0.09 + 0.09 * (0.5 + 0.5 * Math.cos(i * 13 + age)), light, fade * 0.85);
        }
    }

    static double fade(double age, double duration) {
        return Mth.clamp(1 - age / duration, 0, 1);
    }

    static double ease(double amount) {
        double x = Mth.clamp(amount, 0, 1);
        return 1 - (1 - x) * (1 - x);
    }

    private ClientSkillScenes() {}
}

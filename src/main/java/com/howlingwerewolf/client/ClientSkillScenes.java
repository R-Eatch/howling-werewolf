/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.ClawSlashTrail;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.client.vfx.VfxTuning;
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
    static final int CLAW_TICKS = com.howlingwerewolf.client.vfx.VfxTuning.CLAW_TICKS;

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

    // A broken air front. The narrow ridgeline oscillates like a voice print, then settles into dust.
    static void howlWaves(Layers layers, SeismicHowl howl, double age, boolean firstPerson) {
        double t = age / VfxTuning.HOWL_WAVE_TICKS;
        if (t >= 1.35) return;
        double radius = VfxTuning.howlRadius(howl.radius(), age);
        if (firstPerson && radius < 1.25) return;
        double fade = 1 - Mth.clamp((t - 0.60) / 0.75, 0, 1);
        double amplitude = switch (howl.form()) {
            case BEAST -> 0.42;
            case QUADRUPED -> 0.15;
            default -> 0.26;
        };
        Vec3 origin = howl.feet().add(0, 0.055, 0);
        int ink = formColor(howl.form()), edge = formLight(howl.form());
        for (int i = 0; i < 12; i++) {
            double start = TAU * i / 12 + 0.035 * Math.sin(i * 7.0);
            double span = 0.32 + 0.14 * Math.pow(Math.sin(i * 1.9), 2);
            Vec3 lastFoot = radial(origin, radius, start, 0), lastPeak = lastFoot;
            for (int j = 1; j <= 9; j++) {
                double angle = start + span * j / 9;
                double taper = Math.sin(Math.PI * j / 9);
                double voice = 0.55 + 0.25 * Math.sin(angle * 31 - age * 0.84)
                        + 0.20 * Math.sin(angle * 73 + age * 0.29);
                double height = taper * (0.06 + amplitude * voice * fade);
                Vec3 foot = radial(origin, radius, angle, 0);
                Vec3 peak = radial(origin, radius - height * 0.86, angle, height);
                int base = tint(ink, fade * 0.28);
                layers.aura().quad(lastFoot, foot, peak, lastPeak, base, base, tint(edge, 0), tint(edge, 0));
                lastFoot = foot;
                lastPeak = peak;
            }
            crescent(layers.aura(), origin, EAST, SOUTH, radius, 0.064, start, span, edge, fade * 0.47, 9);
        }
    }

    static void moonblood(Layers layers, Vec3 feet, double age, boolean firstPerson) {
        double duration = com.howlingwerewolf.client.vfx.VfxTuning.MOONBLOOD_BURST_DURATION;
        double shatter = com.howlingwerewolf.client.vfx.VfxTuning.MOONBLOOD_SHATTER_TICK;
        double fade = fade(age, duration);
        Vec3 ground = feet.add(0, 0.075, 0);
        double growth = 0.30 + 0.70 * ease(age / 10);
        moonPhase(layers, ground, 4.5 * growth, age * 0.048, CRIMSON, BLOOD_WHITE, fade);
        groundGouges(layers, ground.add(0, 0.025, 0), Vec3.directionFromRotation(0, 26), 4,
                3.8 * growth, 0.58 * growth, DARK_BLOOD, SCARLET, fade * 0.85);
        waves(layers, ground, age, 5.9, CRIMSON, SCARLET, 4, 2.8);
        column(layers, ground, 14, 0.77, age, CRIMSON, BLOOD_WHITE, fade(age, 88), firstPerson);
        Vec3 moon = feet.add(0, 3.65, 0);
        if (age < shatter) {
            moonOrb(layers, moon, 0.80 + 0.38 * ease(age / 14), age, CRIMSON, BLOOD_WHITE, fade(age, shatter + 2));
        } else {
            shards(layers.glow(), moon, age - shatter, 0.8, 3.4, SCARLET, 28, (int) (duration - shatter));
        }
    }

    static void resonance(Layers layers, MoonbloodResonance link, double age, boolean firstPerson) {
        double fade = fade(age, 22);
        moonPhase(layers, link.feet().add(0, 0.08, 0), 1.48, age * 0.10, CRIMSON, BLOOD_WHITE, fade * 0.84);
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
        slashArcs(layers, slash, strike, 3, width * 1.38, height * 0.60, -0.72, height * 0.15,
                CRIMSON, SCARLET, BLOOD_WHITE, 0, false, tearFade, ease((strikeAge + 0.8) / 1.9), null);
        ring(layers.glow(), slash, side, UP, width * (0.48 + ease(strikeAge / 7)),
                0.13, SCARLET, tearFade * 0.72, 32);
    }

    static void clawStrike(Layers layers, ClawStrike strike, Vec3 center, double targetWidth, double age, int casterId) {
        boolean beast = strike.form() == WerewolfForm.BEAST;
        boolean quadruped = strike.form() == WerewolfForm.QUADRUPED;
        boolean sweep = strike.has(ClawStrike.LONG_CLAWS);
        boolean critical = strike.has(ClawStrike.CRITICAL);
        boolean blood = strike.has(ClawStrike.MOONBLOOD);
        boolean reversed = strike.has(ClawStrike.REVERSE);
        double halfSpan = (beast ? 1.25 : quadruped ? 0.79 : 0.98) + Math.min(targetWidth * 0.21, 0.40);
        if (sweep) halfSpan += 0.89;
        double strength = critical ? 1.14 : 1.0;
        double tilt = (reversed ? 1 : -1) * (sweep ? 0.33 : 0.75)
                + Math.sin(strike.targetId() * 7.3 + casterId * 0.71 + center.x * 1.9) * 0.13;
        int base = beast ? 0x660D59 : quadruped ? 0x428884 : 0x5D8DB1;
        int blade = beast || blood ? SCARLET : quadruped ? 0xA5F4EA : 0xC8E9FF;
        int tip = critical ? 0xFFF0B9 : beast || blood ? 0xFFB2BF : 0xEAFBFF;
        if (blood) base = beast ? 0x7A1031 : CRIMSON;
        Vec3 direction = strike.direction();
        Vec3 face = center.subtract(direction.scale(Mth.clamp(targetWidth * 0.55, 0.30, 0.94)));
        ClawSlashTrail trail = HWClientConfig.enhancedCombatAnimation() ? ClawSlashTrail.atTarget(strike, center, targetWidth) : null;
        double opacity = fade(age, CLAW_TICKS);
        double u = Mth.clamp(age / (CLAW_TICKS * .34), 0, 1);
        slashArcs(layers, face, direction, beast ? 4 : 3, halfSpan * strength, sweep ? 0.43 : 0.36,
                tilt, beast ? 0.19 : 0.105, base, blade, tip,
                strike.has(ClawStrike.FIRE_CLAWS) ? 0xFF9B28 : 0, reversed, opacity,
                trail == null ? ease((age + 0.72) / 2.05) : u * u * (3 - 2 * u), trail);
    }

    private static void slashArcs(Layers layers, Vec3 center, Vec3 strike, int count, double span, double bend,
                                  double tilt, double width, int base, int blade, int highlight, int flame,
                                  boolean reversed, double opacity, double revealed, ClawSlashTrail trail) {
        Vec3 across = UP.cross(strike).normalize();
        Vec3 along = across.scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
        Vec3 normal = across.scale(-Math.sin(tilt)).add(0, Math.cos(tilt), 0);
        if (reversed) along = along.scale(-1);
        if (trail != null) {
            normal = trail.transverse();
            width = trail.width();
        }
        for (int claw = 0; claw < count; claw++) {
            double offset = claw - (count - 1) * 0.5;
            Vec3 root = center.add(normal.scale(offset * width * 1.9));
            double length = span * (1 - Math.abs(offset) * 0.09);
            Vec3 previous = trail == null ? root.add(along.scale(-length)) : trail.point(0, offset);
            double previousWidth = 0;
            for (int i = 1; i <= 16; i++) {
                double progress = Math.min(revealed, i / 16.0);
                double taper = Math.sin(Math.PI * progress);
                Vec3 point = trail != null ? trail.point(progress, offset) : root.add(along.scale((2 * progress - 1) * length))
                        .add(normal.scale(taper * bend)).subtract(strike.scale(taper * bend * 0.68));
                double nextWidth = width * taper;
                feather(layers.aura(), previous, point, normal.scale(previousWidth), normal.scale(nextWidth),
                        2.8, base, base, opacity * previousWidth / width, opacity * taper);
                feather(layers.glow(), previous, point, normal.scale(previousWidth), normal.scale(nextWidth),
                        1.40, blade, blade, opacity * previousWidth / width * 0.78, opacity * taper * 0.78);
                feather(layers.glow(), previous, point, normal.scale(previousWidth), normal.scale(nextWidth),
                        0.44, highlight, highlight, opacity * previousWidth / width * 0.83, opacity * taper * 0.83);
                if (flame != 0) {
                    Vec3 a = previous.add(normal.scale(previousWidth * 0.79));
                    Vec3 b = point.add(normal.scale(nextWidth * (0.85 + 0.21 * Math.sin(i * 2.9 + claw))));
                    feather(layers.glow(), a, b, normal.scale(previousWidth), normal.scale(nextWidth), 0.82,
                            flame, flame, opacity * previousWidth / width * 0.81, opacity * taper * 0.81);
                }
                previous = point;
                previousWidth = nextWidth;
                if (progress >= revealed) break;
            }
        }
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
        groundGouges(layers, ground, EAST, 3, radius * 0.97, 0.15, DARK_BLOOD, SCARLET, opacity * 0.72);
    }

    static void summon(Layers layers, WolfSpiritSummon summon, double age) {
        Vec3 ground = summon.feet().add(0, 0.08, 0);
        double fade = fade(age, 30);
        double size = 3.0 * (0.40 + 0.60 * ease(age / 6));
        ring(layers.aura(), ground, size, 0.37, SOUL_BLUE, fade * 0.62);
        moonPhase(layers, ground, size, -age * 0.073, SOUL_BLUE, SOUL_WHITE, fade);
        for (int i = 0; i < summon.arrivals().size(); i++) {
            Vec3 arrival = summon.arrivals().get(i).add(0, 0.07, 0);
            double arrivalAge = age - (3 + i);
            Vec3 start = ground.add(0, 0.51, 0);
            spiritRush(layers, start, arrival, ease(age / (4 + i)), fade, i);
            if (arrivalAge < 0) continue;
            waves(layers, arrival, arrivalAge, 2.55, SOUL_BLUE, SOUL_WHITE, 2, 2.7);
            helix(layers, arrival, arrival.add(0, 2.2, 0), 0.74, 0.36, age + i, SOUL_BLUE, SOUL_WHITE,
                    fade(arrivalAge, 21) * 0.83, 22);
        }
    }

    private static void spiritRush(Layers layers, Vec3 start, Vec3 arrival, double progress, double opacity, int index) {
        Vec3 forward = arrival.subtract(start).multiply(1, 0, 1).normalize();
        Vec3 side = UP.cross(forward);
        Vec3 previous = start;
        for (int i = 1; i <= 16; i++) {
            double t = i * progress / 16.0;
            double arch = Math.sin(t * Math.PI);
            Vec3 point = start.lerp(arrival, t).add(side.scale(arch * (index % 2 == 0 ? 0.84 : -0.84)))
                    .add(0, arch * 1.80, 0);
            beam(layers.aura(), previous, point, 0.37, SOUL_BLUE, opacity * t * 0.46, opacity * t * 0.59);
            beam(layers.glow(), previous, point, 0.105, SOUL_WHITE, opacity * t * 0.63, opacity * t * 0.81);
            previous = point;
        }
        if (progress > 0.02 && progress < 0.999) {
            Vec3 muzzle = previous.add(forward.scale(0.48)).add(0, -0.04, 0);
            int core = tint(SOUL_WHITE, opacity * 0.85), tail = tint(SOUL_BLUE, 0);
            for (int sideIndex : new int[]{-1, 1}) {
                Vec3 cheek = previous.add(side.scale(sideIndex * 0.24));
                Vec3 ear = cheek.subtract(forward.scale(0.13)).add(0, 0.43, 0);
                layers.glow().triangle(muzzle, cheek, ear, core, core, tail);
                beam(layers.glow(), cheek, muzzle, 0.09, SOUL_WHITE, opacity * 0.58, opacity);
            }
        }
    }

    static void launch(Layers layers, PounceLaunch launch, double age) {
        Vec3 ground = launch.feet().add(0, 0.07, 0);
        int color = formColor(launch.form()), light = formLight(launch.form());
        double heading = Math.atan2(launch.direction().z, launch.direction().x);
        moonPhase(layers, ground, 0.5 + 2.8 * ease(age / 10), heading - 0.70, color, light, fade(age, 15));
        waves(layers, ground, age, 3.4, color, light, 1, 2);
    }

    static void impact(Layers layers, PounceImpact impact, double age) {
        Vec3 ground = impact.feet().add(0, 0.077, 0);
        WerewolfForm form = impact.form();
        int color = formColor(form), light = formLight(form);
        double radius = impact.radius() * (form == WerewolfForm.BEAST ? 1.20 : 1.12);
        double fade = fade(age, 18), progress = ease((age + 1) / 14);
        waves(layers, ground, age, radius, color, light, 2, 2.6);
        double rise = form == WerewolfForm.QUADRUPED ? 0.24 : 0.48;
        dome(layers, ground, radius * progress, radius * rise * progress, color, light, fade);
        groundGouges(layers, ground, new Vec3(0.63, 0, 0.78), form == WerewolfForm.BEAST ? 4 : 3,
                radius * ease((age + 2.0) / 9), radius * 0.13, color, light, fade(age, 24) * 0.88);
    }

    static void transform(Layers layers, Vec3 feet, Vec3 heading, Transform transform, double age, boolean firstPerson) {
        Vec3 ground = feet.add(0, 0.07, 0);
        WerewolfForm form = transform.to();
        int color = formColor(form), light = formLight(form);
        double total = FormTransitionTiming.worldEffectTicks(transform.from(), transform.to());
        double fade = fade(age, total), growth = ease((age + 1) / 6);
        if (transform.cause() == TransformCause.FULL_MOON) {
            moonPhase(layers, ground, 4.9 * growth, age * 0.062, 0x667BE8, 0xFFE0EC, fade);
            orb(layers, ground.add(0, 5, 0), 1.85 * growth, age, 0xAA88C8, 0xFDE4F0, fade, 0);
            column(layers, ground, 8.5, 0.86, age, 0x7C95FF, 0xEFF5FF, fade, firstPerson);
            waves(layers, ground, age, 6.2, 0x6787EB, 0xE9EFFF, 2, 3);
            return;
        }
        switch (form) {
            case WEREWOLF -> {
                moonPhase(layers, ground, 3.4 * growth, age * 0.065, color, light, fade);
                helix(layers, feet, feet.add(0, 4.4, 0), firstPerson ? 1.65 : 0.94, 0,
                        age * 1.55, color, light, fade, 36);
                waves(layers, ground, age, 4, color, light, 2, 3);
            }
            case QUADRUPED -> {
                Vec3 front = ground.add(heading.scale(1.7 * growth));
                double yaw = Math.atan2(heading.z, heading.x);
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 origin = front.add(UP.cross(heading).scale(i * 0.45));
                    crescent(layers.aura(), origin, EAST, SOUTH, 2.8 * growth, 0.66,
                            yaw + i * 0.54 - 0.74, 1.48, color, fade, 19);
                    crescent(layers.glow(), origin, EAST, SOUTH, 2.8 * growth, 0.15,
                            yaw + i * 0.54 - 0.74, 1.48, light, fade, 19);
                }
            }
            case BEAST -> {
                groundGouges(layers, ground, heading, 3, 5.1 * growth, 0.69 * growth, color, light, fade);
                column(layers, ground, 12, 0.82, age * 1.4, color, light, fade(age, total * 0.85), firstPerson);
                dome(layers, ground, 5.5 * growth, 1.50 * growth, color, light, fade(age, total * 0.75));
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

    static void moonPhase(Layers layers, Vec3 ground, double radius, double rotation,
                          int color, int light, double opacity) {
        for (int i = 0; i < 2; i++) {
            double angle = rotation + i * Math.PI + 0.18;
            crescent(layers.aura(), ground, EAST, SOUTH, radius, radius * 0.32, angle,
                    2.70, color, opacity * 0.86, 28);
            crescent(layers.glow(), ground.add(0, 0.022, 0), EAST, SOUTH, radius * 1.045,
                    radius * 0.065, angle, 2.70, light, opacity * 0.86, 28);
        }
    }

    private static void moonOrb(Layers layers, Vec3 moon, double size, double age, int color, int light, double opacity) {
        orb(layers, moon, size, age, color, light, opacity, 0);
        for (int i = 0; i < 2; i++) {
            double angle = age * (i == 0 ? 0.11 : -0.13) + i * Math.PI;
            Vec3 horizontal = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 tilt = UP.scale(0.47).add(UP.cross(horizontal).scale(i == 0 ? 0.88 : -0.88));
            crescent(layers.glow(), moon, horizontal, tilt, size * (1.34 + i * 0.21), 0.095,
                    angle, 3.1, i == 0 ? light : SCARLET, opacity * 0.84, 24);
        }
    }

    private static void groundGouges(Layers layers, Vec3 center, Vec3 heading, int count, double length,
                                     double spacing, int color, int light, double opacity) {
        Vec3 forward = heading.multiply(1, 0, 1).normalize();
        Vec3 side = UP.cross(forward);
        for (int claw = 0; claw < count; claw++) {
            double offset = claw - (count - 1) * 0.5;
            Vec3 base = center.add(side.scale(offset * spacing)).subtract(forward.scale(length * 0.54));
            Vec3 previous = base;
            double last = 0;
            for (int step = 1; step <= 11; step++) {
                double t = step / 11.0, taper = Math.sin(t * Math.PI);
                double ragged = Math.sin(step * 2.34 + claw * 3.1) * spacing * 0.21;
                Vec3 point = base.add(forward.scale(t * length * (1 - Math.abs(offset) * 0.08)))
                        .add(side.scale((offset * (t * 0.64 + taper * 0.18) + taper * 0.51) * spacing
                                + ragged * taper)).add(0, t * 0.026, 0);
                feather(layers.aura(), previous, point, side.scale(last), side.scale(taper), spacing * 0.66,
                        color, color, opacity * last, opacity * taper);
                feather(layers.glow(), previous, point, side.scale(last), side.scale(taper), spacing * 0.19,
                        light, light, opacity * last * 0.79, opacity * taper * 0.79);
                previous = point;
                last = taper;
            }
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

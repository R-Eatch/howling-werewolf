/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.ClawSlashTrail;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;
import static com.howlingwerewolf.client.vfx.VfxMath.*;

/**
 * Combat Skill Enhanced VFX (Claw Strikes, Moonblood Surge/Resonance/Orbits/Crash, Bloody Bite,
 * Wound Marks, and Wolf Spirit Summon). Preserved cleanly as a decoupled module.
 */
public final class CombatVfx {
    public static final int CLAW_TICKS = VfxTuning.CLAW_TICKS;

    public static void seismicHowl(Matrix4f vp, Vec3 cam, Layers layers, SeismicHowl howl, double age, boolean firstPerson) {
        int color = formColor(howl.form()), light = formLight(howl.form());
        double f = fade(age, VfxTuning.HOWL_DURATION);
        double t = age / VfxTuning.HOWL_WAVE_TICKS;
        double radius = 0.45 + (howl.radius() - 0.45) * ease(t);
        Vec3 ground = howl.feet().add(0, 0.065, 0);
        Vec3 throat = howl.feet().add(0, howl.eyeHeight(), 0);
        double pulse = f * (0.83 - 0.17 * Math.cos(age * TAU / 10));
        drawGroundSigil(vp, cam, ground, howl.radius() * (0.29 + 0.21 * ease(age / 6)), -age * 0.052,
                age / 20, pulse, age / VfxTuning.HOWL_DURATION, SIGIL_VORTEX, color, 0.0, light, 1.0);
        drawGroundSigil(vp, cam, ground.add(0, 0.022, 0), radius, 0.0, age / 20, f * 0.7,
                ease(t), SIGIL_FRACTURE, color, 1.2, light, 1.0);
        if (t < 1) {
            drawDomeShell(vp, cam, ground, radius, (1.1 + howl.eyeHeight()) * (1 - 0.75 * t),
                    age / 20, (firstPerson ? 0.22 : 0.55) * (1 - t), t, color, light, false);
            if (HWClientConfig.skillScreenEffects()) {
                SkillPostFrame.addShockwave(throat, radius, (firstPerson ? 0.38 : 0.76) * (1 - t), 0.07, 0.52, 0);
            }
        }
        if (!firstPerson) {
            Vec3 crest = throat.add(0, 1.1 + 0.46 * ease(age / 10), 0);
            drawCelestial(vp, cam, crest, 0.52 + 0.19 * pulse, age / 20, f,
                    age / VfxTuning.HOWL_DURATION, CELESTIAL_FULLMOON, color, pulse, light, 0.52);
            orbitRing(layers.glow(), crest, 0.88, age, 0.3, 0.52, light, f);
            if (age < 17) shards3D(layers.glow(), throat, age, 0.65, howl.radius() * 0.63, color, light, 18, 17);
        }
        SkillPostFrame.addLight(throat, howl.radius() * 1.38, light, pulse * (firstPerson ? 0.44 : 0.86));
    }

    public static void moonbloodBurst(Matrix4f vp, Vec3 cam, Layers layers, Vec3 feet, double age, boolean firstPerson) {
        double duration = VfxTuning.MOONBLOOD_BURST_DURATION;
        double shatterTick = VfxTuning.MOONBLOOD_SHATTER_TICK;
        double shatterDur = duration - shatterTick;
        double timeSec = age / 20.0;
        double f = fade(age, duration);
        double growth = 0.28 + 0.72 * ease(age / 10.0);
        double breath = 0.90 + 0.10 * Math.sin(age * 0.22);
        double climaxKick = age >= shatterTick ? 0.22 * fade(age - shatterTick, 16.0) : 0.0;
        Vec3 ground = feet.add(0.0, 0.065, 0.0);

        drawGroundSigil(vp, cam, ground, 5.1 * growth * (1.0 + 0.04 * climaxKick), age * 0.032, timeSec,
                Math.min(1.0, f * (0.94 * breath + climaxKick)), age / duration,
                SIGIL_ASTROLABE, CRIMSON, 0.0, BLOOD_WHITE, 1.0);
        drawGroundSigil(vp, cam, ground.add(0.0, 0.025, 0.0), 4.3 * growth, 0.45, timeSec,
                Math.min(1.0, f * (0.86 * breath + climaxKick)), ease(age / 12.0),
                SIGIL_FRACTURE, CRIMSON, 1.3, SCARLET, 1.0);

        double pillarFade = fade(age, 88.0);
        if (pillarFade > 0.01) {
            double pillarPulse = 0.86 + 0.14 * Math.sin(age * 0.26) + 0.25 * climaxKick;
            drawEnergyPillar(vp, cam, ground, 0.82 * (0.94 + 0.08 * Math.sin(age * 0.20)), 0.44, 16.0, timeSec,
                    Math.min(0.95, pillarFade * 0.72 * pillarPulse),
                    CRIMSON, BLOOD_WHITE, firstPerson, layers.viewForward());
        }

        Vec3 moon = feet.add(0.0, 3.65, 0.0);
        if (age < shatterTick) {
            double orbFade = fade(age, shatterTick + 2.0);
            double collapse = smooth(shatterTick - 12.0, shatterTick - 0.5, age);
            double rad = (0.78 + 0.48 * ease(age / 14.0) + 0.06 * Math.sin(age * 0.24)) * (1.0 - 0.52 * collapse);
            drawCelestial(vp, cam, moon, rad, timeSec * 1.15, orbFade, collapse,
                    CELESTIAL_BLOODMOON, CRIMSON, 0.42 + 0.58 * collapse, BLOOD_WHITE, 0.85 * (1.0 - collapse));
            SkillPostFrame.addGodRay(moon, orbFade * (0.95 + 0.20 * Math.sin(age * 0.22)));
        } else {
            double shatterAge = age - shatterTick;
            double shatterFade = fade(shatterAge, shatterDur);
            drawDomeShell(vp, cam, moon.add(0.0, -0.4, 0.0), 0.7 + 4.8 * ease(shatterAge / 16.0),
                    0.7 + 3.4 * ease(shatterAge / 16.0), timeSec, shatterFade * 0.80, shatterAge / shatterDur,
                    CRIMSON, BLOOD_WHITE, false);
            shards3D(layers.glow(), moon, shatterAge, 0.7, 4.6, SCARLET, BLOOD_WHITE, 34, (int) shatterDur);
        }

        double lightStrength = f * (1.35 * breath + 0.55 * climaxKick);
        SkillPostFrame.addLight(feet.add(0.0, 2.2, 0.0), 19.0, SCARLET, lightStrength);
        if (age < 22.0) {
            double wProg = ease(age / 22.0);
            SkillPostFrame.addShockwave(feet.add(0.0, 1.2, 0.0), 1.0 + 13.5 * wProg,
                    fade(age, 22.0) * 1.10, 0.085, 1.0, 0);
        }
        if (age >= 34.0 && age < 54.0) {
            double mAge = age - 34.0;
            SkillPostFrame.addShockwave(feet.add(0.0, 1.2, 0.0), 1.0 + 10.5 * ease(mAge / 20.0),
                    fade(mAge, 20.0) * 0.65, 0.065, 0.75, 0);
        }
        if (age >= shatterTick - 1.0 && age < shatterTick + 22.0) {
            double sAge = age - (shatterTick - 1.0);
            SkillPostFrame.addShockwave(moon, 0.8 + 12.5 * ease(sAge / 23.0),
                    fade(sAge, 23.0) * 1.15, 0.080, 0.95, 0);
        }
    }

    public static void moonbloodResonance(Matrix4f vp, Vec3 cam, MoonbloodResonance link, double age, boolean firstPerson) {
        double timeSec = age / 20.0;
        double f = fade(age, 22.0);
        drawGroundSigil(vp, cam, link.feet().add(0.0, 0.07, 0.0), 1.85, age * 0.09, timeSec, f * 0.90, age / 22.0,
                SIGIL_VORTEX, CRIMSON, 0.0, BLOOD_WHITE, 0.0);

        Vec3 from = link.from();
        if (firstPerson) {
            double dist = from.distanceTo(link.to());
            from = from.lerp(link.to(), Math.min(0.5, 1.35 / Math.max(0.01, dist)));
        }
        List<Vec3> spine = buildArcSpine(from, link.to(), 0.58, 0.24, age * 0.12, 22);
        drawCrossedStream(vp, cam, spine, 0.34, timeSec, f * 0.92, age / 22.0, SLASH_HELIX, CRIMSON, 0.0, BLOOD_WHITE, 0.0);
        SkillPostFrame.addLight(link.to(), 7.5, SCARLET, f * 0.65);
    }

    public static void moonbloodOrbits(Matrix4f vp, Vec3 cam, Layers layers, Vec3 feet, double width, double height, double time, boolean emitLight) {
        Vec3 center = feet.add(0.0, height * 0.54, 0.0);
        double rad = Math.max(0.70, width * 0.84);
        drawGroundSigil(vp, cam, feet.add(0.0, 0.045, 0.0), rad * 1.25, time * 0.05, time / 20.0, 0.42, 0.5,
                SIGIL_VORTEX, CRIMSON, 0.0, SCARLET, 0.0);
        orbitRing(layers.glow(), center, rad, time, 0.0, 0.72, SCARLET, 0.56);
        orbitRing(layers.glow(), center, rad * 1.16, -time * 1.32, 1.7, -0.62, BLOOD_WHITE, 0.44);
        if (emitLight) {
            SkillPostFrame.addLight(center, 6.8, CRIMSON, 0.34 + 0.10 * Math.sin(time * 0.24));
        }
    }

    public static void moonbloodCrash(Matrix4f vp, Vec3 cam, Layers layers, MoonbloodCrash crash, double age) {
        double timeSec = age / 20.0;
        double f = fade(age, 19.0);
        double spread = ease(age / 16.0);
        Vec3 ground = crash.feet().add(0.0, 0.06, 0.0);

        drawGroundSigil(vp, cam, ground, 1.0 + 2.8 * spread, -age * 0.05, timeSec, f * 0.75, age / 19.0,
                SIGIL_VORTEX, 0x627388, 0.0, FROST, 0.0);
        drawDomeShell(vp, cam, ground, 0.55 + 2.9 * spread, 0.35 + 1.35 * spread,
                timeSec, f * 0.88, age / 19.0, 0x6E829B, FROST, true);
        shards3D(layers.glow(), crash.feet().add(0.0, crash.height() * 0.52, 0.0), age, 0.55, 2.9, FROST, 0xFFFFFF, 24, 19);
        SkillPostFrame.addLight(crash.feet().add(0.0, 1.0, 0.0), 9.5, FROST, f * 0.65);
    }

    public static void bloodyBite(Matrix4f vp, Vec3 cam, Vec3 center, Vec3 strike, double width, double height, double age) {
        double timeSec = age / 20.0;
        double close = ease(age / 3.0);
        double f = fade(Math.max(0.0, age - 3.0), 7.5);
        double gap = 0.055 + height * 0.54 * (1.0 - close);
        Vec3 side = UP.cross(strike).normalize();
        Vec3 face = center.subtract(strike.scale(width * 0.52));
        double snapFlare = age >= 2.6 && age < 6.0 ? fade(Math.abs(age - 3.2), 2.8) : 0.0;

        drawBiteJaws(vp, cam, face, side, strike, width, height, gap, timeSec, f, snapFlare, CRIMSON, BLOOD_WHITE);

        if (age < 2.8) return;
        double strikeAge = age - 2.8;
        double tearFade = fade(strikeAge, 7.2);
        Vec3 slashOrigin = face.subtract(strike.scale(0.10));
        drawClawArcs(vp, cam, slashOrigin, strike, 3, width * 1.48, height * 0.64, -0.68, height * 0.22,
                CRIMSON, BLOOD_WHITE, 0.0, 0.90, false, tearFade, strikeAge / 7.2, timeSec);
        drawSigil(vp, cam, slashOrigin, side, UP, width * (0.65 + 1.15 * ease(strikeAge / 6.5)),
                timeSec, tearFade * 0.85, strikeAge / 7.2, SIGIL_VORTEX, CRIMSON, 0.0, BLOOD_WHITE, 0.0);

        SkillPostFrame.addLight(slashOrigin, 9.0, SCARLET, tearFade * 1.15);
        SkillPostFrame.addShockwave(slashOrigin, 0.4 + 4.8 * ease(strikeAge / 6.5),
                tearFade * 0.85, 0.065, 0.78, 0);
    }

    public static void woundMark(Matrix4f vp, Vec3 cam, Vec3 feet, double width, double time, boolean poisoned) {
        double rad = Math.max(0.45, width * 0.74);
        double op = 0.65 + 0.20 * Math.sin(time * 0.18);
        drawGroundSigil(vp, cam, feet.add(0.0, 0.042, 0.0), rad, time * 0.03, time / 20.0, op, 0.5,
                SIGIL_WOUND, CRIMSON, 0.0, SCARLET, poisoned ? 1.0 : 0.0);
    }

    public static void clawStrike(Matrix4f vp, Vec3 cam, ClawStrike strike, Vec3 center, double targetWidth, double age, int casterId) {
        boolean beast = strike.form() == WerewolfForm.BEAST;
        boolean quadruped = strike.form() == WerewolfForm.QUADRUPED;
        boolean sweep = strike.has(ClawStrike.LONG_CLAWS);
        boolean critical = strike.has(ClawStrike.CRITICAL);
        boolean blood = strike.has(ClawStrike.MOONBLOOD);
        boolean fire = strike.has(ClawStrike.FIRE_CLAWS);
        boolean reversed = strike.has(ClawStrike.REVERSE);

        double halfSpan = (beast ? 1.42 : quadruped ? 0.88 : 1.10) + Math.min(targetWidth * 0.24, 0.45);
        if (sweep) halfSpan += 0.96;
        double strength = critical ? 1.18 : 1.0;
        double tilt = (reversed ? 1.0 : -1.0) * (sweep ? 0.31 : 0.74)
                + Math.sin(strike.targetId() * 7.3 + casterId * 0.71 + center.x * 1.9) * 0.14;

        int bladeCol = blood ? SCARLET : beast ? 0xB81D7A : quadruped ? 0x4CE8D8 : 0x6BB6FF;
        int coreCol = critical ? 0xFFF2BC : (beast || blood) ? 0xFFD0DB : 0xF0FDFF;
        double abyssTear = (beast ? 0.95 : 0.0) + (critical ? 0.65 : 0.0) + (blood ? 0.55 : 0.0);
        abyssTear = Mth.clamp(abyssTear, 0.0, 1.0);
        double flameStr = fire ? 1.0 : 0.0;

        Vec3 dir = strike.direction();
        Vec3 face = center.subtract(dir.scale(Mth.clamp(targetWidth * 0.52, 0.28, 0.90)));
        ClawSlashTrail trail = HWClientConfig.enhancedCombatAnimation() ? ClawSlashTrail.atTarget(strike, center, targetWidth) : null;
        if (trail != null) face = trail.center();
        double f = fade(age, CLAW_TICKS);
        double prog = Mth.clamp(age / CLAW_TICKS, 0.0, 1.0);
        double timeSec = age / 20.0;

        drawClawArcs(vp, cam, face, dir, beast ? 4 : 3, halfSpan * strength, sweep ? 0.48 : 0.39,
                tilt, beast ? 0.26 : 0.155, bladeCol, coreCol, flameStr, abyssTear, reversed, f, prog, timeSec, trail);

        if (beast || critical || blood || fire) {
            int lightCol = fire ? 0xFF8A28 : (blood || beast) ? SCARLET : coreCol;
            SkillPostFrame.addLight(face, beast ? 8.5 : 5.8, lightCol, f * (critical ? 0.95 : 0.65));
            if (age < 4.5 && (beast || critical)) {
                SkillPostFrame.addShockwave(face, 0.3 + 3.6 * ease(age / 4.5), f * 0.52, 0.055, 0.55, 2);
            }
        }
    }

    public static void drawClawArcs(
            Matrix4f vp, Vec3 cam, Vec3 center, Vec3 strike, int count, double span, double bend,
            double tilt, double halfWidth, int bladeCol, int coreCol, double flameStr, double abyssTear,
            boolean reversed, double opacity, double prog, double timeSec) {
        drawClawArcs(vp, cam, center, strike, count, span, bend, tilt, halfWidth, bladeCol, coreCol,
                flameStr, abyssTear, reversed, opacity, prog, timeSec, null);
    }

    private static void drawClawArcs(
            Matrix4f vp, Vec3 cam, Vec3 center, Vec3 strike, int count, double span, double bend,
            double tilt, double halfWidth, int bladeCol, int coreCol, double flameStr, double abyssTear,
            boolean reversed, double opacity, double prog, double timeSec, ClawSlashTrail trail) {
        Vec3 across = UP.cross(strike).normalize();
        Vec3 along = across.scale(Math.cos(tilt)).add(0.0, Math.sin(tilt), 0.0);
        Vec3 normal = across.scale(-Math.sin(tilt)).add(0.0, Math.cos(tilt), 0.0);
        if (reversed) along = along.scale(-1.0);

        if (trail != null) {
            normal = trail.transverse();
            halfWidth = trail.width() * 1.35;
        }
        int segs = 18;
        List<Vec3> spine = new ArrayList<>(segs + 1);
        List<Vec3> norms = new ArrayList<>(segs + 1);
        double[] widths = new double[segs + 1];

        for (int claw = 0; claw < count; claw++) {
            double offset = claw - (count - 1) * 0.5;
            Vec3 root = center.add(normal.scale(offset * halfWidth * 1.65));
            double length = span * (1.0 - Math.abs(offset) * 0.08);
            spine.clear();
            norms.clear();
            for (int i = 0; i <= segs; i++) {
                double u = i / (double) segs;
                double taper = Math.sin(Math.PI * u);
                Vec3 p = trail != null ? trail.point(u, offset) : root.add(along.scale((2.0 * u - 1.0) * length))
                        .add(normal.scale(taper * bend))
                        .subtract(strike.scale(taper * bend * 0.72));
                spine.add(p);
                norms.add(normal);
                widths[i] = halfWidth * (0.35 + 1.15 * taper);
            }
            drawSlashRibbon(vp, cam, spine, norms, widths, timeSec + claw * 0.13, opacity, prog,
                    SLASH_CLAW, bladeCol, flameStr, coreCol, abyssTear);
        }
    }

    public static void wolfSpiritSummon(Matrix4f vp, Vec3 cam, Layers layers, WolfSpiritSummon summon, double age) {
        double timeSec = age / 20.0;
        double f = fade(age, 30.0);
        Vec3 ground = summon.feet().add(0.0, 0.07, 0.0);
        double size = 3.5 * (0.35 + 0.65 * ease(age / 6.0));

        drawGroundSigil(vp, cam, ground, size, -age * 0.055, timeSec, f * 0.95, age / 30.0,
                SIGIL_ASTROLABE, SOUL_BLUE, 0.0, SOUL_WHITE, 0.0);
        SkillPostFrame.addLight(ground.add(0.0, 1.5, 0.0), 12.0, SOUL_BLUE, f * 0.95);

        Vec3 start = ground.add(0.0, 0.55, 0.0);
        for (int i = 0; i < summon.arrivals().size(); i++) {
            Vec3 arrival = summon.arrivals().get(i).add(0.0, 0.07, 0.0);
            double rushProg = ease(age / (4.5 + i));
            double arrivalAge = age - (3.0 + i);

            int steps = 18;
            Vec3 forward = horizontalDir(arrival.subtract(start));
            Vec3 side = UP.cross(forward);
            List<Vec3> path = new ArrayList<>(steps + 1);
            for (int k = 0; k <= steps; k++) {
                double t = k * rushProg / steps;
                double arch = Math.sin(t * Math.PI);
                path.add(start.lerp(arrival, t)
                        .add(side.scale(arch * (i % 2 == 0 ? 0.92 : -0.92)))
                        .add(0.0, arch * 1.95, 0.0));
            }
            drawCrossedStream(vp, cam, path, 0.36, timeSec + i * 0.2, f * 0.94, rushProg,
                    SLASH_FLIGHT, SOUL_BLUE, i, SOUL_WHITE, 0.0);

            if (rushProg > 0.04 && rushProg < 0.995) {
                Vec3 head = path.get(path.size() - 1);
                Vec3 muzzle = head.add(forward.scale(0.56)).add(0.0, -0.04, 0.0);
                int core = tint(SOUL_WHITE, f * 0.92), tail = tint(SOUL_BLUE, 0.0);
                for (int s : new int[]{-1, 1}) {
                    Vec3 cheek = head.add(side.scale(s * 0.28));
                    Vec3 ear = cheek.subtract(forward.scale(0.14)).add(0.0, 0.48, 0.0);
                    layers.glow().quad(muzzle, cheek, ear, ear, core, core, tail, tail);
                    beam(layers.glow(), cheek, muzzle, 0.11, SOUL_WHITE, f * 0.65, f);
                }
            }

            if (arrivalAge >= 0.0) {
                double af = fade(arrivalAge, 22.0);
                drawGroundSigil(vp, cam, arrival, 1.4 + 1.45 * ease(arrivalAge / 10.0), age * 0.08 + i,
                        timeSec, af * 0.90, arrivalAge / 22.0, SIGIL_VORTEX, SOUL_BLUE, i, SOUL_WHITE, 0.0);
                drawEnergyPillar(vp, cam, arrival, 0.58, 0.26, 4.4, timeSec + i * 0.4, af * 0.84,
                        SOUL_BLUE, SOUL_WHITE, false, layers.viewForward());
            }
        }
    }

    private CombatVfx() {}
}

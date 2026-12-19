/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.SkillParticles;
import com.howlingwerewolf.network.SkillVisualPacket.PounceImpact;
import com.howlingwerewolf.network.SkillVisualPacket.PounceLaunch;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import com.howlingwerewolf.client.vfx.SkillShaderEngine.Batch;

import java.util.ArrayList;
import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;
import static com.howlingwerewolf.client.vfx.VfxMath.*;

/**
 * Feral Pounce Enhanced VFX — aligned with our grounded, dust-first Transformation & Scent aesthetic:
 * authentic terrain block chunks, multi-tick rolling ground dust collar, subtle shock ring,
 * airy wind wake ribbons, and crisp tactical landing reticle.
 */
public final class PounceVfx {
    private static final int EARTH_DUST = 0x8F8578;
    private static final int BEAST_DUST = 0x6E454A;
    private static final int QUADRUPED_DUST = 0x7BA4A1;

    // =========================================================================
    // 1. PARTICLE CHOREOGRAPHY (Dust & Terrain Block Debris First!)
    // =========================================================================

    public static void presentLaunchParticles(ClientLevel level, PounceLaunch launch) {
        boolean beast = launch.form() == WerewolfForm.BEAST;
        Vec3 feet = launch.feet();
        Vec3 back = horizontalDir(launch.direction()).scale(-1.0);
        SkillParticles.debris(level, feet, beast ? 28 : 20, 0.72, beast ? 0.28 : 0.22);
        for (int i = 0; i < (beast ? 14 : 10); i++) {
            double spread = (level.getRandom().nextDouble() - 0.5) * 1.1;
            Vec3 side = UP.cross(back).normalize();
            Vec3 p = feet.add(side.scale(spread * 0.65)).add(0.0, 0.14, 0.0);
            Vec3 v = back.scale(0.14 + level.getRandom().nextDouble() * 0.12)
                    .add(side.scale(spread * 0.08)).add(0.0, 0.05 + level.getRandom().nextDouble() * 0.04, 0.0);
            SkillParticles.emit(level, ParticleTypes.POOF, p, v);
        }
    }

    public static void presentImpactParticles(ClientLevel level, PounceImpact impact) {
        boolean beast = impact.form() == WerewolfForm.BEAST;
        Vec3 feet = impact.feet();
        double rad = impact.radius();
        // Heavy authentic terrain block chunks flying upward & outward
        SkillParticles.debris(level, feet, beast ? 52 : 36, rad * 0.45, beast ? 0.44 : 0.34);
        // Inner earthy dust burst hugging the ground
        dustCollar(level, feet, impact.form(), beast ? 22 : 16, rad * 0.30, beast ? 0.22 : 0.17);
        if (beast) {
            var embers = SkillParticles.dust(0xCC2C3E, 0x45121D, 0.68F);
            SkillParticles.scatter(level, embers, feet.add(0.0, 0.35, 0.0), 14, rad * 0.35, 0.25, 0.12);
        }
    }

    /** Staged rolling ground dust collar over ticks 1..3 so dust physically billows outward across the AoE! */
    public static void tickImpactParticles(ClientLevel level, PounceImpact impact, long age) {
        if (age < 1 || age > 3) return;
        boolean beast = impact.form() == WerewolfForm.BEAST;
        double frac = 0.32 + age * 0.22;
        double rad = impact.radius() * frac;
        int count = beast ? 18 : 13;
        dustCollar(level, impact.feet(), impact.form(), count, rad, (beast ? 0.16 : 0.12) * (1.15 - age * 0.18));
        if (age == 1) {
            SkillParticles.debris(level, impact.feet(), beast ? 20 : 12, impact.radius() * 0.68, 0.22);
        }
    }

    private static void dustCollar(ClientLevel level, Vec3 feet, WerewolfForm form, int count, double radius, double speed) {
        int mistCol = form == WerewolfForm.BEAST ? BEAST_DUST
                : form == WerewolfForm.QUADRUPED ? QUADRUPED_DUST : EARTH_DUST;
        double rot = level.getRandom().nextDouble() * TAU;
        for (int i = 0; i < count; i++) {
            double a = rot + TAU * i / count;
            Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            Vec3 p = feet.add(dir.scale(radius * (0.82 + level.getRandom().nextDouble() * 0.32)))
                    .add(0.0, 0.08 + level.getRandom().nextDouble() * 0.16, 0.0);
            Vec3 drift = dir.scale(speed * (0.7 + level.getRandom().nextDouble() * 0.55))
                    .add(0.0, 0.025 + level.getRandom().nextDouble() * 0.04, 0.0);
            SkillParticles.mist(level, p, drift, mistCol, 0.85F + level.getRandom().nextFloat() * 0.40F,
                    0.42F, 16 + level.getRandom().nextInt(10));
            if (i % 2 == 0) {
                SkillParticles.emit(level, ParticleTypes.POOF, p, drift.scale(0.85));
            }
        }
    }

    // =========================================================================
    // 2. CONVERGED WORLD-SPACE ACCENTS (NO DOME SHELL, NO NEON SHARDS!)
    // =========================================================================

    public static void launch(Batch vp, Vec3 cam, PounceLaunch launch, double age) {
        double timeSec = age / 20.0;
        double f = fade(age, 14.0);
        int col = formColor(launch.form()), lit = formLight(launch.form());
        double yaw = Math.atan2(launch.direction().z, launch.direction().x);
        Vec3 ground = launch.feet().add(0.0, 0.055, 0.0);

        drawGroundSigil(vp, cam, ground, 0.65 + 1.85 * ease(age / 9.0), yaw, timeSec, f * 0.42, age / 14.0,
                SIGIL_VORTEX, col, 0.0, lit, 0.0);
        vp.addLight(ground.add(0.0, 0.6, 0.0), 5.5, lit, f * 0.24);
    }

    public static void flightTrail(Batch vp, Vec3 cam, List<Vec3> rawPoints, double[] fades,
                                   WerewolfForm form, double timeSec) {
        if (rawPoints.size() < 2) return;
        int col = formColor(form), lit = formLight(form);
        double maxFade = 0.0;
        for (double fv : fades) maxFade = Math.max(maxFade, fv);
        if (maxFade <= 0.01) return;

        int n = rawPoints.size();
        for (int claw = -1; claw <= 1; claw++) {
            double off = claw * 0.30;
            List<Vec3> spine = new ArrayList<>(n);
            List<Vec3> norms = new ArrayList<>(n);
            double[] widths = new double[n];
            for (int i = 0; i < n; i++) {
                Vec3 prev = rawPoints.get(Math.max(0, i - 1));
                Vec3 next = rawPoints.get(Math.min(n - 1, i + 1));
                Vec3 dir = next.subtract(prev);
                Vec3 side = dir.lengthSqr() < 1e-6 ? EAST : UP.cross(dir).normalize();
                double fv = fades[i];
                Vec3 p = rawPoints.get(i)
                        .add(side.scale(off * (1.32 - fv * 0.28)))
                        .add(0.0, Math.sin(timeSec * 8.0 + i * 0.7 + off * 4.0) * 0.09 * off, 0.0);
                spine.add(p);
                norms.add(claw == 0 ? side : side.scale(0.85).add(0.0, 0.52 * claw, 0.0).normalize());
                widths[i] = (claw == 0 ? 0.26 : 0.18) * (0.35 + 0.65 * fv);
            }
            drawSlashRibbon(vp, cam, spine, norms, widths, timeSec + claw * 0.25,
                    maxFade * VfxTuning.POUNCE_FLIGHT_OPACITY, 0.5, SLASH_FLIGHT, col, claw, lit, 0.0);
        }
    }

    public static void impact(Batch vp, Vec3 cam, Layers layers, PounceImpact impact, double age) {
        double timeSec = age / 20.0;
        WerewolfForm form = impact.form();
        boolean beast = form == WerewolfForm.BEAST;
        int col = formColor(form), lit = formLight(form);
        double radius = impact.radius();
        Vec3 ground = impact.feet().add(0.0, 0.055, 0.0);

        // 1. Subtle grounded fracture imprint showing the exact impact footprint cleanly
        double fracFade = fade(age, 18.0);
        if (fracFade > 0.01) {
            double fracAlpha = beast ? VfxTuning.POUNCE_IMPACT_FRACTURE_ALPHA_BEAST : VfxTuning.POUNCE_IMPACT_FRACTURE_ALPHA;
            drawGroundSigil(vp, cam, ground, radius * (0.48 + 0.38 * ease((age + 1.0) / 7.0)), 0.88,
                    timeSec, fracFade * fracAlpha, ease(age / 8.0),
                    SIGIL_FRACTURE, beast ? 0x7A162E : col, 2.1, lit, beast ? 1.0 : 0.0);
        }

        // 2. Crisp converging hairline terrain shock-rings skimming the dirt (NO glowing bubble dome!)
        if (age < 13.0) {
            double rf = fade(age, 13.0);
            double spread = ease((age + 0.8) / 12.0);
            ring(layers.aura(), ground.add(0.0, 0.04, 0.0), radius * (0.32 + 0.72 * spread), 0.28 * rf,
                    beast ? 0x6B2638 : col, rf * 0.34);
            ring(layers.glow(), ground.add(0.0, 0.06, 0.0), radius * (0.35 + 0.75 * spread), 0.085 * rf,
                    lit, rf * 0.52);
        }

        // 3. Restrained ground bounce light (and micro kinetic thump for Beast only)
        double lightF = fade(age, 14.0);
        vp.addLight(ground.add(0.0, 0.9, 0.0), radius * 1.6, lit,
                lightF * (beast ? VfxTuning.POUNCE_IMPACT_LIGHT_BEAST : VfxTuning.POUNCE_IMPACT_LIGHT_NORMAL));
        if (beast && age < 7.0) {
            vp.addShockwave(ground.add(0.0, 0.6, 0.0), 0.5 + radius * 1.1 * ease(age / 7.0),
                    fade(age, 7.0) * 0.18, 0.06, 0.20, 0);
        }
    }

    public static void reticle(Batch vp, Vec3 cam, Vec3 center, double radius, double timeSec, boolean reachable) {
        int col = reachable ? 0x4CE8FF : 0xFF473E;
        int lit = reachable ? 0xE6FDFF : 0xFFBA94;
        drawGroundSigil(vp, cam, center.add(0.0, 0.04, 0.0), radius * 1.06, 0.0, timeSec, 0.92, 0.5,
                SIGIL_RETICLE, col, reachable ? 1.0 : 0.0, lit, reachable ? 1.0 : 0.0);
    }

    private PounceVfx() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.client.SkillParticles;
import com.howlingwerewolf.companion.CompanionRitual;
import com.howlingwerewolf.network.SkillVisualPacket.AlphaPackSummon;
import com.howlingwerewolf.network.SkillVisualPacket.TrialCue;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;
import static com.howlingwerewolf.client.vfx.VfxMath.*;

/**
 * 100% Original Ritual, Trial, Barrier, Summoning & Victory VFX — completely independent of Moonfall!
 *
 * Strict artistic guarantees:
 * - ZERO Moonfall wolf-moon herald (heraldStrength is always 0.0 here; Moonfall remains unique).
 * - ZERO Moonfall floating obsidian monolith crystals or black-hole accretion discs.
 * - Distinct Minecraft-inspired sculptural identity for every trial:
 *   * Overworld Trial: Diamond-Azure Beacon Prism + 3D Floating Cardinal Compass Rose + pure pearl moon halo.
 *   * Nether Trial: Volcanic Molten Forge Sun + 6 Orbiting 3D Blaze-Rod Flame Pylons in dual counter-rotating tiers.
 *   * End Trial: Parallax Starry End-Portal Void Core + Counter-Rotating 3D End-Crystal Wireframe Cubes.
 *   * Alpha Trial (Hunters): Silver Moonstone Octahedron + 3D Armillary Meridian Hoops + 4 Cathedral Vaulted Arches.
 *   * Alpha Trial (Phase 1): Dark-Garnet Heart + 3D Floating 8-Spire Crimson Sovereign Crown + Battle Pennant Ribbons.
 *   * Alpha Trial (Phase 2 Revived): Sapphire Moonfire Star-Core + 3D Shimmering Aurora Borealis Sky-Curtain Halo.
 *   * Brotherhood Ritual: Twin Orbiting Amethyst & Jade Soul-Pearls in ascending infinity double-helix.
 *   * Victory: 4-Act Cathedral Triumph Crescendo — 4 altar ribbon arches, radiant Triumph Star-Sunburst & triple
 *     armillary laurel crown, dual overhead shimmering Aurora Borealis canopies, 144 rising sky-lanterns, and
 *     6 staggered 3D chrysanthemum aerial star-bloom fireworks synced with vanilla firework particles (zero wolf moon!).
 * - Balanced, non-blinding summoning illumination across all wave & boss spawn cues.
 */
public final class RitualVfx {
    private static final int[] VICTORY_BLOOM_TICKS = {6, 13, 21, 29, 38, 47};
    private static final double[] VICTORY_BLOOM_RADII = {5.8, 7.6, 6.4, 8.8, 7.0, 9.4};
    private static final double[] VICTORY_BLOOM_HEIGHTS = {7.6, 9.4, 11.2, 8.6, 10.6, 12.2};
    private static final double[] VICTORY_BLOOM_ANGLES = {0.35, 1.48, 2.52, 3.68, 4.74, 5.78};

    // =========================================================================
    // 1. ARENA BARRIER
    // =========================================================================

    public static void trialBarrier(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, Vec3 viewer, double time,
                                    int color, int light) {
        double timeSec = time / 20.0;
        double rad = AlphaTrialManager.BARRIER_RADIUS;
        drawBarrierCylinder(vp, cam, center.add(0.0, 0.04, 0.0), rad, 11.0, timeSec,
                VfxTuning.BARRIER_OPACITY, color, light, viewer, 7.6);

        Vec3 crown = center.add(0.0, 10.6, 0.0);
        for (int i = 0; i < 24; i++) {
            double heading = TAU * i / 24.0 + time * 0.011;
            Vec3 star = radial(crown, rad, heading, Math.sin(heading * 8.0 - time * 0.06) * 0.30);
            glint(layers.glow(), star, i % 3 == 0 ? 0.38 : 0.18, light, 0.58);
        }
    }

    // =========================================================================
    // 2. ALPHA TRIAL CENTERPIECE (3 DISTINCT ORIGINAL ARCHITECTURAL PHASES!)
    // =========================================================================

    public static void alphaTrialCore(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center,
                                      RitualAltarBlockEntity altar, double age, double time) {
        double timeSec = time / 20.0;
        int phase = altar.getTrialPhase();
        boolean alphaPhase = phase == RitualAltarBlockEntity.PHASE_ALPHA;
        boolean revived = alphaPhase && altar.isAlphaRevived();

        double rise = phase != RitualAltarBlockEntity.PHASE_ACTIVATION ? 1.0
                : Mth.clamp((age - 100.0) / Math.max(1.0, altar.getActivationTicks() - 100.0), 0.0, 1.0);
        Vec3 core = center.add(0.0, 4.6 + 4.2 * ease(rise), 0.0);
        Vec3 pedestal = center.add(0.0, 1.05, 0.0);
        double vis = ease(rise * 5.0);
        double pulse = 0.5 + 0.5 * Math.sin(time * 0.22);

        if (revived) {
            // --- PHASE 2 REVIVED: PALE MOONFIRE STAR-CORE + 3D AURORA BOREALIS SKY-CURTAIN ---
            drawCelestial(vp, cam, core, 1.55 + 0.08 * pulse, timeSec, vis * 0.90, rise,
                    CELESTIAL_MOONFIRE, MOONFIRE_COL, pulse * 0.7, MOONFIRE_LIT, 0.0);

            // Undulating 3D Northern-Lights Aurora Veil circling gracefully above & around the star-core
            drawAuroraRing(vp, cam, core.add(0.0, 0.85, 0.0), 5.4, 3.2, timeSec, vis * 0.74,
                    0x4CA8FF, 0xE8F8FF);
            drawAuroraRing(vp, cam, core.add(0.0, 1.55, 0.0), 7.2, 2.5, -timeSec * 0.85, vis * 0.38,
                    0x7AC8FF, 0xFFFFFF);

            // Delicate translucent moonfire prism + 6 floating pale spirit-flame lanterns
            drawOctahedron(layers, core, 1.05, 1.72, -timeSec * 0.42, 0.14 * Math.sin(timeSec * 0.8),
                    MOONFIRE_COL, MOONFIRE_LIT, vis * 0.72);
            for (int i = 0; i < 6; i++) {
                double a = TAU * i / 6.0 + timeSec * 0.24;
                double bob = Math.sin(timeSec * 1.9 + i * 1.2) * 0.45;
                Vec3 lantern = radial(core, 3.15, a, -0.45 + bob);
                drawOctahedron(layers, lantern, 0.16, 0.34, timeSec * 1.1 + i, 0.0, MOONFIRE_COL, MOONFIRE_LIT, vis * 0.75);
                beam(layers.glow(), lantern.add(0.0, 0.34, 0.0), lantern.add(0.0, 1.55, 0.0),
                        0.06, MOONFIRE_LIT, vis * 0.42, 0.0);
            }
            // Slender pale soul-tether from altar to star-core
            beam(layers.glow(), pedestal, core.add(0.0, -1.65, 0.0), 0.16, MOONFIRE_LIT, vis * 0.32, vis * 0.55);

            SkillPostFrame.addLight(core, 22.0, MOONFIRE_COL, vis * VfxTuning.RITUAL_CORE_LIGHT_REVIVED);
            SkillPostFrame.addGodRay(core, vis * VfxTuning.RITUAL_GODRAY_IDLE);

        } else if (alphaPhase) {
            // --- PHASE 1 ALPHA: DARK-GARNET HEART + 3D 8-SPIRE CRIMSON SOVEREIGN CROWN + BATTLE PENNANTS ---
            drawCelestial(vp, cam, core, 1.42 + 0.08 * pulse, timeSec, vis * 0.92, rise,
                    CELESTIAL_CROWN_HEART, CRIMSON, pulse * 0.8, 0xFFBC9E, 0.0);

            // Original 3D Floating 8-Spire Crimson Sovereign Crown cradling the garnet heart!
            drawSovereignCrown(layers, core, 2.12, 2.25, timeSec * 0.28, vis * 0.92, 0xB81834, 0xFFAA70);

            // 3 flowing crimson-gold battle-pennant ribbons streaming around the crown
            for (int i = 0; i < 3; i++) {
                double baseA = TAU * i / 3.0 - timeSec * 0.52;
                List<Vec3> pennant = new ArrayList<>(14);
                for (int k = 0; k <= 13; k++) {
                    double u = k / 13.0;
                    double a = baseA - u * 1.45;
                    double rad = 2.65 + 0.55 * u + 0.14 * Math.sin(u * 8.0 - timeSec * 4.5 + i);
                    double y = -0.35 - u * 0.75 + 0.22 * Math.sin(u * 6.0 - timeSec * 3.8 + i * 2.0);
                    pennant.add(radial(core, rad, a, y));
                }
                drawCrossedStream(vp, cam, pennant, 0.19, timeSec + i * 0.3, vis * 0.62, 0.5,
                        SLASH_FLIGHT, 0xB81632, i, 0xFF9470, 0.0);
            }
            beam(layers.glow(), pedestal, core.add(0.0, -1.45, 0.0), 0.15, 0xD62442, vis * 0.28, vis * 0.48);

            SkillPostFrame.addLight(core, 22.0, SCARLET, vis * VfxTuning.RITUAL_CORE_LIGHT_ALPHA);
            SkillPostFrame.addGodRay(core, vis * VfxTuning.RITUAL_GODRAY_IDLE);

        } else {
            // --- HUNTERS PHASE: SILVER MOONSTONE OCTAHEDRON + 3D ARMILLARY MERIDIAN HOOPS + VAULTED ARCHES ---
            drawCelestial(vp, cam, core, 1.05 + 0.05 * pulse, timeSec, vis * 0.68, rise,
                    CELESTIAL_FULLMOON, OVERWORLD_COL, pulse * 0.4, OVERWORLD_LIT, 0.0);
            drawOctahedron(layers, core, 0.98, 1.56, timeSec * 0.45, 0.18, OVERWORLD_COL, OVERWORLD_LIT, vis * 0.85);
            // 2 graceful counter-tilted silver armillary meridian hoops
            orbitRing(layers.glow(), core, 2.05, time * 0.65, 0.0, 0.58, OVERWORLD_LIT, vis * 0.68);
            orbitRing(layers.glow(), core, 2.38, -time * 0.52, 1.8, -0.78, OVERWORLD_COL, vis * 0.58);
            // 4 cathedral-like vaulted silver arcs linking the outer pedestals up toward the central armillary
            drawVaultedArches(layers, center, core, timeSec, vis * 0.46, OVERWORLD_COL, OVERWORLD_LIT);

            SkillPostFrame.addLight(core, 19.0, OVERWORLD_COL, vis * VfxTuning.RITUAL_CORE_LIGHT);
        }
    }

    // =========================================================================
    // 3. REALM TRIAL CENTERPIECES (OVERWORLD / NETHER / END — 3 TOTALLY UNIQUE MOTIFS!)
    // =========================================================================

    public static void realmTrialCore(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, double age, byte kind) {
        double timeSec = age / 20.0;
        double ignition = StageTrialType.IGNITION_TICKS;
        double rise = ease(age / ignition);
        Vec3 core = center.add(0.0, 1.35 + 6.45 * rise, 0.0);
        Vec3 altar = center.add(0.0, 1.0, 0.0);
        Vec3 ground = center.add(0.0, 0.06, 0.0);
        int col = realmColor(kind, OVERWORLD_COL);
        int lit = realmLight(kind, OVERWORLD_LIT);
        double pulse = 0.5 + 0.5 * Math.cos(age * 0.15);

        // Restrained ignition ground circle & pedestal streams (NO overbright flare!)
        if (age < ignition) {
            double op = 0.62 * fade(age, ignition);
            drawGroundSigil(vp, cam, ground, 4.8, age * 0.035, timeSec, op, age / ignition,
                    SIGIL_ASTROLABE, col, kind, lit, 0.0);
            for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
                Vec3 outerPos = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i)));
                List<Vec3> tether = buildArcSpine(outerPos.add(0.0, 0.88, 0.0), core, 0.95, 0.22, age * 0.1 + i, 18);
                drawCrossedStream(vp, cam, tether, 0.16, timeSec + i * 0.3, op * 0.88, age / ignition,
                        SLASH_HELIX, col, i, lit, 0.0);
            }
        } else {
            drawGroundSigil(vp, cam, ground, 1.9, age * 0.025, timeSec, 0.36, 0.5, SIGIL_VORTEX, col, kind, lit, 0.0);
        }

        // Slender vertical resonance thread from central pedestal
        beam(layers.glow(), altar, core.add(0.0, -1.25, 0.0), 0.12, lit, 0.22, 0.44);

        switch (kind) {
            case 2 -> {
                // --- STAGE 2: NETHER TRIAL — VOLCANIC FORGE SUN + 6 ORBITING 3D BLAZE-ROD FLAME PYLONS ---
                drawCelestial(vp, cam, core, 1.24 + 0.08 * pulse, timeSec, 0.92, rise,
                        CELESTIAL_NETHER, NETHER_COL, pulse * 0.75, NETHER_LIT, 0.0);
                // 6 slender golden-ember Blaze Rods orbiting in two counter-rotating tiers!
                for (int i = 0; i < 6; i++) {
                    boolean upper = i < 3;
                    double dir = upper ? 1.0 : -1.0;
                    double a = TAU * (i % 3) / 3.0 + dir * timeSec * (upper ? 0.68 : 0.50) + (upper ? 0.0 : 0.52);
                    double rad = upper ? 2.10 : 2.55;
                    double y = (upper ? 0.55 : -0.58) + 0.28 * Math.sin(timeSec * 2.1 + i * 1.4);
                    Vec3 p = radial(core, rad, a, y);
                    drawBlazePylon(layers, p, 0.11, 1.02, a, 0.86, NETHER_COL, NETHER_LIT);
                }
                ring(layers.glow(), core, EAST, SOUTH, 2.30, 0.055, NETHER_LIT, 0.32, 42);
            }
            case 3 -> {
                // --- STAGE 3: END TRIAL — PARALLAX STARRY END-PORTAL CORE + COUNTER-ROTATING END-CRYSTAL CUBES ---
                drawCelestial(vp, cam, core, 1.18 + 0.06 * pulse, timeSec, 0.94, rise,
                        CELESTIAL_END, END_COL, pulse * 0.65, END_LIT, 0.0);
                // Iconic Minecraft End-Crystal nested glass wireframe cubes spinning along tilted axes!
                drawWireCube(layers, core, 1.56, timeSec * 0.52, timeSec * 0.74, 0.35,
                        END_COL, END_LIT, 0.042, 0.82);
                drawWireCube(layers, core, 1.16, -timeSec * 0.68 + 0.7, timeSec * 0.46, -timeSec * 0.38,
                        0x4FD6D8, 0xE6D8FF, 0.032, 0.76);
            }
            default -> {
                // --- STAGE 1: OVERWORLD TRIAL — DIAMOND BEACON PRISM + 3D FLOATING CARDINAL COMPASS ROSE ---
                drawCelestial(vp, cam, core, 1.08 + 0.06 * pulse, timeSec, 0.70, rise,
                        CELESTIAL_FULLMOON, OVERWORLD_COL, pulse * 0.45, OVERWORLD_LIT, 0.0);
                drawOctahedron(layers, core, 0.88, 1.45, timeSec * 0.55, 0.0, OVERWORLD_COL, OVERWORLD_LIT, 0.88);
                drawCompassRose(layers, core, 2.35, timeSec * 0.16, 0.84, OVERWORLD_COL, OVERWORLD_LIT);
            }
        }

        SkillPostFrame.addLight(core, 20.0, col, VfxTuning.RITUAL_CORE_LIGHT + 0.08 * pulse);
        SkillPostFrame.addGodRay(core, VfxTuning.RITUAL_GODRAY_IDLE);
    }

    // =========================================================================
    // 4. ALPHA ACTIVATION & BROTHERHOOD RITUAL
    // =========================================================================

    public static void alphaActivation(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, double age, double clock,
                                       RitualAltarBlockEntity altar) {
        double timeSec = clock / 20.0;
        byte kind = altar.getTrialKind();
        int col = realmColor(kind, 0x9C5CFF);
        int lit = realmLight(kind, 0xE8F8FF);
        int convergence = kind == 0 ? 100 : altar.getActivationTicks() * 5 / 12;
        double glow = 0.28 + 0.42 * ease((age + 4.0) / 70.0);
        Vec3 ground = center.add(0.0, 0.056, 0.0);

        // Restrained lunar sundial ring on altar floor (not blinding!)
        drawGroundSigil(vp, cam, ground, 5.4 * (0.55 + 0.45 * ease(age / 40.0)), age * 0.028,
                timeSec, glow * 0.78, age / Math.max(1.0, altar.getActivationTicks()), SIGIL_ASTROLABE, col, 0.0, lit, 0.0);

        double progress = Mth.clamp((age - convergence) / Math.max(1.0, altar.getActivationTicks() - convergence), 0.0, 1.0);
        Vec3 core = center.add(0.0, 4.6 + 4.2 * ease(progress), 0.0);
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 outerPos = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i)));
            drawGroundSigil(vp, cam, outerPos.add(0.0, 0.06, 0.0), 1.15, -age * 0.05 + i * 0.8,
                    timeSec, glow * 0.65, 0.5, SIGIL_VORTEX, col, i, lit, 0.0);
            if (age >= convergence) {
                List<Vec3> stream = buildArcSpine(outerPos.add(0.0, 1.0, 0.0), core, 1.45, 0.28, age * 0.11 + i, 20);
                drawCrossedStream(vp, cam, stream, 0.20 + 0.08 * progress, timeSec + i * 0.4,
                        0.38 + 0.42 * progress, progress, SLASH_HELIX, col, i, lit, 0.0);
            }
        }
        SkillPostFrame.addLight(center.add(0.0, 2.4, 0.0), 15.0, col, glow * 0.72);
    }

    public static void brotherhoodRitual(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, double age) {
        double timeSec = age / 20.0;
        double prog = Mth.clamp(age / CompanionRitual.DURATION, 0.0, 1.0);
        double intensity = 0.45 + 0.38 * ease(prog);
        Vec3 ground = center.add(0.0, 0.06, 0.0);
        Vec3 heart = center.add(0.0, 1.25 + prog * 2.35, 0.0);

        drawGroundSigil(vp, cam, ground, 4.2, -age * 0.035, timeSec, intensity * 0.74, prog,
                SIGIL_ASTROLABE, BROTHER_COL, 0.0, BROTHER_LIT, 0.0);
        drawCelestial(vp, cam, heart, 0.52 + 0.32 * Math.sin(prog * Math.PI * 0.85), timeSec, intensity * 0.78, prog,
                CELESTIAL_BROTHER, BROTHER_COL, 0.45, BROTHER_LIT, 0.0);

        // Twin Orbiting Amethyst & Jade Soul-Pearls dancing in a figure-eight double helix!
        double orbitR = 0.78 + 0.24 * Math.sin(prog * Math.PI);
        double spin = timeSec * 2.4;
        for (int pIdx = 0; pIdx < 2; pIdx++) {
            double a = spin + pIdx * Math.PI;
            int pCol = pIdx == 0 ? BROTHER_COL : 0x3EE8B8;
            int pLit = pIdx == 0 ? 0xECD6FF : BROTHER_LIT;
            Vec3 gem = heart.add(Math.cos(a) * orbitR, Math.sin(a * 2.0) * 0.32, Math.sin(a) * orbitR);
            drawOctahedron(layers, gem, 0.18, 0.30, a * 1.4, 0.25, pCol, pLit, intensity);
            glint(layers.glow(), gem, 0.28, pLit, intensity * 0.78);
        }

        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 outerPos = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i)));
            List<Vec3> stream = buildArcSpine(outerPos.add(0.0, 0.86, 0.0), heart, 0.90, 0.16, age * 0.09 + i, 16);
            drawCrossedStream(vp, cam, stream, 0.15, timeSec + i * 0.3, intensity * 0.72, prog,
                    SLASH_HELIX, BROTHER_COL, i, BROTHER_LIT, 0.0);
        }
        SkillPostFrame.addLight(heart, 12.0, BROTHER_LIT, intensity * 0.54);
    }

    // =========================================================================
    // 5. SUMMONING, WAVE & VICTORY CUES (BALANCED BRIGHTNESS, ZERO WOLF MOON!)
    // =========================================================================

    public static void trialCue(Matrix4f vp, Vec3 cam, Layers layers, TrialCue cue, double age) {
        double timeSec = age / 20.0;
        Vec3 center = cue.center().add(0.0, 0.065, 0.0);
        Vec3 focus = cue.focus().add(0.0, 0.075, 0.0);
        int col = realmColor(cue.trialKind(), 0x9C5CFF);
        int lit = realmLight(cue.trialKind(), 0xE8F8FF);

        switch (cue.moment()) {
            case ACTIVATION -> {
                double f = fade(age, 16.0);
                drawGroundSigil(vp, cam, center, 1.8 + 4.4 * ease(age / 14.0), age * 0.05, timeSec, f * 0.56, age / 16.0,
                        SIGIL_VORTEX, col, 0.0, lit, 0.0);
                ring(layers.glow(), center.add(0.0, 0.08, 0.0), 1.5 + 5.2 * ease(age / 14.0), 0.14 * f, lit, f * 0.52);
                SkillPostFrame.addLight(center.add(0.0, 1.8, 0.0), 13.0, lit, f * 0.48);
            }
            case REALM_WAVE -> {
                // Crisp, readable, non-glaring wave summoning: slender spirit threads + compact ground seals!
                double f = fade(age, 25.0);
                ring(layers.glow(), center.add(0.0, 0.06, 0.0), 1.8 + 4.8 * ease(age / 16.0), 0.12 * f, lit, f * 0.46);
                for (int i = 0; i < cue.arrivals().size(); i++) {
                    Vec3 land = cue.arrivals().get(i).add(0.0, 0.08, 0.0);
                    List<Vec3> stream = buildArcSpine(focus, land, 1.35, 0.22, age * 0.14 + i, 18);
                    drawCrossedStream(vp, cam, stream, 0.14, timeSec + i * 0.3, f * 0.58, age / 25.0,
                            SLASH_HELIX, col, i, lit, 0.0);
                    drawGroundSigil(vp, cam, land, 1.15 + 0.35 * ease(age / 9.0), -age * 0.06,
                            timeSec, f * 0.52, age / 25.0, SIGIL_VORTEX, col, i, lit, 0.0);
                }
                SkillPostFrame.addLight(focus, 13.0, lit, f * VfxTuning.RITUAL_SUMMON_LIGHT_WAVE);
            }
            case HUNTERS_ARRIVE -> {
                // Restrained hunter wave summoning: ground rings + short sheer 3.0m mist wisps (NO blinding 10m lasers!)
                double f = fade(age, 31.0);
                drawGroundSigil(vp, cam, center, 5.6 * ease(age / 12.0), age * 0.035, timeSec, f * 0.52, age / 31.0,
                        SIGIL_VORTEX, 0x9C5CFF, 0.0, 0xE8F8FF, 0.0);
                ring(layers.glow(), center.add(0.0, 0.08, 0.0), 1.5 + 6.8 * ease(age / 16.0), 0.16 * f, 0xE8F8FF, f * 0.54);
                int hunters = AlphaTrialManager.HUNTER_COUNT;
                for (int i = 0; i < hunters; i++) {
                    Vec3 land = radial(center, AlphaTrialManager.HUNTER_SPAWN_RADIUS, TAU * i / hunters, 0.08);
                    drawGroundSigil(vp, cam, land, 1.25, -age * 0.05, timeSec, fade(age, 25.0) * 0.50, age / 25.0,
                            SIGIL_VORTEX, OVERWORLD_COL, i, OVERWORLD_LIT, 0.0);
                    drawEnergyPillar(vp, cam, land, 0.24, 0.14, 3.2, timeSec + i * 0.2, fade(age, 22.0) * 0.36,
                            OVERWORLD_COL, OVERWORLD_LIT, false, layers.viewForward());
                }
                SkillPostFrame.addLight(center.add(0.0, 2.4, 0.0), 16.0, 0xB898FF, f * VfxTuning.RITUAL_SUMMON_LIGHT_HUNTERS);
            }
            case ALPHA_ARRIVES -> {
                // Dramatic Crown Ignition summoning WITHOUT white-out pillars or wolf moon!
                double extent = ease((age + 1.0) / 18.0);
                double f = fade(age, 39.0);
                drawGroundSigil(vp, cam, center, 5.4 * extent, age * 0.035, timeSec, f * 0.58, age / 39.0,
                        SIGIL_FRACTURE, 0x9C2A5E, 4.2, SCARLET, 1.0);
                // 8 vertical Crown Ignition Spires snapping up in a circle around the summoning point
                for (int i = 0; i < 8; i++) {
                    double a = TAU * i / 8.0 + age * 0.015;
                    Vec3 base = radial(center, 2.8 + 1.6 * extent, a, 0.08);
                    double spireH = (i % 2 == 0 ? 5.2 : 3.6) * ease((age + 1.0) / 11.0);
                    beam(layers.glow(), base, base.add(0.0, spireH, 0.0), 0.16 * f,
                            i % 2 == 0 ? 0xFF8872 : 0xB81C3E, f * 0.68, 0.0);
                    glint(layers.glow(), base.add(0.0, spireH, 0.0), 0.26 * f, 0xFFE2D8, f * 0.72);
                }
                // Low sheer expanding shock-ring (never opaque white-out dome!)
                ring(layers.aura(), center.add(0.0, 0.22, 0.0), 1.0 + 9.2 * extent, 0.55 * f, 0x8F2862, f * 0.36);
                ring(layers.glow(), center.add(0.0, 0.26, 0.0), 1.0 + 9.5 * extent, 0.14 * f, 0xFF7082, f * 0.58);
                drawDomeShell(vp, cam, center, 9.0 * extent, 2.2 * extent, timeSec, fade(age, 22.0) * 0.38,
                        age / 22.0, 0x9C2C66, 0xFF8092, false);

                SkillPostFrame.addLight(center.add(0.0, 3.2, 0.0), 22.0, SCARLET, f * VfxTuning.RITUAL_SUMMON_LIGHT_BOSS);
                SkillPostFrame.addGodRay(center.add(0.0, 4.5, 0.0), f * 0.32);
                if (age < 15.0) {
                    SkillPostFrame.addShockwave(center.add(0.0, 1.5, 0.0), 1.0 + 11.0 * ease(age / 15.0),
                            fade(age, 15.0) * 0.38, 0.08, 0.45, 0);
                }
            }
            case ALPHA_REVIVES -> {
                // Pale Moonfire Rebirth — soaring Aurora Ring burst + 8 crystal ice-fire spires (NO wolf moon, NO blinding flash!)
                double extent = ease((age + 1.0) / 18.0);
                double f = fade(age, 39.0);
                drawGroundSigil(vp, cam, focus, 5.2 * extent, age * 0.04, timeSec, f * 0.56, age / 39.0,
                        SIGIL_VORTEX, MOONFIRE_COL, 0.0, MOONFIRE_LIT, 0.0);
                drawAuroraRing(vp, cam, focus.add(0.0, 1.2 + 3.2 * extent, 0.0), 2.4 + 4.4 * extent, 2.8,
                        timeSec * 1.4, fade(age, 32.0) * 0.68, 0x4CA8FF, MOONFIRE_LIT);
                for (int i = 0; i < 8; i++) {
                    double a = TAU * i / 8.0 - age * 0.02;
                    Vec3 base = radial(focus, 2.4 + 1.8 * extent, a, 0.08);
                    double spireH = (i % 2 == 0 ? 5.6 : 3.8) * ease((age + 1.0) / 11.0);
                    beam(layers.glow(), base, base.add(0.0, spireH, 0.0), 0.15 * f,
                            i % 2 == 0 ? MOONFIRE_LIT : MOONFIRE_COL, f * 0.65, 0.0);
                    glint(layers.glow(), base.add(0.0, spireH, 0.0), 0.25 * f, MOONFIRE_LIT, f * 0.72);
                }
                shards3D(layers.glow(), focus.add(0.0, 1.8, 0.0), age, 0.9, 5.4, MOONFIRE_COL, MOONFIRE_LIT, 24, 26);

                SkillPostFrame.addLight(focus.add(0.0, 3.4, 0.0), 23.0, MOONFIRE_COL, f * VfxTuning.RITUAL_SUMMON_LIGHT_BOSS);
                SkillPostFrame.addGodRay(focus.add(0.0, 4.8, 0.0), f * 0.34);
                if (age < 15.0) {
                    SkillPostFrame.addShockwave(focus.add(0.0, 1.6, 0.0), 1.0 + 12.0 * ease(age / 15.0),
                            fade(age, 15.0) * 0.40, 0.08, 0.42, 0);
                }
            }
            case VICTORY -> renderVictory(vp, cam, layers, cue, age, timeSec);
            case BARRIER_IMPACT -> {
                Vec3 normal = horizontalDir(cue.focus().subtract(cue.center()));
                Vec3 tangent = UP.cross(normal);
                Vec3 pos = cue.focus().subtract(normal.scale(0.04));
                double f = fade(age, 14.0);
                drawSigil(vp, cam, pos, tangent, UP, 0.60 + 2.1 * ease(age / 12.0), timeSec, f * 0.72, age / 14.0,
                        SIGIL_VORTEX, col, 0.0, lit, 0.0);
                SkillPostFrame.addLight(pos, 6.0, lit, f * 0.42);
            }
            case BROTHER_COMPLETE -> {
                double f = fade(age, 25.0);
                drawGroundSigil(vp, cam, center, 4.4 * ease((age + 2.0) / 10.0), age * 0.04, timeSec, f * 0.56, age / 25.0,
                        SIGIL_ASTROLABE, BROTHER_COL, 0.0, BROTHER_LIT, 0.0);
                ring(layers.glow(), center.add(0.0, 0.5 + 2.2 * ease(age / 20.0), 0.0),
                        1.0 + 3.2 * ease(age / 20.0), 0.12 * f, BROTHER_LIT, f * 0.62);
                shards3D(layers.glow(), center.add(0.0, 1.4, 0.0), age, 0.45, 3.2, BROTHER_COL, BROTHER_LIT, 20, 24);
                SkillPostFrame.addLight(center.add(0.0, 2.0, 0.0), 13.0, BROTHER_LIT, f * 0.56);
            }
        }
    }

    public static void alphaPackSummon(Matrix4f vp, Vec3 cam, Layers layers, AlphaPackSummon summon, double age) {
        double timeSec = age / 20.0;
        int col = summon.revived() ? MOONFIRE_COL : 0x9C5CFF;
        int lit = summon.revived() ? MOONFIRE_LIT : 0xE8F8FF;
        Vec3 origin = summon.origin().add(0.0, 0.07, 0.0);
        double f = fade(age, 28.0);

        drawGroundSigil(vp, cam, origin, 2.4 * (0.45 + 0.55 * ease(age / 7.0)), age * 0.06, timeSec, f * 0.46, age / 28.0,
                SIGIL_VORTEX, col, 0.0, lit, 0.0);
        for (int i = 0; i < summon.arrivals().size(); i++) {
            Vec3 land = summon.arrivals().get(i).add(0.0, 0.07, 0.0);
            if (age < 18.0) {
                List<Vec3> stream = buildArcSpine(origin.add(0.0, 0.95, 0.0), land.add(0.0, 0.55, 0.0),
                        0.75, 0.20, age * 0.13 + i, 16);
                drawCrossedStream(vp, cam, stream, 0.14, timeSec + i * 0.3, fade(age, 18.0) * 0.56,
                        age / 18.0, SLASH_HELIX, col, i, lit, 0.0);
            }
            drawGroundSigil(vp, cam, land, 1.20 * (0.5 + 0.5 * ease(age / 6.0)), -age * 0.06 + i,
                    timeSec, fade(age, 25.0) * 0.48, age / 25.0, SIGIL_VORTEX, col, i, lit, 0.0);
            drawEnergyPillar(vp, cam, land, 0.24, 0.12, 2.6, timeSec + i * 0.25, fade(age, 22.0) * 0.34,
                    col, lit, false, layers.viewForward());
        }
        SkillPostFrame.addLight(origin.add(0.0, 1.8, 0.0), 13.0, lit, f * VfxTuning.RITUAL_SUMMON_LIGHT_PACK);
    }

    // =========================================================================
    // 5B. GRAND 4-ACT CATHEDRAL VICTORY FINALE (ZERO WOLF MOON, PURE TRIUMPH!)
    // =========================================================================

    private static void renderVictory(Matrix4f vp, Vec3 cam, Layers layers, TrialCue cue, double age, double timeSec) {
        double dur = VfxTuning.RITUAL_VICTORY_DURATION;
        Vec3 center = cue.center().add(0.0, 0.07, 0.0);
        Vec3 focus = cue.focus().add(0.0, 0.08, 0.0);
        int vCol = realmColor(cue.trialKind(), GOLD_COL);
        int vLit = realmLight(cue.trialKind(), GOLD_LIT);
        int vAccent = victoryAccentColor(cue.trialKind());

        double f = fade(age, dur);
        double bloom = ease(age / 22.0);
        double rise = ease(age / 54.0);
        double intro = Mth.clamp(age / 7.0, 0.0, 1.0);
        Vec3 apex = center.add(0.0, 3.4 + 6.4 * rise, 0.0);

        // --- ACT 1: SACRED ALTAR BENEDICTION, 4 CATHEDRAL ARCH RIBBONS & ARENA LIBERATION WAVE ---
        drawGroundSigil(vp, cam, center, 2.4 + 4.4 * ease(age / 20.0), age * 0.026, timeSec,
                fade(age, 82.0) * 0.78, age / dur, SIGIL_ASTROLABE, vCol, 0.0, vLit, 0.0);
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 outerPos = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i)));
            drawGroundSigil(vp, cam, outerPos.add(0.0, 0.01, 0.0), 1.45 * (0.55 + 0.45 * bloom), -age * 0.042 + i * 0.9,
                    timeSec, fade(age, 72.0) * 0.64, age / dur, SIGIL_VORTEX, vCol, i, vLit, 0.0);
            if (age < 74.0) {
                List<Vec3> arch = buildArcSpine(outerPos.add(0.0, 0.90, 0.0), apex, 2.15, 0.34, age * 0.095 + i * 1.57, 22);
                drawCrossedStream(vp, cam, arch, 0.19 * fade(age, 74.0), timeSec + i * 0.35,
                        fade(age, 74.0) * 0.78, age / 74.0, SLASH_HELIX, vCol, i, vLit, 0.0);
            }
        }
        // When boss fell away from the altar (e.g. Alpha Trial), channel its vanquished golden light home to the crown!
        if (focus.distanceToSqr(center) > 2.25 && age < 48.0) {
            double bf = fade(age, 48.0);
            drawGroundSigil(vp, cam, focus, 1.4 + 2.6 * ease(age / 14.0), -age * 0.055, timeSec,
                    bf * 0.68, age / 48.0, SIGIL_VORTEX, vCol, 2.0, vLit, 0.0);
            List<Vec3> homeStream = buildArcSpine(focus.add(0.0, 0.85, 0.0), apex, 2.6, 0.32, age * 0.12, 22);
            drawCrossedStream(vp, cam, homeStream, 0.22 * bf, timeSec, bf * 0.84, age / 48.0,
                    SLASH_HELIX, vAccent, 1.0, vLit, 0.0);
        }
        // Expanding Barrier Liberation Shock-Wave sweeping cleanly to the full 18m perimeter
        if (age < 36.0) {
            double wf = fade(age, 36.0);
            double wRad = 1.2 + (AlphaTrialManager.BARRIER_RADIUS - 0.6) * ease(age / 28.0);
            ring(layers.aura(), center.add(0.0, 0.16, 0.0), wRad, 0.82 * wf, vCol, wf * 0.42);
            ring(layers.glow(), center.add(0.0, 0.22, 0.0), wRad, 0.18 * wf, vLit, wf * 0.86);
        }
        if (age < 18.0) {
            SkillPostFrame.addShockwave(center.add(0.0, 1.8, 0.0), 1.4 + 17.0 * ease(age / 18.0),
                    fade(age, 18.0) * 0.42, 0.08, 0.36, 0);
        }

        // --- ACT 2: ASCENDING RADIANT TRIUMPH STAR-SUNBURST, DOUBLE PRISM & TRIPLE ARMILLARY LAUREL CROWN ---
        double crownFade = fade(age, 86.0);
        if (age < 70.0) {
            drawEnergyPillar(vp, cam, center, 0.54, 0.24, 18.5, timeSec * 0.85, fade(age, 70.0) * 0.36 * intro,
                    vCol, vLit, false, layers.viewForward());
        }
        double pulse = 0.5 + 0.5 * Math.sin(age * 0.26);
        drawCelestial(vp, cam, apex, 0.62 + 1.24 * bloom, timeSec, crownFade * 0.94 * intro, rise,
                CELESTIAL_TRIUMPH_SUN, vCol, 0.45 + 0.45 * pulse, vLit, 0.0);
        drawOctahedron(layers, apex, 0.52 + 0.58 * bloom, 0.92 + 1.02 * bloom, timeSec * 0.62,
                0.14 * Math.sin(timeSec * 1.4), vCol, vLit, crownFade * 0.88);
        drawOctahedron(layers, apex, 0.78 + 0.82 * bloom, 0.48 + 0.54 * bloom, -timeSec * 0.48,
                -0.18 * Math.cos(timeSec * 1.2), vAccent, vLit, crownFade * 0.52);

        orbitRing(layers.glow(), apex, 1.40 + 3.05 * bloom, age * 0.85, 0.0, 0.34, vLit, crownFade * 0.84);
        orbitRing(layers.glow(), apex, 1.05 + 2.40 * bloom, -age * 1.12, 1.35, -0.48, vAccent, crownFade * 0.76);
        orbitRing(layers.glow(), apex, 0.82 + 1.80 * bloom, age * 1.38, 2.55, 0.78, vCol, crownFade * 0.68);
        for (int p = 0; p < 16; p++) {
            double a = TAU * p / 16.0 + age * 0.024;
            boolean major = (p % 2 == 0);
            Vec3 innerP = radial(apex, 0.68 + 0.78 * bloom, a, 0.0);
            Vec3 outerP = radial(apex, (major ? 1.85 : 1.32) + (major ? 2.95 : 2.15) * bloom, a,
                    (major ? 0.58 : -0.34) * Math.sin(p * 1.15 + age * 0.09));
            beam(layers.glow(), innerP, outerP, (major ? 0.115 : 0.072) * crownFade,
                    major ? vLit : vAccent, crownFade * (major ? 0.82 : 0.64), 0.0);
            glint(layers.glow(), outerP, (major ? 0.30 : 0.20) * crownFade, major ? vLit : vCol, crownFade * 0.90);
        }

        // --- ACT 3: DUAL OVERHEAD SHIMMERING TRIUMPH AURORA BOREALIS SKY-CANOPY ---
        double auroraVis = Mth.clamp(age / 10.0, 0.0, 1.0) * f;
        drawAuroraRing(vp, cam, center.add(0.0, 7.2 + 2.2 * rise, 0.0), 3.8 + 4.8 * bloom, 4.0,
                timeSec * 0.95, auroraVis * 0.78, vCol, vLit);
        drawAuroraRing(vp, cam, center.add(0.0, 9.4 + 2.8 * rise, 0.0), 6.2 + 7.8 * bloom, 3.6,
                -timeSec * 0.72, auroraVis * 0.56, vAccent, vLit);

        // --- ACT 4: 144 RISING SKY-LANTERNS + 6 STAGGERED 3D AERIAL STAR-BLOOM FIREWORKS ---
        for (int i = 0; i < 96; i++) {
            double rising = ease((age - i % 13) / 72.0);
            Vec3 p = radial(center, AlphaTrialManager.BARRIER_RADIUS + rising * (0.9 + Math.sin(i * 2.13)),
                    i * TAU / 96.0 + rising * 0.30, (i % 7) * 0.30 + rising * (4.2 + i % 12));
            double rem = fade(age + i % 17, 94.0);
            int lCol = i % 3 == 0 ? vLit : (i % 3 == 1 ? vAccent : vCol);
            glint(layers.glow(), p, 0.20 + 0.09 * Math.sin(i * 14.5 + age * 0.22), lCol, rem * 0.92);
            if (i % 3 == 0) {
                beam(layers.glow(), p.add(0.0, -0.95, 0.0), p, 0.045, lCol, 0.0, rem * 0.54);
            }
        }
        for (int i = 0; i < 48; i++) {
            double rising = ease((age - i % 11) / 68.0);
            double rad = 2.6 + (i % 6) * 2.15 + rising * 0.8;
            Vec3 p = radial(center, rad, i * 2.39996323 + rising * 0.45, 0.5 + (i % 5) * 0.45 + rising * (5.2 + i % 9));
            double rem = fade(age + i % 15, 92.0);
            int lCol = i % 2 == 0 ? vLit : vAccent;
            glint(layers.glow(), p, 0.18 + 0.08 * Math.cos(i * 11.3 + age * 0.24), lCol, rem * 0.88);
            if (i % 2 == 0) {
                beam(layers.glow(), p.add(0.0, -0.82, 0.0), p, 0.038, lCol, 0.0, rem * 0.48);
            }
        }

        // 6 Staggered 3D Chrysanthemum Aerial Star-Bloom Fireworks erupting across the celebratory sky!
        for (int b = 0; b < VICTORY_BLOOM_TICKS.length; b++) {
            double bAge = age - VICTORY_BLOOM_TICKS[b];
            if (bAge < 0.0 || bAge >= 28.0) continue;
            Vec3 bc = victoryBloomCenter(center, b);
            double bf = fade(bAge, 28.0);
            double spread = ease(bAge / 17.0);
            double droop = 0.0022 * bAge * bAge;
            int bCol = (b % 2 == 0) ? vCol : vAccent;
            if (bAge < 9.0) {
                double pop = fade(bAge, 9.0);
                glint(layers.glow(), bc, 0.45 + 0.95 * pop, vLit, pop * 0.95);
            }
            orbitRing(layers.glow(), bc.add(0.0, -droop * 0.5, 0.0), 0.35 + 2.45 * spread,
                    bAge * 1.4 + b, b * 1.1, (b % 2 == 0 ? 0.52 : -0.58), bCol, bf * 0.62);
            int rays = 18;
            for (int r = 0; r < rays; r++) {
                double yDir = 1.0 - 2.0 * (r + 0.5) / rays;
                double ringR = Math.sqrt(Math.max(0.0, 1.0 - yDir * yDir));
                double theta = r * 2.39996323 + b * 1.7;
                Vec3 dir = new Vec3(Math.cos(theta) * ringR, yDir, Math.sin(theta) * ringR);
                double len = 0.30 + (2.45 + 0.55 * Math.cos(r * 3.1 + b)) * spread;
                double tailLen = Math.max(0.10, len - 0.95 * Math.min(1.0, bAge / 7.0));
                Vec3 tail = bc.add(dir.scale(tailLen)).add(0.0, -droop * 0.55, 0.0);
                Vec3 tip = bc.add(dir.scale(len)).add(0.0, -droop, 0.0);
                int rayCol = (r % 3 == 0) ? vLit : bCol;
                beam(layers.glow(), tail, tip, 0.055 * bf, rayCol, 0.0, bf * 0.88);
                glint(layers.glow(), tip, 0.16 * bf, vLit, bf * 0.92);
            }
        }

        SkillPostFrame.addLight(apex, 28.0, vLit, crownFade * VfxTuning.RITUAL_VICTORY_LIGHT);
        SkillPostFrame.addLight(center.add(0.0, 1.8, 0.0), 16.0, vCol, crownFade * 0.44);
        SkillPostFrame.addGodRay(apex, crownFade * 0.46);
    }

    /** Tick-0 grand opening celebratory particle fountain for TrialMoment.VICTORY. */
    public static void presentVictoryParticles(ClientLevel level, TrialCue cue) {
        Vec3 center = cue.center();
        int vCol = realmColor(cue.trialKind(), GOLD_COL);
        int vLit = realmLight(cue.trialKind(), GOLD_LIT);
        var dust = SkillParticles.dust(vCol, vLit, 0.95F);

        // Central altar triumphant fountain
        for (int i = 0; i < 40; i++) {
            double a = TAU * i / 40.0;
            double speed = 0.08 + (i % 4) * 0.045;
            Vec3 origin = radial(center, 0.75, a, 0.85 + (i % 3) * 0.25);
            Vec3 vel = new Vec3(Math.cos(a) * speed, 0.18 + (i % 5) * 0.055, Math.sin(a) * speed);
            SkillParticles.emit(level, i % 3 == 0 ? ParticleTypes.FIREWORK : (i % 3 == 1 ? ParticleTypes.END_ROD : dust), origin, vel);
        }
        // 4 Outer altar celebratory upward spark plumes
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 outerPos = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i))).add(0.0, 1.0, 0.0);
            SkillParticles.scatter(level, ParticleTypes.END_ROD, outerPos, 8, 0.32, 0.35, 0.09);
            SkillParticles.scatter(level, ParticleTypes.FIREWORK, outerPos.add(0.0, 0.2, 0.0), 6, 0.28, 0.30, 0.11);
        }
        // Dissolving 18m barrier ring lifts into golden starlight
        for (int i = 0; i < 48; i++) {
            double a = TAU * i / 48.0;
            Vec3 p = radial(center, AlphaTrialManager.BARRIER_RADIUS, a, 0.25 + (i % 5) * 0.55);
            SkillParticles.emit(level, i % 2 == 0 ? dust : ParticleTypes.END_ROD, p,
                    new Vec3(0.0, 0.16 + (i % 3) * 0.04, 0.0));
        }
        // Celebratory burst where the defeated boss fell (if away from altar)
        if (cue.focus().distanceToSqr(center) > 2.25) {
            SkillParticles.scatter(level, ParticleTypes.FIREWORK, cue.focus().add(0.0, 1.0, 0.0), 22, 0.65, 0.75, 0.18);
            SkillParticles.scatter(level, ParticleTypes.END_ROD, cue.focus().add(0.0, 1.2, 0.0), 16, 0.55, 0.65, 0.14);
        }
    }

    /** Per-tick live aerial star-bloom firework showers and drifting starlight for TrialMoment.VICTORY. */
    public static void tickVictoryParticles(ClientLevel level, TrialCue cue, long age) {
        Vec3 center = cue.center();
        int vCol = realmColor(cue.trialKind(), GOLD_COL);
        int vLit = realmLight(cue.trialKind(), GOLD_LIT);
        var dust = SkillParticles.dust(vCol, vLit, 0.88F);

        // Synced Minecraft firework-spark bursts at each of the 6 staggered aerial Star-Blooms!
        for (int b = 0; b < VICTORY_BLOOM_TICKS.length; b++) {
            if (age == VICTORY_BLOOM_TICKS[b]) {
                Vec3 bc = victoryBloomCenter(center, b);
                for (int r = 0; r < 24; r++) {
                    double yDir = 1.0 - 2.0 * (r + 0.5) / 24.0;
                    double ringR = Math.sqrt(Math.max(0.0, 1.0 - yDir * yDir));
                    double theta = r * 2.39996323 + b * 1.7;
                    Vec3 vel = new Vec3(Math.cos(theta) * ringR, yDir, Math.sin(theta) * ringR).scale(0.18 + (r % 3) * 0.06);
                    SkillParticles.emit(level, r % 3 == 0 ? ParticleTypes.END_ROD : (r % 3 == 1 ? ParticleTypes.FIREWORK : dust),
                            bc, vel);
                }
            }
        }

        // Continuous triumphant golden starlight drift across the arena
        if (age >= 2 && age <= 72 && age % 2 == 0) {
            double a = age * 0.42;
            for (int i = 0; i < 4; i++) {
                double ang = a + i * TAU / 4.0;
                double rad = 1.8 + ((age + i * 7) % 13) * 1.1;
                Vec3 p = radial(center, rad, ang, 1.0 + ((age + i * 5) % 9) * 0.85);
                SkillParticles.emit(level, i % 2 == 0 ? ParticleTypes.END_ROD : dust, p,
                        new Vec3(Math.cos(ang) * 0.02, 0.08, Math.sin(ang) * 0.02));
            }
            // Altar ascending triumph embers
            Vec3 spire = radial(center, 0.65, -age * 0.35, 1.2 + (age % 12) * 0.55);
            SkillParticles.emit(level, ParticleTypes.GLOW, spire, new Vec3(0.0, 0.14, 0.0));
        }
    }

    private static Vec3 victoryBloomCenter(Vec3 center, int idx) {
        return radial(center, VICTORY_BLOOM_RADII[idx], VICTORY_BLOOM_ANGLES[idx], VICTORY_BLOOM_HEIGHTS[idx]);
    }

    private static int victoryAccentColor(byte trialKind) {
        return switch (trialKind) {
            case 1 -> 0xA8ECFF;
            case 2 -> 0xFFA438;
            case 3 -> 0x5EE8E6;
            default -> 0xFFD278;
        };
    }

    // =========================================================================
    // 6. ORIGINAL 3D SCULPTURAL HELPERS (ZERO MOONFALL REUSE!)
    // =========================================================================

    /** Original 3D Floating 8-Spire Crimson Sovereign Crown for Alpha Trial Phase 1. */
    private static void drawSovereignCrown(Layers layers, Vec3 center, double radius, double spireHeight,
                                           double yaw, double opacity, int baseCol, int tipCol) {
        if (opacity <= 0.01) return;
        Vec3 bandY = center.add(0.0, -0.58, 0.0);
        ring(layers.aura(), bandY, EAST, SOUTH, radius, 0.22, baseCol, opacity * 0.42, 32);
        ring(layers.glow(), bandY, EAST, SOUTH, radius, 0.065, tipCol, opacity * 0.78, 32);
        ring(layers.glow(), bandY.add(0.0, 0.28, 0.0), EAST, SOUTH, radius * 1.03, 0.038, baseCol, opacity * 0.56, 32);

        int spires = 8;
        for (int i = 0; i < spires; i++) {
            double a = yaw + TAU * i / spires;
            double nextA = yaw + TAU * (i + 1) / spires;
            boolean major = (i % 2 == 0);
            double h = spireHeight * (major ? 1.0 : 0.64);
            double flare = radius * (major ? 1.24 : 1.12);
            Vec3 baseL = radial(bandY, radius, a - 0.16, 0.0);
            Vec3 baseR = radial(bandY, radius, a + 0.16, 0.0);
            Vec3 peak = radial(bandY, flare, a, h);
            Vec3 midArch = radial(bandY, radius * 1.04, (a + nextA) * 0.5, 0.38);

            // Translucent dark-garnet crown horn facet + glowing ember ridge
            int darkFill = tint(0x280510, opacity * 0.56);
            int litFill = tint(baseCol, opacity * 0.42);
            layers.aura().quad(baseL, baseR, peak, peak, darkFill, darkFill, litFill, litFill);
            beam(layers.glow(), baseL, peak, major ? 0.048 : 0.034, tipCol, opacity * 0.48, opacity * 0.90);
            beam(layers.glow(), baseR, peak, major ? 0.048 : 0.034, tipCol, opacity * 0.48, opacity * 0.90);
            beam(layers.glow(), baseR, midArch, 0.030, baseCol, opacity * 0.55, opacity * 0.45);
            if (major) {
                glint(layers.glow(), peak, 0.24, tipCol, opacity * 0.85);
            }
        }
    }

    /** Original 3D Floating Cardinal Compass Rose for Overworld Trial Stage 1. */
    private static void drawCompassRose(Layers layers, Vec3 center, double radius, double yaw,
                                        double opacity, int col, int lit) {
        if (opacity <= 0.01) return;
        ring(layers.glow(), center, EAST, SOUTH, radius * 0.72, 0.048, lit, opacity * 0.55, 40);
        ring(layers.aura(), center, EAST, SOUTH, radius * 0.72, 0.16, col, opacity * 0.24, 40);
        for (int i = 0; i < 8; i++) {
            double a = yaw + TAU * i / 8.0;
            boolean cardinal = (i % 2 == 0);
            double len = radius * (cardinal ? 1.15 : 0.84);
            Vec3 tip = radial(center, len, a, 0.0);
            Vec3 left = radial(center, radius * 0.56, a - 0.16, 0.0);
            Vec3 right = radial(center, radius * 0.56, a + 0.16, 0.0);
            Vec3 top = radial(center, radius * 0.62, a, cardinal ? 0.24 : 0.12);
            int fill = tint(col, opacity * (cardinal ? 0.34 : 0.20));
            layers.aura().quad(left, tip, right, top, fill, fill, fill, fill);
            beam(layers.glow(), left, tip, cardinal ? 0.040 : 0.025, lit, opacity * 0.45, opacity * 0.85);
            beam(layers.glow(), right, tip, cardinal ? 0.040 : 0.025, lit, opacity * 0.45, opacity * 0.85);
            if (cardinal) glint(layers.glow(), tip, 0.24, lit, opacity * 0.82);
        }
    }

    /** Slender glowing Minecraft Blaze-Rod Flame Pylon for Nether Trial Stage 2. */
    private static void drawBlazePylon(Layers layers, Vec3 center, double halfW, double halfH,
                                       double yaw, double opacity, int col, int lit) {
        if (opacity <= 0.01) return;
        Vec3 bot = center.add(0.0, -halfH, 0.0);
        Vec3 top = center.add(0.0, halfH, 0.0);
        Vec3 ax = new Vec3(Math.cos(yaw) * halfW, 0.0, Math.sin(yaw) * halfW);
        Vec3 az = new Vec3(-Math.sin(yaw) * halfW, 0.0, Math.cos(yaw) * halfW);
        Vec3[] corners = {ax, az, ax.scale(-1.0), az.scale(-1.0)};
        int botC = tint(col, opacity * 0.45);
        int topC = tint(lit, opacity * 0.65);
        for (int f = 0; f < 4; f++) {
            Vec3 c0 = corners[f], c1 = corners[(f + 1) & 3];
            layers.aura().quad(bot.add(c0), bot.add(c1), top.add(c1), top.add(c0), botC, botC, topC, topC);
            beam(layers.glow(), bot.add(c0), top.add(c0), 0.024, lit, opacity * 0.45, opacity * 0.82);
        }
        beam(layers.glow(), bot, top, halfW * 1.1, col, opacity * 0.55, opacity * 0.85);
        glint(layers.glow(), top.add(0.0, 0.08, 0.0), 0.20, lit, opacity * 0.80);
    }

    /** 4 Cathedral Vaulted Silver Arches uniting the 4 outer altars toward the central Alpha armillary. */
    private static void drawVaultedArches(Layers layers, Vec3 center, Vec3 apex, double timeSec,
                                          double opacity, int col, int lit) {
        if (opacity <= 0.01) return;
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 start = center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(i))).add(0.0, 0.92, 0.0);
            Vec3 end = apex.add(0.0, -1.35, 0.0);
            Vec3 prev = start;
            int segs = 14;
            for (int k = 1; k <= segs; k++) {
                double t = k / (double) segs;
                double arch = Math.sin(t * Math.PI) * 1.65;
                Vec3 next = start.lerp(end, t).add(0.0, arch, 0.0);
                double pulse = 0.72 + 0.28 * Math.sin(t * 10.0 - timeSec * 3.0 + i);
                double env = Math.sin(t * Math.PI);
                beam(layers.glow(), prev, next, 0.065 * (0.4 + 0.6 * env),
                        k % 2 == 0 ? lit : col, opacity * env * pulse, opacity * env * pulse);
                prev = next;
            }
        }
    }

    private RitualVfx() {}
}

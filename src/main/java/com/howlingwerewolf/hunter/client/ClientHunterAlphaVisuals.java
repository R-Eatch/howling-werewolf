/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.ClientSkillGeometry.Layers;
import com.howlingwerewolf.client.SkillParticles;
import com.howlingwerewolf.client.vfx.SkillPostFrame;
import com.howlingwerewolf.client.vfx.SkillShaderEngine;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;

/**
 * Dual-mode (Particle / Classic AND Enhanced GPU-Shader + 3D Geometry) VFX suite for the
 * Silver-Oath Tempering Anvil Hunter Alpha Trial:
 * - 20-block Silver-Eclipse Sanctuary Barrier with live proximity warning lattice & impact ripples
 * - 10-second 3-act Anvil Summoning Ceremony (Silver Astrolabe -> 4 Cardinal Helixes -> Singularity Fracture)
 * - Floating Silver-Oath Cross-Blade Astrolabe centerpiece evolving across Phase 1 & Revived Phase 2
 * - Grand Silver-Gold Cathedral Victory Finale with aerial star-bloom fireworks & rising sky-lanterns
 */
public final class ClientHunterAlphaVisuals {
    private static final double RADIUS = HunterAlphaTrialManager.BARRIER_RADIUS;
    private static final double PROXIMITY = 6.0D;
    private static final int MAX_CUES = 32;

    private static final int[] VICTORY_BLOOM_TICKS = {8, 17, 27, 38, 50};
    private static final double[] VICTORY_BLOOM_RADII = {5.5, 8.2, 6.8, 9.4, 7.2};
    private static final double[] VICTORY_BLOOM_HEIGHTS = {7.8, 10.2, 11.8, 9.0, 12.6};
    private static final double[] VICTORY_BLOOM_ANGLES = {0.4, 1.7, 2.9, 4.2, 5.5};

    private record Palette(int color, int light, DustColorTransitionOptions dust, DustColorTransitionOptions boldDust) {
        Palette(int color, int light) {
            this(color, light,
                    new DustColorTransitionOptions(rgb(color), rgb(light), 0.92F),
                    new DustColorTransitionOptions(rgb(color), rgb(light), 1.65F));
        }
    }

    private static final Palette SILVER_IGNITE = new Palette(0x58C8FF, 0xEFFBFF);
    private static final Palette ECLIPSE_GOLD = new Palette(0xE8B442, 0xFFF3C8);
    private static final Palette HUNTER_CLASH = new Palette(0xD83A5E, 0xFFD978);
    private static final Palette MOON_AMETHYST = new Palette(0xA855F7, 0xF3E8FF);
    private static final Palette PALE_STARLIGHT = new Palette(0x98DCFF, 0xFFFFFF);
    private static final Palette VICTORY_GOLD = new Palette(0xFFD254, 0xFFF8E0);

    private record ActiveCue(HunterSkillVisualPacket packet, long startTick) {
        double age(double now) { return Math.max(0.0D, now - startTick); }
    }

    private static final Set<SilverForgeBlockEntity> ANVILS = new HashSet<>();
    private static final ArrayDeque<ActiveCue> CUES = new ArrayDeque<>();
    private static Level currentLevel;

    public static void trackAnvil(Level level, BlockPos pos, BlockState state, SilverForgeBlockEntity anvil) {
        setLevel(level);
        if (anvil.isTrialActive()) {
            ANVILS.add(anvil);
        }
    }

    private static void setLevel(Level level) {
        if (currentLevel == level) return;
        ANVILS.clear();
        CUES.clear();
        currentLevel = level;
    }

    public static void reset() {
        ANVILS.clear();
        CUES.clear();
        currentLevel = null;
    }

    public static void receiveCue(HunterSkillVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        setLevel(mc.level);
        long now = mc.level.getGameTime();
        if (CUES.size() >= MAX_CUES) CUES.removeFirst();
        CUES.addLast(new ActiveCue(packet, now));

        boolean enhanced = ClientEffectStyle.current().usesWorldGeometry();
        emitCueBurstParticles(mc.level, packet, enhanced);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        setLevel(mc.level);
        if (mc.isPaused()) return;
        ClientLevel level = mc.level;
        Player player = mc.player;
        long now = level.getGameTime();
        boolean enhanced = ClientEffectStyle.current().usesWorldGeometry();

        ANVILS.removeIf(a -> a.isRemoved() || !a.isTrialActive());
        CUES.removeIf(c -> now - c.startTick >= c.packet.durationTicks());

        // Per-tick Victory aerial firework particles (works identically in BOTH Particle & Enhanced styles!)
        for (ActiveCue cue : CUES) {
            if (cue.packet.kind() == HunterSkillVisualPacket.Kind.ALPHA_TRIAL_VICTORY) {
                tickVictoryParticles(level, cue.packet.origin(), now - cue.startTick);
            }
        }

        for (SilverForgeBlockEntity anvil : ANVILS) {
            Vec3 base = Vec3.atBottomCenterOf(anvil.getBlockPos());
            if (base.distanceToSqr(player.position()) > 76.0D * 76.0D) continue;
            Palette pal = paletteFor(anvil);
            double radius = radiusFor(anvil);

            if (enhanced) {
                if (now % 4 == 0) {
                    emitEnhancedBarrierParticles(level, base, player.position(), radius, now, pal);
                    emitEnhancedAnvilParticles(level, base, anvil, now, pal);
                }
            } else {
                // Rich standalone Particle Mode (CLASSIC): crisp barrier + summoning + core halo!
                emitClassicBarrierParticles(level, base, player.position(), radius, now, pal);
                emitClassicAnvilParticles(level, base, anvil, now, pal);
            }
        }
    }

    // =========================================================================
    // 1. PARTICLE MODE (CLASSIC) & AMBIENT PARTICLES
    // =========================================================================

    private static void emitClassicBarrierParticles(ClientLevel level, Vec3 center, Vec3 viewer, double radius, long now, Palette pal) {
        // Always-visible 3-tier glowing perimeter lattice so the full arena reads clearly from anywhere inside!
        int points = 64;
        int phase = (int) (now & 1L);
        for (int i = phase; i < points; i += 2) {
            double a = TAU * i / points + now * 0.004D;
            double bandY = 0.45D + (i % 4) * 1.15D;
            Vec3 p = radial(center, radius, a, bandY);
            level.addAlwaysVisibleParticle(i % 6 == 0 ? ParticleTypes.END_ROD : pal.boldDust,
                    p.x, p.y, p.z, 0.0D, 0.035D, 0.0D);
        }
        // 16 vertical sanctuary light-pillars standing around the horizon (always visible)
        if (now % 2 == 0) {
            for (int i = 0; i < 16; i++) {
                double a = TAU * i / 16.0D + now * 0.003D;
                for (int layer = 0; layer < 2; layer++) {
                    double y = 0.55D + (((now / 2 + i * 2 + layer * 4) % 8) * 0.85D);
                    Vec3 p = radial(center, radius, a, y);
                    level.addAlwaysVisibleParticle(
                            layer == 0 ? ParticleTypes.END_ROD
                                    : (i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : pal.boldDust),
                            p.x, p.y, p.z, 0.0D, 0.065D, 0.0D);
                }
            }
        }
        // Upper crown ring at y = 6.2 marking the top rim of the sanctuary wall
        if (now % 3 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = TAU * i / 24.0D - now * 0.006D;
                Vec3 p = radial(center, radius, a, 6.2D);
                level.addAlwaysVisibleParticle(i % 2 == 0 ? pal.boldDust : ParticleTypes.END_ROD,
                        p.x, p.y, p.z, 0.0D, 0.01D, 0.0D);
            }
        }
        // Dense proximity shield curtain when player approaches within 6 blocks of the barrier edge
        double distToWall = Math.abs(Math.hypot(viewer.x - center.x, viewer.z - center.z) - radius);
        if (distToWall < PROXIMITY) {
            double facing = Math.atan2(viewer.z - center.z, viewer.x - center.x);
            for (int i = -5; i <= 5; i++) {
                double a = facing + i * 0.052D;
                double y = 0.45D + Math.floorMod((int) now + i * 5, 18) * 0.26D;
                Vec3 p = radial(center, radius, a, y);
                level.addAlwaysVisibleParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD,
                        p.x, p.y, p.z, 0.0D, 0.045D, 0.0D);
            }
        }
    }

    private static void emitClassicAnvilParticles(ClientLevel level, Vec3 center, SilverForgeBlockEntity anvil, long now, Palette pal) {
        if (anvil.isActivationPhase()) {
            double age = anvil.clientRitualAge(now);
            double total = activationTicksFor(anvil);
            double conv = anvil.isContractTrialActive() ? total * 0.35D : HunterAlphaTrialManager.CONVERGENCE_START;
            double ritualProg = Mth.clamp(age / total, 0.0D, 1.0D);
            Vec3 apex = center.add(0.0D, 5.4D, 0.0D);

            // Ground dual concentric silver seal rings + 6-pointed star edges
            if (now % 2 == 0) {
                double outerR = 2.0D + 3.8D * ease(age / 55.0D);
                for (int i = 0; i < 24; i++) {
                    double a = TAU * i / 24.0D + age * 0.045D;
                    Vec3 p = radial(center, outerR, a, 0.16D);
                    level.addAlwaysVisibleParticle(i % 3 == 0 ? ParticleTypes.END_ROD : pal.boldDust,
                            p.x, p.y, p.z, 0.0D, 0.035D, 0.0D);
                }
                // Inner 6-point hexagram vertices & spokes
                double innerR = outerR * 0.62D;
                for (int i = 0; i < 6; i++) {
                    double a1 = TAU * i / 6.0D - age * 0.03D;
                    double a2 = TAU * ((i + 2) % 6) / 6.0D - age * 0.03D;
                    Vec3 v1 = radial(center, innerR, a1, 0.18D);
                    Vec3 v2 = radial(center, innerR, a2, 0.18D);
                    double t = ((now / 2 + i) % 5) / 4.0D;
                    Vec3 edge = v1.lerp(v2, t);
                    level.addAlwaysVisibleParticle(ECLIPSE_GOLD.boldDust, edge.x, edge.y, edge.z, 0.0D, 0.02D, 0.0D);
                }
            }

            // Central rising double-helix silver/gold beam from anvil surface up to the floating singularity
            for (int h = 0; h < 2; h++) {
                double baseA = age * 0.24D + h * Math.PI;
                for (int s = 0; s < 4; s++) {
                    double u = ((now % 6) / 6.0D + s * 0.25D) % 1.0D;
                    double y = 1.05D + u * 4.45D;
                    double rad = 0.55D * (1.0D - u * 0.45D);
                    Vec3 p = radial(center, rad, baseA + u * Math.PI * 2.5D, y);
                    level.addAlwaysVisibleParticle(
                            h == 0 ? pal.boldDust : (age >= conv ? HUNTER_CLASH.boldDust : ECLIPSE_GOLD.boldDust),
                            p.x, p.y, p.z, 0.0D, 0.04D, 0.0D);
                }
            }

            // Glowing Singularity Orb hovering at y = 5.4 above the anvil (growing as convergence builds)
            double orbR = 0.65D + ritualProg * 0.75D;
            for (int i = 0; i < 8; i++) {
                double theta = age * 0.22D + TAU * i / 8.0D;
                double phi = Math.sin(age * 0.15D + i * 1.1D) * 1.25D;
                Vec3 pt = apex.add(Math.cos(theta) * Math.cos(phi) * orbR,
                        Math.sin(phi) * orbR,
                        Math.sin(theta) * Math.cos(phi) * orbR);
                level.addAlwaysVisibleParticle(
                        i % 3 == 0 ? ParticleTypes.END_ROD
                                : (age >= conv ? HUNTER_CLASH.boldDust : pal.boldDust),
                        pt.x, pt.y, pt.z, 0.0D, 0.015D, 0.0D);
            }

            // Act 2: 4 dense spiraling cardinal energy ribbons climbing from ground to the Singularity
            if (age >= conv && age < total - 18.0D) {
                double prog = Mth.clamp((age - conv) / Math.max(1.0D, total - conv - 18.0D), 0.0D, 1.0D);
                for (int i = 0; i < 4; i++) {
                    double baseA = TAU * i / 4.0D + age * 0.06D;
                    Vec3 start = radial(center, 3.6D, baseA, 0.40D);
                    for (int k = 0; k < 5; k++) {
                        double u = Mth.clamp(k * 0.20D + (now % 5) * 0.04D, 0.0D, 1.0D);
                        Vec3 pt = start.lerp(apex, u).add(
                                Math.cos(age * 0.25D + i * 1.57D + u * 4.0D) * 0.45D * (1.0D - u),
                                Math.sin(Math.PI * u) * 0.95D,
                                Math.sin(age * 0.25D + i * 1.57D + u * 4.0D) * 0.45D * (1.0D - u));
                        level.addAlwaysVisibleParticle(
                                k % 2 == 0 ? (prog > 0.45D ? HUNTER_CLASH.boldDust : ECLIPSE_GOLD.boldDust)
                                        : ParticleTypes.SOUL_FIRE_FLAME,
                                pt.x, pt.y, pt.z, 0.0D, 0.03D, 0.0D);
                    }
                }
            }

            // Act 3: Implosion vortex pulling sparks inward just before Alpha materializes!
            if (age >= total - 30.0D) {
                for (int i = 0; i < 10; i++) {
                    double a = age * 0.55D + TAU * i / 10.0D;
                    Vec3 spawn = radial(apex, 3.2D, a, (i % 3 - 1) * 0.9D);
                    Vec3 inward = apex.subtract(spawn).scale(0.14D);
                    level.addAlwaysVisibleParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD,
                            spawn.x, spawn.y, spawn.z, inward.x, inward.y, inward.z);
                }
            }
            if (now % 2 == 0) {
                level.addAlwaysVisibleParticle(ParticleTypes.ENCHANT, center.x, center.y + 1.4D, center.z,
                        (level.random.nextDouble() - 0.5D) * 1.6D, 0.9D, (level.random.nextDouble() - 0.5D) * 1.6D);
            }
        } else if (now % 2 == 0) {
            // Battle phase: glowing crimson/gold floating crown & ground seal above the anvil
            Vec3 core = center.add(0.0D, 6.2D, 0.0D);
            for (int i = 0; i < 10; i++) {
                double a = now * 0.14D + TAU * i / 10.0D;
                Vec3 p = radial(core, 2.0D, a, Math.sin(now * 0.14D + i) * 0.65D);
                level.addAlwaysVisibleParticle(i % 3 == 0 ? ParticleTypes.END_ROD : pal.boldDust,
                        p.x, p.y, p.z, 0.0D, 0.025D, 0.0D);
            }
            for (int i = 0; i < 8; i++) {
                double a = TAU * i / 8.0D - now * 0.05D;
                Vec3 g = radial(center, 3.6D, a, 0.15D);
                level.addAlwaysVisibleParticle(anvil.isAlphaRevived() ? ParticleTypes.SOUL_FIRE_FLAME : pal.boldDust,
                        g.x, g.y, g.z, 0.0D, 0.025D, 0.0D);
            }
            Vec3 spire = center.add(0.0D, 1.2D + (now % 20) * 0.26D, 0.0D);
            level.addAlwaysVisibleParticle(anvil.isAlphaRevived() ? ParticleTypes.SOUL_FIRE_FLAME : ECLIPSE_GOLD.boldDust,
                    spire.x, spire.y, spire.z, 0.0D, 0.055D, 0.0D);
        }
    }

    private static void emitEnhancedBarrierParticles(ClientLevel level, Vec3 center, Vec3 viewer, double radius, long now, Palette pal) {
        for (int i = 0; i < 10; i++) {
            double a = now * 0.015D + TAU * i / 10.0D;
            Vec3 p = radial(center, radius, a, 0.35D + (i % 3) * 1.2D);
            level.addParticle(pal.dust, p.x, p.y, p.z, 0.0D, 0.06D, 0.0D);
            if (i % 2 == 0) {
                SkillParticles.emit(level, ParticleTypes.END_ROD, radial(center, radius - 0.15D, a + 0.05D, 0.3D),
                        new Vec3(0.0D, 0.075D, 0.0D));
            }
        }
        double distToWall = Math.abs(Math.hypot(viewer.x - center.x, viewer.z - center.z) - radius);
        if (distToWall < PROXIMITY) {
            double facing = Math.atan2(viewer.z - center.z, viewer.x - center.x);
            for (int i = -3; i <= 3; i++) {
                double a = facing + i * 0.06D;
                Vec3 p = radial(center, radius, a, 0.5D + Math.floorMod((int) now + i * 4, 14) * 0.20D);
                level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0.0D, 0.055D, 0.0D);
            }
        }
    }

    private static void emitEnhancedAnvilParticles(ClientLevel level, Vec3 center, SilverForgeBlockEntity anvil, long now, Palette pal) {
        Vec3 core = anvil.isActivationPhase()
                ? center.add(0.0D, 2.2D + 3.2D * ease(anvil.clientRitualAge(now) / activationTicksFor(anvil)), 0.0D)
                : center.add(0.0D, 6.6D, 0.0D);
        double a = now * 0.28D;
        SkillParticles.emit(level, ParticleTypes.END_ROD, radial(core, 2.1D, a, Math.sin(now * 0.16D) * 1.2D),
                new Vec3(0.0D, 0.025D, 0.0D));
        SkillParticles.emit(level, anvil.isAlphaRevived() ? ParticleTypes.SOUL_FIRE_FLAME : pal.dust,
                radial(core, 1.9D, a + Math.PI, Math.cos(now * 0.20D) * 1.1D), new Vec3(0.0D, 0.03D, 0.0D));
    }

    private static void emitCueBurstParticles(ClientLevel level, HunterSkillVisualPacket p, boolean enhanced) {
        Vec3 center = p.origin();
        Vec3 focus = p.target();
        int scale = enhanced ? 1 : 2;
        switch (p.kind()) {
            case ALPHA_TRIAL_IGNITE -> {
                for (int i = 0; i < 24 * scale; i++) {
                    double a = TAU * i / (24.0D * scale);
                    Vec3 pos = radial(center, 1.2D, a, 1.0D);
                    level.addParticle(i % 2 == 0 ? ParticleTypes.END_ROD : SILVER_IGNITE.dust,
                            pos.x, pos.y, pos.z, Math.cos(a) * 0.14D, 0.12D, Math.sin(a) * 0.14D);
                }
            }
            case ALPHA_TRIAL_ARRIVE -> {
                // 8 vertical rising spire bursts + crimson-gold shock ring!
                for (int s = 0; s < 8; s++) {
                    double a = TAU * s / 8.0D;
                    Vec3 base = radial(center, 3.4D, a, 0.2D);
                    for (int h = 0; h < 6 * scale; h++) {
                        level.addParticle(s % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : HUNTER_CLASH.dust,
                                base.x, base.y + h * (0.65D / scale), base.z, 0.0D, 0.12D, 0.0D);
                    }
                }
                SkillParticles.scatter(level, ParticleTypes.END_ROD, focus.add(0.0D, 1.4D, 0.0D), 28 * scale, 1.1D, 1.2D, 0.16D);
                SkillParticles.scatter(level, ParticleTypes.CRIMSON_SPORE, focus.add(0.0D, 1.4D, 0.0D), 24 * scale, 1.2D, 1.0D, 0.10D);
            }
            case ALPHA_TRIAL_REVIVE -> {
                SkillParticles.scatter(level, ParticleTypes.TOTEM_OF_UNDYING, focus.add(0.0D, 1.5D, 0.0D), 54 * scale, 1.0D, 1.3D, 0.18D);
                SkillParticles.scatter(level, ParticleTypes.END_ROD, focus.add(0.0D, 1.4D, 0.0D), 32 * scale, 0.9D, 1.2D, 0.16D);
                for (int i = 0; i < 32; i++) {
                    double a = TAU * i / 32.0D;
                    level.addParticle(PALE_STARLIGHT.dust,
                            focus.x + Math.cos(a) * 1.6D, focus.y + 0.5D, focus.z + Math.sin(a) * 1.6D,
                            Math.cos(a) * 0.22D, 0.08D, Math.sin(a) * 0.22D);
                }
            }
            case ALPHA_TRIAL_BARRIER_HIT -> {
                Palette pal = p.comboStep() >= 2 ? PALE_STARLIGHT : (p.comboStep() == 1 ? HUNTER_CLASH : SILVER_IGNITE);
                for (int i = 0; i < 10 * scale; i++) {
                    double a = TAU * i / (10.0D * scale);
                    level.addParticle(i % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : pal.dust,
                            focus.x, focus.y, focus.z,
                            Math.cos(a) * 0.10D, (i % 3 - 1) * 0.08D, Math.sin(a) * 0.10D);
                }
            }
            case ALPHA_TRIAL_VICTORY -> {
                for (int i = 0; i < 44; i++) {
                    double a = TAU * i / 44.0D;
                    Vec3 rim = radial(center, p.radius(), a, 0.4D + (i % 4) * 0.5D);
                    level.addParticle(i % 2 == 0 ? ParticleTypes.END_ROD : VICTORY_GOLD.dust,
                            rim.x, rim.y, rim.z, 0.0D, 0.18D + (i % 3) * 0.05D, 0.0D);
                }
                SkillParticles.scatter(level, ParticleTypes.TOTEM_OF_UNDYING, center.add(0.0D, 1.4D, 0.0D), 48, 1.1D, 1.2D, 0.18D);
                SkillParticles.scatter(level, ParticleTypes.FIREWORK, focus.add(0.0D, 1.2D, 0.0D), 28, 0.9D, 0.9D, 0.18D);
            }
            default -> {}
        }
    }

    private static void tickVictoryParticles(ClientLevel level, Vec3 center, long age) {
        for (int b = 0; b < VICTORY_BLOOM_TICKS.length; b++) {
            if (age == VICTORY_BLOOM_TICKS[b]) {
                Vec3 bc = radial(center, VICTORY_BLOOM_RADII[b], VICTORY_BLOOM_ANGLES[b], VICTORY_BLOOM_HEIGHTS[b]);
                for (int r = 0; r < 24; r++) {
                    double yDir = 1.0D - 2.0D * (r + 0.5D) / 24.0D;
                    double ringR = Math.sqrt(Math.max(0.0D, 1.0D - yDir * yDir));
                    double theta = r * 2.39996323D + b * 1.7D;
                    Vec3 vel = new Vec3(Math.cos(theta) * ringR, yDir, Math.sin(theta) * ringR).scale(0.18D + (r % 3) * 0.05D);
                    level.addParticle(r % 3 == 0 ? ParticleTypes.END_ROD : (r % 3 == 1 ? ParticleTypes.FIREWORK : VICTORY_GOLD.dust),
                            bc.x, bc.y, bc.z, vel.x, vel.y, vel.z);
                }
            }
        }
        if (age >= 2 && age <= 76 && age % 2 == 0) {
            for (int i = 0; i < 4; i++) {
                double a = age * 0.36D + TAU * i / 4.0D;
                double rad = 2.0D + ((age + i * 7) % 15) * 1.15D;
                Vec3 p = radial(center, rad, a, 1.0D + ((age + i * 5) % 9) * 0.85D);
                level.addParticle(i % 2 == 0 ? ParticleTypes.END_ROD : VICTORY_GOLD.dust, p.x, p.y, p.z, 0.0D, 0.09D, 0.0D);
            }
        }
    }

    // =========================================================================
    // 2. ENHANCED MODE (GPU SHADERS + 3D WORLD GEOMETRY + DYNAMIC LIGHTING)
    // =========================================================================

    public static void renderWorld(RenderLevelStageEvent event, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientEffectStyle.current().usesWorldGeometry()) return;
        setLevel(mc.level);
        if (ANVILS.isEmpty() && CUES.isEmpty()) return;

        PoseStack pose = event.getPoseStack();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        Vec3 viewer = mc.player.getPosition(partialTick);
        double now = mc.level.getGameTime() + partialTick;
        double timeSec = now / 20.0D;
        boolean gpu = SkillShaderEngine.ready();
        Matrix4f viewProj = gpu ? new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()) : null;

        drawLayers(pose, camera, layers -> {
            // A. Active Tempering Anvil Trial Barriers & Centerpieces
            for (SilverForgeBlockEntity anvil : ANVILS) {
                if (anvil.isRemoved() || !anvil.isTrialActive()) continue;
                Vec3 center = Vec3.atBottomCenterOf(anvil.getBlockPos());
                if (center.distanceToSqr(camPos) > 90.0D * 90.0D && center.distanceToSqr(viewer) > 40.0D * 40.0D) continue;
                Palette pal = paletteFor(anvil);
                double radius = radiusFor(anvil);
                drawBarrier(viewProj, camPos, layers, center, viewer, radius, now, timeSec, pal, gpu);

                if (anvil.isActivationPhase()) {
                    drawActivationScene(viewProj, camPos, layers, center, anvil.clientRitualAge(now),
                            activationTicksFor(anvil), pal, now, timeSec, gpu);
                } else {
                    drawBattleCenterpiece(viewProj, camPos, layers, center, anvil.isAlphaRevived(), now, timeSec, gpu);
                }
            }

            // B. Transient Trial Cues (Ignite, Arrive, Revive, Barrier Ripple, Victory)
            for (ActiveCue cue : CUES) {
                double age = cue.age(now);
                int dur = Math.max(1, cue.packet.durationTicks());
                if (age >= dur) continue;
                drawCue(viewProj, camPos, layers, cue.packet, age, dur, timeSec, gpu);
            }
        });
    }

    private static void drawBarrier(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, Vec3 viewer,
                                    double radius, double now, double timeSec, Palette pal, boolean gpu) {
        Vec3 ground = center.add(0.0D, 0.05D, 0.0D);
        if (gpu) {
            drawBarrierCylinder(vp, cam, ground, radius, 11.5D, timeSec, 0.72D,
                    pal.color, pal.light, viewer, PROXIMITY + 1.5D);
        } else {
            // Non-shader Enhanced fallback: crisp 3D double ground ring + vertical pillar curtains
            ring(layers.aura(), ground, radius, 0.75D, pal.color, 0.30D);
            ring(layers.glow(), ground.add(0.0D, 0.04D, 0.0D), radius, 0.24D, pal.light, 0.70D);
            ring(layers.glow(), center.add(0.0D, 11.0D, 0.0D), radius, 0.18D, pal.light, 0.42D);
            for (int i = 0; i < 24; i++) {
                double a = TAU * i / 24.0D;
                Vec3 foot = radial(ground, radius, a, 0.05D);
                beam(layers.aura(), foot, foot.add(0.0D, 10.5D, 0.0D), 0.50D, pal.color, 0.18D, 0.0D);
                beam(layers.glow(), foot, foot.add(0.0D, 3.4D, 0.0D), 0.12D, pal.light, 0.58D, 0.0D);
            }
        }
        // Signature Silver-Oath Barrier Crown: 24 orbiting silver-gold starlight glints + 12 vertical spire threads
        Vec3 crown = center.add(0.0D, 11.2D, 0.0D);
        for (int i = 0; i < 24; i++) {
            double a = TAU * i / 24.0D + now * 0.011D;
            double bob = Math.sin(a * 6.0D - now * 0.07D) * 0.35D;
            Vec3 star = radial(crown, radius, a, bob);
            boolean major = (i % 2 == 0);
            glint(layers.glow(), star, major ? 0.42D : 0.20D, major ? ECLIPSE_GOLD.light : pal.light, 0.68D);
            if (major) {
                beam(layers.glow(), star.add(0.0D, -2.4D, 0.0D), star, 0.065D, pal.light, 0.0D, 0.52D);
            }
        }
    }

    private static void drawActivationScene(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center,
                                            double age, double total, Palette pal, double now, double timeSec, boolean gpu) {
        double conv = total <= HunterTrialManager.ACTIVATION_TICKS ? total * 0.35D : HunterAlphaTrialManager.CONVERGENCE_START;
        double prog = Mth.clamp(age / Math.max(1.0D, total), 0.0D, 1.0D);
        double glow = 0.32D + 0.58D * ease(age / Math.min(55.0D, total * 0.6D));
        Vec3 ground = center.add(0.0D, 0.06D, 0.0D);
        Vec3 apex = center.add(0.0D, 2.0D + 3.4D * ease(prog), 0.0D);

        // Ground Silver-Oath Cathedral Astrolabe Seal directly beneath the Tempering Anvil
        double sealR = 6.2D * (0.45D + 0.55D * ease(age / Math.min(45.0D, total * 0.55D)));
        if (gpu) {
            drawGroundSigil(vp, cam, ground, sealR, age * 0.026D, timeSec, glow * 0.80D, prog,
                    SIGIL_ASTROLABE, pal.color, 0.0D, ECLIPSE_GOLD.light, 0.0D);
            drawGroundSigil(vp, cam, ground.add(0.0D, 0.06D, 0.0D), sealR * 0.66D, -age * 0.042D, timeSec,
                    glow * 0.55D, prog, SIGIL_VORTEX, ECLIPSE_GOLD.color, 1.0D, pal.light, 0.0D);
        } else {
            ring(layers.aura(), ground, sealR, 0.45D, pal.color, glow * 0.42D);
            ring(layers.glow(), ground.add(0.0D, 0.03D, 0.0D), sealR, 0.12D, ECLIPSE_GOLD.light, glow * 0.85D);
            ring(layers.glow(), ground.add(0.0D, 0.05D, 0.0D), sealR * 0.65D, 0.09D, pal.light, glow * 0.72D);
        }

        // 4 Cardinal Silver-Oath Anchor Seals & Converging Helical Streams
        double convProg = Mth.clamp((age - conv) / Math.max(1.0D, total - conv), 0.0D, 1.0D);
        for (int i = 0; i < 4; i++) {
            double a = TAU * i / 4.0D + age * 0.014D;
            Vec3 anchor = radial(center, 3.2D, a, 0.07D);
            if (gpu) {
                drawGroundSigil(vp, cam, anchor, 1.15D, -age * 0.06D + i, timeSec, glow * 0.68D, prog,
                        SIGIL_VORTEX, ECLIPSE_GOLD.color, i, SILVER_IGNITE.light, 0.0D);
            } else {
                ring(layers.glow(), anchor, 1.1D, 0.08D, ECLIPSE_GOLD.light, glow * 0.75D);
            }
            if (age >= conv) {
                if (gpu) {
                    List<Vec3> spine = buildArcSpine(anchor.add(0.0D, 0.45D, 0.0D), apex, 1.35D, 0.24D, age * 0.12D + i, 18);
                    drawCrossedStream(vp, cam, spine, 0.18D + 0.09D * convProg, timeSec + i * 0.35D,
                            0.42D + 0.48D * convProg, convProg, SLASH_HELIX, SILVER_IGNITE.color, i, ECLIPSE_GOLD.light, 0.0D);
                } else {
                    helix(layers, anchor.add(0.0D, 0.45D, 0.0D), apex, 0.30D, 1.2D, age + i * 10.0D,
                            SILVER_IGNITE.color, ECLIPSE_GOLD.light, 0.45D + 0.45D * convProg, 28);
                }
            }
        }

        // Suspended Silver-Eclipse Singularity & Cross-Blade Armillary Relic above the Anvil!
        double coreR = 0.65D + 0.75D * ease(convProg);
        if (gpu) {
            drawCelestial(vp, cam, apex, coreR, timeSec, glow * 0.90D, prog,
                    CELESTIAL_FULLMOON, SILVER_IGNITE.color, 0.5D + 0.4D * Math.sin(now * 0.25D), ECLIPSE_GOLD.light, 0.0D);
            SkillPostFrame.addLight(apex, 18.0D, SILVER_IGNITE.color, glow * 0.85D);
            SkillPostFrame.addGodRay(apex, glow * 0.36D * convProg);
        }
        drawHunterCrossBladeRelic(layers, apex, 1.15D + 0.85D * ease(convProg), now, glow,
                SILVER_IGNITE.color, ECLIPSE_GOLD.light);
        beam(layers.glow(), center.add(0.0D, 1.05D, 0.0D), apex, 0.14D, ECLIPSE_GOLD.light, glow * 0.45D, glow * 0.88D);
    }

    private static void drawBattleCenterpiece(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center,
                                              boolean revived, double now, double timeSec, boolean gpu) {
        Vec3 core = center.add(0.0D, 6.8D, 0.0D);
        Vec3 anvilTop = center.add(0.0D, 1.05D, 0.0D);
        double pulse = 0.5D + 0.5D * Math.sin(now * 0.22D);

        if (revived) {
            // Phase 2 Revived: Blazing Pale Starlight Moonfire + Overhead Dual Aurora Canopies + Golden Relic
            if (gpu) {
                drawCelestial(vp, cam, core, 1.50D + 0.10D * pulse, timeSec, 0.92D, 1.0D,
                        CELESTIAL_MOONFIRE, PALE_STARLIGHT.color, 0.75D * pulse, PALE_STARLIGHT.light, 0.0D);
                drawAuroraRing(vp, cam, core.add(0.0D, 0.9D, 0.0D), 5.6D, 3.2D, timeSec, 0.72D,
                        0x56B8FF, 0xFFF8E0);
                drawAuroraRing(vp, cam, core.add(0.0D, 1.7D, 0.0D), 7.6D, 2.6D, -timeSec * 0.8D, 0.42D,
                        ECLIPSE_GOLD.color, 0xFFFFFF);
                SkillPostFrame.addLight(core, 24.0D, PALE_STARLIGHT.color, 0.85D);
                SkillPostFrame.addGodRay(core, 0.32D);
            }
            drawHunterCrossBladeRelic(layers, core, 2.35D, now * 1.35D, 0.92D, PALE_STARLIGHT.color, ECLIPSE_GOLD.light);
            beam(layers.glow(), anvilTop, core.add(0.0D, -1.6D, 0.0D), 0.16D, PALE_STARLIGHT.light, 0.34D, 0.68D);
        } else {
            // Phase 1 Alpha: Consecrated Gold & Crimson Clashing Eclipse Relic + 4 Floating Silver Sword Spires
            if (gpu) {
                drawCelestial(vp, cam, core, 1.38D + 0.08D * pulse, timeSec, 0.90D, 0.5D,
                        CELESTIAL_CROWN_HEART, HUNTER_CLASH.color, 0.7D * pulse, ECLIPSE_GOLD.light, 0.0D);
                SkillPostFrame.addLight(core, 22.0D, ECLIPSE_GOLD.color, 0.78D);
                SkillPostFrame.addGodRay(core, 0.26D);
            }
            drawHunterCrossBladeRelic(layers, core, 2.15D, now, 0.88D, ECLIPSE_GOLD.color, HUNTER_CLASH.light);
            // 4 floating vertical silver-gold cross-blade pylons orbiting the centerpiece
            for (int i = 0; i < 4; i++) {
                double a = TAU * i / 4.0D - timeSec * 0.48D;
                Vec3 p = radial(core, 3.15D, a, Math.sin(timeSec * 2.0D + i * 1.5D) * 0.42D);
                beam(layers.glow(), p.add(0.0D, -0.95D, 0.0D), p.add(0.0D, 1.15D, 0.0D), 0.11D, ECLIPSE_GOLD.light, 0.35D, 0.85D);
                beam(layers.glow(), radial(p, 0.42D, a + Math.PI * 0.5D, 0.38D),
                        radial(p, -0.42D, a + Math.PI * 0.5D, 0.38D), 0.08D, SILVER_IGNITE.light, 0.78D, 0.78D);
                glint(layers.glow(), p.add(0.0D, 0.38D, 0.0D), 0.26D, 0xFFFFFF, 0.85D);
            }
            beam(layers.glow(), anvilTop, core.add(0.0D, -1.5D, 0.0D), 0.15D, ECLIPSE_GOLD.color, 0.30D, 0.60D);
        }
    }

    /** Original Silver-Oath sculptural motif: triple counter-tilted armillary hoops + radiant 4-point cross-blade star. */
    private static void drawHunterCrossBladeRelic(Layers layers, Vec3 center, double radius, double now,
                                                  double opacity, int primary, int bright) {
        double spin = now * 0.065D;
        drawTiltedRing(layers, center, radius * 1.10D, spin, 0.48D, bright, opacity * 0.80D);
        drawTiltedRing(layers, center, radius * 1.28D, -spin * 1.18D, -0.82D, primary, opacity * 0.68D);
        drawTiltedRing(layers, center, radius * 0.86D, spin * 1.55D, 1.25D, 0xFFFFFF, opacity * 0.62D);
        // 4 radiant cardinal silver sword-rays projecting from the core
        for (int i = 0; i < 4; i++) {
            double a = spin * 0.6D + TAU * i / 4.0D;
            Vec3 tip = radial(center, radius * 0.92D, a, 0.0D);
            beam(layers.glow(), center, tip, 0.09D, bright, opacity * 0.88D, 0.0D);
            glint(layers.glow(), tip, 0.24D, 0xFFFFFF, opacity * 0.90D);
        }
        beam(layers.glow(), center.add(0.0D, -radius * 1.05D, 0.0D), center.add(0.0D, radius * 1.05D, 0.0D),
                0.12D, 0xFFFFFF, 0.0D, opacity * 0.92D);
    }

    private static void drawTiltedRing(Layers layers, Vec3 center, double radius, double yaw, double tilt, int color, double opacity) {
        Vec3 ax = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
        Vec3 ay = new Vec3(-Math.sin(yaw) * Math.cos(tilt), Math.sin(tilt), Math.cos(yaw) * Math.cos(tilt)).normalize();
        ring(layers.glow(), center, ax, ay, radius, 0.068D, color, opacity, 32);
    }

    private static void drawCue(Matrix4f vp, Vec3 cam, Layers layers, HunterSkillVisualPacket p,
                                double age, int dur, double timeSec, boolean gpu) {
        Vec3 center = p.origin().add(0.0D, 0.07D, 0.0D);
        Vec3 focus = p.target().add(0.0D, 0.08D, 0.0D);
        double f = fade(age, dur);
        switch (p.kind()) {
            case ALPHA_TRIAL_IGNITE -> {
                double ex = ease(age / 24.0D);
                if (gpu) {
                    drawGroundSigil(vp, cam, center, 2.0D + 6.5D * ex, age * 0.05D, timeSec, f * 0.70D, age / dur,
                            SIGIL_ASTROLABE, SILVER_IGNITE.color, 0.0D, ECLIPSE_GOLD.light, 0.0D);
                    drawEnergyPillar(vp, cam, center, 0.45D, 0.20D, 14.0D * ex, timeSec, f * 0.46D,
                            SILVER_IGNITE.color, ECLIPSE_GOLD.light, false, layers.viewForward());
                    SkillPostFrame.addLight(center.add(0.0D, 2.4D, 0.0D), 16.0D, SILVER_IGNITE.light, f * 0.72D);
                }
                ring(layers.glow(), center.add(0.0D, 0.14D, 0.0D), 1.4D + 9.0D * ex, 0.18D * f, ECLIPSE_GOLD.light, f * 0.85D);
            }
            case ALPHA_TRIAL_ARRIVE -> {
                double ex = ease((age + 1.0D) / 20.0D);
                if (gpu) {
                    drawGroundSigil(vp, cam, center, 6.2D * ex, age * 0.04D, timeSec, f * 0.65D, age / dur,
                            SIGIL_FRACTURE, HUNTER_CLASH.color, 4.0D, ECLIPSE_GOLD.light, 1.0D);
                    drawDomeShell(vp, cam, center, 10.5D * ex, 3.0D * ex, timeSec, fade(age, 26.0D) * 0.44D,
                            age / 26.0D, HUNTER_CLASH.color, ECLIPSE_GOLD.light, false);
                    SkillPostFrame.addLight(center.add(0.0D, 3.2D, 0.0D), 26.0D, ECLIPSE_GOLD.light, f * 0.95D);
                    SkillPostFrame.addGodRay(center.add(0.0D, 4.8D, 0.0D), f * 0.42D);
                    if (age < 16.0D) {
                        SkillPostFrame.addShockwave(center.add(0.0D, 1.6D, 0.0D), 1.2D + 14.0D * ease(age / 16.0D),
                                fade(age, 16.0D) * 0.44D, 0.08D, 0.46D, 0);
                    }
                }
                for (int i = 0; i < 8; i++) {
                    double a = TAU * i / 8.0D + age * 0.015D;
                    Vec3 base = radial(center, 2.8D + 2.2D * ex, a, 0.08D);
                    double spireH = (i % 2 == 0 ? 6.0D : 4.2D) * ease((age + 1.0D) / 12.0D);
                    beam(layers.glow(), base, base.add(0.0D, spireH, 0.0D), 0.18D * f,
                            i % 2 == 0 ? ECLIPSE_GOLD.light : HUNTER_CLASH.color, f * 0.78D, 0.0D);
                    glint(layers.glow(), base.add(0.0D, spireH, 0.0D), 0.30D * f, 0xFFFFFF, f * 0.85D);
                }
                ring(layers.aura(), center.add(0.0D, 0.22D, 0.0D), 1.2D + 12.0D * ex, 0.62D * f, HUNTER_CLASH.color, f * 0.40D);
                ring(layers.glow(), center.add(0.0D, 0.26D, 0.0D), 1.2D + 12.2D * ex, 0.16D * f, ECLIPSE_GOLD.light, f * 0.78D);
            }
            case ALPHA_TRIAL_REVIVE -> {
                double ex = ease((age + 1.0D) / 20.0D);
                if (gpu) {
                    drawGroundSigil(vp, cam, focus, 5.8D * ex, age * 0.045D, timeSec, f * 0.62D, age / dur,
                            SIGIL_VORTEX, PALE_STARLIGHT.color, 0.0D, PALE_STARLIGHT.light, 0.0D);
                    drawAuroraRing(vp, cam, focus.add(0.0D, 1.2D + 3.4D * ex, 0.0D), 2.5D + 5.2D * ex, 3.0D,
                            timeSec * 1.4D, fade(age, 36.0D) * 0.75D, 0x56B8FF, 0xFFFFFF);
                    SkillPostFrame.addLight(focus.add(0.0D, 3.2D, 0.0D), 26.0D, PALE_STARLIGHT.light, f * 0.95D);
                    SkillPostFrame.addGodRay(focus.add(0.0D, 4.8D, 0.0D), f * 0.42D);
                    if (age < 16.0D) {
                        SkillPostFrame.addShockwave(focus.add(0.0D, 1.6D, 0.0D), 1.2D + 14.0D * ease(age / 16.0D),
                                fade(age, 16.0D) * 0.44D, 0.08D, 0.44D, 0);
                    }
                }
                for (int i = 0; i < 8; i++) {
                    double a = TAU * i / 8.0D - age * 0.02D;
                    Vec3 base = radial(focus, 2.5D + 2.0D * ex, a, 0.08D);
                    double spireH = (i % 2 == 0 ? 6.2D : 4.2D) * ease((age + 1.0D) / 12.0D);
                    beam(layers.glow(), base, base.add(0.0D, spireH, 0.0D), 0.16D * f,
                            i % 2 == 0 ? PALE_STARLIGHT.light : ECLIPSE_GOLD.light, f * 0.74D, 0.0D);
                }
                ring(layers.glow(), focus.add(0.0D, 0.24D, 0.0D), 1.0D + 10.5D * ex, 0.16D * f, PALE_STARLIGHT.light, f * 0.80D);
            }
            case ALPHA_TRIAL_BARRIER_HIT -> {
                Vec3 normal = focus.subtract(center).multiply(1.0D, 0.0D, 1.0D);
                normal = normal.lengthSqr() < 1e-4 ? EAST : normal.normalize();
                Vec3 tangent = UP.cross(normal).normalize();
                Vec3 pos = focus.subtract(normal.scale(0.04D));
                Palette pal = p.comboStep() >= 2 ? PALE_STARLIGHT : (p.comboStep() == 1 ? HUNTER_CLASH : SILVER_IGNITE);
                double r = 0.55D + 2.3D * ease(age / 12.0D);
                if (gpu) {
                    drawSigil(vp, cam, pos, tangent, UP, r, timeSec, f * 0.78D, age / dur,
                            SIGIL_VORTEX, pal.color, 0.0D, pal.light, 0.0D);
                    SkillPostFrame.addLight(pos, 7.0D, pal.light, f * 0.48D);
                }
                ring(layers.glow(), pos, tangent, UP, r * 0.85D, 0.12D * f, pal.light, f * 0.90D, 28);
            }
            case ALPHA_TRIAL_VICTORY -> drawVictoryFinale(vp, cam, layers, center, focus, p.radius(), age, dur, timeSec, gpu);
            default -> {}
        }
    }

    private static void drawVictoryFinale(Matrix4f vp, Vec3 cam, Layers layers, Vec3 center, Vec3 focus,
                                          double radius, double age, int dur, double timeSec, boolean gpu) {
        double f = fade(age, dur);
        double bloom = ease(age / 24.0D);
        double rise = ease(age / 54.0D);
        Vec3 apex = center.add(0.0D, 3.5D + 6.5D * rise, 0.0D);

        if (gpu) {
            drawGroundSigil(vp, cam, center, 2.5D + 5.0D * ease(age / 22.0D), age * 0.028D, timeSec,
                    fade(age, 82.0D) * 0.82D, age / dur, SIGIL_ASTROLABE, VICTORY_GOLD.color, 0.0D, VICTORY_GOLD.light, 0.0D);
            if (age < 70.0D) {
                drawEnergyPillar(vp, cam, center, 0.60D, 0.25D, 20.0D, timeSec * 0.85D, fade(age, 70.0D) * 0.42D,
                        VICTORY_GOLD.color, SILVER_IGNITE.light, false, layers.viewForward());
            }
            drawCelestial(vp, cam, apex, 0.75D + 1.35D * bloom, timeSec, f * 0.95D, rise,
                    CELESTIAL_TRIUMPH_SUN, VICTORY_GOLD.color, 0.65D, VICTORY_GOLD.light, 0.0D);
            drawAuroraRing(vp, cam, center.add(0.0D, 7.4D + 2.2D * rise, 0.0D), 4.0D + 5.2D * bloom, 4.0D,
                    timeSec * 0.95D, f * 0.76D, VICTORY_GOLD.color, VICTORY_GOLD.light);
            drawAuroraRing(vp, cam, center.add(0.0D, 9.8D + 2.6D * rise, 0.0D), 6.4D + 7.8D * bloom, 3.4D,
                    -timeSec * 0.75D, f * 0.56D, SILVER_IGNITE.color, 0xFFFFFF);
            SkillPostFrame.addLight(apex, 30.0D, VICTORY_GOLD.light, f * 1.10D);
            SkillPostFrame.addGodRay(apex, f * 0.52D);
            if (age < 20.0D) {
                SkillPostFrame.addShockwave(center.add(0.0D, 1.8D, 0.0D), 1.6D + 19.0D * ease(age / 20.0D),
                        fade(age, 20.0D) * 0.46D, 0.08D, 0.40D, 0);
            }
        }

        // Expand the victory wave from the actual trial barrier.
        if (age < 38.0D) {
            double wf = fade(age, 38.0D);
            double wRad = 1.4D + (radius - 0.5D) * ease(age / 30.0D);
            ring(layers.aura(), center.add(0.0D, 0.16D, 0.0D), wRad, 0.85D * wf, VICTORY_GOLD.color, wf * 0.45D);
            ring(layers.glow(), center.add(0.0D, 0.22D, 0.0D), wRad, 0.20D * wf, VICTORY_GOLD.light, wf * 0.90D);
        }

        // Sovereign Crown Astrolabe & 84 Rising Sky-Lanterns
        drawHunterCrossBladeRelic(layers, apex, 1.8D + 1.8D * bloom, age * 1.3D, f * 0.92D, VICTORY_GOLD.color, SILVER_IGNITE.light);
        for (int i = 0; i < 84; i++) {
            double rising = ease((age - (i % 13)) / 72.0D);
            Vec3 pt = radial(center, (i % 2 == 0 ? radius : 3.5D + (i % 7) * 2.1D) + rising * 0.8D,
                    TAU * i / 84.0D + rising * 0.35D, 0.4D + (i % 6) * 0.45D + rising * (5.0D + i % 10));
            double rem = fade(age + (i % 17), 90.0D);
            int lCol = i % 3 == 0 ? 0xFFFFFF : (i % 3 == 1 ? SILVER_IGNITE.light : VICTORY_GOLD.color);
            glint(layers.glow(), pt, 0.22D, lCol, rem * 0.92D);
            if (i % 3 == 0) beam(layers.glow(), pt.add(0.0D, -0.95D, 0.0D), pt, 0.048D, lCol, 0.0D, rem * 0.55D);
        }

        // 5 Staggered 3D Aerial Chrysanthemum Star-Bloom Fireworks!
        for (int b = 0; b < VICTORY_BLOOM_TICKS.length; b++) {
            double bAge = age - VICTORY_BLOOM_TICKS[b];
            if (bAge < 0.0D || bAge >= 28.0D) continue;
            Vec3 bc = radial(center, VICTORY_BLOOM_RADII[b], VICTORY_BLOOM_ANGLES[b], VICTORY_BLOOM_HEIGHTS[b]);
            double bf = fade(bAge, 28.0D);
            double spread = ease(bAge / 17.0D);
            double droop = 0.0022D * bAge * bAge;
            int bCol = (b % 2 == 0) ? VICTORY_GOLD.color : SILVER_IGNITE.color;
            for (int r = 0; r < 16; r++) {
                double yDir = 1.0D - 2.0D * (r + 0.5D) / 16.0D;
                double ringR = Math.sqrt(Math.max(0.0D, 1.0D - yDir * yDir));
                double theta = r * 2.39996323D + b * 1.7D;
                Vec3 dir = new Vec3(Math.cos(theta) * ringR, yDir, Math.sin(theta) * ringR);
                double len = 0.35D + 2.65D * spread;
                double tailLen = Math.max(0.10D, len - 0.95D * Math.min(1.0D, bAge / 7.0D));
                Vec3 tail = bc.add(dir.scale(tailLen)).add(0.0D, -droop * 0.55D, 0.0D);
                Vec3 tip = bc.add(dir.scale(len)).add(0.0D, -droop, 0.0D);
                beam(layers.glow(), tail, tip, 0.055D * bf, r % 3 == 0 ? 0xFFFFFF : bCol, 0.0D, bf * 0.88D);
                glint(layers.glow(), tip, 0.16D * bf, 0xFFFFFF, bf * 0.92D);
            }
        }
    }

    private static List<Vec3> buildArcSpine(Vec3 start, Vec3 end, double arch, double twistAmp, double phase, int steps) {
        List<Vec3> pts = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double u = i / (double) steps;
            double env = Math.sin(Math.PI * u);
            double twist = phase + u * 5.0D;
            pts.add(start.lerp(end, u).add(
                    Math.cos(twist) * twistAmp * env,
                    arch * env,
                    Math.sin(twist) * twistAmp * env));
        }
        return pts;
    }

    private static double radiusFor(SilverForgeBlockEntity anvil) {
        if (anvil.isContractTrialActive()) {
            HunterTrialType type = anvil.getActiveContract();
            if (type != null) return type.arenaRadius();
        }
        return RADIUS;
    }

    private static double activationTicksFor(SilverForgeBlockEntity anvil) {
        return anvil.getTrialPhase() == SilverForgeBlockEntity.PHASE_CONTRACT_ACTIVATION
                ? HunterTrialManager.ACTIVATION_TICKS
                : HunterAlphaTrialManager.ACTIVATION_TICKS;
    }

    private static Palette paletteFor(SilverForgeBlockEntity anvil) {
        if (anvil.isContractTrialActive()) {
            HunterTrialType type = anvil.getActiveContract();
            if (type == HunterTrialType.TRIBE_CRACKDOWN) return HUNTER_CLASH;
            if (type == HunterTrialType.MOON_RECKONING) return MOON_AMETHYST;
            return SILVER_IGNITE;
        }
        if (anvil.getTrialPhase() == SilverForgeBlockEntity.PHASE_ACTIVATION) return SILVER_IGNITE;
        return anvil.isAlphaRevived() ? PALE_STARLIGHT : HUNTER_CLASH;
    }

    private static double ease(double t) {
        double c = Mth.clamp(t, 0.0D, 1.0D);
        return 1.0D - (1.0D - c) * (1.0D - c);
    }

    private static double fade(double age, double dur) {
        double c = Mth.clamp(age / Math.max(1.0D, dur), 0.0D, 1.0D);
        return Math.pow(1.0D - c, 1.35D);
    }

    private static Vector3f rgb(int rgb) {
        return new Vector3f(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F);
    }

    private ClientHunterAlphaVisuals() {}
}

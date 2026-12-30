/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.ClientSkillGeometry;
import com.howlingwerewolf.client.ClientSkillGeometry.Layers;
import com.howlingwerewolf.client.ClientSkillGeometry.Mesh;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket.Kind;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayDeque;

import static com.howlingwerewolf.client.ClientSkillGeometry.EAST;
import static com.howlingwerewolf.client.ClientSkillGeometry.SOUTH;
import static com.howlingwerewolf.client.ClientSkillGeometry.TAU;
import static com.howlingwerewolf.client.ClientSkillGeometry.UP;
import static com.howlingwerewolf.client.ClientSkillGeometry.beam;
import static com.howlingwerewolf.client.ClientSkillGeometry.crescent;
import static com.howlingwerewolf.client.ClientSkillGeometry.drawLayers;
import static com.howlingwerewolf.client.ClientSkillGeometry.glint;
import static com.howlingwerewolf.client.ClientSkillGeometry.helix;
import static com.howlingwerewolf.client.ClientSkillGeometry.radial;
import static com.howlingwerewolf.client.ClientSkillGeometry.ring;
import static com.howlingwerewolf.client.ClientSkillGeometry.tint;

/**
 * Enhanced-grade 3D world additive light geometry, active-aura orbits, FOV pulses, camera impact tremor,
 * and translucent screen-edge vignettes for Silver-Oath Hunter skills & tiered 3-hit sword slashes.
 * Uses the mod's battle-tested ClientSkillGeometry additive/translucent pipeline so shaders & lighting stay spotless.
 */
public final class HunterSkillVisuals {
    private static final int MAX_EFFECTS = 96;
    private static final int SILVER_CORE = 0xE8F6FF;
    private static final int SILVER_CYAN = 0x5CC8FF;
    private static final int SNARE_TEAL = 0x3ED9C8;
    private static final int AMETHYST_GLOW = 0xBA7AFF;
    private static final int ECLIPSE_GOLD = 0xFFD464;
    private static final int SOVEREIGN_CRIMSON = 0xFF5C8A;
    private static final int MOON_WHITE = 0xFFF9E6;

    private static final RenderType HUD_EDGE = RenderType.create("howlingwerewolf_hunter_hud",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 2048, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderType.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderType.NO_CULL)
                    .setDepthTestState(RenderType.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .createCompositeState(false));

    private record ActiveFx(HunterSkillVisualPacket packet, long startTick) {
        double age(double now) { return Math.max(0.0, now - startTick); }
    }

    private record ScreenPulse(long startTick, int rgb, double intensity, double tremor, double fovDelta, int duration) {
        double age(double now) { return Math.max(0.0, now - startTick); }
        double fade(double now) {
            double p = Mth.clamp(age(now) / Math.max(1, duration), 0.0, 1.0);
            return (1.0 - p) * (1.0 - p);
        }
    }

    private static final ArrayDeque<ActiveFx> ACTIVE = new ArrayDeque<>();
    private static ClientLevel lastLevel;
    private static ScreenPulse pulse;

    public static void receive(HunterSkillVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        syncLevel(mc.level);
        if (packet.kind() == Kind.CLEAR_SNARES) {
            ACTIVE.removeIf(fx -> fx.packet.casterId() == packet.casterId() && fx.packet.kind() == Kind.SILVER_SNARE_ZONE);
            return;
        }
        if (isAlphaTrialKind(packet.kind())) {
            ClientHunterAlphaVisuals.receiveCue(packet);
            if (ClientEffectStyle.current().usesScreenEffects()
                    && mc.player.position().distanceToSqr(packet.origin()) <= 44.0D * 44.0D) {
                long now = mc.level.getGameTime();
                pulse = switch (packet.kind()) {
                    case ALPHA_TRIAL_IGNITE -> new ScreenPulse(now, SILVER_CYAN, 0.24, 0.65, 0.035, 16);
                    case ALPHA_TRIAL_ARRIVE -> new ScreenPulse(now, SOVEREIGN_CRIMSON, 0.36, 1.35, 0.070, 22);
                    case ALPHA_TRIAL_REVIVE -> new ScreenPulse(now, SILVER_CORE, 0.34, 1.25, 0.065, 22);
                    case ALPHA_TRIAL_VICTORY -> new ScreenPulse(now, ECLIPSE_GOLD, 0.32, 0.85, 0.055, 24);
                    default -> pulse;
                };
            }
            return;
        }
        long now = mc.level.getGameTime();
        if (packet.kind() == Kind.SWORD_SLASH) {
            Entity caster = mc.level.getEntity(packet.casterId());
            if (caster instanceof Player p) {
                com.howlingwerewolf.hunter.client.animation.HunterClientAnimator.syncComboStep(p, packet.comboStep());
            }
        }
        if (ACTIVE.size() >= MAX_EFFECTS) ACTIVE.removeFirst();
        ACTIVE.addLast(new ActiveFx(packet, now));

        if (!ClientEffectStyle.current().usesScreenEffects()) return;
        boolean local = packet.casterId() == mc.player.getId();
        if (local) {
            pulse = switch (packet.kind()) {
                case HAWKEYE_PULSE -> new ScreenPulse(now, SILVER_CYAN, 0.24, 0.30, -0.048, 12);
                case SILVER_SNARE_ZONE -> new ScreenPulse(now, SNARE_TEAL, 0.20, 0.45, 0.025, 10);
                case MOON_JUDGMENT_CAST -> new ScreenPulse(now, ECLIPSE_GOLD, 0.34, 1.15, 0.068, 18);
                case JUDGMENT_DETONATE -> new ScreenPulse(now, ECLIPSE_GOLD, 0.28, 1.05, 0.036, 10);
                case SWORD_SLASH -> packet.comboStep() == 2
                        ? new ScreenPulse(now, tierMainColor(packet.tier()), 0.12, 0.42, 0.018, 7)
                        : pulse;
                default -> pulse;
            };
        }
    }

    private static boolean isAlphaTrialKind(Kind kind) {
        return kind == Kind.ALPHA_TRIAL_IGNITE
                || kind == Kind.ALPHA_TRIAL_ARRIVE
                || kind == Kind.ALPHA_TRIAL_REVIVE
                || kind == Kind.ALPHA_TRIAL_BARRIER_HIT
                || kind == Kind.ALPHA_TRIAL_VICTORY;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            reset();
            return;
        }
        syncLevel(mc.level);
        if (mc.isPaused()) return;
        long now = mc.level.getGameTime();
        ACTIVE.removeIf(fx -> now - fx.startTick >= fx.packet.durationTicks());
        if (pulse != null && now - pulse.startTick >= pulse.duration) {
            pulse = null;
        }
    }

    public static void reset() {
        ACTIVE.clear();
        pulse = null;
        lastLevel = null;
    }

    private static void syncLevel(ClientLevel level) {
        if (lastLevel != level) {
            ACTIVE.clear();
            pulse = null;
            lastLevel = level;
        }
    }

    // ------------------------------------------------------------------ 3D World Additive Light Rendering

    public static void renderWorld(RenderLevelStageEvent event, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientEffectStyle.current().usesWorldGeometry()) return;
        syncLevel(mc.level);
        double now = mc.level.getGameTime() + partialTick;

        boolean localHawkeye = HunterApi.get(mc.player)
                .map(d -> d.isHawkeyeActive(mc.level.getGameTime())).orElse(false);
        boolean anyJudgmentAura = false;
        for (Player p : mc.level.players()) {
            if (p.isAlive() && HunterApi.get(p).map(d -> d.showJudgment(mc.level.getGameTime())).orElse(false)) {
                anyJudgmentAura = true;
                break;
            }
        }
        final boolean hasJudgmentAura = anyJudgmentAura;
        if (ACTIVE.isEmpty() && !localHawkeye && !hasJudgmentAura) return;

        PoseStack pose = event.getPoseStack();
        Camera camera = event.getCamera();
        drawLayers(pose, camera, layers -> {
            // 1. Active transient skill & sword-slash scenes
            for (ActiveFx fx : ACTIVE) {
                double age = fx.age(now);
                int dur = Math.max(1, fx.packet.durationTicks());
                if (age >= dur) continue;
                boolean firstPersonCaster = !camera.isDetached() && camera.getEntity() != null
                        && camera.getEntity().getId() == fx.packet.casterId();
                switch (fx.packet.kind()) {
                    case HAWKEYE_PULSE -> drawHawkeyePulse(mc.level, layers, fx.packet, age, dur, partialTick);
                    case SILVER_SNARE_ZONE -> drawSilverSnare(layers, fx.packet, age, dur, now);
                    case MOON_JUDGMENT_CAST -> drawMoonJudgmentCast(mc.level, layers, fx.packet, age, dur, partialTick, firstPersonCaster);
                    case JUDGMENT_DETONATE -> drawJudgmentDetonate(layers, fx.packet, age, dur);
                    case SWORD_SLASH -> drawSwordSlashRibbon(layers, fx.packet, age, dur);
                    default -> {}
                }
            }

            // 2. Active Hawkeye 3D diamond target-lock reticles hovering over nearby foes
            if (localHawkeye) {
                AABB scan = mc.player.getBoundingBox().inflate(32.0D);
                for (LivingEntity foe : mc.level.getEntitiesOfClass(LivingEntity.class, scan,
                        e -> e != mc.player && e.isAlive() && !e.isInvisible()
                                && (e instanceof Enemy || Identity.exposedWolf(e) || com.howlingwerewolf.client.ClientPerception.wolf(e)))) {
                    Vec3 center = foe.getPosition(partialTick).add(0, foe.getBbHeight() * 0.56D, 0);
                    double r = Math.max(0.45D, foe.getBbWidth() * 0.62D);
                    double spin = now * 0.14D + foe.getId();
                    Vec3 axisX = new Vec3(Math.cos(spin), 0, Math.sin(spin));
                    Vec3 axisY = new Vec3(-axisX.z * 0.45, 0.89, axisX.x * 0.45).normalize();
                    ring(layers.glow(), center, axisX, axisY, r, 0.055, SILVER_CYAN, 0.58, 4);
                    ring(layers.glow(), center, axisX, UP, r * 0.72, 0.035, SILVER_CORE, 0.48, 4);
                }
            }

            // 3. Active Moon Judgment 3D orbiting golden-silver crescent halo around buffed Hunters
            if (hasJudgmentAura) {
                for (Player p : mc.level.players()) {
                    if (!p.isAlive() || p.isInvisible()) continue;
                    if (!camera.isDetached() && camera.getEntity() == p) continue;
                    boolean active = HunterApi.get(p).map(d -> d.showJudgment(mc.level.getGameTime())).orElse(false);
                    if (!active) continue;
                    Vec3 pos = p.getPosition(partialTick);
                    double spin = now * 0.11D + p.getId();
                    ring(layers.aura(), pos.add(0, 0.18, 0), 0.92, 0.18, ECLIPSE_GOLD, 0.24);
                    ring(layers.glow(), pos.add(0, 0.22, 0), 0.90, 0.045, MOON_WHITE, 0.55);
                    for (int i = 0; i < 3; i++) {
                        double a = spin + i * (TAU / 3.0);
                        Vec3 cPos = pos.add(0, 1.05 + 0.14 * Math.sin(now * 0.16 + i * 2.1), 0);
                        crescent(layers.glow(), cPos, EAST, SOUTH, 0.92, 0.14, a, 1.15,
                                i == 0 ? MOON_WHITE : ECLIPSE_GOLD, 0.72, 10);
                        glint(layers.glow(), radial(cPos, 0.94, a + 0.57, 0), 0.18, MOON_WHITE, 0.75);
                    }
                }
            }
        });
    }

    private static void drawHawkeyePulse(ClientLevel level, Layers layers, HunterSkillVisualPacket p,
                                         double age, int dur, float partialTick) {
        double t = Mth.clamp(age / dur, 0.0, 1.0);
        double ease = 1.0 - (1.0 - t) * (1.0 - t);
        double fade = Math.sin(Math.PI * t) * (1.0 - t * 0.35);
        Entity caster = level.getEntity(p.casterId());
        Vec3 feet = caster != null ? caster.getPosition(partialTick) : p.origin();

        // Twin expanding silver-cyan sonar wave rings across the ground
        double r1 = 0.6 + ease * 10.5;
        double r2 = 0.3 + ease * 6.8;
        ring(layers.aura(), feet.add(0, 0.14, 0), r1, 0.55, SILVER_CYAN, fade * 0.32);
        ring(layers.glow(), feet.add(0, 0.18, 0), r1, 0.12, SILVER_CORE, fade * 0.85);
        ring(layers.glow(), feet.add(0, 0.26, 0), r2, 0.08, SILVER_CYAN, fade * 0.65);

        // Rotating optic compass ticks around waist height
        Vec3 eyeRing = feet.add(0, 1.32, 0);
        double rot = age * 0.18;
        Vec3 rx = new Vec3(Math.cos(rot), 0, Math.sin(rot));
        Vec3 rz = new Vec3(-rx.z, 0, rx.x);
        ring(layers.glow(), eyeRing, rx, rz, 0.95 + ease * 0.55, 0.05, SILVER_CORE, fade * 0.72, 4);
        for (int i = 0; i < 4; i++) {
            double a = rot + i * (TAU / 4.0);
            glint(layers.glow(), radial(eyeRing, 0.98 + ease * 0.55, a, 0), 0.20, SILVER_CORE, fade * 0.85);
        }
    }

    private static void drawSilverSnare(Layers layers, HunterSkillVisualPacket p, double age, int dur, double now) {
        Vec3 start = p.origin();
        Vec3 impact = p.target();
        double r = Math.max(1.5, p.radius());
        int flightTicks = com.howlingwerewolf.hunter.ability.SnareTargeting.flightTicks(start, impact);
        Vec3 ground = impact.add(0, 0.09, 0);

        // 1. Parabolic throw projectile & curved comet trail before landing
        if (age < flightTicks) {
            double t = Mth.clamp(age / (double) flightTicks, 0.0, 1.0);
            Vec3 orb = com.howlingwerewolf.hunter.ability.SnareTargeting.arcPoint(start, impact, t);
            int trailSteps = 8;
            double trailSpan = Math.min(t, 0.42);
            Vec3 prev = orb;
            for (int i = 1; i <= trailSteps; i++) {
                double pt = Math.max(0.0, t - trailSpan * (i / (double) trailSteps));
                Vec3 next = com.howlingwerewolf.hunter.ability.SnareTargeting.arcPoint(start, impact, pt);
                double fade = 1.0 - (i / (double) trailSteps);
                beam(layers.glow(), prev, next, 0.11 * fade, SILVER_CORE, fade * 0.85, fade * 0.65);
                beam(layers.aura(), prev, next, 0.24 * fade, SNARE_TEAL, fade * 0.42, fade * 0.24);
                prev = next;
            }
            glint(layers.glow(), orb, 0.34, SILVER_CORE, 0.96);
            glint(layers.aura(), orb, 0.56, SNARE_TEAL, 0.62);
            // Subtle converging telegraph ring at landing spot
            double teleR = r * (0.30 + 0.70 * t);
            ring(layers.glow(), ground, teleR, 0.055, SNARE_TEAL, 0.30 + 0.40 * t);
            return;
        }

        // 2. Persistent 3D hexagonal silver-rune trap circle after landing
        double zoneAge = age - flightTicks;
        double zoneDur = Math.max(20.0, dur - flightTicks);
        if (zoneAge < 10.0) {
            double bt = zoneAge / 10.0;
            double shockR = r * (0.25 + 0.95 * (1.0 - (1.0 - bt) * (1.0 - bt)));
            ring(layers.glow(), ground.add(0, 0.06, 0), shockR, 0.14 * (1.0 - bt), SILVER_CORE, (1.0 - bt) * 0.92);
        }

        double enter = Mth.clamp(zoneAge / 7.0, 0.0, 1.0);
        double exit = Mth.clamp((zoneDur - zoneAge) / 14.0, 0.0, 1.0);
        double op = enter * exit;
        if (op <= 0.01) return;

        double curR = r * (0.35 + 0.65 * (1.0 - (1.0 - enter) * (1.0 - enter)));
        double spin = now * 0.038;

        // Outer translucent seal + crisp luminous silver-teal rim
        ring(layers.aura(), ground, curR, 0.42, SNARE_TEAL, op * 0.34);
        ring(layers.glow(), ground.add(0, 0.03, 0), curR, 0.085, SILVER_CORE, op * 0.86);
        ring(layers.glow(), ground.add(0, 0.02, 0), curR * 0.78, 0.055, SNARE_TEAL, op * 0.64);

        // Inscribed rotating 6-point hexagram + 6 luminous silver binding pillars at vertices
        for (int i = 0; i < 6; i++) {
            double a0 = spin + i * (TAU / 6.0);
            double a2 = spin + ((i + 2) % 6) * (TAU / 6.0);
            Vec3 v0 = radial(ground, curR * 0.96, a0, 0.04);
            Vec3 v2 = radial(ground, curR * 0.96, a2, 0.04);
            beam(layers.glow(), v0, v2, 0.065, SNARE_TEAL, op * 0.62, op * 0.62);

            double pillarH = (1.55 + 0.32 * Math.sin(now * 0.18 + i)) * enter;
            beam(layers.aura(), v0, v0.add(0, pillarH, 0), 0.24, SNARE_TEAL, op * 0.38, 0.0);
            beam(layers.glow(), v0, v0.add(0, pillarH, 0), 0.07, SILVER_CORE, op * 0.82, 0.0);
            glint(layers.glow(), v0.add(0, 0.25, 0), 0.22, SILVER_CORE, op * 0.88);
        }

        // Orbiting silver chain arcs hovering mid-air inside the snare perimeter
        for (int i = 0; i < 3; i++) {
            double a = -spin * 2.1 + i * (TAU / 3.0);
            crescent(layers.glow(), ground.add(0, 0.55 + 0.12 * Math.sin(now * 0.14 + i), 0),
                    EAST, SOUTH, curR * 0.92, 0.16, a, 1.25, SILVER_CORE, op * 0.68, 12);
        }
    }

    private static void drawMoonJudgmentCast(ClientLevel level, Layers layers, HunterSkillVisualPacket p,
                                             double age, int dur, float partialTick, boolean firstPersonCaster) {
        double t = Mth.clamp(age / dur, 0.0, 1.0);
        double fade = t < 0.15 ? (t / 0.15) : Math.pow(1.0 - (t - 0.15) / 0.85, 1.4);
        Entity caster = level.getEntity(p.casterId());
        Vec3 feet = caster != null ? caster.getPosition(partialTick) : p.origin();

        // Towering celestial moonlight pillar descending onto the Hunter (hollow in 1st person so vision stays crystal clear!)
        double height = 14.0 * (0.4 + 0.6 * Math.min(1.0, t * 3.5));
        if (!firstPersonCaster) {
            beam(layers.aura(), feet, feet.add(0, height, 0), 1.95, ECLIPSE_GOLD, fade * 0.36, 0.0);
            beam(layers.glow(), feet, feet.add(0, height, 0), 0.72, MOON_WHITE, fade * 0.85, 0.0);
        }
        helix(layers, feet.add(0, 0.15, 0), feet.add(0, height * 0.78, 0),
                firstPersonCaster ? 1.75 : 1.18, 0.0, age * 0.85,
                ECLIPSE_GOLD, MOON_WHITE, fade * (firstPersonCaster ? 0.55 : 0.92), 34);

        // Triple golden-silver expanding ground shockwave rings
        double ease = 1.0 - (1.0 - t) * (1.0 - t);
        ring(layers.aura(), feet.add(0, 0.12, 0), 0.9 + ease * 6.5, 0.58, ECLIPSE_GOLD, fade * 0.42);
        ring(layers.glow(), feet.add(0, 0.16, 0), 0.9 + ease * 6.5, 0.14, MOON_WHITE, fade * 0.90);
        ring(layers.glow(), feet.add(0, 0.22, 0), 0.6 + ease * 3.8, 0.10, SILVER_CYAN, fade * 0.72);

        // Crown ring floating above the Hunter's raised blade
        Vec3 crown = feet.add(0, 2.55 + ease * 0.9, 0);
        ring(layers.glow(), crown, 1.35 + ease * 0.65, 0.09, ECLIPSE_GOLD, fade * 0.85);
        for (int i = 0; i < 6; i++) {
            double a = age * 0.12 + i * (TAU / 6.0);
            glint(layers.glow(), radial(crown, 1.35 + ease * 0.65, a, 0), 0.28, MOON_WHITE, fade * 0.90);
        }
    }

    private static void drawJudgmentDetonate(Layers layers, HunterSkillVisualPacket p, double age, int dur) {
        double t = Mth.clamp(age / dur, 0.0, 1.0);
        double fade = Math.pow(1.0 - t, 1.35);
        double ease = 1.0 - (1.0 - t) * (1.0 - t);
        Vec3 center = p.origin();

        // Huge 3D golden-silver X-Cross Slash Blades cleaving through the detonated target!
        Vec3 dir = p.target().lengthSqr() > 1e-4 ? p.target().normalize() : EAST;
        Vec3 right = UP.cross(dir);
        if (right.lengthSqr() < 1e-4) right = SOUTH;
        right = right.normalize();

        double r = 0.85 + ease * 1.45;
        Vec3 diag1 = right.scale(0.707).add(0, 0.707, 0);
        Vec3 diag2 = right.scale(0.707).add(0, -0.707, 0);
        crescent(layers.aura(), center, diag1, dir, r, 0.42, -1.25, 2.5, ECLIPSE_GOLD, fade * 0.55, 16);
        crescent(layers.glow(), center, diag1, dir, r, 0.16, -1.25, 2.5, MOON_WHITE, fade * 0.95, 16);
        crescent(layers.aura(), center, diag2, dir, r, 0.42, -1.25, 2.5, SILVER_CYAN, fade * 0.52, 16);
        crescent(layers.glow(), center, diag2, dir, r, 0.16, -1.25, 2.5, MOON_WHITE, fade * 0.95, 16);

        // Vertical celestial execution beam + ground blast ring
        beam(layers.glow(), center.add(0, -1.2, 0), center.add(0, 4.8, 0), 0.42 * (1.0 - t * 0.5), MOON_WHITE, fade * 0.85, 0.0);
        ring(layers.glow(), center.add(0, -0.6, 0), 0.5 + ease * 2.8, 0.14, ECLIPSE_GOLD, fade * 0.88);
        glint(layers.glow(), center, 0.65 * (1.0 + ease * 0.6), MOON_WHITE, fade);
    }

    /**
     * Renders razor-sharp 3D additive luminous sword-slash ribbons matching the exact plane of the
     * Hunter's 3-hit Dungeons/Elden-Ring combo (Hit 1 diagonal cleave, Hit 2 rising backhand, Hit 3 overhead finisher).
     */
    private static void drawSwordSlashRibbon(Layers layers, HunterSkillVisualPacket p, double age, int dur) {
        double t = Mth.clamp(age / dur, 0.0, 1.0);
        double fade = Math.pow(1.0 - t, 1.45);
        double sweep = 1.0 - (1.0 - t) * (1.0 - t);

        Vec3 center = p.origin();
        Vec3 forward = p.target().lengthSqr() > 1e-4 ? p.target().normalize() : EAST;
        Vec3 flatFwd = new Vec3(forward.x, 0, forward.z);
        if (flatFwd.lengthSqr() < 1e-4) flatFwd = EAST;
        flatFwd = flatFwd.normalize();
        Vec3 right = UP.cross(flatFwd).normalize();

        int mainRgb = tierMainColor(p.tier());
        int coreRgb = tierCoreColor(p.tier());
        int step = Math.floorMod(p.comboStep(), 3);
        double tierScale = 1.0 + Math.clamp(p.tier(), 0, 4) * 0.12;

        if (step == 0) {
            // Hit 1: Crisp diagonal right-to-left forehand cleave
            Vec3 planeX = flatFwd;
            Vec3 planeY = right.scale(0.86).add(0, -0.51, 0).normalize();
            double r = (1.35 + sweep * 0.35) * tierScale;
            double startAngle = -1.18 + sweep * 0.36;
            crescent(layers.aura(), center, planeX, planeY, r, 0.34 * tierScale, startAngle, 2.15, mainRgb, fade * 0.50, 18);
            crescent(layers.glow(), center, planeX, planeY, r, 0.13 * tierScale, startAngle, 2.15, coreRgb, fade * 0.92, 18);
            if (p.tier() >= 2) {
                crescent(layers.glow(), center, planeX, planeY, r * 0.86, 0.06, startAngle + 0.12, 1.90, mainRgb, fade * 0.70, 14);
            }
            if (p.tier() >= 4) {
                crescent(layers.glow(), center, planeX, planeY, r * 1.08, 0.09, startAngle - 0.08, 2.30, ECLIPSE_GOLD, fade * 0.88, 18);
                glint(layers.glow(), center.add(flatFwd.scale(r * 0.92)), 0.34, MOON_WHITE, fade * 0.95);
            }
        } else if (step == 1) {
            // Hit 2: Sweeping rising left-to-right backhand crescent
            Vec3 planeX = flatFwd;
            Vec3 planeY = right.scale(-0.82).add(0, 0.57, 0).normalize();
            double r = (1.42 + sweep * 0.38) * tierScale;
            double startAngle = -1.22 + sweep * 0.40;
            crescent(layers.aura(), center, planeX, planeY, r, 0.36 * tierScale, startAngle, 2.25, mainRgb, fade * 0.52, 18);
            crescent(layers.glow(), center, planeX, planeY, r, 0.14 * tierScale, startAngle, 2.25, coreRgb, fade * 0.94, 18);
            if (p.tier() >= 2) {
                crescent(layers.glow(), center, planeX, planeY, r * 0.88, 0.065, startAngle + 0.1, 2.0, mainRgb, fade * 0.72, 14);
            }
            if (p.tier() >= 4) {
                crescent(layers.glow(), center, planeX, planeY, r * 1.08, 0.09, startAngle - 0.08, 2.35, ECLIPSE_GOLD, fade * 0.88, 18);
                glint(layers.glow(), center.add(flatFwd.scale(r * 0.92)), 0.34, MOON_WHITE, fade * 0.95);
            }
        } else {
            // Hit 3 (Finisher!): Towering vertical overhead moon-cleave + horizontal cross-flare!
            double r = (1.68 + sweep * 0.48) * tierScale;
            double startAngle = -1.28 + sweep * 0.34;
            crescent(layers.aura(), center, flatFwd, UP, r, 0.46 * tierScale, startAngle, 2.45, mainRgb, fade * 0.58, 22);
            crescent(layers.glow(), center, flatFwd, UP, r, 0.18 * tierScale, startAngle, 2.45, coreRgb, fade * 0.98, 22);
            // Cross shock-arc on impact
            crescent(layers.glow(), center.add(flatFwd.scale(r * 0.62)), flatFwd, right,
                    0.85 * tierScale, 0.12, -1.05, 2.1, mainRgb, fade * 0.76, 14);
            glint(layers.glow(), center.add(flatFwd.scale(r * 0.88)), 0.38 * tierScale, coreRgb, fade * 0.95);
        }
    }

    private static int tierMainColor(int tier) {
        return switch (Math.clamp(tier, 0, 4)) {
            case 1 -> SILVER_CYAN;
            case 2 -> AMETHYST_GLOW;
            case 3 -> ECLIPSE_GOLD;
            case 4 -> SOVEREIGN_CRIMSON;
            default -> 0xB8CCE0;
        };
    }

    private static int tierCoreColor(int tier) {
        return tier >= 3 ? MOON_WHITE : SILVER_CORE;
    }

    // ------------------------------------------------------------------ Viewport FOV, Camera Tremor & Screen-Edge Vignette

    public static void applyFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || !ClientEffectStyle.current().usesScreenEffects()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || event.getCamera().getEntity() != mc.player || mc.player.isScoping()) return;
        if (pulse == null) return;
        double now = mc.level.getGameTime() + event.getPartialTick();
        double f = pulse.fade(now);
        if (f <= 0.001) return;
        event.setFOV(event.getFOV() * (1.0 + Mth.clamp(pulse.fovDelta * f, -0.08, 0.10)));
    }

    public static void applyCamera(ViewportEvent.ComputeCameraAngles event) {
        if (!ClientEffectStyle.current().usesScreenEffects()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || event.getCamera().getEntity() != mc.player) return;
        if (pulse == null || pulse.tremor <= 0.001) return;
        double now = mc.level.getGameTime() + event.getPartialTick();
        double f = pulse.fade(now);
        if (f <= 0.001) return;
        double shake = pulse.tremor * f * Math.sin((pulse.age(now) + 0.25) * 1.95);
        event.setPitch(event.getPitch() + (float) Mth.clamp(shake, -2.0, 2.0));
        event.setRoll(event.getRoll() + (float) (Mth.clamp(shake, -2.0, 2.0) * 0.28));
    }

    public static void drawScreenEdge(GuiGraphics gui, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientEffectStyle.current().usesScreenEffects() || mc.screen != null
                || mc.level == null || mc.player == null || mc.options.hideGui) return;
        double now = mc.level.getGameTime() + partialTick;
        HunterData data = HunterApi.get(mc.player).orElse(null);
        boolean hawk = data != null && data.isHawkeyeActive(mc.level.getGameTime());
        boolean judge = data != null && data.isJudgmentActive(mc.level.getGameTime());
        boolean hasPulse = pulse != null && pulse.fade(now) > 0.01;
        if (!hawk && !judge && !hasPulse) return;

        gui.flush();
        var buffers = mc.renderBuffers().bufferSource();
        Mesh mesh = new Mesh(buffers.getBuffer(HUD_EDGE), gui.pose().last().pose(), Vec3.ZERO, false);
        double w = gui.guiWidth(), h = gui.guiHeight();
        double breath = 0.5 + 0.5 * Math.sin(now * 0.15);

        if (hawk) {
            drawEdgeVignette(mesh, w, h, 0.085, SILVER_CYAN, 0.08 + 0.05 * breath);
        }
        if (judge) {
            drawEdgeVignette(mesh, w, h, 0.125 + 0.015 * breath, ECLIPSE_GOLD, 0.13 + 0.07 * breath);
        }
        if (hasPulse) {
            double f = pulse.fade(now);
            drawEdgeVignette(mesh, w, h, 0.18 + 0.05 * f, pulse.rgb, pulse.intensity * f);
        }
        buffers.endBatch(HUD_EDGE);
    }

    private static void drawEdgeVignette(Mesh mesh, double width, double height, double inset, int rgb, double opacity) {
        Vec3[] corners = {new Vec3(0, 0, 0), new Vec3(width, 0, 0), new Vec3(width, height, 0), new Vec3(0, height, 0)};
        Vec3 center = new Vec3(width * 0.5, height * 0.5, 0);
        int rim = tint(rgb, opacity);
        int mid = tint(rgb, opacity * 0.32);
        int clear = tint(rgb, 0.0);
        for (int i = 0; i < 4; i++) {
            Vec3 a = corners[i], b = corners[(i + 1) % 4];
            Vec3 inA = a.lerp(center, inset * 0.45), inB = b.lerp(center, inset * 0.45);
            mesh.quad(a, inA, inB, b, rim, mid, mid, rim);
            mesh.quad(inA, a.lerp(center, inset), b.lerp(center, inset), inB, mid, clear, clear, mid);
        }
    }

    private HunterSkillVisuals() {}
}

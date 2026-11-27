/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.companion.CompanionRitual;
import com.howlingwerewolf.network.SkillVisualPacket.AlphaPackSummon;
import com.howlingwerewolf.network.SkillVisualPacket.TrialCue;
import com.howlingwerewolf.network.SkillVisualPacket.TrialMoment;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.*;

public final class ClientRitualVisuals {
    private static final double RADIUS = AlphaTrialManager.BARRIER_RADIUS;
    private static final double PROXIMITY = 5.5;
    private static final int HUNTERS = AlphaTrialManager.HUNTER_COUNT;
    private static final double HUNTER_RADIUS = AlphaTrialManager.HUNTER_SPAWN_RADIUS;
    static final int CONVERGENCE_START = 100;
    static final int PACK_SUMMON_DURATION = 29;
    private static final Palette SILVER_BLUE = new Palette(0x74D2FF, 0xE8F8FF);
    private static final Palette VIOLET = new Palette(0xA44BFF, 0xE4C4FF);
    private static final Palette BLOOD_MOON = new Palette(0xE01E37, 0xFF6B7E);
    private static final Palette PALE_MOONFIRE = new Palette(0xD8E2EE, 0xFFFFFF);
    private static final Palette BROTHER = new Palette(0xAE80F1, 0xA9FFE4);
    private static final Palette GOLD = new Palette(0xE6AD46, 0xFFF1CE);
    private static final Set<RitualAltarBlockEntity> ALTARS = new HashSet<>();
    private static Level currentLevel;

    private record Palette(int color, int light, DustColorTransitionOptions dust) {
        Palette(int color, int light) { this(color, light, new DustColorTransitionOptions(rgb(color), rgb(light), 0.8F)); }
    }

    /** Ticked for loaded central altars regardless of whether their block models are in view. */
    public static void trackAltar(Level level, BlockPos pos, BlockState state, RitualAltarBlockEntity altar) {
        setLevel(level);
        if (active(altar)) ALTARS.add(altar);
    }

    static void setLevel(Level level) {
        if (currentLevel == level) return;
        ALTARS.clear();
        currentLevel = level;
    }

    static void tick(ClientLevel level, Player player, ClientEffectStyle style) {
        setLevel(level);
        ALTARS.removeIf(altar -> altar.isRemoved() || !active(altar));
        long now = level.getGameTime();
        for (RitualAltarBlockEntity altar : ALTARS) {
            Vec3 base = Vec3.atBottomCenterOf(altar.getBlockPos());
            if (base.distanceToSqr(player.position()) > 64 * 64) continue;
            if (altar.isTrialActive()) {
                if (style.usesWorldGeometry()) {
                    if (now % 5 == 0) barrierParticles(level, base, player.position(), now,
                            palette(altar.getTrialPhase(), altar.isAlphaRevived()));
                } else {
                    ClassicSkillParticles.barrier(level, base, now);
                }
            }
            if (now % 5 == 0 && (altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION
                    || altar.isCompanionRitualActive())) {
                boolean brother = altar.isCompanionRitualActive();
                long age = (long) altar.clientRitualAge(now, brother);
                if (style.usesWorldGeometry()) altarParticles(level, base, age, brother);
                else ClassicSkillParticles.altar(level, base, age, brother);
            }
        }
    }

    private static void altarParticles(ClientLevel level, Vec3 base, double age, boolean brother) {
        Palette color = brother ? BROTHER : VIOLET;
        EnhancedSkillParticles.fogRing(level, base.add(0, 0.34, 0), 6, 1.2, color.light, 0.82F, 0.024, 0.042);
        double progress = brother ? age / CompanionRitual.DURATION
                : (age - CONVERGENCE_START) / (AlphaTrialManager.ACTIVATION_TICKS - CONVERGENCE_START);
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 start = outer(base, i).add(0, 0.82, 0);
            Vec3 end = base.add(0, brother ? 2.9 : 4.5, 0);
            Vec3 point = arcPoint(start, end, ease(progress), brother ? 0.9 : 1.4);
            SkillParticles.emit(level, ParticleTypes.END_ROD, point, new Vec3(0, 0.058, 0));
        }
    }

    static boolean hasActiveAltars() { return !ALTARS.isEmpty(); }

    static void draw(Layers layers, Player player, Vec3 camera, double time, float partialTick) {
        if (currentLevel != player.level()) return;
        Vec3 viewer = player.getPosition(partialTick);
        for (RitualAltarBlockEntity altar : ALTARS) {
            if (altar.isRemoved()) continue;
            Vec3 center = Vec3.atBottomCenterOf(altar.getBlockPos());
            if (center.distanceToSqr(camera) > 80 * 80 && center.distanceToSqr(viewer) > 32 * 32) continue;
            if (altar.isTrialActive()) {
                barrier(layers, center, viewer, time, palette(altar.getTrialPhase(), altar.isAlphaRevived()));
                if (altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION) {
                    activation(layers, center, altar.clientRitualAge(time, false), time);
                }
            } else if (altar.isCompanionRitualActive()) {
                brother(layers, center, altar.clientRitualAge(time, true));
            }
        }
    }

    private static boolean active(RitualAltarBlockEntity altar) {
        return altar.isTrialActive() || altar.isCompanionRitualActive();
    }

    private static Palette palette(int phase, boolean revived) {
        return phase == RitualAltarBlockEntity.PHASE_ALPHA ? (revived ? PALE_MOONFIRE : VIOLET) : SILVER_BLUE;
    }

    private static void activation(Layers layers, Vec3 center, double age, double clock) {
        Vec3 ground = center.add(0, 0.056, 0);
        double glow = 0.29 + 0.58 * ease((age + 4) / 74);
        sigil(layers, ground, 6 * (0.60 + 0.40 * ease(age / 40)), 8, age, VIOLET.color, VIOLET.light, glow);
        sigil(layers, ground.add(0, 0.14, 0), 4.3, 8, -age * 1.36, 0x6149AB, SILVER_BLUE.light, glow * 0.60);
        Vec3 badge = center.add(0, 1 + Math.min(1, age / CONVERGENCE_START) * 1.35, 0);
        orbit(layers.glow(), badge, 0.87, clock, 0, 0.84, VIOLET.light, glow);
        orbit(layers.glow(), badge, 1.03, -clock, 1.5, 0.64, SILVER_BLUE.light, glow * 0.70);

        double progress = Math.clamp((age - CONVERGENCE_START) / (AlphaTrialManager.ACTIVATION_TICKS - CONVERGENCE_START), 0, 1);
        Vec3 core = center.add(0, 4.5, 0);
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 base = outer(center, i);
            sigil(layers, base.add(0, 0.061, 0), 1.1, 6, -age + i * 5,
                    VIOLET.color, SILVER_BLUE.light, glow * 0.84);
            if (age >= CONVERGENCE_START) {
                helix(layers, base.add(0, 1.0, 0), core, 0.38 + 0.16 * progress, 1.4, age + i * 11,
                        VIOLET.color, SILVER_BLUE.light, 0.35 + progress * 0.62, 36);
            }
        }
        if (age >= CONVERGENCE_START) {
            double speed = 0.78 + progress * 2.1;
            orb(layers, core, 0.28 + 1.26 * ease(progress), age * speed, VIOLET.color, VIOLET.light,
                    0.39 + progress * 0.61, 3);
        }
    }

    private static void brother(Layers layers, Vec3 center, double age) {
        double progress = Mth.clamp(age / CompanionRitual.DURATION, 0, 1);
        double intensity = 0.48 + 0.48 * ease(progress);
        Vec3 fromGround = center.add(0, 0.065, 0);
        Vec3 pearl = center.add(0, 1 + progress * 2, 0);
        sigil(layers, fromGround, 4.4, 8, -age, BROTHER.color, BROTHER.light, intensity);
        orbit(layers.glow(), pearl, 0.7 + 0.4 * Math.sin(progress * Math.PI), age, 0, 0.6, BROTHER.light, intensity);
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            Vec3 outer = outer(center, i);
            sigil(layers, outer.add(0, 0.07, 0), 0.73, 5, age + i * 8, BROTHER.color, BROTHER.light, intensity);
            helix(layers, outer.add(0, 0.84, 0), pearl, 0.17, 0.9, age + i * 4,
                    BROTHER.color, BROTHER.light, intensity, 23);
        }
    }

    static Vec3 outer(Vec3 center, int altar) {
        return center.add(Vec3.atLowerCornerOf(MoonOathRitual.OUTER_OFFSETS.get(altar)));
    }

    static Vec3 arcPoint(Vec3 from, Vec3 to, double progress, double arc) {
        return from.lerp(to, progress).add(0, Math.sin(Math.PI * progress) * arc, 0);
    }

    private static void barrierParticles(ClientLevel level, Vec3 center, Vec3 viewer, double time,
                                         Palette palette) {
        double angle = Math.atan2(viewer.z - center.z, viewer.x - center.x);
        for (int i = 0; i < 12; i++) {
            double heading = time * 0.013 + i * TAU / 12;
            Vec3 point = radial(center, RADIUS, heading, 0.26 + (i % 3) * 1.1);
            level.addParticle(palette.dust, point.x, point.y, point.z, 0, 0.08, 0);
            Vec3 fog = radial(center, RADIUS - 0.10, heading + 0.06, 0.27);
            SkillParticles.mist(level, fog, new Vec3(-Math.sin(heading) * 0.065, 0.032, Math.cos(heading) * 0.065),
                    i % 3 == 0 ? palette.light : palette.color, 0.90F, 0.47F, 25);
            if (i % 3 == 0) SkillParticles.emit(level, ParticleTypes.END_ROD, fog, new Vec3(0, 0.071, 0));
        }
        if (Math.abs(Math.hypot(viewer.x - center.x, viewer.z - center.z) - RADIUS) > PROXIMITY) return;
        for (int i = -3; i <= 3; i++) {
            double heading = angle + i * 0.065 + Math.sin(time * 0.10) * 0.027;
            Vec3 point = radial(center, RADIUS, heading, 0.42 + Math.floorMod((int) time + i * 4, 13) * 0.17);
            level.addParticle(ParticleTypes.END_ROD, point.x, point.y, point.z, 0, 0.061, 0);
        }
    }

    private static void barrier(Layers layers, Vec3 center, Vec3 viewer, double time, Palette palette) {
        Vec3 ground = center.add(0, 0.075, 0);
        int color = palette.color, light = palette.light;
        ring(layers.aura(), ground, RADIUS, 0.84, color, 0.30);
        ring(layers.glow(), ground.add(0, 0.035, 0), RADIUS, 0.32, light, 0.67);
        ring(layers.glow(), ground, RADIUS - 0.24, 0.14, color, 0.44);
        ring(layers.glow(), ground.add(0, 0.085, 0), RADIUS + 0.26, 0.12, color, 0.42);
        Vec3 crown = center.add(0, 10, 0);
        ring(layers.glow(), crown, RADIUS, 0.22, light, 0.41);
        ring(layers.aura(), crown, RADIUS, 0.68, color, 0.17);
        for (int i = 0; i < 96; i++) {
            double a = TAU * i / 96, b = a + TAU / 96;
            double height = 1.8 + Math.sin(a * 9 - time * 0.13) * 0.36;
            double nextHeight = 1.8 + Math.sin(b * 9 - time * 0.13) * 0.36;
            Vec3 from = radial(ground, RADIUS, a, 0.02), to = radial(ground, RADIUS, b, 0.02);
            layers.aura().quad(from, to, to.add(0, nextHeight, 0), from.add(0, height, 0),
                    tint(color, 0.23 + 0.10 * Math.sin(a * 6 + time * 0.17)),
                    tint(color, 0.23 + 0.10 * Math.sin(b * 6 + time * 0.17)), tint(color, 0), tint(color, 0));
            lineOnPlane(layers.glow(), radial(ground, RADIUS - 0.19, a, 0.03),
                    radial(ground, RADIUS + (i % 4 == 0 ? 0.38 : 0.09), a, 0.03),
                    0.093, light, i % 4 == 0 ? 0.73 : 0.34);
            if (i % 4 == 0) {
                Vec3 foot = from.add(0, 0.08, 0);
                Vec3 middle = foot.add(0, 2.3 + 0.31 * Math.sin(time * 0.19 + a * 7), 0);
                Vec3 top = foot.add(0, 9.0, 0);
                beam(layers.aura(), foot, top, 0.61, color, 0.21, 0);
                beam(layers.glow(), foot, middle, 0.16, light, 0.58, 0.43);
                beam(layers.glow(), middle, top, 0.14, light, 0.43, 0);
                double heading = a + time * 0.010;
                Vec3 star = radial(crown, RADIUS, heading, Math.sin(heading * 8 - time * 0.055) * 0.29);
                glint(layers.glow(), star, i % 12 == 0 ? 0.43 : 0.21, light, 0.61);
                if (i % 12 == 0) {
                    Vec3 x = new Vec3(-Math.sin(heading), 0, Math.cos(heading));
                    ring(layers.glow(), star, x, UP, 0.29 + 0.06 * Math.sin(time * 0.08), 0.093, color, 0.63, 12);
                }
            }
        }
        double distance = Math.abs(Math.hypot(viewer.x - center.x, viewer.z - center.z) - RADIUS);
        if (distance < PROXIMITY) {
            shieldNet(layers, ground, viewer, distance, time, palette);
        }
    }

    private static void shieldNet(Layers layers, Vec3 ground, Vec3 viewer, double distance, double time, Palette palette) {
        double facing = Math.atan2(viewer.z - ground.z, viewer.x - ground.x);
        double nearest = Math.rint(facing * RADIUS / 0.94);
        double intensity = 1 - distance / PROXIMITY;
        for (int lane = -6; lane <= 6; lane++) {
            for (int row = 0; row < 5; row++) {
                double heading = (nearest + lane + (row & 1) * 0.5) * 0.94 / RADIUS;
                double y = 0.45 + row * 0.84;
                double edgeFade = 1 - Math.abs(lane) / 7.0;
                double opacity = intensity * edgeFade * (0.58 + 0.24 * Math.sin(time * 0.16 + lane - row * 1.3));
                Vec3 top = radial(ground, RADIUS, heading, y + 0.53), bottom = top.add(0, -1.06, 0);
                Vec3 left = radial(ground, RADIUS, heading - 0.47 / RADIUS, y);
                Vec3 right = radial(ground, RADIUS, heading + 0.47 / RADIUS, y);
                int fill = tint(palette.color, opacity * 0.12);
                layers.aura().quad(top, right, bottom, left, fill, fill, fill, fill);
                beam(layers.glow(), left, top, 0.066, palette.light, opacity, opacity);
                beam(layers.glow(), top, right, 0.066, palette.light, opacity, opacity);
                beam(layers.glow(), right, bottom, 0.066, palette.light, opacity, opacity);
                beam(layers.glow(), bottom, left, 0.066, palette.light, opacity, opacity);
            }
        }
    }

    static int duration(TrialMoment moment) {
        return switch (moment) {
            case ACTIVATION -> 16;
            case HUNTERS_ARRIVE -> 31;
            case ALPHA_ARRIVES, ALPHA_REVIVES -> 39;
            case VICTORY -> 62;
            case BARRIER_IMPACT -> 14;
            case BROTHER_COMPLETE -> 25;
        };
    }

    static void drawCue(Layers layers, TrialCue cue, double age) {
        Vec3 center = cue.center().add(0, 0.074, 0);
        Vec3 focus = cue.focus().add(0, 0.08, 0);
        switch (cue.moment()) {
            case ACTIVATION -> waves(layers, center, age, 6, VIOLET.color, VIOLET.light, 2, 3);
            case HUNTERS_ARRIVE -> {
                column(layers, center, 17, 0.90, age, VIOLET.color, VIOLET.light, fade(age, 26), false);
                waves(layers, center, age, 8, VIOLET.color, VIOLET.light, 3, 2.6);
                for (int i = 0; i < HUNTERS; i++) {
                    Vec3 landing = radial(center, HUNTER_RADIUS, TAU * i / HUNTERS, 1);
                    column(layers, landing, 8, 0.36, age + i, SILVER_BLUE.color, SILVER_BLUE.light, fade(age, 23), false);
                    sigil(layers, landing, 1.45, 8, -age, SILVER_BLUE.color, SILVER_BLUE.light, fade(age, 25));
                    for (int j = 0; j < 4; j++) {
                        Vec3 tip = radial(landing, 2.1 * ease((age + 3) / 14), TAU * j / 4, 0);
                        lineOnPlane(layers.glow(), landing, tip, 0.25, SILVER_BLUE.light, fade(age, 19));
                    }
                }
            }
            case ALPHA_ARRIVES -> {
                double extent = ease((age + 1) / 19);
                double fade = fade(age, 39);
                column(layers, center, 28, 1.25, age, VIOLET.color, BLOOD_MOON.light, fade, false);
                orb(layers, center.add(0, 6.5, 0), 1.95 * (0.4 + 0.6 * extent), age * 1.6,
                        BLOOD_MOON.color, BLOOD_MOON.light, fade, 3);
                dome(layers, center, 12 * extent, 4.6 * extent, VIOLET.color, VIOLET.light, fade(age, 25));
                if (age > 4) dome(layers, center, 10.5 * ease((age - 4) / 17), 3.0 * extent,
                        BLOOD_MOON.color, BLOOD_MOON.light, fade(age, 27) * 0.55);
                waves(layers, center, age, 12, VIOLET.color, VIOLET.light, 3, 3);
            }
            case ALPHA_REVIVES -> {
                double extent = ease((age + 1) / 19);
                double fade = fade(age, 39);
                column(layers, focus, 24, 1.35, age, PALE_MOONFIRE.color, PALE_MOONFIRE.light, fade, false);
                moonPhase(layers, focus, 4.8 * (0.4 + 0.6 * extent), age * 0.08,
                        PALE_MOONFIRE.color, PALE_MOONFIRE.light, fade * 0.92);
                orb(layers, focus.add(0, 6.5, 0), 2.05 * (0.4 + 0.6 * extent), age * 1.6,
                        PALE_MOONFIRE.color, PALE_MOONFIRE.light, fade, 3);
                dome(layers, focus, 12 * extent, 4.6 * extent, PALE_MOONFIRE.color, PALE_MOONFIRE.light, fade(age, 25));
                if (age > 4) dome(layers, focus, 10.5 * ease((age - 4) / 17), 3.0 * extent,
                        0xC8DCF5, PALE_MOONFIRE.light, fade(age, 27) * 0.62);
                waves(layers, focus, age, 12, PALE_MOONFIRE.color, PALE_MOONFIRE.light, 3, 3);
                shards(layers.glow(), focus.add(0, 2.1, 0), age, 1, 6.5, PALE_MOONFIRE.light, 36, 26);
            }
            case VICTORY -> {
                column(layers, center, 22, 0.88, age, GOLD.color, GOLD.light, fade(age, 52), false);
                sigil(layers, center, 6.0, 8, age, GOLD.color, GOLD.light, fade(age, 44));
                for (int i = 0; i < 96; i++) {
                    double rising = ease((age - i % 13) / 53);
                    Vec3 point = radial(center, RADIUS + rising * (0.9 + Math.sin(i * 2.13)),
                            i * TAU / 96 + rising * 0.20, (i % 7) * 0.28 + rising * (3.0 + i % 11));
                    double remaining = fade(age + i % 17, 70);
                    glint(layers.glow(), point, 0.18 + 0.09 * Math.sin(i * 14.5), i % 3 == 0 ? GOLD.light : GOLD.color, remaining);
                }
            }
            case BARRIER_IMPACT -> ripple(layers, cue, age, palette(cue.phase(), cue.alphaRevived()));
            case BROTHER_COMPLETE -> {
                column(layers, center, 6, 0.59, age, BROTHER.color, SILVER_BLUE.light, fade(age, 20), false);
                waves(layers, center, age, 5.0, BROTHER.color, BROTHER.light, 2, 3);
                shards(layers.glow(), center.add(0, 1.35, 0), age, 0.4, 3.4, SILVER_BLUE.light, 24, 23);
            }
        }
    }

    private static void ripple(Layers layers, TrialCue cue, double age, Palette palette) {
        Vec3 normal = cue.focus().subtract(cue.center()).multiply(1, 0, 1).normalize();
        Vec3 tangent = UP.cross(normal);
        Vec3 position = cue.focus().subtract(normal.scale(0.034));
        for (int i = 0; i < 3; i++) {
            double elapsed = age - i * 2;
            if (elapsed < 0) continue;
            double radius = 0.18 + 1.9 * ease(elapsed / 14);
            double fade = fade(elapsed, 14);
            ring(layers.aura(), position, tangent, UP, radius, 0.44 * fade, palette.color, fade * 0.46, 32);
            ring(layers.glow(), position, tangent, UP, radius, 0.13 * fade, palette.light, fade * 0.92, 32);
        }
    }

    static void cueParticles(ClientLevel level, TrialCue cue) {
        if (cue.moment() == TrialMoment.HUNTERS_ARRIVE) {
            for (int i = 0; i < HUNTERS; i++) {
                Vec3 feet = radial(cue.center(), HUNTER_RADIUS, i * TAU / HUNTERS, 1.1);
                burstParticles(level, feet, SILVER_BLUE, 10, 0.9);
            }
            return;
        }
        Palette color = switch (cue.moment()) {
            case VICTORY -> GOLD;
            case BROTHER_COMPLETE -> BROTHER;
            case ACTIVATION, ALPHA_ARRIVES -> VIOLET;
            case ALPHA_REVIVES -> PALE_MOONFIRE;
            default -> palette(cue.phase(), cue.alphaRevived());
        };
        boolean ripple = cue.moment() == TrialMoment.BARRIER_IMPACT;
        burstParticles(level, cue.focus().add(0, ripple ? 0 : 0.7, 0), color,
                ripple ? 5 : 32, ripple ? 0.15 : 1.0);
        if (cue.moment() == TrialMoment.ALPHA_REVIVES) {
            EnhancedSkillParticles.fogRing(level, cue.focus().add(0, 0.35, 0), 30, 1.6,
                    PALE_MOONFIRE.color, 1.15F, 0.22, 0.14);
            EnhancedSkillParticles.fogRing(level, cue.focus().add(0, 1.1, 0), 18, 0.9,
                    PALE_MOONFIRE.light, 0.95F, 0.12, 0.22);
            SkillParticles.scatter(level, ParticleTypes.END_ROD, cue.focus().add(0, 1.3, 0), 24, 0.9, 1.0, 0.16);
        }
        if (cue.moment() == TrialMoment.VICTORY) {
            for (int i = 0; i < 32; i++) {
                Vec3 point = radial(cue.center(), RADIUS, TAU * i / 32, 0.17 + (i % 4) * 0.5);
                level.addParticle(color.dust, point.x, point.y, point.z, 0, 0.14, 0);
            }
        }
    }

    static void drawPackSummon(Layers layers, AlphaPackSummon summon, double age) {
        Palette palette = summon.revived() ? PALE_MOONFIRE : VIOLET;
        Vec3 origin = summon.origin().add(0, 0.08, 0);
        double originFade = fade(age, 25);
        moonPhase(layers, origin, 2.8 * (0.4 + 0.6 * ease(age / 7)), age * 0.09,
                palette.color, palette.light, originFade);
        waves(layers, origin, age, 5.5, palette.color, palette.light, 2, 2.5);
        for (int i = 0; i < summon.arrivals().size(); i++) {
            Vec3 landing = summon.arrivals().get(i).add(0, 0.075, 0);
            if (age < 18) {
                helix(layers, origin.add(0, 1.0, 0), landing.add(0, 0.6, 0), 0.22, 0.65, age + i * 3,
                        palette.color, palette.light, fade(age, 18) * 0.85, 22);
            }
            column(layers, landing, 8.5, 0.42, age + i * 1.5, palette.color, palette.light, fade(age, 24), false);
            moonPhase(layers, landing, 1.55 * (0.5 + 0.5 * ease(age / 6)), -age * 0.08 + i * 1.1,
                    palette.color, palette.light, fade(age, 27));
            ring(layers.aura(), landing, 1.55, 0.24, palette.color, fade(age, 26) * 0.52);
            for (int j = 0; j < 4; j++) {
                Vec3 tip = radial(landing, 2.1 * ease((age + 3) / 14), TAU * j / 4 + Math.PI / 4, 0);
                lineOnPlane(layers.glow(), landing, tip, 0.22, palette.light, fade(age, 20));
            }
        }
    }

    static void packSummonParticles(ClientLevel level, AlphaPackSummon summon) {
        Palette palette = summon.revived() ? PALE_MOONFIRE : VIOLET;
        EnhancedSkillParticles.fogRing(level, summon.origin().add(0, 0.2, 0), 16, 1.1,
                palette.color, 0.95F, 0.14, 0.08);
        for (Vec3 arrival : summon.arrivals()) {
            EnhancedSkillParticles.fogRing(level, arrival.add(0, 0.15, 0), 14, 0.62,
                    palette.color, 0.88F, 0.12, 0.12);
            burstParticles(level, arrival.add(0, 0.75, 0), palette, 12, 0.75);
            SkillParticles.scatter(level, summon.revived() ? ParticleTypes.END_ROD : ParticleTypes.WITCH,
                    arrival.add(0, 0.9, 0), 8, 0.45, 0.55, 0.08);
        }
    }

    private static void burstParticles(ClientLevel level, Vec3 center, Palette palette, int count, double radius) {
        for (int i = 0; i < count; i++) {
            double angle = i * TAU / count;
            Vec3 point = radial(center, radius, angle, (i % 3) * 0.115);
            level.addParticle(i % 3 == 0 ? palette.dust : ParticleTypes.END_ROD,
                    point.x, point.y, point.z, 0.068 * Math.cos(angle), 0.078, 0.068 * Math.sin(angle));
        }
    }

    private static Vector3f rgb(int rgb) {
        return new Vector3f((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
    }

    private ClientRitualVisuals() {}
}

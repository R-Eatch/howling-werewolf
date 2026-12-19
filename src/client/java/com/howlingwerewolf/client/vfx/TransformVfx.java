/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.SkillParticles;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import com.howlingwerewolf.network.SkillVisualPacket.TransformCause;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import com.howlingwerewolf.client.vfx.SkillShaderEngine.Batch;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;
import static com.howlingwerewolf.client.vfx.VfxMath.*;

/**
 * Vanilla-flavored, particle-first Transformation VFX across all 6 form transition directions
 * plus Full Moon forced transformations.
 *
 * Designed to frame the 3D skeletal morph animation cleanly with zero light pollution:
 * tactile ground interaction, voxel-true Minecraft particles, and restrained hairline light accents.
 */
public final class TransformVfx {
    private static final int NIGHT_MIST = 0x52648C;
    private static final int SILVER_MIST = 0x9CB8DF;
    private static final int BEAST_SMOKE = 0x33122B;
    private static final int CRIMSON_VAPOR = 0x7E152C;
    private static final int STRIDE_MIST = 0x6BB9B5;

    public enum Route {
        FULL_MOON,
        TO_WEREWOLF,
        TO_BEAST,
        UNBEAST,
        TO_QUADRUPED,
        RISE,
        TO_HUMAN
    }

    public static Route classify(Transform change) {
        if (change.cause() == TransformCause.FULL_MOON) return Route.FULL_MOON;
        return switch (change.to()) {
            case BEAST -> Route.TO_BEAST;
            case QUADRUPED -> Route.TO_QUADRUPED;
            case HUMAN -> Route.TO_HUMAN;
            case WEREWOLF -> switch (change.from()) {
                case BEAST -> Route.UNBEAST;
                case QUADRUPED -> Route.RISE;
                default -> Route.TO_WEREWOLF;
            };
        };
    }

    // =========================================================================
    // 1. INITIAL BURST PARTICLES (tick 0)
    // =========================================================================

    public static void presentParticles(ClientLevel level, Transform change) {
        Vec3 feet = change.feet();
        switch (classify(change)) {
            case FULL_MOON -> {
                mistRing(level, feet, 16, 1.05, 0x7A98D4, 0.85F, 0.34F, 0.055, 0.05);
                // Opening curtain of gentle falling silver moon-motes
                var moonDust = SkillParticles.dust(0xE8F3FF, 0x7A98D4, 0.68F);
                for (int i = 0; i < 18; i++) {
                    double a = TAU * i / 18.0 + level.getRandom().nextDouble() * 0.25;
                    double r = 0.45 + level.getRandom().nextDouble() * 0.95;
                    Vec3 p = radial(feet, r, a, 2.2 + level.getRandom().nextDouble() * 2.2);
                    SkillParticles.emit(level, i % 3 == 0 ? ParticleTypes.END_ROD : moonDust, p, new Vec3(0.0, -0.055, 0.0));
                }
            }
            case TO_WEREWOLF -> {
                // Soft lunar mist swirl around feet + enchanting-table awakening runes
                mistRing(level, feet, 14, 0.78, NIGHT_MIST, 0.78F, 0.36F, 0.045, 0.045);
                for (int i = 0; i < 14; i++) {
                    double a = TAU * i / 14.0;
                    Vec3 p = radial(feet, 0.85 + level.getRandom().nextDouble() * 0.35, a, 0.2 + level.getRandom().nextDouble() * 1.4);
                    SkillParticles.emit(level, ParticleTypes.ENCHANT, p, new Vec3(-Math.cos(a) * 0.14, 0.25, -Math.sin(a) * 0.14));
                }
            }
            case TO_BEAST -> {
                // Heavy gathering tremor before the roar apex at tick 10
                SkillParticles.debris(level, feet, 14, 0.65, 0.16);
                mistRing(level, feet, 16, 1.15, BEAST_SMOKE, 0.92F, 0.46F, -0.065, 0.04);
                SkillParticles.scatter(level, ParticleTypes.SMOKE, feet.add(0.0, 0.85, 0.0), 14, 0.55, 0.45, 0.03);
            }
            case UNBEAST -> {
                // Excess beast heat venting upward and cooling into ash
                mistRing(level, feet.add(0.0, 0.95, 0.0), 14, 0.75, CRIMSON_VAPOR, 0.82F, 0.36F, 0.04, 0.09);
                SkillParticles.scatter(level, ParticleTypes.ASH, feet.add(0.0, 1.35, 0.0), 16, 0.55, 0.45, 0.04);
            }
            case TO_QUADRUPED -> {
                // Grounded paw-plant turf kick + crisp dust gust
                SkillParticles.debris(level, feet, 18, 0.65, 0.24);
                mistRing(level, feet, 12, 0.62, STRIDE_MIST, 0.74F, 0.38F, 0.14, 0.03);
                for (int i = 0; i < 10; i++) {
                    double a = TAU * i / 10.0;
                    SkillParticles.emit(level, ParticleTypes.POOF, radial(feet, 0.48, a, 0.14),
                            new Vec3(Math.cos(a) * 0.12, 0.04, Math.sin(a) * 0.12));
                }
            }
            case RISE -> {
                // Light upward breeze lifting off the ground as the wolf rears upright
                SkillParticles.debris(level, feet, 8, 0.48, 0.14);
                mistRing(level, feet, 10, 0.60, SILVER_MIST, 0.68F, 0.32F, 0.03, 0.10);
            }
            case TO_HUMAN -> {
                // Soft inward-gathering silver mist & dissolving white ash
                mistRing(level, feet.add(0.0, 0.65, 0.0), 16, 1.15, SILVER_MIST, 0.78F, 0.30F, -0.085, 0.035);
                SkillParticles.scatter(level, ParticleTypes.WHITE_ASH, feet.add(0.0, 1.0, 0.0), 18, 0.55, 0.55, 0.025);
            }
        }
    }

    // =========================================================================
    // 2. CONTINUOUS MULTI-TICK PARTICLE CHOREOGRAPHY (tracks live player!)
    // =========================================================================

    public static void tickParticles(ClientLevel level, Vec3 feet, Vec3 heading, Transform change,
                                     long age, boolean firstPerson) {
        double fpPush = firstPerson ? 0.55 : 0.0;
        switch (classify(change)) {
            case FULL_MOON -> {
                if (age <= 24 && age % 2 == 0) {
                    // Serene descending moonlight shower (END_ROD + GLOW + pale silver dust)
                    var moonDust = SkillParticles.dust(0xEAF4FF, 0x8AAAE6, 0.65F);
                    for (int i = 0; i < 3; i++) {
                        double a = age * 0.62 + i * TAU / 3.0;
                        double r = 0.65 + fpPush + (i % 2) * 0.42;
                        Vec3 p = radial(feet, r, a, 3.8 + (level.getRandom().nextDouble() - 0.5) * 0.7);
                        var type = (age + i) % 4 == 0 ? ParticleTypes.GLOW
                                : (age + i) % 3 == 0 ? ParticleTypes.END_ROD : moonDust;
                        SkillParticles.emit(level, type, p, new Vec3(0.0, -0.075, 0.0));
                    }
                }
                if (age == 14) {
                    // Soft lunar bloom when transformation locks in
                    mistRing(level, feet, 18, 1.10, 0x8BA9E2, 0.82F, 0.34F, 0.11, 0.04);
                    for (int i = 0; i < 12; i++) {
                        double a = TAU * i / 12.0;
                        SkillParticles.emit(level, ParticleTypes.END_ROD, radial(feet, 0.95 + fpPush, a, 0.22),
                                new Vec3(Math.cos(a) * 0.05, 0.08, Math.sin(a) * 0.05));
                    }
                }
            }
            case TO_WEREWOLF -> {
                if (age <= 18) {
                    // Dual crisp ascending silver-dust spirals framing the growing wolf silhouette
                    double t = age / 18.0;
                    double r = 0.72 + fpPush + 0.18 * Math.sin(t * Math.PI);
                    double y = 0.18 + t * 1.95;
                    var silverDust = SkillParticles.dust(SILVER, 0x5B759C, 0.62F);
                    for (int s = 0; s < 2; s++) {
                        double a = age * 0.42 + s * Math.PI;
                        Vec3 p = radial(feet, r, a, y);
                        Vec3 tangent = new Vec3(-Math.sin(a) * 0.04, 0.045, Math.cos(a) * 0.04);
                        SkillParticles.emit(level, (age % 3 == 0 && s == 0) ? ParticleTypes.END_ROD : silverDust, p, tangent);
                    }
                }
                if (age == 10) {
                    // Morph apex: crisp wolf-fur shedding puff + soft ground turf kick
                    SkillParticles.debris(level, feet, 10, 0.58, 0.16);
                    for (int i = 0; i < 14; i++) {
                        double a = TAU * i / 14.0;
                        Vec3 p = radial(feet, 0.55 + fpPush * 0.6, a, 0.95 + (i % 3) * 0.18);
                        SkillParticles.emit(level, i % 2 == 0 ? ParticleTypes.POOF : ParticleTypes.WHITE_ASH,
                                p, new Vec3(Math.cos(a) * 0.095, 0.035, Math.sin(a) * 0.095));
                    }
                }
            }
            case TO_BEAST -> {
                if (age >= 2 && age <= 8 && age % 2 == 0) {
                    // Inward drawing dark vapor before the massive expansion
                    for (int i = 0; i < 4; i++) {
                        double a = age * 0.9 + i * TAU / 4.0;
                        Vec3 p = radial(feet, 1.55 + fpPush, a, 0.35 + i * 0.25);
                        Vec3 inward = feet.add(0.0, 1.0, 0.0).subtract(p).scale(0.11);
                        SkillParticles.mist(level, p, inward, BEAST_SMOKE, 0.72F, 0.42F, 13);
                    }
                }
                if (age == 10) {
                    // ROAR APEX: Heavy physical block debris + rolling shock dust + primal furnace embers!
                    SkillParticles.debris(level, feet, 34, 1.05, 0.34);
                    mistRing(level, feet, 22, 0.85, BEAST_SMOKE, 0.96F, 0.48F, 0.22, 0.045);
                    var emberDust = SkillParticles.dust(0xDC2A42, 0x350A22, 0.78F);
                    for (int i = 0; i < 18; i++) {
                        double a = TAU * i / 18.0;
                        Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
                        SkillParticles.emit(level, ParticleTypes.POOF, feet.add(dir.scale(0.70)).add(0.0, 0.16, 0.0),
                                dir.scale(0.17).add(0.0, 0.05, 0.0));
                        SkillParticles.emit(level, i % 3 == 0 ? ParticleTypes.FLAME : emberDust,
                                feet.add(dir.scale(0.65 + fpPush * 0.7)).add(0.0, 0.9 + (i % 4) * 0.32, 0.0),
                                dir.scale(0.09).add(0.0, 0.11 + (i % 3) * 0.04, 0.0));
                    }
                }
                if (age > 12 && age <= 30 && age % 3 == 0) {
                    // Lingering dark-crimson shoulder steam & floating ember cinders
                    double a = age * 0.85;
                    Vec3 shoulder = radial(feet, 0.72 + fpPush * 0.65, a, 1.45 + level.getRandom().nextDouble() * 0.75);
                    SkillParticles.mist(level, shoulder, new Vec3(0.0, 0.055, 0.0), CRIMSON_VAPOR, 0.66F, 0.36F, 16);
                    SkillParticles.emit(level, age % 6 == 0 ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.SMOKE,
                            shoulder, new Vec3(0.0, 0.05, 0.0));
                }
            }
            case UNBEAST -> {
                if (age <= 18 && age % 2 == 0) {
                    // Cooling embers fading smoothly from crimson to calm pale ash
                    double t = age / 18.0;
                    int fromCol = t < 0.45 ? 0xB83248 : 0x8BA0C2;
                    var coolDust = SkillParticles.dust(fromCol, 0x5E6C82, 0.60F);
                    for (int i = 0; i < 2; i++) {
                        double a = age * 0.52 + i * Math.PI;
                        Vec3 p = radial(feet, 0.78 + fpPush, a, 1.65 - t * 0.85);
                        SkillParticles.emit(level, i == 0 ? coolDust : ParticleTypes.ASH, p, new Vec3(0.0, 0.045, 0.0));
                    }
                }
            }
            case TO_QUADRUPED -> {
                if (age >= 2 && age <= 12 && age % 2 == 0) {
                    // Sleek directional wind-streamlines zipping past flanks along facing heading
                    Vec3 fwd = horizontalDir(heading);
                    Vec3 side = UP.cross(fwd).normalize();
                    var windDust = SkillParticles.dust(0x74E2D6, SILVER, 0.56F);
                    for (int s : new int[]{-1, 1}) {
                        Vec3 p = feet.add(side.scale(s * (0.58 + fpPush * 0.55))).add(0.0, 0.48 + (age % 4) * 0.08, 0.0)
                                .subtract(fwd.scale(0.30));
                        SkillParticles.emit(level, windDust, p, fwd.scale(0.16).add(0.0, 0.015, 0.0));
                        if (age % 4 == 0) {
                            SkillParticles.emit(level, ParticleTypes.CRIT, p, fwd.scale(0.18));
                        }
                    }
                }
            }
            case RISE -> {
                if (age <= 14 && age % 2 == 0) {
                    double t = age / 14.0;
                    var riseDust = SkillParticles.dust(0xA6DFF0, SILVER, 0.58F);
                    for (int i = 0; i < 2; i++) {
                        double a = age * 0.65 + i * Math.PI;
                        Vec3 p = radial(feet, 0.66 + fpPush, a, 0.25 + t * 1.55);
                        SkillParticles.emit(level, (age % 4 == 0 && i == 0) ? ParticleTypes.END_ROD : riseDust,
                                p, new Vec3(0.0, 0.085, 0.0));
                    }
                }
            }
            case TO_HUMAN -> {
                if (age <= 16 && age % 2 == 0) {
                    double a = age * 0.58;
                    Vec3 p = radial(feet, (0.90 + fpPush) * (1.0 - age / 24.0), a, 0.45 + age * 0.075);
                    SkillParticles.emit(level, age % 4 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WHITE_ASH,
                            p, new Vec3(0.0, 0.032, 0.0));
                }
            }
        }
    }

    // =========================================================================
    // 3. RESTRAINED VANILLA-FLAVORED WORLD ACCENTS (ZERO LIGHT POLLUTION!)
    // =========================================================================

    public static void renderWorld(Batch vp, Vec3 cam, Layers layers, Vec3 feet, Vec3 heading,
                                   Transform change, double age, boolean firstPerson) {
        double timeSec = age / 20.0;
        Vec3 ground = feet.add(0.0, 0.055, 0.0);
        double total = FormTransitionTiming.worldEffectTicks(change.from(), change.to());
        double f = fade(age, total);
        double growth = ease((age + 1.0) / 7.0);

        switch (classify(change)) {
            case FULL_MOON -> {
                // Serene descending moonlight veil (NO wolf moon billboard, NO glaring plasma beam!)
                drawGroundSigil(vp, cam, ground, 2.25 * growth, age * 0.035, timeSec, f * 0.44, age / total,
                        SIGIL_VORTEX, 0x6F8EE8, 0.0, 0xDCEBFF, 0.0);
                double veilOp = f * (firstPerson ? 0.11 : 0.22);
                drawEnergyPillar(vp, cam, ground, 0.72, 0.88, 6.2, timeSec, veilOp,
                        0x7496EB, 0xE6F1FF, firstPerson, layers.viewForward());
                // Delicate descending hairline moonbeam ring
                double scanY = 3.4 * (1.0 - ease(age / (total * 0.75)));
                ring(layers.glow(), ground.add(0.0, scanY, 0.0), 1.05 + (firstPerson ? 0.55 : 0.0),
                        0.065, 0xDCEBFF, f * 0.42);
                vp.addLight(feet.add(0.0, 1.8, 0.0), 9.0, 0xA8C8FF, f * VfxTuning.TRANSFORM_LIGHT_FULL_MOON);
            }
            case TO_WEREWOLF -> {
                // Compact lunar ground crescent + single graceful rising moonlight scan ring
                drawGroundSigil(vp, cam, ground, 1.80 * growth, age * 0.045, timeSec, f * 0.40, age / total,
                        SIGIL_VORTEX, formColor(WerewolfForm.WEREWOLF), 0.0, SILVER, 0.0);
                if (age < 24.0) {
                    double t = ease(age / 22.0);
                    double rf = fade(age, 24.0);
                    double rad = (firstPerson ? 1.35 : 0.88) + 0.16 * Math.sin(t * Math.PI);
                    ring(layers.glow(), ground.add(0.0, 0.12 + t * 1.95, 0.0), rad, 0.06, SILVER, rf * 0.48);
                }
                vp.addLight(feet.add(0.0, 1.3, 0.0), 6.5, 0x9CC2F5, f * VfxTuning.TRANSFORM_LIGHT_WOLF);
            }
            case TO_BEAST -> {
                // Tactile cracked-earth claw mark + crisp low ground shock-rings (NO 15m beam, NO neon dome!)
                double yaw = Math.atan2(heading.z, heading.x);
                double roarAge = Math.max(0.0, age - 8.5);
                double crackGrowth = ease((age + 1.0) / 11.0);
                drawGroundSigil(vp, cam, ground, 2.55 * crackGrowth, yaw, timeSec, f * 0.54, crackGrowth,
                        SIGIL_FRACTURE, 0x7A1228, 3.7, 0xE83B52, 1.0);
                if (roarAge > 0.0 && roarAge < 14.0) {
                    double rf = fade(roarAge, 14.0);
                    double sp = ease(roarAge / 13.0);
                    ring(layers.aura(), ground.add(0.0, 0.08, 0.0), 0.65 + 2.35 * sp, 0.24 * rf, 0x5E1238, rf * 0.40);
                    ring(layers.glow(), ground.add(0.0, 0.10, 0.0), 0.70 + 2.45 * sp, 0.08 * rf, 0xFF5A6E, rf * 0.58);
                    // Micro kinetic thump right at the roar apex without washing out the screen
                    if (roarAge < 7.0) {
                        vp.addShockwave(feet.add(0.0, 1.0, 0.0), 0.6 + 4.0 * ease(roarAge / 7.0),
                                fade(roarAge, 7.0) * 0.22, 0.06, 0.25, 0);
                    }
                }
                vp.addLight(feet.add(0.0, 1.4, 0.0), 8.5, 0xC82438, f * VfxTuning.TRANSFORM_LIGHT_BEAST);
            }
            case UNBEAST -> {
                // Calm settling hairline ring shifting from muted crimson to silver
                double rad = 1.65 * (0.45 + 0.55 * growth);
                ring(layers.aura(), ground.add(0.0, 0.06, 0.0), rad, 0.18 * f, 0x6E3552, f * 0.32);
                ring(layers.glow(), ground.add(0.0, 0.08, 0.0), rad, 0.065, SILVER, f * 0.44);
                vp.addLight(feet.add(0.0, 1.2, 0.0), 5.8, 0xB898B0, f * VfxTuning.TRANSFORM_LIGHT_UNBEAST);
            }
            case TO_QUADRUPED -> {
                // Single crisp forward-swept ground wind crescent
                Vec3 dir = horizontalDir(heading);
                double yaw = Math.atan2(dir.z, dir.x);
                Vec3 front = ground.add(dir.scale(0.85 * growth));
                crescent(layers.aura(), front, EAST, SOUTH, 1.45 * growth, 0.28 * f,
                        yaw - 1.15, 2.30, formColor(WerewolfForm.QUADRUPED), f * 0.42, 22);
                crescent(layers.glow(), front.add(0.0, 0.02, 0.0), EAST, SOUTH, 1.50 * growth, 0.075 * f,
                        yaw - 1.05, 2.10, ICE, f * 0.56, 22);
                vp.addLight(front.add(0.0, 0.6, 0.0), 5.0, ICE, f * VfxTuning.TRANSFORM_LIGHT_QUADRUPED);
            }
            case RISE -> {
                // Subtle ascending wind ring mirroring rearing onto hind legs
                double t = ease(age / Math.max(1.0, total * 0.72));
                double rad = (firstPerson ? 1.25 : 0.85) * (1.15 - 0.30 * t);
                ring(layers.glow(), ground.add(0.0, 0.15 + t * 1.65, 0.0), rad, 0.065, 0xB8ECFF, f * 0.46);
                vp.addLight(feet.add(0.0, 1.1, 0.0), 4.8, 0xB8E4FF, f * VfxTuning.TRANSFORM_LIGHT_RISE);
            }
            case TO_HUMAN -> {
                // Quiet contracting hairline silver ring returning to stillness
                double rad = 0.28 + 1.35 * f;
                ring(layers.aura(), ground.add(0.0, 0.12 + 0.55 * (1.0 - f), 0.0), rad, 0.14 * f, SILVER, f * 0.26);
                ring(layers.glow(), ground.add(0.0, 0.14 + 0.55 * (1.0 - f), 0.0), rad, 0.05, 0xF3F8FF, f * 0.42);
                vp.addLight(feet.add(0.0, 1.0, 0.0), 4.5, SILVER, f * VfxTuning.TRANSFORM_LIGHT_HUMAN);
            }
        }
    }

    private static void mistRing(ClientLevel level, Vec3 feet, int count, double radius, int color,
                                 float size, float alpha, double spread, double lift) {
        double rot = level.getRandom().nextDouble() * TAU;
        for (int i = 0; i < count; i++) {
            double a = rot + TAU * i / count;
            double speed = spread * (0.65 + level.getRandom().nextDouble() * 0.45);
            double dist = radius * (0.50 + level.getRandom().nextDouble() * 0.55);
            Vec3 p = radial(feet, dist, a, 0.08 + level.getRandom().nextDouble() * 0.24);
            Vec3 drift = new Vec3(Math.cos(a) * speed, lift * (0.65 + level.getRandom().nextDouble() * 0.55), Math.sin(a) * speed);
            SkillParticles.mist(level, p, drift, color, size * (0.76F + level.getRandom().nextFloat() * 0.44F),
                    alpha, 15 + level.getRandom().nextInt(10));
        }
    }

    private TransformVfx() {}
}

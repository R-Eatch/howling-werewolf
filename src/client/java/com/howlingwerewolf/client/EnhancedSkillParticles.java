/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.*;
import static com.howlingwerewolf.client.SkillParticles.*;

/** Particle choreography for the enhanced world scenes. */
final class EnhancedSkillParticles {
    private static final int BLOOD_MIST = 0x8E1537;
    private static final int NIGHT_MIST = 0x4C5C83;
    private static final int SOUL_MIST = 0x4972BA;
    private static final int BEAST_MIST = 0x40163F;

    static int present(ClientLevel level, Effect effect) {
        return switch (effect) {
            case MoonbloodBurst burst -> {
                Vec3 feet = burst.feet();
                fogRing(level, feet, 32, 1.3, BLOOD_MIST, 1.05F, 0.20, 0.13);
                fogRing(level, feet.add(0, 0.62, 0), 20, 0.68, 0x560C25, 0.93F, 0.10, 0.19);
                var embers = dust(SCARLET, DARK_BLOOD, 0.75F);
                for (int i = 0; i < 38; i++) {
                    double angle = TAU * i / 38;
                    Vec3 point = radial(feet, 0.50 + level.getRandom().nextDouble() * 1.3, angle, 0.12 + level.getRandom().nextDouble());
                    Vec3 drift = new Vec3(Math.cos(angle) * 0.18, 0.09 + level.getRandom().nextDouble() * 0.26,
                            Math.sin(angle) * 0.18);
                    emit(level, i % 4 == 0 ? BLOOD_DROP : embers, point, drift);
                }
                yield 28;
            }
            case MoonbloodResonance link -> {
                fogRing(level, link.feet(), 12, 0.58, BLOOD_MIST, 0.84F, 0.07, 0.13);
                yield 22;
            }
            case MoonbloodCrash crash -> {
                fogRing(level, crash.feet().add(0, crash.height() * 0.55, 0), 32, 1.18,
                        0xA9BED2, 1.12F, 0.14, -0.074);
                fogRing(level, crash.feet(), 21, 1.48, CRASH_GRAY, 0.93F, 0.16, 0.012);
                scatter(level, ParticleTypes.ASH, crash.feet().add(0, 0.6, 0), 28, 1.2, 0.24, 0.07);
                yield 19;
            }
            case BloodyBite ignored -> 10; // The bite lands when the jaws close on tick three.
            case Transform change -> {
                transformation(level, change);
                yield FormTransitionTiming.worldEffectTicks(change.from(), change.to());
            }
            case WolfSpiritSummon summon -> {
                fogRing(level, summon.feet(), 25, 1.1, SOUL_MIST, 1.0F, 0.10, 0.12);
                scatter(level, ParticleTypes.SOUL, summon.feet().add(0, 0.75, 0), 15, 0.63, 0.5, 0.13);
                scatter(level, ParticleTypes.SOUL_FIRE_FLAME, summon.feet().add(0, 0.55, 0),
                        16, 0.80, 0.38, 0.12);
                yield 30;
            }
            case PounceLaunch launch -> {
                debris(level, launch.feet(), launch.form() == WerewolfForm.BEAST ? 34 : 26, 0.81, 0.29);
                leapDust(level, launch.feet(), launch.form(), 23, 0.8, 0.24);
                yield 17;
            }
            case PounceImpact impact -> {
                boolean beast = impact.form() == WerewolfForm.BEAST;
                debris(level, impact.feet(), beast ? 58 : 42, impact.radius() * 0.42, beast ? 0.49 : 0.39);
                leapDust(level, impact.feet(), impact.form(), beast ? 48 : 36, impact.radius() * 0.35, 0.30);
                if (beast) {
                    fogRing(level, impact.feet(), 22, impact.radius() * 0.51, BLOOD_MIST, 1.0F, 0.25, 0.04);
                    scatter(level, dust(SCARLET, DARK_BLOOD, 0.86F), impact.feet().add(0, 0.46, 0),
                            28, 1.15, 0.42, 0.24);
                }
                yield 24;
            }
            case ClawStrike slash -> {
                clawSparks(level, slash);
                yield CLAW_TICKS;
            }
            case TrialCue trial -> {
                ClientRitualVisuals.cueParticles(level, trial);
                yield ClientRitualVisuals.duration(trial.moment());
            }
            case AlphaPackSummon summon -> {
                ClientRitualVisuals.packSummonParticles(level, summon);
                yield ClientRitualVisuals.PACK_SUMMON_DURATION;
            }
            default -> 0;
        };
    }

    static void continueCue(ClientLevel level, Effect effect, long age) {
        switch (effect) {
            case BloodyBite bite when age == 3 -> bite(level, bite);
            case MoonbloodBurst burst when age == 12 -> {
                Vec3 moon = burst.feet().add(0, 3.5, 0);
                scatter(level, dust(SCARLET, DARK_BLOOD, 0.68F), moon, 26, 0.68, 0.68, 0.21);
                fogRing(level, moon, 12, 0.75, BLOOD_MIST, 0.85F, 0.19, -0.05);
            }
            case WolfSpiritSummon summon when age >= 3 && age < 3 + summon.arrivals().size() -> {
                Vec3 arrival = summon.arrivals().get((int) age - 3);
                fogRing(level, arrival, 13, 0.5, SOUL_MIST, 0.80F, 0.12, 0.10);
                scatter(level, ParticleTypes.SOUL, arrival.add(0, 0.50, 0), 10, 0.36, 0.40, 0.08);
                scatter(level, ParticleTypes.END_ROD, arrival.add(0, 0.72, 0), 5, 0.27, 0.45, 0.075);
            }
            default -> {}
        }
    }

    private static void bite(ClientLevel level, BloodyBite bite) {
        Vec3 strike = bite.strike();
        Vec3 side = UP.cross(strike);
        Vec3 feet = level.getEntity(bite.targetId()) instanceof LivingEntity target ? target.position() : bite.feet();
        Vec3 center = feet.add(0, bite.height() * 0.57, 0).subtract(strike.scale(bite.width() * 0.25));
        for (int i = 0; i < 44; i++) {
            double spread = (level.getRandom().nextDouble() - 0.5) * 1.45;
            Vec3 point = center.add(side.scale(spread * Mth.clamp(bite.width(), 0.5, 2.4) * 0.61))
                    .add(0, (level.getRandom().nextDouble() - 0.5) * 0.64, 0);
            Vec3 direction = strike.add(side.scale(spread)).normalize();
            Vec3 motion = direction.scale(0.17 + level.getRandom().nextDouble() * 0.41);
            if (i % 2 == 0) {
                emit(level, BLOOD_DROP, point, motion.add(0, 0.16 + level.getRandom().nextDouble() * 0.22, 0));
            } else {
                mist(level, point, motion.add(0, 0.02, 0), i % 3 == 0 ? DARK_BLOOD : BLOOD_MIST, 0.88F, 0.60F, 19);
            }
        }
    }

    private static void clawSparks(ClientLevel level, ClawStrike slash) {
        Vec3 facing = slash.direction();
        Vec3 side = UP.cross(facing);
        Vec3 origin = slash.center().subtract(facing.scale(0.23));
        int color = slash.has(ClawStrike.MOONBLOOD) || slash.form() == WerewolfForm.BEAST
                ? SCARLET : formLight(slash.form());
        var sparks = dust(color, formColor(slash.form()), 0.48F);
        for (int i = 0; i < 6; i++) {
            double t = (i + 0.5) / 6;
            double width = slash.has(ClawStrike.LONG_CLAWS) ? 2.2 : 1.25;
            Vec3 point = origin.add(side.scale((t - 0.5) * width))
                    .add(0, (t - 0.5) * (slash.has(ClawStrike.REVERSE) ? 0.95 : -0.95), 0);
            Vec3 drift = facing.scale(0.075).add(side.scale((t - 0.5) * 0.18)).add(0, 0.07, 0);
            emit(level, sparks, point, drift);
            if (slash.has(ClawStrike.FIRE_CLAWS)) emit(level, ParticleTypes.FLAME, point, drift);
            if (slash.has(ClawStrike.CRITICAL) && i % 2 == 0) {
                emit(level, ParticleTypes.END_ROD, point, drift.scale(1.7));
            }
        }
        if (slash.has(ClawStrike.MOONBLOOD)) fogRing(level, origin, 4, 0.33, BLOOD_MIST, 0.54F, 0.09, 0.08);
        else emit(level, ParticleTypes.POOF, origin, facing.scale(0.11));
    }

    private static void transformation(ClientLevel level, Transform change) {
        Vec3 feet = change.feet();
        WerewolfForm form = change.to();
        if (change.cause() == TransformCause.FULL_MOON) {
            fogRing(level, feet, 32, 1.4, SOUL_MIST, 1.15F, 0.10, 0.15);
            fogRing(level, feet.add(0, 1.1, 0), 18, 1.05, 0xA8C0EB, 0.93F, 0.055, 0.18);
            starRain(level, feet, 31, 1.5, 0xCDE4FF);
            return;
        }
        switch (form) {
            case WEREWOLF -> {
                for (int i = 0; i < 33; i++) {
                    double angle = i * 0.64;
                    Vec3 point = radial(feet, 0.58 + i % 5 * 0.12, angle, 0.13 + i * 0.066);
                    Vec3 drift = new Vec3(-Math.sin(angle) * 0.12, 0.078, Math.cos(angle) * 0.12);
                    mist(level, point, drift, i % 3 == 0 ? 0x91B0D7 : NIGHT_MIST, 1.0F, 0.58F, 25);
                }
                scatter(level, ParticleTypes.ASH, feet.add(0, 1.06, 0), 28, 0.64, 0.49, 0.12);
                starRain(level, feet, 22, 1.03, SILVER);
            }
            case QUADRUPED -> {
                debris(level, feet, 29, 0.70, 0.28);
                leapDust(level, feet, form, 31, 0.75, 0.34);
                starRain(level, feet, 14, 0.85, CYAN);
            }
            case BEAST -> {
                debris(level, feet, 51, 1.22, 0.46);
                fogRing(level, feet, 34, 1.26, BEAST_MIST, 1.22F, 0.24, 0.12);
                fogRing(level, feet.add(0, 0.84, 0), 26, 0.93, BLOOD_MIST, 1.0F, 0.14, 0.21);
                scatter(level, dust(SCARLET, BEAST_PURPLE, 0.85F), feet.add(0, 1.2, 0),
                        34, 0.92, 0.78, 0.26);
            }
            case HUMAN -> {
                fogRing(level, feet.add(0, 0.53, 0), 34, 1.38, 0xB6C9E6, 1.0F, -0.135, 0.039);
                for (int i = 0; i < 18; i++) {
                    double angle = TAU * i / 18;
                    Vec3 point = radial(feet, 1.08, angle, 0.25 + level.getRandom().nextDouble() * 1.3);
                    emit(level, ParticleTypes.ASH, point, feet.add(0, 1, 0).subtract(point).scale(0.13));
                }
            }
        }
    }

    static void flight(ClientLevel level, Vec3 position, Vec3 movement, WerewolfForm form) {
        Vec3 back = movement.normalize().scale(-0.30);
        Vec3 side = UP.cross(back).normalize().scale(0.36);
        int color = flightColor(form);
        mist(level, position.add(back).add(side), back.scale(0.41), color, 0.76F, 0.55F, 16);
        mist(level, position.add(back).subtract(side), back.scale(0.38), color, 0.72F, 0.50F, 16);
        emit(level, form == WerewolfForm.BEAST ? dust(SCARLET, BEAST_PURPLE, 0.55F) : ParticleTypes.POOF,
                position.add(back.scale(1.8)), back.scale(0.55));
    }

    static void bloodVapor(ClientLevel level, LivingEntity entity, long phase) {
        Vec3 center = entity.position();
        double angle = phase * 0.55;
        Vec3 point = radial(center, entity.getBbWidth() * 0.61, angle, entity.getBbHeight() * 0.40);
        mist(level, point, new Vec3(Math.cos(angle) * 0.035, 0.092, Math.sin(angle) * 0.035),
                BLOOD_MIST, 0.60F, 0.50F, 18);
        if (phase % 3 == 0) emit(level, dust(SCARLET, DARK_BLOOD, 0.60F), point, new Vec3(0, 0.1, 0));
    }

    static void spiritMist(ClientLevel level, LivingEntity spirit) {
        Vec3 point = spirit.position().add(0, 0.28, 0).subtract(spirit.getLookAngle().scale(0.40));
        mist(level, point, new Vec3(0, 0.035, 0), SOUL_MIST, 0.59F, 0.49F, 19);
        emit(level, ParticleTypes.SOUL_FIRE_FLAME, point, new Vec3(0, 0.04, 0));
    }

    private static void starRain(ClientLevel level, Vec3 feet, int count, double radius, int color) {
        var moonDust = dust(SILVER, color, 0.72F);
        for (int i = 0; i < count; i++) {
            double angle = level.getRandom().nextDouble() * TAU;
            Vec3 point = radial(feet, radius * level.getRandom().nextDouble(), angle, level.getRandom().nextDouble() * 2.6);
            Vec3 drift = new Vec3(Math.cos(angle) * 0.027, 0.06 + level.getRandom().nextDouble() * 0.14, Math.sin(angle) * 0.027);
            emit(level, i % 5 == 0 ? ParticleTypes.END_ROD : moonDust, point, drift);
        }
    }

    private static void leapDust(ClientLevel level, Vec3 feet, WerewolfForm form, int count, double radius, double speed) {
        fogRing(level, feet, count, radius, flightColor(form), 1.03F, speed, 0.033);
        for (int i = 0; i < count / 3; i++) {
            double angle = TAU * i / (count / 3);
            Vec3 point = radial(feet, radius * 0.85, angle, 0.16);
            emit(level, ParticleTypes.POOF, point, new Vec3(Math.cos(angle) * speed, 0.07, Math.sin(angle) * speed));
        }
    }

    private static int flightColor(WerewolfForm form) {
        return switch (form) {
            case BEAST -> BEAST_MIST;
            case QUADRUPED -> 0x78BFBB;
            default -> 0xA6BCDA;
        };
    }

    static void fogRing(ClientLevel level, Vec3 feet, int count, double radius, int color, float size,
                        double spread, double lift) {
        double rotation = level.getRandom().nextDouble() * TAU;
        for (int i = 0; i < count; i++) {
            double angle = rotation + TAU * i / count;
            double speed = spread * (0.58 + level.getRandom().nextDouble() * 0.55);
            double distance = radius * (0.45 + level.getRandom().nextDouble() * 0.62);
            Vec3 point = radial(feet, distance, angle, 0.06 + level.getRandom().nextDouble() * 0.34);
            Vec3 drift = new Vec3(Math.cos(angle) * speed, lift * (0.58 + level.getRandom().nextDouble() * 0.66),
                    Math.sin(angle) * speed);
            mist(level, point, drift, color, size * (0.71F + level.getRandom().nextFloat() * 0.58F),
                    0.57F, 17 + level.getRandom().nextInt(14));
        }
    }

    private EnhancedSkillParticles() {}
}

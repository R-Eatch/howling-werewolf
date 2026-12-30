/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.ClawSlashTrail;
import com.howlingwerewolf.companion.CompanionRitual;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.ease;
import static com.howlingwerewolf.client.SkillParticles.*;

/** Vanilla skill particles and the original redstone boundary. */
final class ClassicSkillParticles {
    private static final DustParticleOptions BARRIER_DUST =
            new DustParticleOptions(new Vector3f(0.52F, 0.04F, 0.10F), 1.2F);

    static void clawPass(ClientLevel level, ClawStrike hit, ClawSlashTrail trail, int age) {
        var type = hit.has(ClawStrike.FIRE_CLAWS) ? ParticleTypes.FLAME : ParticleTypes.CRIT;
        for (int i = 0; i < 2; i++) {
            double u = (2 * age + i + .5) / 6;
            emit(level, type, trail.point(u, 0), trail.tangent().scale(.06));
        }
    }

    static void present(ClientLevel level, Effect effect) {
        switch (effect) {
            case SeismicHowl howl -> emit(level, ParticleTypes.GUST, howl.feet().add(0, howl.eyeHeight(), 0), Vec3.ZERO);
            case MoonbloodBurst burst -> {
                Vec3 center = burst.feet().add(0, 1, 0);
                scatter(level, ParticleTypes.CRIMSON_SPORE, center, 34, 0.55, 0.55, 0.048);
                scatter(level, ParticleTypes.DAMAGE_INDICATOR, center, 12, 0.42, 0.55, 0.06);
            }
            case MoonbloodResonance link ->
                    scatter(level, ParticleTypes.CRIMSON_SPORE, link.feet().add(0, 1, 0), 18, 0.44, 0.48, 0.045);
            case MoonbloodCrash crash ->
                    scatter(level, ParticleTypes.ASH, crash.feet().add(0, 1, 0), 32, 0.65, 0.62, 0.04);
            case BloodyBite bite -> scatter(level, ParticleTypes.DAMAGE_INDICATOR,
                    bite.feet().add(0, bite.height() * 0.60, 0), 12, 0.42, 0.44, 0.065);
            case Transform change -> transform(level, change);
            case WolfSpiritSummon summon -> {
                for (Vec3 arrival : summon.arrivals()) {
                    scatter(level, ParticleTypes.SOUL, arrival.add(0, 0.8, 0), 12, 0.34, 0.44, 0.035);
                }
            }
            case PounceLaunch launch ->
                    debris(level, launch.feet(), 12, 0.55, 0.12);
            case PounceImpact impact ->
                    debris(level, impact.feet(), impact.form() == WerewolfForm.BEAST ? 36 : 16,
                            impact.radius() * 0.35, 0.20);
            case TrialCue trial -> trialCue(level, trial);
            case AlphaPackSummon summon -> {
                for (Vec3 arrival : summon.arrivals()) {
                    scatter(level, ParticleTypes.POOF, arrival.add(0, 0.5, 0), 18, 0.35, 0.4, 0.06);
                }
            }
            default -> {} // Scent has its own particle presentation; enhanced cues require no fallback.
        }
    }

    private static void transform(ClientLevel level, Transform change) {
        Vec3 center = change.feet().add(0, 1, 0);
        if (change.to() == WerewolfForm.HUMAN) {
            scatter(level, ParticleTypes.POOF, center, 18, 0.35, 0.60, 0.04);
            scatter(level, ParticleTypes.HAPPY_VILLAGER, center, 24, 0.45, 0.70, 0.04);
        } else {
            scatter(level, ParticleTypes.POOF, center, 28, 0.45, 0.65, 0.08);
            scatter(level, ParticleTypes.CRIT, center.add(0, 0.25, 0), 16, 0.35, 0.55, 0.12);
        }
    }

    static void barrier(ClientLevel level, Vec3 center, long now) {
        if (now % 2 != 0) return;
        for (int i = 0; i < 48; i++) {
            Vec3 point = radial(center, AlphaTrialManager.BARRIER_RADIUS,
                    i * TAU / 48, 0.4 + (i % 5) * 0.55);
            emit(level, BARRIER_DUST, point, Vec3.ZERO);
        }
    }

    static void altar(ClientLevel level, Vec3 base, long age, boolean brother, RitualAltarBlockEntity altar) {
        int convergence = brother ? 0 : ClientRitualVisuals.convergenceStart(altar);
        if (age < convergence) {
            scatter(level, ParticleTypes.SMOKE, base.add(0, 1, 0), 10, 0.65, 0.50, 0.025);
            return;
        }
        int duration = brother ? CompanionRitual.DURATION : altar.getActivationTicks();
        double progress = ease((age - convergence) / (double) (duration - convergence));
        for (int i = 0; i < 4; i++) {
            Vec3 from = ClientRitualVisuals.outer(base, i).add(0, 0.9, 0);
            Vec3 point = ClientRitualVisuals.arcPoint(from, base.add(0, 2.5, 0), progress, 0.55);
            scatter(level, ParticleTypes.END_ROD, point, 2, 0.12, 0.20, 0.035);
        }
    }

    private static void trialCue(ClientLevel level, TrialCue cue) {
        if (cue.moment() == TrialMoment.REALM_WAVE) {
            ClientRitualVisuals.realmWaveParticles(level, cue);
            return;
        }
        if (cue.moment() == TrialMoment.HUNTERS_ARRIVE) {
            for (int i = 0; i < AlphaTrialManager.HUNTER_COUNT; i++) {
                Vec3 feet = radial(cue.center(), AlphaTrialManager.HUNTER_SPAWN_RADIUS,
                        i * TAU / AlphaTrialManager.HUNTER_COUNT, 1.6);
                scatter(level, ParticleTypes.POOF, feet, 16, 0.5, 0.65, 0.07);
            }
            return;
        }
        ParticleOptions particle = switch (cue.moment()) {
            case VICTORY -> ParticleTypes.TOTEM_OF_UNDYING;
            case BROTHER_COMPLETE -> ParticleTypes.END_ROD;
            case ALPHA_ARRIVES, ALPHA_REVIVES, REALM_WAVE -> ParticleTypes.POOF;
            case ACTIVATION -> ParticleTypes.SMOKE;
            default -> null;
        };
        if (particle != null) scatter(level, particle, cue.focus().add(0, 1, 0), 34, 0.90, 0.60, 0.05);
    }

    private ClassicSkillParticles() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import net.minecraft.util.Mth;

import static com.howlingwerewolf.WerewolfForm.*;
import static com.howlingwerewolf.client.animation.FormTransitionRoute.*;

/** A score in game ticks. The camera, joints, skin exchange and particles use the same beats. */
enum CinematicTransform {
    // Route, duration, first contact, transfer of weight, release, opening and closing azimuths.
    AWAKENING(HUMAN_TO_WEREWOLF, 180, 76, 99, 132, 62, -36),
    BREAKOUT(WEREWOLF_TO_BEAST, 144, 53, 73, 102, -69, 38),
    ECLIPSE(HUMAN_TO_BEAST, 194, 81, 109, 148, 74, -57),
    FIRST_HUNT(HUMAN_TO_QUADRUPED, 128, 59, 77, 99, 47, -63),
    RETURN(WEREWOLF_TO_HUMAN, 116, 35, 52, 85, -41, 24),
    SHED(BEAST_TO_WEREWOLF, 108, 33, 53, 78, 52, -31),
    RELEASE(BEAST_TO_HUMAN, 134, 43, 67, 99, -59, 34),
    BOUND(WEREWOLF_TO_QUADRUPED, 84, 30, 44, 62, -72, 46),
    FOLD(BEAST_TO_QUADRUPED, 104, 36, 53, 79, 61, -53),
    RISE(QUADRUPED_TO_WEREWOLF, 100, 28, 45, 72, 71, -32),
    SURGE(QUADRUPED_TO_BEAST, 126, 37, 55, 89, -55, 42),
    HOMECOMING(QUADRUPED_TO_HUMAN, 108, 32, 49, 78, 39, -28);

    final FormTransitionRoute route;
    final int duration, impact, handoff, release;
    private final float opening, closing;

    CinematicTransform(FormTransitionRoute route, int duration, int impact, int handoff, int release,
                       float opening, float closing) {
        this.route = route;
        this.duration = duration;
        this.impact = impact;
        this.handoff = handoff;
        this.release = release;
        this.opening = opening;
        this.closing = closing;
    }

    static CinematicTransform forRoute(FormTransitionRoute route) {
        return switch (route) {
            case HUMAN_TO_WEREWOLF -> AWAKENING;
            case HUMAN_TO_BEAST -> ECLIPSE;
            case HUMAN_TO_QUADRUPED -> FIRST_HUNT;
            case WEREWOLF_TO_HUMAN -> RETURN;
            case WEREWOLF_TO_BEAST -> BREAKOUT;
            case WEREWOLF_TO_QUADRUPED -> BOUND;
            case BEAST_TO_HUMAN -> RELEASE;
            case BEAST_TO_WEREWOLF -> SHED;
            case BEAST_TO_QUADRUPED -> FOLD;
            case QUADRUPED_TO_HUMAN -> HOMECOMING;
            case QUADRUPED_TO_WEREWOLF -> RISE;
            case QUADRUPED_TO_BEAST -> SURGE;
        };
    }

    boolean heavy() { return route.to() == BEAST; }
    boolean shedding() { return route.to() == HUMAN || this == SHED; }
    boolean low() { return route.to() == QUADRUPED; }
    boolean rising() { return route.from() == QUADRUPED; }
    static float ramp(float t, float a, float b) { return smooth((t - a) / (b - a)); }
    static float peak(float t, float a, float b, float c) { return ramp(t, a, b) * (1 - ramp(t, b, c)); }

    // The body changes along a single load path. Keep adjacent joints close in time while
    // letting growth run from the wrists to the shoulder girdle and finally into the face.
    float outgoing(Part part, float t) {
        float start = impact + 0.5F;
        float end = release - 2;
        float p = ramp(t, start, end);
        float offset = switch (part) {
            case RIGHT_ARM -> 0.13F;
            case LEFT_ARM -> 0.09F;
            case RIGHT_LEG -> 0.065F;
            case LEFT_LEG -> 0.04F;
            case HEAD -> -0.085F;
            case TAIL -> -0.065F;
            case BODY -> 0;
        };
        if (low() || rising()) offset *= 0.33F;
        if (shedding()) offset = -offset;
        return 1 - (p + offset * 4 * p * (1 - p));
    }

    float swell(Part part, int segment, float t, float age) {
        float beat = switch (part) {
            case RIGHT_ARM, LEFT_ARM -> segment == 0 ? 0.31F : segment == 1 ? 0.22F : 0.055F;
            case RIGHT_LEG, LEFT_LEG -> segment == 0 ? 0.23F : 0.115F;
            case BODY -> segment == 0 ? 0.18F : 0.045F;
            default -> 0;
        };
        float local = shedding() ? 1 - t : t;
        float wave = peak(local, 0, 0.42F + 0.08F * segment, 1);
        float left = part == Part.LEFT_ARM || part == Part.LEFT_LEG ? 1 : 0;
        float windUp = peak(age / impact, .16F + left * .22F, .37F + left * .22F, .92F);
        float recoil = peak(age, release - 8, release + 3, duration - 2);
        return beat * (heavy() ? 1.19F : low() ? 0.56F : 1)
                * (wave + .58F * windUp + (shedding() ? .18F : .65F) * recoil);
    }

    // Leave quadrupeds at their own scale. Meet a crouched biped near the floor, never stretch
    // a wolf vertically to the height of a standing beast.
    float match(float t, float from, float to, boolean outgoing) {
        if (low()) {
            float drop = ramp(t, impact - 6, handoff + 6);
            return outgoing ? 1 - 0.19F * drop : 1 + 0.17F * (1 - ramp(t, handoff, release));
        }
        if (rising()) {
            return outgoing ? 1 + 0.17F * ramp(t, impact - 6, handoff)
                    : 0.81F + 0.19F * ramp(t, handoff - 4, release);
        }
        return Mth.lerp(ramp(t, impact - 6, release), from, to) / (outgoing ? from : to);
    }

    boolean changesCoat() { return route.from() == HUMAN || route.to() == HUMAN; }

    // Fraction of the whole region covered in wolf fur, independent of the skeleton blend.
    // The leading wrist is the first patch to grow and the last to clear on the return.
    float coat(Part part, float age) {
        if (route.to() == HUMAN) {
            return 1 - switch (part) {
                case HEAD -> ramp(age, handoff - 7, handoff + 11);
                case BODY, TAIL -> ramp(age, handoff - 3, release + 2);
                case LEFT_LEG -> ramp(age, handoff + 3, release + 9);
                case RIGHT_LEG -> ramp(age, handoff + 6, release + 14);
                case LEFT_ARM -> ramp(age, handoff + 8, duration - 12);
                case RIGHT_ARM -> ramp(age, handoff + 11, duration - 5);
            };
        }
        return switch (part) {
            case RIGHT_ARM -> ramp(age, impact * .13F, impact * .72F);
            case LEFT_ARM -> ramp(age, impact * .29F, impact * .84F);
            case RIGHT_LEG -> ramp(age, impact * .34F, impact * .88F);
            case LEFT_LEG -> ramp(age, impact * .42F, impact * .98F);
            case BODY, TAIL -> ramp(age, impact * .65F, handoff + 2);
            case HEAD -> ramp(age, handoff - 8, handoff + 11);
        };
    }

    // Retain the Dynamic hand's inspection, flex and follow-through. Its change of
    // volume belongs on the weight transfer, even on routes of very different length.
    FirstPersonTransformAnimator.Frame handFrame(float age, boolean right) {
        Part arm = right ? Part.RIGHT_ARM : Part.LEFT_ARM;
        float progress = Mth.clamp(handProgress(age, arm), 0, 1);
        return new FirstPersonTransformAnimator.Frame(route.from(), route.to(), progress, age / 20,
                changesCoat() ? coat(arm, age) : -1);
    }

    private float handProgress(float age, Part arm) {
        float transfer = 1 - outgoing(arm, age);
        if (rising() || low()) return .18F * ramp(age, 0, impact) + .64F * transfer
                + .18F * ramp(age, release - 2, duration);
        if (route.from() == HUMAN) {
            return .19F * ramp(age, 0, impact * .28F) + .23F * ramp(age, impact * .28F, impact)
                    + .36F * transfer + .22F * ramp(age, release - 2, duration);
        }
        if (route.to() == HUMAN) {
            return .22F * ramp(age, 0, impact) + .36F * transfer + .42F * ramp(age, handoff + 5, duration);
        }
        return .12F * ramp(age, 0, impact) + .66F * transfer + .22F * ramp(age, release - 2, duration);
    }

    record Motion(float crouch, float plant, float twist, float pitch, float reach, float spread,
                  float stretch, float bulk, float lift, float jaw) {}

    Motion motion(float t) {
        float p = t / impact;
        float down = ramp(t, impact - 12, impact) * (1 - ramp(t, handoff + 9, release));
        float snap = peak(t, release - 14, release + 1, duration - 6);
        float settle = peak(t, release + 3, release + 15, duration);
        float inspect = peak(p, 0, 0.24F, 0.58F);
        float wrench = peak(p, 0.19F, 0.38F, 0.55F) - 0.85F * peak(p, 0.48F, 0.68F, 0.91F);
        float coil = peak(p, 0.23F, 0.81F, 1);
        float shiver = Mth.sin(t * 1.36F) * coil;
        float breath = peak(t, impact, handoff - 5, handoff + 8);
        if (shedding()) {
            // The jaw slackens first. The smaller body catches itself and checks its hands.
            float exhale = peak(p, 0, 0.34F, 0.89F);
            float hands = peak(t, release - 9, release + 9, duration);
            return new Motion(coil + 0.44F * snap, down, -0.25F * wrench + 0.16F * hands,
                    -0.45F * exhale + 0.54F * coil + 0.61F * hands, 0.69F * coil + 1.19F * hands,
                    0.63F * exhale + 0.22F * snap, 0.08F * exhale, 0.12F * exhale - 0.045F * breath,
                    -0.09F * coil - 0.055F * snap, exhale);
        }
        if (low()) {
            float dive = peak(p, 0.29F, 0.76F, 1);
            return new Motion(dive, down, 0.31F * wrench, 0.51F * dive - 0.22F * snap,
                    (route.from() == HUMAN ? 1.24F : 0.45F) * inspect + 0.79F * dive,
                    0.29F * coil, 0.13F * dive, 0.08F * breath, -0.12F * dive, 0.38F * snap);
        }
        float reach = route.from() == HUMAN ? 1.61F * inspect : 0.52F * inspect;
        float heave = heavy() ? 1 : 0.64F;
        float strain = peak(t, handoff + 5, release - 9, release);
        return new Motion(heave * coil + 0.44F * settle, down, heave * 0.51F * wrench + 0.046F * shiver,
                0.58F * inspect + 0.52F * coil + 0.24F * strain - (heavy() ? .70F : .86F) * snap + 0.22F * settle,
                reach + 0.58F * coil, heave * 0.59F * coil + (heavy() ? 1.16F : 0.91F) * snap,
                0.21F * coil + 0.11F * inspect, heave * (0.2F * coil + 0.1F * breath + 0.17F * snap),
                -0.08F * coil + 0.12F * snap - 0.07F * settle, 0.33F * strain + snap);
    }

    record Shoulder(float shrug, float sweep, float fold, float flex) {}

    Shoulder shoulder(float t, boolean right) {
        // Successive contractions travel from wrist to deltoid. The second shoulder releases
        // late, so the arms never read as a mirrored pair of straight wings.
        float p = t / impact;
        float clench = right ? peak(p, .12F, .35F, .60F) : peak(p, .35F, .61F, .90F);
        float after = peak(t, release - 6, release + (right ? 2 : 8), duration - 2);
        if (shedding()) {
            float palm = peak(t, release - 8, release + (right ? 8 : 14), duration);
            return new Shoulder(.48F * clench, -.28F * clench + (right ? -.28F : .10F) * palm,
                    (right ? .33F : -.52F) * palm, .23F * clench);
        }
        float power = heavy() ? 1 : .67F;
        float pull = peak(t, impact + 2, handoff - 3, release - 8);
        return new Shoulder(power * (.86F * clench + .48F * after),
                power * (.23F * clench - (right ? .20F : .40F) * after),
                power * (.28F * clench - (right ? .34F : .13F) * after),
                power * (.18F * clench + .19F * after + .10F * pull));
    }

    record Step(float right, float left, float stance, float load, float recoil) {}

    Step step(float t) {
        float p = t / impact;
        float first = peak(p, 0.26F, 0.40F, 0.54F);
        float second = peak(p, 0.56F, 0.70F, 0.84F);
        float stance = ramp(p, 0.3F, 0.79F) * (1 - ramp(t, release + 2, duration - 1));
        float load = peak(t, handoff + 7, release - 6, release + 4);
        float recoil = peak(t, release + 4, release + 13, duration);
        return new Step(shedding() ? second : first, shedding() ? first : second, stance, load, recoil);
    }

    record Head(float yaw, float roll, float nod, float muzzle, float bristle, float ear, float bite) {}

    Head head(float t) {
        float p = t / impact;
        float first = peak(p, 0.02F, 0.22F, 0.45F), second = peak(p, 0.43F, 0.59F, 0.83F);
        float tremor = peak(t, impact - 7, impact + 3, handoff);
        float shake = Mth.sin((t - handoff) * 0.58F) * peak(t, handoff - 5, handoff + 9, release);
        float sniff = peak(t, release + 3, release + 11, duration);
        float grow = ramp(t, impact + 4, handoff + 9);
        float muzzle = route.from() == HUMAN ? grow : route.to() == HUMAN ? 1 - ramp(t, impact, handoff + 3) : 1;
        return new Head(0.41F * first - 0.38F * second + 0.28F * shake - 0.26F * sniff,
                -0.28F * first + 0.31F * second + 0.16F * shake,
                0.23F * tremor + 0.12F * shake + 0.09F * sniff * Mth.sin(t * 0.51F), muzzle,
                peak(t, handoff - 8, release - 6, release + 16), 0.43F * tremor + 0.31F * shake,
                peak(t, handoff + 3, handoff + 8, handoff + 14) + 0.36F * sniff);
    }

    record Shot(float yawOffset, float pitch, float focus, float distance, float roll,
                float forward, float lateral, float lens) {
        Shot {
            // Leave a little more space for extended claws and the crest of the howl.
            distance *= 1.08F;
            float floor = (float) Math.asin(Mth.clamp((.22F - focus) / distance, -1, 1)) * Mth.RAD_TO_DEG;
            pitch = Math.max(pitch, floor);
        }
    }

    private static float center(WerewolfForm form) {
        return switch (form) {
            case BEAST -> 1.39F;
            case QUADRUPED -> 0.53F;
            default -> 1.00F;
        };
    }

    Shot shot(float t, boolean motion) {
        float source = center(route.from()), target = center(route.to());
        if (!motion) return new Shot(24, 0, Math.max(source, target), Math.max(source, target) * 2 + 1.63F, 0, 0, 0, 0);
        if (this == AWAKENING || this == BREAKOUT || this == RETURN) return CinematicCamera.sample(this, t);
        float inspect = peak(t / impact, 0, 0.22F, 0.48F);
        float legs = peak(t / impact, 0.28F, 0.58F, 0.94F);
        float drop = ramp(t, impact - 12, impact + 2);
        float rise = ramp(t, handoff + 9, release + 3);
        float reveal = peak(t, release - 10, release + 3, release + 18);
        float close = peak(t, impact + 2, handoff + 6, release - 3);
        float shake = peak(t, impact - 1, impact, impact + 6) * Mth.sin((t - impact) * 2.6F);
        float yaw = Mth.lerp(ramp(t, 2, release + 16), opening, closing);
        float focus = Mth.lerp(rise, Mth.lerp(drop, source, 0.57F), target);
        // The snout stays higher than the wrists even at full compression, especially on Beast.
        focus += close * (heavy() ? 0.46F : low() ? 0.12F : 0.28F);
        float distance = Mth.lerp(rise, 1.74F + source, 1.98F + target * 1.38F);
        if (!rising()) {
            focus += 0.26F * inspect - 0.48F * legs;
            distance -= 0.83F * inspect + 0.62F * legs;
        }
        distance += 0.62F * reveal - 0.54F * close;
        distance = Math.max(2.06F, distance);
        float pitch = 9 * inspect - 6 * legs - 5 * close - 12 * reveal + 1.3F * shake;
        return new Shot(yaw, pitch,
                focus, distance, (heavy() ? -1 : 1) * (2.4F * legs - 1.8F * reveal),
                .38F * drop * (1 - rise), 0, -.05F * close + .04F * reveal);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Playback time in ticks, with the authored motion sampled in seconds. */
public final class FormTransitionTiming {
    public static final float ELASTIC_TICKS = 16;
    private static final float FADE_TICKS = 5;
    private static final float READY_SCALE = 0.65F;

    public enum Part {
        BODY(0.22F), HEAD(0.34F), RIGHT_ARM(0.48F), LEFT_ARM(0.48F),
        RIGHT_LEG(0.54F), LEFT_LEG(0.54F), TAIL(0.54F);

        private final float fallback;
        Part(float fallback) { this.fallback = fallback; }
    }

    private static final Part[] PARTS = Part.values();

    public static float duration(float baseTicks, WerewolfForm target) {
        return baseTicks * multiplier(target);
    }

    public static float authoredSeconds(float elapsedTicks, WerewolfForm target) {
        return elapsedTicks / (20 * multiplier(target));
    }

    private static float multiplier(WerewolfForm target) {
        return switch (target) {
            case BEAST -> 2.25F;
            case QUADRUPED -> 1.125F;
            default -> 1.5F;
        };
    }

    public static final class Handoff {
        private final float duration;
        private final float[] starts = new float[PARTS.length];

        public Handoff(float duration, WerewolfForm target, @Nullable DynamicAnimationClip fullBodyClip) {
            this.duration = duration;
            for (Part part : PARTS) {
                float sample = fullBodyClip == null ? -1 : readiness(fullBodyClip, target, part);
                starts[part.ordinal()] = sample < 0 ? part.fallback * duration
                        : Math.min(duration, duration(20 * sample, target));
            }
        }

        public float outgoing(Part part, float elapsed) {
            if (elapsed >= duration) return 0;
            float start = starts[part.ordinal()];
            if (elapsed <= start) return 1;
            float progress = Mth.clamp((elapsed - start) / Math.min(FADE_TICKS, duration - start), 0, 1);
            return 1 - progress * progress * (3 - 2 * progress);
        }
    }

    private static float readiness(DynamicAnimationClip clip, WerewolfForm target, Part part) {
        boolean quadruped = target == WerewolfForm.QUADRUPED;
        return switch (part) {
            case BODY -> Math.max(readyAt(clip, "ribs"), readyAt(clip, "body_lower_bone"));
            case HEAD -> readyAt(clip, "head");
            case RIGHT_ARM -> readyAt(clip, quadruped ? "front_RightLeg" : "rightArm");
            case LEFT_ARM -> readyAt(clip, quadruped ? "front_LeftLeg" : "leftArm");
            case RIGHT_LEG -> readyAt(clip, "rightLeg");
            case LEFT_LEG -> readyAt(clip, "leftLeg");
            case TAIL -> readyAt(clip, "tail");
        };
    }

    private static float readyAt(DynamicAnimationClip clip, String bone) {
        var track = clip.bones().get(bone);
        if (track == null || track.scale().isEmpty()) return -1;
        List<DynamicAnimationClip.Keyframe> frames = track.scale();
        if (minimumScale(frames.getFirst().value()) >= READY_SCALE) return 0;
        for (int i = 1; i < frames.size(); i++) {
            var from = frames.get(i - 1);
            var to = frames.get(i);
            if (minimumScale(to.value()) < READY_SCALE) continue;
            float crossing = Math.max(crossing(from.value().x(), to.value().x()),
                    Math.max(crossing(from.value().y(), to.value().y()), crossing(from.value().z(), to.value().z())));
            return Mth.lerp(crossing, from.time(), to.time());
        }
        return clip.lengthSeconds();
    }

    private static float crossing(float from, float to) {
        return from >= READY_SCALE ? 0 : (READY_SCALE - from) / (to - from);
    }

    private static float minimumScale(DynamicAnimationClip.Value value) {
        return Math.min(value.x(), Math.min(value.y(), value.z()));
    }

    private FormTransitionTiming() {}
}

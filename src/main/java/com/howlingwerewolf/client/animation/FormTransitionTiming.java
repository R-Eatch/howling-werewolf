/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Playback time in ticks, with the authored motion sampled in seconds. */
public final class FormTransitionTiming {
    public static final float ELASTIC_TICKS = 24.0F;
    public static final float FADE_TICKS = 5.0F;
    private static final float READY_SCALE = 0.65F;
    private static final float LIMB_READY_SCALE = 0.15F;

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

    public static int eyeHeightTicks(WerewolfForm from, WerewolfForm to) {
        return switch (to) {
            case BEAST -> 28;
            case QUADRUPED -> 20;
            default -> 22;
        };
    }

    public static int worldEffectTicks(WerewolfForm from, WerewolfForm to) {
        return switch (to) {
            case BEAST -> 52;
            case QUADRUPED -> 38;
            case WEREWOLF -> from == WerewolfForm.HUMAN ? 46 : 34;
            case HUMAN -> 34;
        };
    }

    public static float authoredSeconds(float elapsedTicks, WerewolfForm target) {
        return elapsedTicks / (20 * multiplier(target));
    }

    private static float multiplier(WerewolfForm target) {
        return switch (target) {
            case BEAST -> 1.75F;
            case QUADRUPED -> 1.125F;
            default -> 1.5F;
        };
    }

    public static final class Handoff {
        private final float duration;
        private final float sourceReady;
        private final @Nullable float[] starts;

        public Handoff(float duration, WerewolfForm target, @Nullable DynamicAnimationClip clip,
                       float clipStart, float sourceReady, boolean overlay) {
            this.duration = duration;
            this.sourceReady = sourceReady;
            starts = clip == null ? null : new float[PARTS.length];
            if (starts == null) return;
            for (Part part : PARTS) {
                float sample = readiness(clip, target, part, overlay);
                float progress = sample < 0 ? part.fallback : sample / clip.lengthSeconds();
                starts[part.ordinal()] = Math.max(clipStart, Mth.lerp(progress, clipStart, duration));
            }
        }

        public float outgoing(Part part, float elapsed) {
            if (elapsed >= duration) return 0;
            float start = starts == null ? sourceReady : starts[part.ordinal()];
            if (elapsed <= start) return 1;
            return 1 - FormTransitionRoute.smooth((elapsed - start) / Math.min(FADE_TICKS, duration - start));
        }
    }

    private static float readiness(DynamicAnimationClip clip, WerewolfForm target, Part part, boolean overlay) {
        if (overlay) {
            return switch (part) {
                case HEAD -> Math.max(readyAt(clip, "right_ear"), readyAt(clip, "left_ear"));
                case RIGHT_ARM -> readyAt(clip, "bone");
                case LEFT_ARM -> readyAt(clip, "bone2");
                case TAIL -> readyAt(clip, "tail_main12");
                default -> -1;
            };
        }
        boolean quadruped = target == WerewolfForm.QUADRUPED;
        // Keep human limbs visible until the growing wolf limbs reach the shoulder and hip sockets.
        float limbReady = target == WerewolfForm.WEREWOLF ? READY_SCALE : LIMB_READY_SCALE;
        return switch (part) {
            case BODY -> Math.max(readyAt(clip, "ribs"), readyAt(clip, "body_lower_bone"));
            case HEAD -> readyAt(clip, "head");
            case RIGHT_ARM -> readyAt(clip, quadruped ? "front_RightLeg" : "rightArm", limbReady);
            case LEFT_ARM -> readyAt(clip, quadruped ? "front_LeftLeg" : "leftArm", limbReady);
            case RIGHT_LEG -> readyAt(clip, "rightLeg", limbReady);
            case LEFT_LEG -> readyAt(clip, "leftLeg", limbReady);
            case TAIL -> readyAt(clip, "tail");
        };
    }

    private static float readyAt(DynamicAnimationClip clip, String bone) {
        return readyAt(clip, bone, READY_SCALE);
    }

    private static float readyAt(DynamicAnimationClip clip, String bone, float threshold) {
        var track = clip.bones().get(bone);
        if (track == null || track.scale().isEmpty()) return -1;
        List<DynamicAnimationClip.Keyframe> frames = track.scale();
        if (minimumScale(frames.getFirst().value()) >= threshold) return 0;
        for (int i = 1; i < frames.size(); i++) {
            var from = frames.get(i - 1);
            var to = frames.get(i);
            if (minimumScale(to.value()) < threshold) continue;
            float crossing = Math.max(crossing(from.value().x(), to.value().x(), threshold),
                    Math.max(crossing(from.value().y(), to.value().y(), threshold),
                            crossing(from.value().z(), to.value().z(), threshold)));
            return Mth.lerp(crossing, from.time(), to.time());
        }
        return clip.lengthSeconds();
    }

    private static float crossing(float from, float to, float threshold) {
        return from >= threshold ? 0 : (threshold - from) / (to - from);
    }

    private static float minimumScale(DynamicAnimationClip.Value value) {
        return Math.min(value.x(), Math.min(value.y(), value.z()));
    }

    private FormTransitionTiming() {}
}

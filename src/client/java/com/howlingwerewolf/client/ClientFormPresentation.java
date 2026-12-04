/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.client.animation.DynamicAnimationClip;
import com.howlingwerewolf.client.animation.DynamicAnimationResources;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiFunction;

/** Render-only transition curves for player bodies and third-person framing. */
public final class ClientFormPresentation {
    private static final Map<Player, Change> CHANGES = new WeakHashMap<>();
    private static final int CAMERA_TICKS = 18;
    private static final float MOTION_RECOVERY_TICKS = 18.0F;

    public enum ClipMode { NONE, FULL, REVERSE, MOTION }

    private static final class Change {
        private final Transform transform;
        private final long start;
        private @Nullable TransitionPlan lastPlan;
        private FormTransitionTiming.Handoff handoff;

        Change(Transform transform, long start) {
            this.transform = transform;
            this.start = start;
        }

        float age(Player player, float partialTick) {
            return Math.max(0, player.level().getGameTime() - start + partialTick);
        }

        FormTransitionTiming.Handoff handoff(TransitionPlan plan) {
            if (lastPlan == null || lastPlan.clip() != plan.clip() || !lastPlan.equals(plan)) {
                handoff = plan.createHandoff();
                lastPlan = plan;
            }
            return handoff;
        }
    }

    public record TransitionPlan(FormTransitionRoute route, boolean playerOverlay, float duration,
                                 @Nullable DynamicAnimationClip clip, ClipMode mode, float clipStart,
                                 float motionStartSeconds) {
        public float handoffTick() {
            return mode == ClipMode.MOTION ? clipStart : route.handoffTick(duration);
        }

        public float clipTime(float age) {
            if (clip == null) return 0;
            float phase = Mth.clamp((age - clipStart) / (duration - clipStart), 0, 1);
            if (mode == ClipMode.MOTION) return Mth.lerp(phase, motionStartSeconds, clip.lengthSeconds());
            return clip.lengthSeconds() * (mode == ClipMode.REVERSE ? 1 - phase : phase);
        }

        public float prepare(float age) {
            if (mode == ClipMode.MOTION) return FormTransitionRoute.smooth(age / handoffTick());
            return route.prepare(age, duration, mode == ClipMode.FULL);
        }

        public float recover(float age) {
            if (mode != ClipMode.MOTION) return route.recover(age, duration);
            if (age >= duration) return 0;
            float start = handoffTick() + FormTransitionTiming.FADE_TICKS;
            if (age <= start) return 1;
            float recoveryTicks = Math.min(duration - start, MOTION_RECOVERY_TICKS);
            return 1 - FormTransitionRoute.smooth((age - start) / recoveryTicks);
        }

        public float motionWeight(float age) {
            if (mode != ClipMode.MOTION) return 0;
            return FormTransitionRoute.smooth((age - handoffTick()) / FormTransitionTiming.FADE_TICKS);
        }

        public FormTransitionTiming.Handoff createHandoff() {
            return new FormTransitionTiming.Handoff(duration, route.to(), mode == ClipMode.FULL ? clip : null,
                    clipStart, handoffTick(), playerOverlay && route.to() == WerewolfForm.WEREWOLF);
        }
    }

    public static TransitionPlan plan(FormTransitionRoute route, WerewolfModelSet modelSet, boolean prefersOverlay,
                                      TransformAnimationStyle style,
                                      BiFunction<WerewolfForm, Boolean, @Nullable DynamicAnimationClip> clips) {
        boolean modern = modelSet == WerewolfModelSet.MODERN;
        boolean overlay = modern && prefersOverlay;
        WerewolfForm target = route.to();
        float handoffTick = route.motionHandoffTick();
        DynamicAnimationClip clip = null;
        ClipMode mode = ClipMode.NONE;
        if (modern && style == TransformAnimationStyle.DYNAMIC) {
            if (route.from() == WerewolfForm.HUMAN) {
                clip = clips.apply(target, overlay);
                mode = ClipMode.FULL;
            } else if (route == FormTransitionRoute.WEREWOLF_TO_HUMAN && overlay) {
                clip = clips.apply(WerewolfForm.WEREWOLF, true);
                mode = ClipMode.REVERSE;
            } else if (handoffTick > 0) {
                clip = clips.apply(target, false);
                mode = ClipMode.MOTION;
            }
        }

        if (clip == null) {
            float duration = FormTransitionTiming.duration(FormTransitionTiming.ELASTIC_TICKS, target);
            return new TransitionPlan(route, overlay, duration, null, ClipMode.NONE, 0, 0);
        }
        if (mode == ClipMode.MOTION) {
            float motionStart = clip.motionStartSeconds();
            float motionTicks = Math.max(1.0F, (clip.lengthSeconds() - motionStart) * 20.0F);
            float duration = handoffTick + FormTransitionTiming.duration(motionTicks, target);
            return new TransitionPlan(route, overlay, duration, clip, mode, handoffTick, motionStart);
        }
        float clipTicks = clip.lengthSeconds() * 20.0F;
        float clipStart = route.fullClipStart();
        float duration = target == WerewolfForm.QUADRUPED ? clipStart + clipTicks
                : FormTransitionTiming.duration(clipTicks, target);
        return new TransitionPlan(route, overlay, duration, clip, mode, clipStart, 0);
    }

    record Frame(TransitionPlan plan, boolean modern, float age, FormTransitionTiming.Handoff handoff) {
        FormTransitionRoute route() { return plan.route(); }
        WerewolfForm from() { return route().from(); }
        WerewolfForm to() { return route().to(); }
        boolean overlay(WerewolfForm form) { return plan.playerOverlay() && form == WerewolfForm.WEREWOLF; }
        boolean vanilla(WerewolfForm form) { return form == WerewolfForm.HUMAN || overlay(form); }
        boolean sharedBody() { return vanilla(from()) && vanilla(to()); }
        @Nullable DynamicAnimationClip clip() { return plan.clip(); }
        boolean authoredBody() { return plan.mode() == ClipMode.FULL && !vanilla(to()); }
        boolean authoredOverlay() {
            return plan.mode() == ClipMode.REVERSE || plan.mode() == ClipMode.FULL && overlay(to());
        }
        boolean clipStarted() { return age >= plan.clipStart(); }
        float clipTime() { return plan.clipTime(age); }
        float motionWeight() { return plan.motionWeight(age); }
        float prepare() { return plan.prepare(age); }
        float recover() { return plan.recover(age); }
        float outgoing(Part part) { return handoff.outgoing(part, age); }

        boolean drawsCustom(boolean outgoing) {
            if (!outgoing && authoredBody()) return clipStarted();
            for (Part part : Part.values()) {
                if (outgoing ? outgoing(part) > 0 : outgoing(part) < 1) return true;
            }
            return false;
        }

        boolean targetEquipment() {
            return outgoing(Part.BODY) <= 0.5F;
        }

        boolean targetHands() {
            return outgoing(Part.RIGHT_ARM) <= 0.5F && outgoing(Part.LEFT_ARM) <= 0.5F;
        }
    }

    static void reset() {
        CHANGES.clear();
        FirstPersonTransformAnimator.reset();
    }

    static void start(Player player, Transform transform, long now) {
        CHANGES.put(player, new Change(transform, now));
        if (player instanceof AbstractClientPlayer clientPlayer) FirstPersonTransformAnimator.start(clientPlayer, transform, now);
    }

    public static WerewolfForm form(Player player) {
        return WerewolfApi.get(player).map(data -> data.getForm()).orElse(WerewolfForm.HUMAN);
    }

    static @Nullable Frame frame(AbstractClientPlayer player, float partialTick) {
        if (WerewolfSkinRenderContext.isPreview(player) || player.isSpectator() || player.isInvisible()
                || FirstPersonBodyCompat.active(null)) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != player.level() || mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        Change change = CHANGES.get(player);
        if (change == null) return null;
        FormTransitionRoute route = FormTransitionRoute.between(change.transform.from(), change.transform.to());
        if (route == null) return null;
        var data = WerewolfApi.get(player).orElse(null);
        WerewolfForm target = route.to();
        if (data == null || data.getForm() != target) return null;
        WerewolfModelSet modelSet = data.getModelSet();
        var plan = plan(route, modelSet, data.prefersModernPlayerModel(), HWClientConfig.transformAnimationStyle(),
                DynamicAnimationResources::forForm);
        float age = change.age(player, partialTick);
        if (age >= plan.duration()) return null;
        return new Frame(plan, modelSet == WerewolfModelSet.MODERN, age, change.handoff(plan));
    }

    public static float cameraDistance(Camera camera, float distance) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!ClientEffectStyle.current().usesScreenEffects() || player == null || camera.getEntity() != player) return distance;
        Change change = CHANGES.get(player);
        double extra = form(player) == WerewolfForm.BEAST ? 1.28 : 0;
        if (change != null) {
            double phase = change.age(player, camera.getPartialTickTime())
                    / FormTransitionTiming.duration(CAMERA_TICKS, change.transform.to());
            if (phase < 1) {
                double eased = phase * phase * (3 - 2 * phase);
                double old = change.transform.from() == WerewolfForm.BEAST ? 1.28 : 0;
                double next = change.transform.to() == WerewolfForm.BEAST ? 1.28 : 0;
                extra = Mth.lerp(eased, old, next) + Math.sin(Math.PI * phase) * 0.86;
            }
        }
        // The vanilla input already includes the player's scale and is clipped after this hook.
        return distance * (1.0F + (float) extra / 4.0F);
    }

    private ClientFormPresentation() {}
}

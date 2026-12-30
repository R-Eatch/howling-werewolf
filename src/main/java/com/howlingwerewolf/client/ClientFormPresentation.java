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
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiFunction;

/** Render-only transition curves for player bodies and third-person framing. */
public final class ClientFormPresentation {
    private static final Map<Player, Change> CHANGES = new WeakHashMap<>();
    private static @Nullable Player actor;
    private static @Nullable CameraType previousView;
    private static final int CAMERA_TICKS = 18;
    private static final float MOTION_RECOVERY_TICKS = 18.0F;

    public enum ClipMode { NONE, FULL, REVERSE, MOTION, CINEMATIC }

    private static final class Change {
        private final Transform transform;
        private final long start;
        private final TransformAnimationStyle style;
        private final float duration;
        private float lastYaw, yaw;
        private @Nullable TransitionPlan lastPlan;
        private FormTransitionTiming.Handoff handoff;

        Change(Transform transform, long start, TransformAnimationStyle style, TransitionPlan plan) {
            this.style = style;
            this.duration = plan.duration();
            handoff(plan);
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
        CinematicTransform cinematic() {
            return mode == ClipMode.CINEMATIC ? CinematicTransform.forRoute(route) : null;
        }

        public float handoffTick() {
            if (mode == ClipMode.CINEMATIC) return cinematic().handoff;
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
        if (style == TransformAnimationStyle.CINEMATIC) {
            return new TransitionPlan(route, overlay, CinematicTransform.forRoute(route).duration,
                    null, ClipMode.CINEMATIC, 0, 0);
        }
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
        float outgoing(Part part) {
            var movie = plan.cinematic();
            return movie == null ? handoff.outgoing(part, age) : movie.outgoing(part, age);
        }

        boolean morphing() {
            return plan.cinematic() != null && !sharedBody() && drawsCustom(true) && drawsCustom(false);
        }

        boolean blendingSkeletons() {
            if (plan.cinematic() == null || sharedBody()) return false;
            float weight = outgoing(Part.BODY);
            return weight > 0 && weight < 1;
        }

        boolean drawsCustom(boolean outgoing) {
            if (!outgoing && authoredBody()) return clipStarted();
            // A fully human skeleton can already carry the other model's coat.
            var movie = plan.cinematic();
            if (movie != null && movie.changesCoat() && !vanilla(outgoing ? from() : to())
                    && movie.coat(Part.RIGHT_ARM, age) > 0) return true;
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
        releaseCamera(Minecraft.getInstance());
        CHANGES.clear();
    }

    static @Nullable CinematicTransform start(Player player, Transform transform, long now) {
        Minecraft mc = Minecraft.getInstance();
        if (player == actor) releaseCamera(mc);
        boolean local = player == mc.player;
        var route = FormTransitionRoute.between(transform.from(), transform.to());
        if (route == null || !(player instanceof AbstractClientPlayer clientPlayer)) return null;
        var style = HWClientConfig.transformAnimationStyle();
        var data = WerewolfApi.get(player).orElse(null);
        var model = WerewolfSkinRenderContext.getModelSet(clientPlayer);
        var plan = plan(route, model, data != null && data.prefersModernPlayerModel(), style, DynamicAnimationResources::forForm);
        Change change = new Change(transform, now, style, plan);
        change.lastYaw = change.yaw = player.yBodyRot;
        CHANGES.put(player, change);
        if (local && HWClientConfig.cinematicTransformations() && eligible(player) && mc.getCameraEntity() == player) {
            actor = player;
            previousView = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        return plan.cinematic();
    }

    private static boolean eligible(Player player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && !player.isInvisible() && !player.isSleeping();
    }

    static CameraType restoredView(CameraType current, @Nullable CameraType saved) {
        // A manual perspective change always wins, including an early exit from a cutscene.
        return saved != null && current == CameraType.THIRD_PERSON_FRONT ? saved : current;
    }

    private static void releaseCamera(Minecraft mc) {
        if (previousView != null) {
            CameraType current = mc.options.getCameraType();
            CameraType restored = restoredView(current, previousView);
            if (restored != current) mc.options.setCameraType(restored);
        }
        previousView = null;
        actor = null;
    }

    static void tick(Minecraft mc) {
        if (actor == null) return;
        Change change = CHANGES.get(actor);
        if (actor != mc.player || actor != mc.getCameraEntity() || actor.level() != mc.level
                || !eligible(actor) || !HWClientConfig.cinematicTransformations()
                || mc.options.getCameraType() != CameraType.THIRD_PERSON_FRONT
                || change == null || change.age(actor, 0) >= change.duration
                || change.age(actor, 0) > 2 && form(actor) != change.transform.to()) {
            CHANGES.remove(actor);
            releaseCamera(mc);
        } else {
            change.lastYaw = change.yaw;
            float turn = Mth.wrapDegrees(actor.yBodyRot - change.yaw);
            change.yaw += Mth.clamp(turn * .32F, -12, 12);
        }
    }

    static boolean playing(Entity player, long start) {
        if (!(player instanceof Player p) || !eligible(p)) return false;
        Change change = CHANGES.get(p);
        return change != null && change.style == TransformAnimationStyle.CINEMATIC && change.start == start;
    }

    public record CameraShot(float yaw, float pitch, Vec3 pivot, float distance, float roll, float lens) {}

    public static @Nullable CameraShot cameraShot(Entity entity, float partialTick) {
        if (actor == null || actor != entity || Minecraft.getInstance().options.getCameraType() != CameraType.THIRD_PERSON_FRONT)
            return null;
        Change change = CHANGES.get(actor);
        if (change == null || change.style != TransformAnimationStyle.CINEMATIC) return null;
        float age = change.age(actor, partialTick);
        if (age >= change.duration) return null;
        var shot = change.lastPlan.cinematic().shot(age, ClientEffectStyle.current().usesScreenEffects());
        float body = Mth.lerp(partialTick, change.lastYaw, change.yaw);
        Vec3 axis = Vec3.directionFromRotation(0, body);
        Vec3 pivot = axis.scale(shot.forward()).add(shot.lateral() * axis.z, shot.focus(), -shot.lateral() * axis.x);
        return new CameraShot(body + 180 + shot.yawOffset(), shot.pitch(), pivot, shot.distance(), shot.roll(), shot.lens());
    }

    public static WerewolfForm form(Player player) {
        return WerewolfApi.get(player).map(data -> data.getForm()).orElse(WerewolfForm.HUMAN);
    }

    /** First and third person read the same change, including its start tick and captured style. */
    static @Nullable FirstPersonTransformAnimator.Frame handFrame(AbstractClientPlayer player, float partialTick) {
        // A manual exit from the automatic camera cancels the entire animation on the next tick.
        if (player == actor || Minecraft.getInstance().player != player || !eligible(player)) return null;
        var change = CHANGES.get(player);
        if (change == null || change.style == TransformAnimationStyle.CLASSIC || form(player) != change.transform.to())
            return null;
        float age = change.age(player, partialTick);
        var movie = change.lastPlan.cinematic();
        if (movie == null) return FirstPersonTransformAnimator.dynamic(change.transform.from(), change.transform.to(), age);
        if (age >= movie.duration) return null;
        return movie.handFrame(age, player.getMainArm() == HumanoidArm.RIGHT);
    }

    static @Nullable Frame frame(AbstractClientPlayer player, float partialTick) {
        if (WerewolfSkinRenderContext.isPreview(player)) return WerewolfSkinRenderContext.previewFrame(player);
        if (player.isSpectator() || player.isInvisible()
                || FirstPersonBodyCompat.active(null)) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != player.level() || mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        Change change = CHANGES.get(player);
        if (change == null || !eligible(player)) return null;
        FormTransitionRoute route = FormTransitionRoute.between(change.transform.from(), change.transform.to());
        if (route == null) return null;
        var data = WerewolfApi.get(player).orElse(null);
        WerewolfForm target = route.to();
        if (data == null || data.getForm() != target) return null;
        WerewolfModelSet modelSet = data.getModelSet();
        boolean overlay = modelSet == WerewolfModelSet.MODERN && data.prefersModernPlayerModel();
        float age = change.age(player, partialTick);
        if (age >= change.duration) {
            CHANGES.remove(player);
            return null;
        }
        var plan = plan(route, modelSet, overlay, change.style, DynamicAnimationResources::forForm);
        if (age >= plan.duration()) return null;
        return new Frame(plan, modelSet == WerewolfModelSet.MODERN, age, change.handoff(plan));
    }

    static void cameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!ClientEffectStyle.current().usesScreenEffects() || player == null || event.getCamera().entity() != player) return;
        Change change = CHANGES.get(player);
        double extra = form(player) == WerewolfForm.BEAST ? 1.28 : 0;
        if (change != null) {
            double phase = change.age(player, event.getCamera().getCameraEntityPartialTicks(mc.getDeltaTracker()))
                    / FormTransitionTiming.duration(CAMERA_TICKS, change.transform.to());
            if (phase < 1) {
                double eased = phase * phase * (3 - 2 * phase);
                double old = change.transform.from() == WerewolfForm.BEAST ? 1.28 : 0;
                double next = change.transform.to() == WerewolfForm.BEAST ? 1.28 : 0;
                extra = Mth.lerp(eased, old, next) + Math.sin(Math.PI * phase) * 0.86;
            }
        }
        event.setDistance((float) (event.getDistance() + extra));
    }

    private ClientFormPresentation() {}
}

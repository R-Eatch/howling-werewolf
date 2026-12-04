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
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Render-only transition curves for player bodies and third-person framing. */
public final class ClientFormPresentation {
    private static final Map<Player, Change> CHANGES = new WeakHashMap<>();
    private static final int CAMERA_TICKS = 18;

    private record Change(Transform transform, long start) {
        float age(Player player, float partialTick) {
            return Math.max(0, player.level().getGameTime() - start + partialTick);
        }
    }

    record Frame(FormTransitionRoute route, boolean modern, boolean playerOverlay, float age, float duration,
                 @Nullable DynamicAnimationClip clip, FormTransitionTiming.Handoff handoff) {
        WerewolfForm from() { return route.from(); }
        WerewolfForm to() { return route.to(); }
        boolean overlay(WerewolfForm form) { return playerOverlay && form == WerewolfForm.WEREWOLF; }
        boolean vanilla(WerewolfForm form) { return form == WerewolfForm.HUMAN || overlay(form); }
        boolean sharedBody() { return vanilla(from()) && vanilla(to()); }
        boolean authoredBody() { return clip != null && !vanilla(to()); }
        boolean clipStarted() { return age >= route.clipStart(duration); }
        float clipTime() {
            float start = route.clipStart(duration);
            return clip == null ? 0 : clip.lengthSeconds() * Mth.clamp((age - start) / (duration - start), 0, 1);
        }
        float prepare() { return route.prepare(age, duration); }
        float recover() { return route.recover(age, duration); }
        float outgoing(Part part) { return handoff.outgoing(part, age); }

        boolean drawsCustom(boolean outgoing) {
            if (!outgoing && authoredBody()) return clipStarted();
            for (Part part : Part.values()) {
                if (outgoing ? outgoing(part) > 0 : outgoing(part) < 1) return true;
            }
            return false;
        }

        boolean targetEquipment() {
            return outgoing(Part.BODY) <= 0.5F
                    && outgoing(Part.RIGHT_ARM) <= 0.5F && outgoing(Part.LEFT_ARM) <= 0.5F;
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
        boolean modern = data.getModelSet() == WerewolfModelSet.MODERN;
        boolean overlay = modern && data.prefersModernPlayerModel();
        var targetClip = modern && HWClientConfig.transformAnimationStyle() == TransformAnimationStyle.DYNAMIC
                ? DynamicAnimationResources.forForm(target, overlay) : null;
        float base = targetClip == null ? FormTransitionTiming.ELASTIC_TICKS : targetClip.lengthSeconds() * 20;
        float duration = FormTransitionTiming.duration(base, target);
        float age = change.age(player, partialTick);
        if (age >= duration) return null;
        var clip = route.usesAuthoredClip() ? targetClip : null;
        var handoff = new FormTransitionTiming.Handoff(duration, route, clip, overlay && target == WerewolfForm.WEREWOLF);
        return new Frame(route, modern, overlay, age, duration, clip, handoff);
    }

    static void cameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!ClientEffectStyle.current().usesScreenEffects() || player == null || event.getCamera().getEntity() != player) return;
        Change change = CHANGES.get(player);
        double extra = form(player) == WerewolfForm.BEAST ? 1.28 : 0;
        if (change != null) {
            double phase = change.age(player, event.getCamera().getPartialTickTime())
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

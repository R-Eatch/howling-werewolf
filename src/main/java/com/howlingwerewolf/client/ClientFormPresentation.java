/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.client.animation.DynamicAnimationClip;
import com.howlingwerewolf.client.animation.DynamicAnimationPlayer;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import com.mojang.blaze3d.vertex.PoseStack;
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

    record Frame(WerewolfForm from, WerewolfForm to, boolean playerOverlay, float age, float duration,
                 @Nullable DynamicAnimationClip clip, FormTransitionTiming.Handoff handoff) {
        boolean overlay(WerewolfForm form) { return playerOverlay && form == WerewolfForm.WEREWOLF; }
        boolean vanilla(WerewolfForm form) { return form == WerewolfForm.HUMAN || overlay(form); }
        boolean sharedBody() { return vanilla(from) && vanilla(to); }
        boolean authoredBody() { return clip != null && !vanilla(to); }
        float progress() { return age / duration; }
        float outgoing(Part part) { return handoff.outgoing(part, age); }

        boolean targetEquipment() {
            return outgoing(Part.BODY) <= 0.5F
                    && outgoing(Part.RIGHT_ARM) <= 0.5F && outgoing(Part.LEFT_ARM) <= 0.5F;
        }
    }

    static void reset() {
        CHANGES.clear();
        DynamicAnimationPlayer.reset();
        FirstPersonTransformAnimator.reset();
    }

    static void start(Player player, Transform transform, long now) {
        CHANGES.put(player, new Change(transform, now));
        if (player instanceof AbstractClientPlayer clientPlayer) {
            DynamicAnimationPlayer.start(clientPlayer, transform.to(), now);
            FirstPersonTransformAnimator.start(clientPlayer, transform, now);
        }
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
        if (change == null || change.transform.from() == change.transform.to()) return null;
        var data = WerewolfApi.get(player).orElse(null);
        WerewolfForm target = change.transform.to();
        if (data == null || data.getForm() != target) return null;
        var clip = DynamicAnimationPlayer.clip(player);
        float base = clip == null ? FormTransitionTiming.ELASTIC_TICKS : clip.lengthSeconds() * 20;
        float duration = FormTransitionTiming.duration(base, target);
        float age = change.age(player, partialTick);
        if (age >= duration) return null;
        boolean overlay = data.getModelSet() == WerewolfModelSet.MODERN && data.prefersModernPlayerModel();
        var handoff = new FormTransitionTiming.Handoff(duration, target,
                overlay && target == WerewolfForm.WEREWOLF ? null : clip);
        return new Frame(change.transform.from(), target, overlay, age, duration, clip, handoff);
    }

    static void scaleTarget(Frame frame, PoseStack pose) {
        double phase = frame.progress();
        double settle = Math.pow(1 - phase, 2);
        float spring = (float) (Math.sin(phase * Math.PI * 3.20) * settle);
        switch (frame.to()) {
            case WEREWOLF, BEAST -> {
                double initial = frame.to() == WerewolfForm.BEAST ? 0.29 : 0.17;
                double rise = Math.min(1, phase / 0.28);
                double overshoot = phase >= 0.16 ? Math.sin((phase - 0.16) * Math.PI / 0.42) * settle * 0.21 : 0;
                float scale = (float) (1 - initial * Math.pow(1 - rise, 3) + overshoot);
                pose.scale(scale, scale, scale);
            }
            case QUADRUPED -> pose.scale(1 + 0.045F * spring,
                    (float) (1 + 0.23 * Math.pow(1 - phase, 7)) - 0.17F * spring,
                    1 + 0.23F * spring);
            case HUMAN -> {
                float scale = (float) (1 + (frame.from() == WerewolfForm.BEAST ? 0.21 : 0.12) * settle);
                pose.scale(scale, scale, scale);
            }
        }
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

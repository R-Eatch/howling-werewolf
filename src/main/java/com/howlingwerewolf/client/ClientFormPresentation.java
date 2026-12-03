/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.client.animation.DynamicAnimationPlayer;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Render-only transition curves for player bodies and third-person framing. */
public final class ClientFormPresentation {
    private static final Map<Player, Change> CHANGES = new WeakHashMap<>();
    private static final int MORPH_TICKS = 16;
    private static final int CAMERA_TICKS = 18;
    public static final ContextKey<BodyScale> BODY_SCALE = new ContextKey<>(
            Identifier.fromNamespaceAndPath("howlingwerewolf", "form_body_scale"));

    public record BodyScale(float x, float y, float z) {
        private BodyScale(float uniform) { this(uniform, uniform, uniform); }
    }

    private record Change(Transform transform, long start) {
        double age(Player player, float partialTick) {
            return Math.max(0, player.level().getGameTime() - start + partialTick);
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

    public static BodyScale bodyScale(Entity entity, float partialTick) {
        if (!(entity instanceof AbstractClientPlayer player) || WerewolfSkinRenderContext.isPreview(player)
                || DynamicAnimationPlayer.sample(player, partialTick) != null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != player.level() || mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson()) {
            return null;
        }
        Change change = CHANGES.get(player);
        if (change == null || form(player) != change.transform.to()) return null;
        double age = change.age(player, partialTick);
        if (age >= MORPH_TICKS) return null;
        double phase = age / MORPH_TICKS;
        double settle = Math.pow(1 - phase, 2);
        float spring = (float) (Math.sin(phase * Math.PI * 3.20) * settle);
        return switch (change.transform.to()) {
            case WEREWOLF, BEAST -> {
                double initial = change.transform.to() == WerewolfForm.BEAST ? 0.29 : 0.17;
                double rise = Math.min(1, phase / 0.28);
                double overshoot = phase >= 0.16 ? Math.sin((phase - 0.16) * Math.PI / 0.42) * settle * 0.21 : 0;
                float scale = (float) (1 - initial * Math.pow(1 - rise, 3) + overshoot);
                yield new BodyScale(scale);
            }
            case QUADRUPED -> new BodyScale(1 + 0.045F * spring,
                    (float) (1 + 0.23 * Math.pow(1 - phase, 7)) - 0.17F * spring,
                    1 + 0.23F * spring);
            case HUMAN -> {
                float scale = (float) (1 + (change.transform.from() == WerewolfForm.BEAST ? 0.21 : 0.12) * settle);
                yield new BodyScale(scale);
            }
        };
    }

    static void cameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!ClientEffectStyle.current().usesScreenEffects() || player == null || event.getCamera().entity() != player) return;
        Change change = CHANGES.get(player);
        double extra = form(player) == WerewolfForm.BEAST ? 1.28 : 0;
        if (change != null) {
            double phase = change.age(player, event.getCamera().getCameraEntityPartialTicks(mc.getDeltaTracker())) / CAMERA_TICKS;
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

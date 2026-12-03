/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.client.animation.DynamicAnimationPlayer;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** Render-only transition curves for player bodies and third-person framing. */
public final class ClientFormPresentation {
    private static final Map<Player, Change> CHANGES = new WeakHashMap<>();
    private static final int MORPH_TICKS = 16;
    private static final int CAMERA_TICKS = 18;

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

    public static boolean scaleBody(Entity entity, float partialTick, PoseStack pose) {
        if (!(entity instanceof AbstractClientPlayer player) || WerewolfSkinRenderContext.isPreview(player)
                || DynamicAnimationPlayer.isPlayingDynamic(player, partialTick)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != player.level() || mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        Change change = CHANGES.get(player);
        if (change == null || form(player) != change.transform.to()) return false;
        double age = change.age(player, partialTick);
        if (age >= MORPH_TICKS) return false;
        double phase = age / MORPH_TICKS;
        double settle = Math.pow(1 - phase, 2);
        float spring = (float) (Math.sin(phase * Math.PI * 3.20) * settle);
        pose.pushPose();
        switch (change.transform.to()) {
            case WEREWOLF, BEAST -> {
                double initial = change.transform.to() == WerewolfForm.BEAST ? 0.29 : 0.17;
                double rise = Math.min(1, phase / 0.28);
                double overshoot = phase >= 0.16 ? Math.sin((phase - 0.16) * Math.PI / 0.42) * settle * 0.21 : 0;
                float scale = (float) (1 - initial * Math.pow(1 - rise, 3) + overshoot);
                pose.scale(scale, scale, scale);
            }
            case QUADRUPED -> pose.scale(1 + 0.045F * spring,
                    (float) (1 + 0.23 * Math.pow(1 - phase, 7)) - 0.17F * spring,
                    1 + 0.23F * spring);
            case HUMAN -> {
                float scale = (float) (1 + (change.transform.from() == WerewolfForm.BEAST ? 0.21 : 0.12) * settle);
                pose.scale(scale, scale, scale);
            }
        }
        return true;
    }

    public static float cameraDistance(Camera camera, float distance) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!ClientEffectStyle.current().usesScreenEffects() || player == null || camera.getEntity() != player) return distance;
        Change change = CHANGES.get(player);
        double extra = form(player) == WerewolfForm.BEAST ? 1.28 : 0;
        if (change != null) {
            double phase = change.age(player, camera.getPartialTickTime()) / CAMERA_TICKS;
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

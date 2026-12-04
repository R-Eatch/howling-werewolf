/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.client.WerewolfSkinRenderContext;
import com.howlingwerewolf.client.animation.DynamicAnimationResources.Clip;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

public final class DynamicAnimationPlayer {
    private record Playback(WerewolfForm target, long startTick) {
        float seconds(AbstractClientPlayer player, float partialTick) {
            return FormTransitionTiming.authoredSeconds(
                    Math.max(0, player.level().getGameTime() - startTick + partialTick), target);
        }
    }

    private static final Map<AbstractClientPlayer, Playback> ACTIVE = new WeakHashMap<>();

    public static void start(AbstractClientPlayer player, WerewolfForm target, long now) {
        ACTIVE.put(player, new Playback(target, now));
    }

    public static void reset() { ACTIVE.clear(); }

    public static @Nullable DynamicAnimationClip clip(AbstractClientPlayer player) {
        Clip kind = select(player, ACTIVE.get(player));
        return kind == null ? null : DynamicAnimationResources.get(kind);
    }

    public static boolean isPlayingDynamic(AbstractClientPlayer player) {
        return isPlayingDynamic(player, 0);
    }

    public static boolean isPlayingDynamic(AbstractClientPlayer player, float partialTick) {
        Playback playback = ACTIVE.get(player);
        Clip kind = select(player, playback);
        if (kind == null) return false;
        DynamicAnimationClip clip = DynamicAnimationResources.get(kind);
        return clip != null && playback.seconds(player, partialTick) < clip.lengthSeconds();
    }

    public static void apply(AbstractClientPlayer player, WerewolfForm form, boolean overlay,
                             Map<String, ModelPart> bones, float partialTick) {
        Playback playback = ACTIVE.get(player);
        Clip kind = select(player, playback);
        if (kind == null || playback.target != form || (kind == Clip.PLAYER_OVERLAY) != overlay) return;
        DynamicAnimationClip clip = DynamicAnimationResources.get(kind);
        float seconds = playback.seconds(player, partialTick);
        if (clip != null && seconds < clip.lengthSeconds()) clip.apply(bones, seconds);
    }

    private static @Nullable Clip select(AbstractClientPlayer player, @Nullable Playback playback) {
        if (playback == null || HWClientConfig.transformAnimationStyle() != TransformAnimationStyle.DYNAMIC
                || WerewolfSkinRenderContext.isPreview(player)) return null;
        var data = WerewolfApi.get(player).orElse(null);
        if (data == null || data.getForm() != playback.target || data.getModelSet() != WerewolfModelSet.MODERN) return null;
        return switch (playback.target) {
            case WEREWOLF -> data.prefersModernPlayerModel() ? Clip.PLAYER_OVERLAY : Clip.WEREWOLF;
            case QUADRUPED -> Clip.QUADRUPED;
            case BEAST -> Clip.BEAST;
            case HUMAN -> null;
        };
    }

    private DynamicAnimationPlayer() {}
}

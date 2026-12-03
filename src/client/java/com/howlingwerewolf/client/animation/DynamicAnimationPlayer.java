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
            return Math.max(0, player.level().getGameTime() - startTick + partialTick) / 20.0F;
        }
    }

    private static final Map<AbstractClientPlayer, Playback> ACTIVE = new WeakHashMap<>();

    public static void start(AbstractClientPlayer player, WerewolfForm target, long now) {
        ACTIVE.put(player, new Playback(target, now));
    }

    public static void reset() { ACTIVE.clear(); }

    /** The chosen clip and timestamp travel with the entity render state. */
    public record Frame(WerewolfForm form, boolean overlay, DynamicAnimationClip clip, float seconds) {
        public boolean matches(WerewolfForm form, boolean overlay) {
            return this.form == form && this.overlay == overlay;
        }

        public void apply(Map<String, ModelPart> bones) {
            clip.apply(bones, seconds);
        }
    }

    public static @Nullable Frame sample(AbstractClientPlayer player, float partialTick) {
        Playback playback = ACTIVE.get(player);
        Clip kind = select(player, playback);
        if (playback == null || kind == null) return null;
        DynamicAnimationClip clip = DynamicAnimationResources.get(kind);
        float seconds = playback.seconds(player, partialTick);
        return clip != null && seconds < clip.lengthSeconds()
                ? new Frame(playback.target(), kind == Clip.PLAYER_OVERLAY, clip, seconds) : null;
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

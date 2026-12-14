/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/** One positional take per actual transition. A rapid reversal fades out the old take. */
final class FormChangeAudio extends AbstractTickableSoundInstance {
    private static final Map<Player, WeakReference<FormChangeAudio>> PLAYING = new WeakHashMap<>();
    private final Player actor;
    private boolean fading;

    static void play(Player player, Transform change) {
        if (!HWClientConfig.formChangeAudio() || player.isSilent() || change.from() == change.to()) return;
        var camera = Minecraft.getInstance().getCameraEntity();
        if (camera != null && player.distanceToSqr(camera) > 24 * 24) return;
        var sound = switch (change.to()) {
            case HUMAN -> ModSounds.SHIFT_HUMAN;
            case BEAST -> ModSounds.SHIFT_BEAST;
            case QUADRUPED -> ModSounds.SHIFT_STRIDE;
            case WEREWOLF -> switch (change.from()) {
                case BEAST -> ModSounds.SHIFT_UNBEAST;
                case QUADRUPED -> ModSounds.SHIFT_RISE;
                default -> ModSounds.SHIFT_WOLF;
            };
        };
        var manager = Minecraft.getInstance().getSoundManager();
        var event = HWClientConfig.wildcallSounds() ? sound.wildcall() : sound.classic();
        var take = new FormChangeAudio(player, event.get(), change);
        var previous = PLAYING.put(player, new WeakReference<>(take));
        var old = previous == null ? null : previous.get();
        if (old != null) old.fading = true;
        manager.play(take);
    }

    private FormChangeAudio(Player player, SoundEvent event, Transform change) {
        super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        actor = player;
        relative = player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        volume = relative ? .72F : .82F;
        pitch = switch (change.from()) {
            case BEAST -> .95F;
            case QUADRUPED -> 1.03F;
            default -> 1F;
        };
        follow();
    }

    private void follow() {
        if (relative) return;
        x = actor.getX();
        y = actor.getY() + actor.getBbHeight() * .54;
        z = actor.getZ();
    }

    @Override
    public void tick() {
        if (fading) volume -= .26F;
        if (actor.isRemoved() || actor.level() != Minecraft.getInstance().level || !HWClientConfig.formChangeAudio()
                || volume <= 0) {
            stop();
            return;
        }
        follow();
    }
}

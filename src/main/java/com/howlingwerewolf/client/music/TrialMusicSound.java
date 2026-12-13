/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import com.howlingwerewolf.content.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;

import java.util.concurrent.CompletableFuture;

final class TrialMusicSound extends AbstractTickableSoundInstance {
    private final TrialMusicFade fade = new TrialMusicFade();
    private volatile boolean streamFailed;

    TrialMusicSound(TrialMusicTrack track) {
        super(ModSounds.trialMusic(track), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        attenuation = Attenuation.NONE;
        relative = true;
        looping = track.looping();
        volume = fade.volume();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean loop) {
        // A decoder error can leave a channel allocated even though playback never started.
        return super.getStream(buffers, sound, loop).whenComplete((stream, failure) -> {
            if (failure != null) streamFailed = true;
        });
    }

    boolean streamFailed() { return streamFailed; }
    void fadeIn() { fade.fadeIn(); }
    void fadeOut(int ticks) { fade.fadeOut(ticks); }

    void stopImmediately(SoundManager manager) {
        stop();
        manager.stop(this);
    }

    @Override
    public void tick() {
        if (isStopped()) return;
        volume = fade.tick();
        if (fade.isSilent()) stop();
    }
}

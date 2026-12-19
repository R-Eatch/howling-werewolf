/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.moonfall.MoonfallClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.howlingwerewolf.moonfall.client.MoonfallScene.smooth;

/** Stereo instruments and pack calls plus a moving mono source for each passing horizon. */
final class MoonfallAudio {
    private Voice score;
    private Crossing crossing;
    private boolean heardRise;
    private long horizon = Long.MIN_VALUE;

    void update(MoonfallClock clock, long age, double distance, Vec3 origin) {
        long current = clock.horizon(age);
        boolean crossed = horizon != Long.MIN_VALUE && current == horizon + 1;
        horizon = Math.max(horizon, current);
        if (!HWClientConfig.moonfallAudio() || distance >= 72) {
            silence();
            return;
        }
        var manager = Minecraft.getInstance().getSoundManager();
        double t = clock.seconds(age);
        if (t < 30) {
            if (score == null && t < 29.1) {
                score = new Voice(false, t);
                score.volumeAt(distance);
                manager.play(score);
            }
            if (t >= 28.94 && crossing != null) crossing.fade = true;
            if (crossed && t < 28.4 && distance < 36) {
                if (crossing != null) crossing.fade = true;
                float speed = (clock.dayAt(age) - clock.dayAt(age - 1)) / 640F;
                crossing = new Crossing(origin, (current & 1) == 0, speed);
                manager.play(crossing);
            }
        } else if (!heardRise) {
            silence();
            if (t < 30.75) {
                score = new Voice(true, 0);
                score.volumeAt(distance);
                manager.play(score);
            }
            heardRise = true;
        }
        if (score != null) score.volumeAt(distance);
    }

    void silence() {
        var manager = Minecraft.getInstance().getSoundManager();
        if (score != null) manager.stop(score);
        if (crossing != null) manager.stop(crossing);
        score = null;
        crossing = null;
    }

    private static final class Crossing extends AbstractTickableSoundInstance {
        private final Vec3 center;
        private final double side;
        private int ticks;
        private boolean fade;

        Crossing(Vec3 origin, boolean dawn, float speed) {
            super((dawn ? ModSounds.MOONFALL_DAWN : ModSounds.MOONFALL_DUSK).get(),
                    SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            center = origin;
            side = dawn ? 1 : -1;
            volume = dawn ? .67F : .96F;
            pitch = .88F + .35F * speed;
            move(0);
        }

        private void move(double u) {
            x = center.x + side * 7 * Math.cos(u * Math.PI);
            y = center.y + 2 + 4 * Math.sin(u * Math.PI);
            z = center.z + 3 * side * Math.sin(u * Math.PI);
        }

        @Override public void tick() {
            if (fade) volume -= .25F;
            if (volume <= 0 || !HWClientConfig.moonfallAudio()) stop();
            else move(Math.min(1, ++ticks * pitch / 38.));
        }
    }

    private static final class Voice extends AbstractTickableSoundInstance {
        private final double offset;

        Voice(boolean rise, double offset) {
            super(rise ? ModSounds.MOONRISE.get() : ModSounds.MOONFALL.get(),
                    SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.offset = offset;
            attenuation = Attenuation.NONE;
            relative = true;
        }

        void volumeAt(double distance) {
            volume = (float) (.77 * (1 - smooth(12, 72, distance)));
        }

        @Override public void tick() {
            if (Minecraft.getInstance().player == null) stop();
        }

        // Seek on a worker when the listener enters a running ritual.
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean loop) {
            var stream = super.getStream(buffers, sound, loop);
            if (offset < .1) return stream;
            return stream.thenApplyAsync(audio -> {
                try {
                    var format = audio.getFormat();
                    int remaining = (int) (offset * format.getFrameRate()) * format.getFrameSize();
                    while (remaining > 0) {
                        int read = audio.read(Math.min(65536, remaining)).remaining();
                        if (read == 0) break;
                        remaining -= read;
                    }
                    return audio;
                } catch (IOException e) {
                    try { audio.close(); } catch (IOException suppressed) { e.addSuppressed(suppressed); }
                    throw new CompletionException(e);
                }
            });
        }
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.network.MoonfallPacket;
import com.howlingwerewolf.trial.MoonfallClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** One event per world. Only the clock travels everywhere. Light and sound recede from the altar. */
public final class ClientMoonfall {
    private static ClientLevel world;
    private static MoonfallClock clock;
    private static Vec3 origin;
    private static Voice voice;
    private static boolean heardRise;
    private static long lastSync;
    private static long beforeFrame;
    private static boolean interpolating;

    public static void accept(MoonfallPacket packet) {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Level.OVERWORLD) return;
        if (packet.ended()) {
            if (packet.clock().equals(clock)) clear();
            return;
        }
        if (world != level || !packet.clock().equals(clock)) {
            clear();
            world = level;
            origin = Vec3.atBottomCenterOf(packet.center());
            clock = packet.clock();
        }
        lastSync = level.getGameTime();
    }

    private static void clear() {
        endFrame();
        silence();
        MoonfallRenderer.release();
        world = null;
        clock = null;
        origin = null;
        heardRise = false;
    }

    private static void silence() {
        if (voice != null) Minecraft.getInstance().getSoundManager().stop(voice);
        voice = null;
    }

    static void tick(Minecraft mc) {
        if (clock == null) return;
        if (mc.level != world || mc.player == null || world.getGameTime() - lastSync > 40) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        long age = world.getGameTime() - clock.startedAt();
        if (age < 0) return;
        if (age >= clock.duration() + MoonfallClock.ECHO) {
            clear();
            return;
        }
        if (age <= clock.duration()) {
            // ClientLevel.setDayTime would also overwrite the synchronized daylight gamerule.
            world.getLevelData().setDayTime(clock.dayAt(age));
        }
        double seconds = clock.seconds(age);
        double distance = mc.player.position().distanceTo(origin);
        if (!HWClientConfig.moonfallAudio() || distance > 72) {
            silence();
        } else if (seconds < 30) {
            if (voice == null && seconds < 29.4) play(false, seconds, distance);
        } else if (!heardRise) {
            silence();
            if (seconds < 30.75) play(true, 0, distance);
            heardRise = true;
        }
        if (distance < 64 && (!ClientEffectStyle.current().usesWorldGeometry() || !MoonfallRenderer.ready())) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + seconds * (.15 + seconds * .033);
                double radius = 3 * (1 - smooth(23, 30, seconds)) + 7 * smooth(30, 33, seconds);
                world.addParticle(seconds < 30 ? ParticleTypes.ENCHANT : ParticleTypes.END_ROD,
                        origin.x + radius * Math.cos(a), origin.y + 1.1 + age % 40 * .06,
                        origin.z + radius * Math.sin(a), -.16 * Math.cos(a), .15, -.16 * Math.sin(a));
            }
        }
    }

    static double smooth(double from, double to, double x) {
        double t = Math.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void play(boolean rise, double seconds, double distance) {
        voice = new Voice(rise, seconds, distance);
        Minecraft.getInstance().getSoundManager().play(voice);
    }

    // Vanilla ignores partialTick in getTimeOfDay. At eight days per call a single tick can
    // span ten degrees. Interpolate only while drawing, leaving the simulation on whole ticks.
    static void beginFrame(float partial) {
        if (clock == null || world != Minecraft.getInstance().level) return;
        long age = world.getGameTime() - clock.startedAt();
        if (age < 0 || age >= clock.duration()) return;
        beforeFrame = world.getDayTime();
        long day = clock.dayAt(age);
        world.getLevelData().setDayTime(day + (long) ((clock.dayAt(age + 1) - day) * partial));
        interpolating = true;
    }

    static void endFrame() {
        if (!interpolating) return;
        world.getLevelData().setDayTime(beforeFrame);
        interpolating = false;
    }

    static void render(RenderLevelStageEvent event) {
        if (clock == null) return;
        var stage = event.getStage();
        if (stage != RenderLevelStageEvent.Stage.AFTER_SKY && stage != RenderLevelStageEvent.Stage.AFTER_WEATHER
                && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (world != Minecraft.getInstance().level || !ClientEffectStyle.current().usesWorldGeometry()) return;
        double distance = event.getCamera().getPosition().distanceTo(origin);
        if (distance >= 112) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age = world.getGameTime() - clock.startedAt() + partial;
        if (age < 0) return;
        double t = clock.seconds(age);
        double fade = (1 - smooth(64, 112, distance)) * smooth(0, .55, t) * (1 - smooth(34, 37, t));
        long passed = Math.clamp(world.getDayTime() - clock.startDay(), 0, clock.remaining());
        if (fade > 0) MoonfallRenderer.draw(event, origin, t, fade, world.getTimeOfDay(partial), passed / 24000.0);
    }

    static void fov(ViewportEvent.ComputeFov event) {
        if (clock == null || !event.usedConfiguredFov() || !ClientEffectStyle.current().usesScreenEffects()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world || mc.player == null || mc.player.isScoping() || event.getCamera().getEntity() != mc.player) return;
        double distance = mc.player.position().distanceTo(origin);
        double t = clock.seconds(world.getGameTime() - clock.startedAt() + event.getPartialTick());
        double pull = .065 * smooth(3, 23, t) - .13 * smooth(26, 29.7, t)
                + .16 * smooth(29.9, 30.42, t) - .095 * smooth(30.42, 33.7, t);
        event.setFOV(event.getFOV() * (1 + pull * (1 - smooth(9, 36, distance))));
    }

    /** A separate downbeat at moonrise keeps the howl on the real server transition. */
    private static final class Voice extends AbstractTickableSoundInstance {
        private final double offset;

        Voice(boolean rise, double offset, double distance) {
            super(rise ? ModSounds.MOONRISE.get() : ModSounds.MOONFALL.get(),
                    SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.offset = offset;
            attenuation = Attenuation.NONE;
            relative = true;
            volume = gain(distance);
        }

        private float gain(double distance) {
            return (float) (.77 * (1 - smooth(12, 72, distance)));
        }

        @Override public void tick() {
            var mc = Minecraft.getInstance();
            if (voice != this || mc.player == null || mc.level != world) stop();
            else volume = gain(mc.player.position().distanceTo(origin));
        }

        // On entering the valley or reloading a world, seek in the decoder worker, never the render thread.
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

    private ClientMoonfall() {}
}

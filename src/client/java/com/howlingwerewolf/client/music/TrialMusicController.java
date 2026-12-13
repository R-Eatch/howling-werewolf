/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import com.howlingwerewolf.music.TrialMusicTrack;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.client.ClientRitualVisuals;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class TrialMusicController {
    private static final double OWNER_RADIUS = 36.0;
    private static final double LISTENER_RADIUS = AlphaTrialManager.BARRIER_RADIUS + 8.0;
    private static final double LISTENER_HEIGHT = 16.0;
    private static final int RELOAD_DELAY_TICKS = 5;

    private record Selection(RitualAltarBlockEntity altar, TrialMusicTrack track) {}

    private final Map<Selection, TrialMusicSound> playing = new HashMap<>();
    private final Map<TrialMusicTrack, Boolean> availability = new EnumMap<>(TrialMusicTrack.class);
    private final Set<RitualAltarBlockEntity> completedActivations = new HashSet<>();
    private @Nullable ClientLevel level;
    private @Nullable Selection desired;
    private boolean leavingLevel;
    private volatile boolean reloadPending;
    private int reloadDelay;

    void tick(Minecraft minecraft) {
        SoundManager sounds = minecraft.getSoundManager();
        if (level != minecraft.level) {
            clear(sounds);
            level = minecraft.level;
            leavingLevel = false;
        }
        if (reloadPending) {
            reloadPending = false;
            stopSounds(sounds);
            completedActivations.clear();
            availability.clear();
            desired = null;
            reloadDelay = RELOAD_DELAY_TICKS;
        } else if (reloadDelay > 0) {
            reloadDelay--;
        }

        if (leavingLevel || level == null) return;
        LocalPlayer player = minecraft.player;
        if (player == null || player.level() != level) {
            clear(sounds);
            return;
        }

        boolean wasSuppressing = suppressesVanillaMusic();
        boolean muted = minecraft.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0.0F
                || minecraft.options.getSoundSourceVolume(SoundSource.MASTER) <= 0.0F;
        if (muted) {
            stopSounds(sounds);
        } else {
            removeStoppedSounds(sounds);
        }
        completedActivations.removeIf(altar -> altar.isRemoved() || trackFor(altar) != TrialMusicTrack.ALPHA_ACTIVATION);

        Selection next = HWClientConfig.playTrialMusic() ? findSelection(level, player) : null;
        // The sound manager has already discarded missing OGGs. Checking the resolved
        // event also supports packs that map it to a completely different file name.
        if (muted || reloadDelay > 0 || minecraft.getOverlay() instanceof LoadingOverlay) next = null;
        if (next != null && !availability.computeIfAbsent(next.track(), track -> {
            var event = sounds.getSoundEvent(ModSounds.trialMusic(track).getLocation());
            return event != null && event.getWeight() > 0;
        })) next = null;
        if (!Objects.equals(desired, next)) changeSelection(next);

        if (desired != null && !minecraft.isPaused()
                && !playing.containsKey(desired) && !completedActivations.contains(desired.altar())) {
            startSound(sounds, desired);
        }
        if (!wasSuppressing && suppressesVanillaMusic()) minecraft.getMusicManager().stopPlaying();
    }

    boolean suppressesVanillaMusic() {
        return !reloadPending && desired != null && playing.containsKey(desired);
    }

    void onSoundEngineLoad() {
        reloadPending = true;
    }

    void leaveLevel(@Nullable ClientLevel outgoing, SoundManager sounds) {
        clear(sounds);
        level = outgoing;
        // Minecraft can tick while the transition screen still references the old level.
        leavingLevel = true;
    }

    private void clear(SoundManager sounds) {
        stopSounds(sounds);
        completedActivations.clear();
        desired = null;
    }

    private void stopSounds(SoundManager sounds) {
        for (TrialMusicSound sound : playing.values()) sound.stopImmediately(sounds);
        playing.clear();
    }

    private void changeSelection(@Nullable Selection next) {
        TrialMusicSound outgoing = playing.get(desired);
        if (outgoing != null) {
            outgoing.fadeOut(next == null ? TrialMusicFade.FADE_OUT_TICKS : TrialMusicFade.CROSSFADE_TICKS);
        }
        desired = next;
        TrialMusicSound resumed = playing.get(next);
        if (resumed != null) resumed.fadeIn();
    }

    private void startSound(SoundManager sounds, Selection selection) {
        TrialMusicSound sound = new TrialMusicSound(selection.track());
        sounds.play(sound);
        if (sounds.isActive(sound)) {
            playing.put(selection, sound);
        } else {
            availability.put(selection.track(), false);
        }
    }

    private void removeStoppedSounds(SoundManager sounds) {
        var iterator = playing.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Selection selection = entry.getKey();
            TrialMusicSound sound = entry.getValue();
            boolean failed = sound.streamFailed();
            if (!sound.isStopped() && !failed && sounds.isActive(sound)) continue;

            iterator.remove();
            if (sound.isStopped()) continue;
            sound.stopImmediately(sounds);
            if (!failed && !selection.track().looping()) {
                // Keep a finished one-shot silent for the rest of this activation.
                completedActivations.add(selection.altar());
            } else if (failed || selection.equals(desired)) {
                availability.put(selection.track(), false);
            }
        }
    }

    private static @Nullable Selection findSelection(ClientLevel level, LocalPlayer player) {
        Selection nearest = null;
        boolean nearestOwned = false;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (RitualAltarBlockEntity altar : ClientRitualVisuals.activeTrialAltars(level)) {
            Vec3 delta = player.position().subtract(Vec3.atBottomCenterOf(altar.getBlockPos()));
            double distance = delta.lengthSqr();
            boolean owned = player.getUUID().equals(altar.getTrialOwner()) && distance <= OWNER_RADIUS * OWNER_RADIUS;
            if (!owned && (nearestOwned || Math.abs(delta.y) > LISTENER_HEIGHT
                    || delta.horizontalDistanceSqr() > LISTENER_RADIUS * LISTENER_RADIUS)) continue;
            if (owned == nearestOwned && distance >= nearestDistance) continue;

            TrialMusicTrack track = trackFor(altar);
            if (track == null) continue;
            nearest = new Selection(altar, track);
            nearestOwned = owned;
            nearestDistance = distance;
        }
        return nearest;
    }

    private static @Nullable TrialMusicTrack trackFor(RitualAltarBlockEntity altar) {
        return TrialMusicTrack.resolve(altar.isTrialActive(), altar.getTrialKind(), altar.getTrialPhase(), altar.isAlphaRevived());
    }
}

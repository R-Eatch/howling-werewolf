/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

public final class TrialMusicFade {
    public static final int FADE_IN_TICKS = 20;
    public static final int CROSSFADE_TICKS = 30;
    public static final int FADE_OUT_TICKS = 35;

    private float volume = 0.0001F;
    private float startVolume = volume;
    private float targetVolume = 1.0F;
    private int duration = FADE_IN_TICKS;
    private int elapsed;

    public float volume() { return volume; }

    public void fadeIn() {
        retarget(1.0F, FADE_IN_TICKS);
    }

    public void fadeOut(int ticks) {
        retarget(0.0F, ticks);
    }

    private void retarget(float target, int ticks) {
        startVolume = volume;
        targetVolume = target;
        duration = ticks;
        elapsed = 0;
    }

    public float tick() {
        if (elapsed < duration) {
            float progress = ++elapsed / (float) duration;
            volume = startVolume + (targetVolume - startVolume) * progress;
        }
        return volume;
    }

    public boolean isSilent() {
        return elapsed == duration && targetVolume == 0.0F;
    }
}

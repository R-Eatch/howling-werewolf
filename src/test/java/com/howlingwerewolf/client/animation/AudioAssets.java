/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import net.minecraft.client.sounds.JOrbisAudioStream;

import java.io.IOException;
import java.util.Objects;

public final class AudioAssets {
    public static void decode(String name, int ticks, int channels) throws IOException {
        String path = "/assets/howlingwerewolf/sounds/" + name + ".ogg";
        try (var input = Objects.requireNonNull(AudioAssets.class.getResourceAsStream(path), path);
             var audio = new JOrbisAudioStream(input)) {
            int bytes = 0;
            int chunk;
            while ((chunk = audio.read(65536).remaining()) > 0) bytes += chunk;
            var format = audio.getFormat();
            double duration = bytes / (double) format.getFrameSize() / format.getFrameRate();
            if (format.getChannels() != channels || Math.abs(duration * 20 - ticks) >= 1) {
                throw new AssertionError("Playback format or duration for " + name);
            }
        }
    }

    private AudioAssets() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import net.minecraft.client.Minecraft;

public final class TrialMusicEvents {
    private static final TrialMusicController CONTROLLER = new TrialMusicController();

    public static void tick(Minecraft minecraft) { CONTROLLER.tick(minecraft); }
    public static void reload() { CONTROLLER.onSoundEngineLoad(); }
    public static boolean suppressesVanillaMusic() { return CONTROLLER.suppressesVanillaMusic(); }

    private TrialMusicEvents() {}
}

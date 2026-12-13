/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class TrialMusicEvents {
    private static final TrialMusicController CONTROLLER = new TrialMusicController();

    private TrialMusicEvents() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        CONTROLLER.tick(Minecraft.getInstance());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onSelectMusic(SelectMusicEvent event) {
        if (CONTROLLER.suppressesVanillaMusic()) event.overrideMusic(null);
    }

    @SubscribeEvent
    public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
        CONTROLLER.onSoundEngineLoad();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            Minecraft minecraft = Minecraft.getInstance();
            if (level == minecraft.level) CONTROLLER.leaveLevel(level, minecraft.getSoundManager());
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft minecraft = Minecraft.getInstance();
        CONTROLLER.leaveLevel(minecraft.level, minecraft.getSoundManager());
    }
}

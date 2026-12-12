/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.sound.SoundEngineLoadEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class TrialMusicEvents {
    private static final TrialMusicController CONTROLLER = new TrialMusicController();

    private TrialMusicEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) CONTROLLER.tick(Minecraft.getInstance());
    }

    public static boolean suppressesVanillaMusic() {
        return CONTROLLER.suppressesVanillaMusic();
    }

    @Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
            CONTROLLER.onSoundEngineLoad();
        }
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

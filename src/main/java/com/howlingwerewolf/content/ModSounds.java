package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.music.TrialMusicTrack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, HowlingWerewolf.MOD_ID);

    /** A solitary wolf's long howl for Moonblood Surge, carried farther than the default sixteen blocks. */
    public static final RegistryObject<SoundEvent> MOONBLOOD_HOWL = SOUNDS.register("moonblood_howl",
            () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonblood_howl"), 64.0F));
    public static final RegistryObject<SoundEvent> FERAL_HOWL = SOUNDS.register("feral_howl",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "feral_howl")));
    public static final RegistryObject<SoundEvent> MOONFALL = SOUNDS.register("moonfall",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonfall")));
    public static final RegistryObject<SoundEvent> MOONFALL_DAWN = SOUNDS.register("moonfall_dawn",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonfall_dawn")));
    public static final RegistryObject<SoundEvent> MOONFALL_DUSK = SOUNDS.register("moonfall_dusk",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonfall_dusk")));
    public static final RegistryObject<SoundEvent> MOONRISE = SOUNDS.register("moonrise",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonrise")));
    private static final Map<TrialMusicTrack, RegistryObject<SoundEvent>> TRIAL_MUSIC = new EnumMap<>(TrialMusicTrack.class);

    static {
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            TRIAL_MUSIC.put(track, SOUNDS.register(track.soundEventPath(), () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, track.soundEventPath()))));
        }
    }

    public static SoundEvent trialMusic(TrialMusicTrack track) { return TRIAL_MUSIC.get(track).get(); }

    public static void playTradeConfirmation(ServerPlayer player, boolean warden) {
        SoundEvent sound = warden ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.BUNDLE_INSERT;
        float volume = warden ? 0.75F : 0.45F;
        player.playNotifySound(sound, SoundSource.NEUTRAL, volume, 1.0F);
    }

    private ModSounds() {}
}

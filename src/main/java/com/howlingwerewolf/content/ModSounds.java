package com.howlingwerewolf.content;

import com.howlingwerewolf.music.TrialMusicTrack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    private static final SoundEvent HOWL = Registry.register(BuiltInRegistries.SOUND_EVENT, ModRegistry.id("moonblood_howl"),
            SoundEvent.createFixedRangeEvent(ModRegistry.id("moonblood_howl"), 64.0F));

    /** A solitary wolf's long howl for Moonblood Surge, carried farther than the default sixteen blocks. */
    public static final Supplier<SoundEvent> MOONBLOOD_HOWL = () -> HOWL;

    private static final SoundEvent FERAL = register("feral_howl");
    public static final Supplier<SoundEvent> FERAL_HOWL = () -> FERAL;
    private static final SoundEvent MOONFALL_EVENT = register("moonfall");
    public static final Supplier<SoundEvent> MOONFALL = () -> MOONFALL_EVENT;
    private static final SoundEvent MOONFALL_DAWN_EVENT = register("moonfall_dawn");
    public static final Supplier<SoundEvent> MOONFALL_DAWN = () -> MOONFALL_DAWN_EVENT;
    private static final SoundEvent MOONFALL_DUSK_EVENT = register("moonfall_dusk");
    public static final Supplier<SoundEvent> MOONFALL_DUSK = () -> MOONFALL_DUSK_EVENT;
    private static final SoundEvent MOONRISE_EVENT = register("moonrise");
    public static final Supplier<SoundEvent> MOONRISE = () -> MOONRISE_EVENT;
    private static final Map<TrialMusicTrack, SoundEvent> TRIAL_MUSIC = new EnumMap<>(TrialMusicTrack.class);

    static {
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            TRIAL_MUSIC.put(track, register(track.soundEventPath()));
        }
    }

    private static SoundEvent register(String path) {
        var id = ModRegistry.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static SoundEvent trialMusic(TrialMusicTrack track) { return TRIAL_MUSIC.get(track); }

    /** Loads the class, registering the sounds. */
    public static void initialize() {}

    public static void playTradeConfirmation(ServerPlayer player, boolean warden) {
        SoundEvent sound = warden ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.BUNDLE_INSERT;
        float volume = warden ? 0.75F : 0.45F;
        player.playNotifySound(sound, SoundSource.NEUTRAL, volume, 1.0F);
    }

    private ModSounds() {}
}

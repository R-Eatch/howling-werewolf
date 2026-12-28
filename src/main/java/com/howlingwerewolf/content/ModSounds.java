package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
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
    public static final RegistryObject<SoundEvent> HOWL_QUADRUPED = SOUNDS.register("howl_quadruped",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "howl_quadruped")));
    public static final RegistryObject<SoundEvent> HOWL_WEREWOLF = SOUNDS.register("howl_werewolf",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "howl_werewolf")));
    public static final RegistryObject<SoundEvent> HOWL_BEAST = SOUNDS.register("howl_beast",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "howl_beast")));
    public static final RegistryObject<SoundEvent> WOLF_IN = SOUNDS.register("wolf_in",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "wolf_in")));
    public static final RegistryObject<SoundEvent> WOLF_OUT = SOUNDS.register("wolf_out",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "wolf_out")));
    public static final RegistryObject<SoundEvent> QUAD_IN = SOUNDS.register("quad_in",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "quad_in")));
    public static final RegistryObject<SoundEvent> QUAD_OUT = SOUNDS.register("quad_out",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "quad_out")));
    public static final RegistryObject<SoundEvent> BEAST_IN = SOUNDS.register("beast_in",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "beast_in")));
    public static final RegistryObject<SoundEvent> BEAST_OUT = SOUNDS.register("beast_out",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "beast_out")));

    public static SoundEvent howl(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> HOWL_QUADRUPED.get();
            case WEREWOLF -> HOWL_WEREWOLF.get();
            case BEAST -> HOWL_BEAST.get();
            case HUMAN -> throw new IllegalArgumentException("Human form cannot howl");
        };
    }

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

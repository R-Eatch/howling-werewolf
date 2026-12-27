package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.music.TrialMusicTrack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, HowlingWerewolf.MOD_ID);

    /** A solitary wolf's long howl for Moonblood Surge, carried farther than the default sixteen blocks. */
    public static final DeferredHolder<SoundEvent, SoundEvent> MOONBLOOD_HOWL = SOUNDS.register("moonblood_howl",
            () -> SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "moonblood_howl"), 64.0F));
    public static final DeferredHolder<SoundEvent, SoundEvent> FERAL_HOWL = SOUNDS.register("feral_howl",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MOONFALL = SOUNDS.register("moonfall",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MOONFALL_DUSK = SOUNDS.register("moonfall_dusk",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MOONFALL_DAWN = SOUNDS.register("moonfall_dawn",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MOONRISE = SOUNDS.register("moonrise",
            SoundEvent::createVariableRangeEvent);

    public static final DeferredHolder<SoundEvent, SoundEvent> HOWL_QUADRUPED = SOUNDS.register("howl_quadruped",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOWL_WEREWOLF = SOUNDS.register("howl_werewolf",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOWL_BEAST = SOUNDS.register("howl_beast",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> WOLF_IN = SOUNDS.register("wolf_in",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> WOLF_OUT = SOUNDS.register("wolf_out",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAD_IN = SOUNDS.register("quad_in",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAD_OUT = SOUNDS.register("quad_out",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAST_IN = SOUNDS.register("beast_in",
            SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAST_OUT = SOUNDS.register("beast_out",
            SoundEvent::createVariableRangeEvent);

    public static SoundEvent howl(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> HOWL_QUADRUPED.get();
            case WEREWOLF -> HOWL_WEREWOLF.get();
            case BEAST -> HOWL_BEAST.get();
            case HUMAN -> throw new IllegalArgumentException("Human form cannot howl");
        };
    }

    private static final Map<TrialMusicTrack, DeferredHolder<SoundEvent, SoundEvent>> TRIAL_MUSIC = new EnumMap<>(TrialMusicTrack.class);

    static {
        for (TrialMusicTrack track : TrialMusicTrack.values()) {
            TRIAL_MUSIC.put(track, SOUNDS.register(track.soundEventPath(), SoundEvent::createVariableRangeEvent));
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

package com.howlingwerewolf.content;

import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.music.TrialMusicTrack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;

import java.util.function.Supplier;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    public static SoundEvent classicWolfHowl(net.minecraft.world.level.Level level) {
        return STAGE_TRIAL_HOWL;
    }

    public static SoundEvent classicWolfGrowl(net.minecraft.world.level.Level level) {
        return classicWolfSounds().growlSound().value();
    }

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
    private static final SoundEvent HOWL_QUADRUPED_EVENT = register("howl_quadruped");
    public static final Supplier<SoundEvent> HOWL_QUADRUPED = () -> HOWL_QUADRUPED_EVENT;
    private static final SoundEvent HOWL_WEREWOLF_EVENT = register("howl_werewolf");
    public static final Supplier<SoundEvent> HOWL_WEREWOLF = () -> HOWL_WEREWOLF_EVENT;
    private static final SoundEvent HOWL_BEAST_EVENT = register("howl_beast");
    public static final Supplier<SoundEvent> HOWL_BEAST = () -> HOWL_BEAST_EVENT;
    private static final SoundEvent WOLF_IN_EVENT = register("wolf_in");
    public static final Supplier<SoundEvent> WOLF_IN = () -> WOLF_IN_EVENT;
    private static final SoundEvent WOLF_OUT_EVENT = register("wolf_out");
    public static final Supplier<SoundEvent> WOLF_OUT = () -> WOLF_OUT_EVENT;
    private static final SoundEvent QUAD_IN_EVENT = register("quad_in");
    public static final Supplier<SoundEvent> QUAD_IN = () -> QUAD_IN_EVENT;
    private static final SoundEvent QUAD_OUT_EVENT = register("quad_out");
    public static final Supplier<SoundEvent> QUAD_OUT = () -> QUAD_OUT_EVENT;
    private static final SoundEvent BEAST_IN_EVENT = register("beast_in");
    public static final Supplier<SoundEvent> BEAST_IN = () -> BEAST_IN_EVENT;
    private static final SoundEvent BEAST_OUT_EVENT = register("beast_out");
    public static final Supplier<SoundEvent> BEAST_OUT = () -> BEAST_OUT_EVENT;

    public static SoundEvent howl(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> HOWL_QUADRUPED.get();
            case WEREWOLF -> HOWL_WEREWOLF.get();
            case BEAST -> HOWL_BEAST.get();
            case HUMAN -> throw new IllegalArgumentException("Human form cannot howl");
        };
    }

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

    public static final SoundEvent STAGE_TRIAL_HOWL =
            SoundEvent.createVariableRangeEvent(ModRegistry.id("stage_trial_howl"));

    public static WolfSoundVariant.WolfSoundSet classicWolfSounds() {
        return SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds();
    }

    public static void playTradeConfirmation(ServerPlayer player, boolean warden) {
        SoundEvent sound = warden ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.BUNDLE_INSERT;
        float volume = warden ? 0.75F : 0.45F;
        notifyPlayer(player, sound, SoundSource.NEUTRAL, volume, 1.0F);
    }

    public static void notifyPlayer(ServerPlayer player, SoundEvent sound, SoundSource source, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                source, player.getX(), player.getY(), player.getZ(), volume, pitch,
                player.getRandom().nextLong()));
    }

    private ModSounds() {}
}

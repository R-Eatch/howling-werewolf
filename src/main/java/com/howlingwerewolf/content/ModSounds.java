package com.howlingwerewolf.content;

import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;

import java.util.function.Supplier;

public final class ModSounds {
    private static final SoundEvent HOWL = Registry.register(BuiltInRegistries.SOUND_EVENT, ModRegistry.id("moonblood_howl"),
            SoundEvent.createFixedRangeEvent(ModRegistry.id("moonblood_howl"), 64.0F));

    /** A solitary wolf's long howl for Moonblood Surge, carried farther than the default sixteen blocks. */
    public static final Supplier<SoundEvent> MOONBLOOD_HOWL = () -> HOWL;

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

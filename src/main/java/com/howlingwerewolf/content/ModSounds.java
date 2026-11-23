package com.howlingwerewolf.content;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, HowlingWerewolf.MOD_ID);

    /** A solitary wolf's long howl for Moonblood Surge, carried farther than the default sixteen blocks. */
    public static final RegistryObject<SoundEvent> MOONBLOOD_HOWL = SOUNDS.register("moonblood_howl",
            () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, "moonblood_howl"), 48.0F));

    public static final RegistryObject<SoundEvent> WEREWOLF_FERAL_IDLE = voice("werewolf_feral_idle");
    public static final RegistryObject<SoundEvent> WEREWOLF_FERAL_GROWL = voice("werewolf_feral_growl");
    public static final RegistryObject<SoundEvent> WEREWOLF_TRIBE_IDLE = voice("werewolf_tribe_idle");
    public static final RegistryObject<SoundEvent> WEREWOLF_HURT = voice("werewolf_hurt");
    public static final RegistryObject<SoundEvent> WEREWOLF_DEATH = voice("werewolf_death");

    private static RegistryObject<SoundEvent> voice(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(HowlingWerewolf.MOD_ID, name)));
    }

    private ModSounds() {}
}

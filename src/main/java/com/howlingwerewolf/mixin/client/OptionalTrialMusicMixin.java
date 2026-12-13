/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.music.TrialMusicTrack;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
abstract class OptionalTrialMusicMixin {
    // Vanilla audits every registered event before SoundEngineLoadEvent. Treat absent optional
    // tracks as empty only in that audit. Never put placeholders into the real sound registry.
    @WrapOperation(method = "reload", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundManager;getSoundEvent(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/sounds/WeighedSoundEvents;"))
    private @Nullable WeighedSoundEvents howling$optionalTrack(SoundManager manager, ResourceLocation id,
                                                              Operation<WeighedSoundEvents> lookup) {
        var event = lookup.call(manager, id);
        return event == null && TrialMusicTrack.optional(id) ? new WeighedSoundEvents(id, null) : event;
    }
}

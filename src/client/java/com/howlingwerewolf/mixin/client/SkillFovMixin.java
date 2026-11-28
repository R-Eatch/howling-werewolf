/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientSkillScreenEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class SkillFovMixin {
    @Shadow private boolean panoramicMode;

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double howling$skillFov(double base, Camera camera, float partialTick, boolean configured) {
        return configured && !panoramicMode ? ClientSkillScreenEffects.fov(base, camera, partialTick) : base;
    }
}

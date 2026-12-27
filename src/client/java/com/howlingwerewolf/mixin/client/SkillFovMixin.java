/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientSkillScreenEffects;
import com.howlingwerewolf.moonfall.client.ClientMoonfall;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class SkillFovMixin {
    @Shadow private boolean panoramicMode;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void howling$sampleMoonfall(DeltaTracker time, CallbackInfo ci) {
        ClientMoonfall.beginFrame(time.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void howling$restoreMoonfall(DeltaTracker time, CallbackInfo ci) {
        ClientMoonfall.endFrame();
    }

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double howling$skillFov(double base, Camera camera, float partialTick, boolean configured) {
        if (!configured || panoramicMode) return base;
        double fov = ClientMoonfall.fov(ClientSkillScreenEffects.fov(base, camera, partialTick), camera);
        return com.howlingwerewolf.hunter.client.HunterSkillVisuals.fov(fov, camera, partialTick);
    }
}

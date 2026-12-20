/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientSkillScreenEffects;
import com.howlingwerewolf.client.vfx.MoonbloodScreenEffect;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class MoonbloodScreenMixin {
    @Shadow @Final private Minecraft minecraft;

    @Unique private final MoonbloodScreenEffect howling$moonblood = new MoonbloodScreenEffect();
    @Unique private MoonbloodScreenEffect.Frame howling$moonbloodFrame;

    @Inject(method = "extractGui", at = @At("HEAD"))
    private void howling$extractMoonblood(DeltaTracker delta, boolean renderLevel, boolean gameLoaded, CallbackInfo ci) {
        var frame = renderLevel ? ClientSkillScreenEffects.moonbloodFrame(minecraft, delta.getGameTimeDeltaPartialTick(false)) : null;
        howling$moonbloodFrame = MoonbloodScreenEffect.prepare(frame, minecraft.getMainRenderTarget());
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void howling$drawMoonblood(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        if (renderLevel && howling$moonbloodFrame != null) {
            howling$moonblood.draw(howling$moonbloodFrame, minecraft.getMainRenderTarget());
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void howling$closeMoonblood(CallbackInfo ci) {
        howling$moonblood.close();
    }
}

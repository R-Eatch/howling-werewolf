/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientSkillScreenEffects;
import com.howlingwerewolf.client.vfx.MoonbloodScreenEffect;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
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
    @Shadow @Final private GameRenderState gameRenderState;
    @Shadow @Final private RenderTarget mainRenderTarget;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Unique private MoonbloodScreenEffect.Frame howling$moonbloodFrame;

    @Inject(method = "extract", at = @At("TAIL"))
    private void howling$extractMoonblood(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        howling$moonbloodFrame = gameRenderState.shouldRenderLevel
                ? ClientSkillScreenEffects.moonbloodFrame(minecraft, delta.getGameTimeDeltaPartialTick(false)) : null;
    }

    @Inject(method = "applyPostEffects", at = @At("TAIL"))
    private void howling$drawMoonblood(CallbackInfo ci) {
        if (howling$moonbloodFrame != null) {
            MoonbloodScreenEffect.draw(howling$moonbloodFrame, mainRenderTarget, resourcePool);
        }
    }
}

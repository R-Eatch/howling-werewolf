/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip only Epic Fight's replacement pass for a custom werewolf renderer. */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.RenderEngine$Events", remap = false)
abstract class EpicFightRenderMixin {
    @Inject(method = "renderLivingEvent(Lnet/minecraftforge/client/event/RenderLivingEvent$Pre;)V",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void howlingwerewolf$keepWolfRig(RenderLivingEvent.Pre<?, ?> event, CallbackInfo ci) {
        if (FormTransitionRender.isWerewolfRenderer(event.getRenderer())) ci.cancel();
    }
}

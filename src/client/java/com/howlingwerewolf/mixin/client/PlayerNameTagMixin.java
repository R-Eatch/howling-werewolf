/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class PlayerNameTagMixin {
    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void howling$hideDuplicateName(Entity entity, Component name, PoseStack pose, MultiBufferSource buffers,
                                          int light, float partialTick, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && !FormTransitionRender.drawsName(this, player)) {
            ci.cancel();
        }
    }
}

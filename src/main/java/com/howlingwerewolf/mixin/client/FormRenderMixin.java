/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class FormRenderMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void howling$renderFormMorph(EntityRenderer<?> renderer, Entity entity, float yaw, float partialTick,
                                         PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> render) {
        if (renderer instanceof PlayerRenderer vanilla && entity instanceof AbstractClientPlayer player) {
            FormTransitionRender.withPlayerFrame(vanilla, player, partialTick,
                    () -> render.call(renderer, entity, yaw, partialTick, pose, buffers, light));
        } else {
            render.call(renderer, entity, yaw, partialTick, pose, buffers, light);
        }
    }
}

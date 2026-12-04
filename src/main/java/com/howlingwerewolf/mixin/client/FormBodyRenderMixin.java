/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class FormBodyRenderMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER))
    private void howling$poseMorph(LivingEntity entity, float yaw, float partialTick, PoseStack pose,
                                  MultiBufferSource buffers, int light, CallbackInfo callback) {
        var renderer = (LivingEntityRenderer<?, ?>) (Object) this;
        FormTransitionRender.pose(this, entity, renderer.getModel(), pose);
    }

    @Redirect(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"))
    private void howling$drawMorph(EntityModel<?> model, PoseStack pose, VertexConsumer consumer, int light, int overlay,
                                  float red, float green, float blue, float alpha, LivingEntity entity,
                                  float yaw, float partialTick, PoseStack renderPose, MultiBufferSource buffers, int renderLight) {
        @SuppressWarnings("unchecked")
        var renderer = (EntityRenderer<LivingEntity>) (Object) this;
        if (!FormTransitionRender.drawBody(renderer, entity, model, pose, buffers, light, overlay, red, green, blue, alpha)) {
            model.renderToBuffer(pose, consumer, light, overlay, red, green, blue, alpha);
        }
    }

    @Redirect(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private <E extends Entity> void howling$drawMorphLayer(RenderLayer<E, ?> layer, PoseStack pose,
                                                         MultiBufferSource buffers, int light, E entity, float swing,
                                                         float amount, float partialTick, float age, float yaw, float pitch) {
        if (FormTransitionRender.drawsLayer(this, entity, layer)) {
            layer.render(pose, buffers, light, entity, swing, amount, partialTick, age, yaw, pitch);
        }
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.howlingwerewolf.client.ClientCombatAnimator;
import com.howlingwerewolf.client.MoonfallActor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Iterator;

@Mixin(LivingEntityRenderer.class)
abstract class FormBodyRenderMixin {
    @Redirect(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private <E extends Entity> void howling$poseMorph(EntityModel<E> model, E entity, float limb, float speed, float age,
                                                      float yaw, float pitch, LivingEntity actor, float rotation,
                                                      float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float swing = model.attackTime;
        var motion = ClientCombatAnimator.bodySample(this, entity, age);
        if (motion == null) {
            model.setupAnim(entity, limb, speed, age, yaw, pitch);
        } else {
            var player = (AbstractClientPlayer) entity;
            if (player.getMainHandItem().isEmpty() && player.swingingArm != net.minecraft.world.InteractionHand.OFF_HAND)
                model.attackTime = 0;
            try {
                model.setupAnim(entity, limb, speed, age, yaw, pitch);
            } finally {
                model.attackTime = swing;
            }
            ClientCombatAnimator.pose(player, model, motion, age);
        }
        MoonfallActor.pose(entity, model, speed);
        FormTransitionRender.pose(this, entity, model, pose);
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

    // Filter only our transition passes. Apoli and other layer hooks still own the render call.
    @ModifyVariable(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("STORE"), ordinal = 0)
    private Iterator<RenderLayer<?, ?>> howling$transitionLayers(Iterator<RenderLayer<?, ?>> layers, LivingEntity entity) {
        return FormTransitionRender.transitionLayers(this, entity, layers);
    }
}

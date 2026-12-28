/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.howlingwerewolf.client.MoonfallActor;
import com.howlingwerewolf.client.ClientCombatAnimator;
import net.minecraft.client.player.AbstractClientPlayer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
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

@Mixin(LivingEntityRenderer.class)
abstract class FormBodyRenderMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void howling$poseMorph(EntityModel<?> model, Entity entity, float limb, float speed, float age,
                                  float yaw, float pitch, Operation<Void> original, @Local(argsOnly = true) PoseStack pose) {
        float swing = model.attackTime;
        var motion = ClientCombatAnimator.bodySample(this, entity, age);
        if (motion == null) {
            original.call(model, entity, limb, speed, age, yaw, pitch);
        } else {
            var player = (AbstractClientPlayer) entity;
            if (player.getMainHandItem().isEmpty() && player.swingingArm != net.minecraft.world.InteractionHand.OFF_HAND)
                model.attackTime = 0;
            try {
                original.call(model, entity, limb, speed, age, yaw, pitch);
            } finally {
                model.attackTime = swing;
            }
            ClientCombatAnimator.pose(player, model, motion, age);
        }
        MoonfallActor.pose(entity, model, speed);
        FormTransitionRender.pose(this, entity, model, pose);
    }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void howling$drawMorph(EntityModel<?> model, PoseStack pose, VertexConsumer consumer, int light, int overlay,
                                  int color, Operation<Void> original, @Local(argsOnly = true) LivingEntity entity,
                                  @Local(argsOnly = true) MultiBufferSource buffers) {
        @SuppressWarnings("unchecked")
        var renderer = (EntityRenderer<LivingEntity>) (Object) this;
        if (!FormTransitionRender.drawBody(renderer, entity, model, pose, buffers, light, overlay, color)) {
            original.call(model, pose, consumer, light, overlay, color);
        }
        FormTransitionRender.drawGrowingCoat(renderer, entity, model, pose, buffers, light);
    }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private void howling$drawMorphLayer(RenderLayer<?, ?> layer, PoseStack pose, MultiBufferSource buffers, int light,
                                       Entity entity, float swing, float amount, float partialTick, float age,
                                       float yaw, float pitch, Operation<Void> original) {
        if (FormTransitionRender.drawsLayer(this, entity, layer)) {
            original.call(layer, pose, buffers, light, entity, swing, amount, partialTick, age, yaw, pitch);
        }
    }
}

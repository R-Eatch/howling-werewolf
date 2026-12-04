/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class FormBodyRenderMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private <S> void howling$submitMorphBody(SubmitNodeCollector collector, Model<? super S> model, S state,
                                            PoseStack pose, RenderType type, int light, int overlay, int color,
                                            UvMapping sprite, int outline, Operation<Void> original) {
        if (state instanceof LivingEntityRenderState living && FormTransitionRender.submitBody(this, living, model,
                pose, collector, type, light, overlay, color, sprite, outline, () -> model.setupAnim(state))) return;
        original.call(collector, model, state, pose, type, light, overlay, color, sprite, outline);
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V"))
    private void howling$poseMorphLayers(EntityModel<?> model, Object state, Operation<Void> original,
                                         @Local(argsOnly = true) PoseStack pose) {
        FormTransitionRender.poseLayers(this, (EntityRenderState) state, model, pose, () -> original.call(model, state));
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private void howling$submitMorphLayer(RenderLayer<?, ?> layer, PoseStack pose, SubmitNodeCollector collector,
                                         int light, EntityRenderState state, float yaw, float pitch, Operation<Void> original) {
        if (FormTransitionRender.drawsLayer(this, state, layer)) {
            original.call(layer, pose, collector, light, state, yaw, pitch);
        }
    }
}

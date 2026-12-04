/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.FormTransitionRender;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class FormBodyRenderMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Shadow protected EntityModel<? super LivingEntityRenderState> model;
    @Shadow public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Inject(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private void howling$poseBeforeSubmission(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                              CameraRenderState camera, CallbackInfo callback) {
        FormTransitionRender.pose(this, state, model, pose);
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void howling$submitPosedBody(SubmitNodeCollector collector, Model<?> body, Object state, PoseStack pose,
                                        RenderType type, int light, int overlay, int color, TextureAtlasSprite sprite,
                                        int outline, ModelFeatureRenderer.CrumblingOverlay crumbling, Operation<Void> original) {
        if (!(state instanceof LivingEntityRenderState living) || !(body instanceof EntityModel<?> entityModel)
                || !FormTransitionRender.submitBody(this, living, entityModel, pose, collector, type, light, overlay,
                        color, outline, () -> getTextureLocation(living))) {
            original.call(collector, body, state, pose, type, light, overlay, color, sprite, outline, crumbling);
        }
    }

    @WrapWithCondition(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V"))
    private boolean howling$keepPosedModelForLayers(EntityModel<?> body, Object state) {
        return !FormTransitionRender.isTransitionPass(this, state);
    }

    @WrapWithCondition(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private boolean howling$submitOwnedLayer(RenderLayer<?, ?> layer, PoseStack pose, SubmitNodeCollector collector,
                                            int light, EntityRenderState state, float yRot, float xRot) {
        return FormTransitionRender.drawsLayer(this, state, layer);
    }
}

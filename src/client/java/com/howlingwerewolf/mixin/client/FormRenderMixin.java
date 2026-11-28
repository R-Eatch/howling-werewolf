/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientFormPresentation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class FormRenderMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void howling$captureFormMorph(LivingEntity entity, LivingEntityRenderState state, float partialTick,
                                          CallbackInfo callback) {
        ((FabricRenderState) state).setData(ClientFormPresentation.BODY_SCALE, ClientFormPresentation.bodyScale(entity, partialTick));
    }

    // Both AvatarRenderer and the transformed renderers submit through this local pose.
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0,
                    shift = At.Shift.AFTER))
    private void howling$submitFormMorph(LivingEntityRenderState state, PoseStack pose,
                                         SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo callback) {
        var scale = ((FabricRenderState) state).getData(ClientFormPresentation.BODY_SCALE);
        if (scale != null) pose.scale(scale.x(), scale.y(), scale.z());
    }
}

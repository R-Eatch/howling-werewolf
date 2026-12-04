/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.WerewolfRenderHooks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntityRenderer.class)
abstract class AvatarSubmitMixin {
    @WrapMethod(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V")
    private void howling$submitAvatar(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                      CameraRenderState camera, Operation<Void> original) {
        if ((Object) this instanceof AvatarRenderer<?> renderer && state instanceof AvatarRenderState avatar
                && WerewolfRenderHooks.submit(renderer, avatar, pose, collector, camera,
                        () -> original.call(state, pose, collector, camera))) return;
        original.call(state, pose, collector, camera);
    }
}

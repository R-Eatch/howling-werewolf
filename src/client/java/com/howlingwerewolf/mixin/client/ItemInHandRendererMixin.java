/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void howling$renderMainHand(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                        float swing, ItemStack renderedStack, float equipProgress, PoseStack pose,
                                        MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND && ClientEvents.renderWerewolfHand(
                player, renderedStack, partialTick, swing, equipProgress, pose, buffers, light)) {
            ci.cancel();
        } else {
            com.howlingwerewolf.hunter.client.animation.HunterClientAnimator.applyFirstPersonPose(
                    player, hand, renderedStack, pose, partialTick);
        }
    }
}

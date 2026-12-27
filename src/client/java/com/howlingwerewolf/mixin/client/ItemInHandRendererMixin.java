/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ArmRenderContext;
import com.howlingwerewolf.client.WerewolfRenderHooks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class ItemInHandRendererMixin {
    @org.spongepowered.asm.mixin.Shadow
    private void renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light,
                                  HumanoidArm arm, PlayerRenderState player) {
        throw new AssertionError();
    }

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
    private void howling$trackMainHand(float partialTick, PoseStack pose, SubmitNodeCollector collector,
                                       PlayerRenderState player, FirstPersonHandsAndItemsRenderState handState,
                                       CallbackInfo ci) {
        WerewolfRenderHooks.trackRenderedMainHand(handState.mainHandItem);
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void howling$renderMainHand(PlayerRenderState player, FirstPersonHandsAndItemsRenderState handState,
                                        float partialTick, float xRot, InteractionHand hand, float swingProgress,
                                        ItemStack stack, float equipProgress, PoseStack pose,
                                        SubmitNodeCollector collector, int light, CallbackInfo ci) {
        var local = Minecraft.getInstance().player;
        if (local != null) {
            com.howlingwerewolf.hunter.client.animation.HunterClientAnimator.applyFirstPersonPose(
                    local, hand, stack, pose, partialTick);
        }
        if (hand != InteractionHand.MAIN_HAND) return;
        if (stack.isEmpty() && player.avatarRenderState != null
                && com.howlingwerewolf.client.MoonfallActor.hands(pose, partialTick, equipProgress, light,
                (arm, lit) -> renderPlayerHand(pose, collector, lit, arm, player))) {
            ci.cancel();
            return;
        }
        if (WerewolfRenderHooks.renderEmptyMainHand(pose, collector, light, swingProgress, equipProgress, stack, partialTick)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPlayerHand", at = @At("HEAD"), cancellable = true)
    private void howling$renderArm(PoseStack pose, SubmitNodeCollector collector, int light,
                                  HumanoidArm arm, PlayerRenderState player, CallbackInfo ci) {
        if (player.avatarRenderState == null) return;
        var local = Minecraft.getInstance().player;
        if (local == null) return;
        var context = new ArmRenderContext(local, arm, pose, collector, light);
        WerewolfRenderHooks.renderArm(context, player.avatarRenderState);
        if (context.isCanceled()) ci.cancel();
    }
}

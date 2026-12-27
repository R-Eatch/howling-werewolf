/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.hunter.client.animation.HunterClientAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Layers decoupled Silver-Oath Hunter combat and ritual gestures onto human-form players.
 * Runs at low Mixin priority (800) so third-party combat/animation mods (e.g. Epic Fight,
 * Better Combat, PlayerAnimator) injecting at default priority (1000+) naturally take precedence.
 */
@Mixin(value = HumanoidModel.class, priority = 800)
public abstract class HunterHumanoidPoseMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void howlingwerewolf$applyHunterPose(T entity, float limbSwing, float limbSwingAmount,
                                                 float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player) {
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            HunterClientAnimator.applyThirdPersonPose((HumanoidModel<?>) (Object) this, player, partial);
        }
    }
}

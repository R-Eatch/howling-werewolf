/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientFormPresentation;
import com.howlingwerewolf.client.ClientSkillScreenEffects;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FormCameraMixin {
    @Inject(method = "alignWithEntity", at = @At("HEAD"))
    private void howling$trackQuarry(float partialTick, CallbackInfo ci) {
        com.howlingwerewolf.client.ClientFeralMovement.track(Minecraft.getInstance(), partialTick);
    }

    @Shadow @Final private static Vector3fc UP;
    @Shadow @Final private static Vector3fc LEFT;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private Entity entity;
    @Shadow private boolean isPanoramicMode;
    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;
    @Unique private Player howling$player;
    @Unique private WerewolfForm howling$form;
    @Unique private float howling$startHeight;
    @Unique private int howling$duration;
    @Unique private int howling$elapsed;
    @Unique private boolean howling$easing;

    @Unique private float howling$roll;

    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V"),
            slice = @Slice(to = @At(value = "FIELD", target = "Lnet/minecraft/client/Camera;detached:Z", ordinal = 0)))
    private void howling$skillMotion(Camera camera, float yaw, float pitch, Operation<Void> original,
                                     @Local(argsOnly = true) float partialTick) {
        var motion = ClientSkillScreenEffects.cameraMotion(camera, partialTick);
        float hunterShake = com.howlingwerewolf.hunter.client.HunterSkillVisuals.cameraShake(camera, partialTick);
        howling$roll = motion.roll() + hunterShake * 0.28F;
        original.call(camera, yaw, pitch + motion.pitch() + hunterShake);
        howling$applyRoll(howling$roll);
    }

    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 2))
    private void howling$reverseSkillMotion(Camera camera, float yaw, float pitch, Operation<Void> original) {
        original.call(camera, yaw, pitch);
        howling$applyRoll(-howling$roll);
    }

    @Unique
    private void howling$applyRoll(float roll) {
        if (roll == 0.0F) return;
        rotation.rotateZ(-roll * Mth.DEG_TO_RAD);
        UP.rotate(rotation, up);
        LEFT.rotate(rotation, left);
    }

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float howling$transformPullback(float distance, @Local(argsOnly = true) float partialTick) {
        return ClientFormPresentation.cameraDistance((Camera) (Object) this, distance, partialTick);
    }

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float howling$skillFov(float base, float partialTick) {
        if (isPanoramicMode) return base;
        com.howlingwerewolf.moonfall.client.ClientMoonfall.beginFrame(partialTick);
        Camera camera = (Camera) (Object) this;
        double fov = com.howlingwerewolf.moonfall.client.ClientMoonfall.fov(
                ClientSkillScreenEffects.fov(base, camera, partialTick), camera);
        return (float) com.howlingwerewolf.hunter.client.HunterSkillVisuals.fov(fov, camera, partialTick);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void howling$easeFormEyeHeight(CallbackInfo callback) {
        Player player = Minecraft.getInstance().player;
        if (player == null || this.entity != player) {
            howling$player = null;
            howling$easing = false;
            return;
        }
        WerewolfForm form = ClientFormPresentation.form(player);
        if (howling$player != player) {
            howling$player = player;
            howling$form = form;
            howling$easing = false;
            return;
        }
        if (howling$form != form) {
            WerewolfForm previous = howling$form;
            howling$form = form;
            howling$duration = FormTransitionTiming.eyeHeightTicks(previous, form);
            howling$startHeight = eyeHeightOld;
            howling$elapsed = 0;
            howling$easing = true;
        }
        if (!howling$easing) return;
        float progress = ++howling$elapsed / (float) howling$duration;
        eyeHeight = Mth.lerp(progress * progress * (3 - 2 * progress), howling$startHeight, player.getEyeHeight());
        if (howling$elapsed >= howling$duration) howling$easing = false;
    }
}

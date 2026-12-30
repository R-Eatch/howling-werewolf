/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientFormPresentation;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FormCameraMixin {
    @Accessor("entity") protected abstract Entity howling$cameraEntity();
    @Accessor("eyeHeight") protected abstract void howling$setEyeHeight(float height);
    @Accessor("eyeHeightOld") protected abstract float howling$previousEyeHeight();
    @org.spongepowered.asm.mixin.gen.Invoker("setPosition") protected abstract void howling$setPosition(Vec3 position);
    @org.spongepowered.asm.mixin.gen.Invoker("setRotation") protected abstract void howling$setRotation(float yaw, float pitch);
    @org.spongepowered.asm.mixin.gen.Invoker("move") protected abstract void howling$move(double distance, double vertical, double lateral);
    @org.spongepowered.asm.mixin.gen.Invoker("getMaxZoom") protected abstract double howling$getMaxZoom(double distance);

    // Move the pivot first, then let vanilla shorten the boom at walls along the new view axis.
    @Inject(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V", at = @At("TAIL"))
    private void howling$frameTransformation(BlockGetter world, Entity subject, boolean detached,
                                             boolean mirror, float partialTick, CallbackInfo ci) {
        if (!detached || !mirror || (Object) this != Minecraft.getInstance().gameRenderer.getMainCamera()) return;
        var shot = ClientFormPresentation.cameraShot(subject, partialTick);
        if (shot == null) return;
        Vec3 pivot = subject.getPosition(partialTick).add(shot.pivot());
        // The pivot itself now travels ahead of the feet. Clip that path as well as the boom.
        Vec3 anchor = subject.getPosition(partialTick).add(0, shot.pivot().y, 0);
        if (pivot.distanceToSqr(anchor) > 1.0E-6) {
            var hit = world.clip(new ClipContext(anchor, pivot, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, subject));
            if (hit.getType() != HitResult.Type.MISS) pivot = anchor.lerp(hit.getLocation(), .8);
        }
        howling$setPosition(pivot);
        howling$setRotation(shot.yaw(), shot.pitch());
        howling$move(-howling$getMaxZoom(shot.distance()), 0.0D, 0.0D);
    }
    @Unique private Player howling$player;
    @Unique private WerewolfForm howling$form;
    @Unique private float howling$startHeight;
    @Unique private int howling$duration;
    @Unique private int howling$elapsed;
    @Unique private boolean howling$easing;

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void howling$easeFormEyeHeight(CallbackInfo callback) {
        Player player = Minecraft.getInstance().player;
        if (player == null || howling$cameraEntity() != player) {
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
            howling$startHeight = howling$previousEyeHeight();
            howling$elapsed = 0;
            howling$easing = true;
        }
        if (!howling$easing) return;
        float progress = ++howling$elapsed / (float) howling$duration;
        howling$setEyeHeight(Mth.lerp(progress * progress * (3 - 2 * progress), howling$startHeight, player.getEyeHeight()));
        if (howling$elapsed >= howling$duration) howling$easing = false;
    }

    @ModifyArg(method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(D)D"))
    private double howling$pullBackDuringTransform(double distance) {
        return ClientFormPresentation.cameraDistance(howling$cameraEntity(), Minecraft.getInstance().getFrameTime(), distance);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientFormPresentation;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FormCameraMixin {
    @Shadow private Entity entity;
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);
    @Shadow protected abstract void move(float distance, float vertical, float lateral);
    @Shadow private float getMaxZoom(float distance) { throw new AssertionError(); }

    // Move the pivot first, then let vanilla shorten the boom at walls along the new view axis.
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void howling$frameTransformation(float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        Entity subject = entity;
        if (!detached || !mc.options.getCameraType().isMirrored() || subject == null
                || (Object) this != mc.gameRenderer.getMainCamera()) return;
        var shot = ClientFormPresentation.cameraShot(subject, partialTick);
        if (shot == null) return;
        Vec3 pivot = subject.getPosition(partialTick).add(shot.pivot());
        // The pivot itself now travels ahead of the feet. Clip that path as well as the boom.
        Vec3 anchor = subject.getPosition(partialTick).add(0, shot.pivot().y, 0);
        if (pivot.distanceToSqr(anchor) > 1.0E-6) {
            var hit = subject.level().clip(new ClipContext(anchor, pivot, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, subject));
            if (hit.getType() != HitResult.Type.MISS) pivot = anchor.lerp(hit.getLocation(), .8);
        }
        setPosition(pivot);
        setRotation(shot.yaw(), shot.pitch(), shot.roll());
        move(-getMaxZoom(shot.distance()), 0, 0);
    }

    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;
    @Unique private Player howling$player;
    @Unique private WerewolfForm howling$form;
    @Unique private float howling$startHeight;
    @Unique private int howling$duration;
    @Unique private int howling$elapsed;
    @Unique private boolean howling$easing;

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

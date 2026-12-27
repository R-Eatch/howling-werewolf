/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.wheel.ClientSkillWheel;
import net.minecraft.client.MouseHandler;
import net.minecraft.util.SmoothDouble;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redirects raw mouse movement deltas into the live Skill Wheel HUD overlay while it is open,
 * allowing full WASD movement without rotating the camera or unlocking/flickering the OS cursor.
 */
@Mixin(MouseHandler.class)
abstract class SkillWheelMouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;
    @Shadow private SmoothDouble smoothTurnX;
    @Shadow private SmoothDouble smoothTurnY;

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void howling$redirectWheelMouse(double movementTime, CallbackInfo ci) {
        if (ClientSkillWheel.isOpen()) {
            ClientSkillWheel.onMouseDelta(accumulatedDX, accumulatedDY);
            accumulatedDX = 0.0D;
            accumulatedDY = 0.0D;
            smoothTurnX.reset();
            smoothTurnY.reset();
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void howling$wheelScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (ClientSkillWheel.onMouseScroll(vertical)) ci.cancel();
    }
}

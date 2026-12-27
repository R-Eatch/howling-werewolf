package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.wheel.ClientSkillWheel;
import com.howlingwerewolf.client.ClientPounceTarget;
import com.howlingwerewolf.hunter.client.ClientSnareTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class PounceClickMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void howling$confirmPounce(CallbackInfoReturnable<Boolean> event) {
        if (ClientSkillWheel.onLeftClick() || ClientSkillWheel.suppressesClicks()) {
            event.setReturnValue(false);
            return;
        }
        if (ClientPounceTarget.confirm() || ClientPounceTarget.consumesAttack()
                || ClientSnareTarget.confirm() || ClientSnareTarget.consumesAttack()) {
            event.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void howling$consumePounceClick(boolean held, CallbackInfo event) {
        if (held && (ClientSkillWheel.suppressesClicks() || ClientPounceTarget.consumesAttack() || ClientSnareTarget.consumesAttack())) {
            event.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void howling$cancelPounce(CallbackInfo event) {
        if (ClientSkillWheel.onRightClick() || ClientSkillWheel.suppressesClicks()) {
            event.cancel();
            return;
        }
        if (ClientPounceTarget.cancel() || ClientSnareTarget.cancel()) event.cancel();
    }

    @Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true)
    private void howling$cancelWheel(boolean pauseOnly, CallbackInfo event) {
        if (ClientSkillWheel.isOpen()) {
            ClientSkillWheel.cancel();
            event.cancel();
        }
    }
}

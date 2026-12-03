/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class TrialMobSunlightMixin {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void howlingwerewolf$preventTrialSunburn(CallbackInfoReturnable<Boolean> callback) {
        if (StageTrialEncounters.isTrialMob((Mob) (Object) this)) callback.setReturnValue(false);
    }
}

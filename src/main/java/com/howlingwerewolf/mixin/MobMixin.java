/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MobMixin {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private net.minecraft.world.entity.LivingEntity howling$ignoreIntimidatingAlpha(net.minecraft.world.entity.LivingEntity target) {
        return com.howlingwerewolf.combat.AlphaIntimidationService.filterTarget((Mob) (Object) this, target);
    }

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void howling$trialTarget(LivingEntity target, CallbackInfo ci) {
        if (!StageTrialEncounters.allowsTarget((Mob) (Object) this, target)) ci.cancel();
    }

    @ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private LivingEntity howling$companionTarget(LivingEntity target) {
        // Replacing with null clears an old target when a companion is passively following.
        return WerewolfCompanionEntity.ignoresFollowingCompanion((Mob) (Object) this, target) ? null : target;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void howling$discardOrphanedTrialMob(CallbackInfo ci) {
        StageTrialEncounters.cleanUpOrphan((Mob) (Object) this);
    }
}

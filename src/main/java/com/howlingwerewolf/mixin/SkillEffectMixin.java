/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.identity.SkillEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.common.EffectCure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
abstract class SkillEffectMixin implements SkillEffects.Chain {
    @Shadow private MobEffectInstance hiddenEffect;

    @Inject(method = "update", at = @At("RETURN"))
    private void howlingwerewolf$inherit(MobEffectInstance incoming, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) SkillEffects.inheritOwner((MobEffectInstance)(Object)this, incoming);
    }

    @Override
    public MobEffectInstance howlingwerewolf$without(EffectCure cure) {
        if (hiddenEffect instanceof SkillEffects.Chain next) hiddenEffect = next.howlingwerewolf$without(cure);
        MobEffectInstance current = (MobEffectInstance)(Object)this;
        return current.getCures().contains(cure) ? hiddenEffect : current;
    }
}

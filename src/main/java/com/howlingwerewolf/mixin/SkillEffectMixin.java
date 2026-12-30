/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.identity.SkillEffects;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
abstract class SkillEffectMixin implements SkillEffects.Chain {
    @Shadow private MobEffectInstance hiddenEffect;

    @Unique
    private byte howlingwerewolf$path;

    @Inject(method = "setDetailsFrom", at = @At("TAIL"))
    private void howlingwerewolf$copyPath(MobEffectInstance other, CallbackInfo ci) {
        if (other instanceof SkillEffects.Chain chain) {
            howlingwerewolf$path = chain.howlingwerewolf$path();
        }
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void howlingwerewolf$inherit(MobEffectInstance incoming, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) SkillEffects.inheritOwner((MobEffectInstance) (Object) this, incoming);
    }

    @Override
    public MobEffectInstance howlingwerewolf$hidden() {
        return hiddenEffect;
    }

    @Override
    public byte howlingwerewolf$path() {
        return howlingwerewolf$path;
    }

    @Override
    public void howlingwerewolf$setPath(byte path) {
        howlingwerewolf$path = SkillEffects.sanitizeCode(path);
    }

    @Override
    public MobEffectInstance howlingwerewolf$without(byte path) {
        if (hiddenEffect instanceof SkillEffects.Chain next) hiddenEffect = next.howlingwerewolf$without(path);
        MobEffectInstance current = (MobEffectInstance) (Object) this;
        return path != SkillEffects.NONE && howlingwerewolf$path == path ? hiddenEffect : current;
    }
}

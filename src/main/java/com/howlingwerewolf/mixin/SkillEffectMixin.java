/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.identity.SkillEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
abstract class SkillEffectMixin implements SkillEffects.Chain {
    @Unique
    private static final String HOWLINGWEREWOLF_PATH_TAG = "howlingwerewolf_path";

    @Accessor("hiddenEffect")
    protected abstract MobEffectInstance howlingwerewolf$getHiddenEffect();

    @Accessor("hiddenEffect")
    protected abstract void howlingwerewolf$setHiddenEffect(MobEffectInstance effect);

    @Unique
    private byte howlingwerewolf$path;

    @Inject(method = "setDetailsFrom(Lnet/minecraft/world/effect/MobEffectInstance;)V", at = @At("TAIL"))
    private void howlingwerewolf$copyPath(MobEffectInstance other, CallbackInfo ci) {
        if (other instanceof SkillEffects.Chain chain) {
            howlingwerewolf$path = chain.howlingwerewolf$path();
        }
    }

    @Inject(method = "update(Lnet/minecraft/world/effect/MobEffectInstance;)Z", at = @At("RETURN"))
    private void howlingwerewolf$inherit(MobEffectInstance incoming, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) SkillEffects.inheritOwner((MobEffectInstance) (Object) this, incoming);
    }

    @Inject(method = "writeDetailsTo(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void howlingwerewolf$savePath(CompoundTag tag, CallbackInfo ci) {
        if (howlingwerewolf$path != SkillEffects.NONE) {
            tag.putByte(HOWLINGWEREWOLF_PATH_TAG, howlingwerewolf$path);
        }
    }

    @Inject(method = "loadSpecifiedEffect(Lnet/minecraft/world/effect/MobEffect;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/effect/MobEffectInstance;", at = @At("RETURN"))
    private static void howlingwerewolf$loadPath(MobEffect effect, CompoundTag source,
                                                 CallbackInfoReturnable<MobEffectInstance> cir) {
        MobEffectInstance loaded = cir.getReturnValue();
        if (loaded != null && source.contains(HOWLINGWEREWOLF_PATH_TAG, Tag.TAG_ANY_NUMERIC)) {
            ((SkillEffects.Chain) loaded).howlingwerewolf$setPath(
                    SkillEffects.sanitizeCode(source.getByte(HOWLINGWEREWOLF_PATH_TAG)));
        }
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
        MobEffectInstance hidden = howlingwerewolf$getHiddenEffect();
        if (hidden instanceof SkillEffects.Chain next) {
            hidden = next.howlingwerewolf$without(path);
            howlingwerewolf$setHiddenEffect(hidden);
        }
        MobEffectInstance current = (MobEffectInstance) (Object) this;
        return path != SkillEffects.NONE && howlingwerewolf$path == path ? hidden : current;
    }
}

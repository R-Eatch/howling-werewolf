/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.identity.SkillEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
    @Unique
    private static final String HOWLINGWEREWOLF_PATH_TAG = "howlingwerewolf_path";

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

    @Inject(method = "save", at = @At("RETURN"))
    private void howlingwerewolf$savePath(CallbackInfoReturnable<Tag> cir) {
        if (!(cir.getReturnValue() instanceof CompoundTag root)) return;
        MobEffectInstance current = (MobEffectInstance) (Object) this;
        CompoundTag tag = root;
        while (current != null && tag != null) {
            byte code = ((SkillEffects.Chain) current).howlingwerewolf$path();
            if (code != SkillEffects.NONE) {
                tag.putByte(HOWLINGWEREWOLF_PATH_TAG, code);
            }
            current = ((SkillEffectMixin) (Object) current).hiddenEffect;
            tag = tag.contains("hidden_effect", Tag.TAG_COMPOUND) ? tag.getCompound("hidden_effect") : null;
        }
    }

    @Inject(method = "load", at = @At("RETURN"))
    private static void howlingwerewolf$loadPath(CompoundTag source, CallbackInfoReturnable<MobEffectInstance> cir) {
        MobEffectInstance current = cir.getReturnValue();
        CompoundTag tag = source;
        while (current != null && tag != null) {
            if (tag.contains(HOWLINGWEREWOLF_PATH_TAG, Tag.TAG_ANY_NUMERIC)) {
                ((SkillEffects.Chain) current).howlingwerewolf$setPath(
                        SkillEffects.sanitizeCode(tag.getByte(HOWLINGWEREWOLF_PATH_TAG)));
            }
            current = ((SkillEffectMixin) (Object) current).hiddenEffect;
            tag = tag.contains("hidden_effect", Tag.TAG_COMPOUND) ? tag.getCompound("hidden_effect") : null;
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
        if (hiddenEffect instanceof SkillEffects.Chain next) hiddenEffect = next.howlingwerewolf$without(path);
        MobEffectInstance current = (MobEffectInstance) (Object) this;
        return path != SkillEffects.NONE && howlingwerewolf$path == path ? hiddenEffect : current;
    }
}

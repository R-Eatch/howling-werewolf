package com.howlingwerewolf.mixin;

import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.combat.ClawCombatEvents;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @WrapMethod(method = "hurtServer")
    private boolean howling$damage(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        return WerewolfDamageEvents.incoming((LivingEntity) (Object) this, level, source, amount,
                value -> original.call(level, source, value));
    }

    @ModifyExpressionValue(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float howling$finalDamage(float damage, @Local(argsOnly = true) DamageSource source, @Local(argsOnly = true) float originalAmount) {
        return WerewolfDamageEvents.finalizeDamage((LivingEntity) (Object) this, source, damage, originalAmount);
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void howling$recordDamage(LivingEntity entity, float health, Operation<Void> original,
                                      @Share("howling$healthDamage") LocalFloatRef dealt) {
        float before = entity.getHealth();
        original.call(entity, health);
        if (entity.getHealth() < before) dealt.set(before - entity.getHealth());
    }

    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void howling$afterDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo ci,
                                     @Share("howling$healthDamage") LocalFloatRef dealt) {
        WerewolfDamageEvents.afterDamage((LivingEntity) (Object) this, source, dealt.get());
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void howling$tickWound(CallbackInfo ci) {
        BloodyBiteWound.tick((LivingEntity) (Object) this);
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void howling$noTrialLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if (StageTrialEncounters.isTrialMob((LivingEntity) (Object) this)) ci.cancel();
    }

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void howling$noTrialBossHealing(float amount, CallbackInfo ci) {
        if (StageTrialEncounters.isBoss((LivingEntity) (Object) this)) ci.cancel();
    }

    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float howling$reduceSilverSnareHealing(float amount) {
        return com.howlingwerewolf.hunter.ability.HunterAbilityService.adjustSnareHealing((LivingEntity) (Object) this, amount);
    }

    @Inject(method = "dropExperience", at = @At("HEAD"), cancellable = true)
    private void howling$noTrialExperience(ServerLevel level, Entity killer, CallbackInfo ci) {
        if (StageTrialEncounters.isTrialMob((LivingEntity) (Object) this)) ci.cancel();
    }

    @Inject(method = "checkPositionAndTeleport", at = @At("HEAD"), cancellable = true)
    private void howling$keepTrialTeleportInsideWard(double x, double y, double z, boolean particles,
                                                    Predicate<BlockState> invalid, BlockState state, Level level,
                                                    CallbackInfoReturnable<Boolean> cir) {
        if (!StageTrialEncounters.allowsTeleport((LivingEntity) (Object) this, x, y, z)) cir.setReturnValue(false);
    }

    @Inject(method = "startUsingItem", at = @At("HEAD"), cancellable = true)
    private void howling$food(InteractionHand hand, CallbackInfo ci) {
        var entity = (LivingEntity) (Object) this;
        if (WerewolfSurvivalRules.restrictFood(entity, entity.getItemInHand(hand))) ci.cancel();
    }

    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void howling$jump(CallbackInfo ci) {
        ClawCombatEvents.jumpBoost((LivingEntity) (Object) this);
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void howling$fall(double distance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (ClawCombatEvents.preventMaxRankFallImpact((LivingEntity) (Object) this)) cir.setReturnValue(false);
    }

    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions howling$dimensions(EntityDimensions original, Pose pose) {
        return (Object) this instanceof Player player ? WerewolfFormService.formDimensions(player, pose, original) : original;
    }
}

package com.howlingwerewolf.mixin;

import com.howlingwerewolf.capability.ModAttachments;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.combat.ClawCombatEvents;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.event.WerewolfGameplayEvents;
import com.howlingwerewolf.world.VillageHunterSpawner;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void howling$beforeTick(CallbackInfo ci) {
        WerewolfGameplayEvents.playerTickPre((Player) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void howling$afterTick(CallbackInfo ci) {
        WerewolfGameplayEvents.playerTickPost((Player) (Object) this);
        if ((Object) this instanceof ServerPlayer player) {
            VillageHunterSpawner.playerTick(player);
            com.howlingwerewolf.hunter.ability.HunterAbilityService.tickJudgmentAura(player);
            com.howlingwerewolf.hunter.gear.HunterEquipmentEvents.enforceArmorTierAndSetBonus(player);
        }
    }

    @Inject(method = "attack", at = @At("HEAD"))
    private void howling$prepareClaws(Entity target, CallbackInfo ci) {
        ClawCombatEvents.prepareClawAttack((Player) (Object) this);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean howling$clawSwing(Entity target, DamageSource source, float damage, Operation<Boolean> original,
                                      @Local(index = 9) boolean critical) {
        return ClawCombatEvents.withClawSwing(target, source, critical, () -> original.call(target, source, damage));
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float howling$clawSpeed(float speed, BlockState state) {
        return ClawCombatEvents.toolClawBreakSpeed((Player) (Object) this, state, speed);
    }

    @ModifyReturnValue(method = "hasCorrectToolForDrops", at = @At("RETURN"))
    private boolean howling$harvest(boolean result, BlockState state) {
        return ClawCombatEvents.toolClawHarvestCheck((Player) (Object) this, state, result);
    }

    @ModifyExpressionValue(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float howling$finalDamage(float damage, @Local(argsOnly = true) DamageSource source, @Local(argsOnly = true) float originalAmount) {
        return WerewolfDamageEvents.finalizeDamage((Player) (Object) this, source, damage, originalAmount);
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void howling$recordDamage(Player player, float health, Operation<Void> original,
                                      @Share("howling$healthDamage") LocalFloatRef dealt) {
        float before = player.getHealth();
        original.call(player, health);
        if (player.getHealth() < before) dealt.set(before - player.getHealth());
    }

    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void howling$afterDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo ci,
                                     @Share("howling$healthDamage") LocalFloatRef dealt) {
        WerewolfDamageEvents.afterDamage((Player) (Object) this, source, dealt.get());
    }

    @Inject(method="readAdditionalSaveData",at=@At("TAIL"))
    private void howling$legacy(ValueInput input, CallbackInfo ci) {
        // Older Forge/NeoForge saves used this mirror. Fabric attachments remain authoritative.
        input.read("ForgeData", CompoundTag.CODEC).ifPresent(this::howling$restoreRoot);
        input.read("NeoForgeData", CompoundTag.CODEC).ifPresent(this::howling$restoreRoot);
    }
    @org.spongepowered.asm.mixin.Unique
    private void howling$restoreRoot(CompoundTag root) {
        var player=(Player)(Object)this;
        var data=WerewolfApi.get(player).orElseThrow();
        if (data.isDefaultState() && root.getCompound("PlayerPersisted").isPresent()) {
            player.setAttached(ModAttachments.LEGACY,root.copy());
            WerewolfPersistence.recoverIfFresh(player,data);
        }
    }
}

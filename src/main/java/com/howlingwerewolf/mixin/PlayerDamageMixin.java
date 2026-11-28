/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.combat.ClawCombatEvents;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
abstract class PlayerDamageMixin {
    @ModifyVariable(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At("HEAD"), argsOnly = true)
    private DamageSource howling$beastDamageSource(DamageSource source) {
        return WerewolfDamageEvents.beastMeleeSource((Player) (Object) this, source);
    }

    @Redirect(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean howling$scopeClawSwing(Entity target, DamageSource source, float amount) {
        return ClawCombatEvents.hurtPrimary(target, source, amount);
    }
}

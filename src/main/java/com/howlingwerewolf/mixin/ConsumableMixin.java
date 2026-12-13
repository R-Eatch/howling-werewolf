/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.form.InstinctService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
abstract class ConsumableMixin {
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void howling$calmOnFood(Level level, LivingEntity eater, ItemStack stack,
                                    CallbackInfoReturnable<ItemStack> cir) {
        InstinctService.eat(eater, stack);
    }
}

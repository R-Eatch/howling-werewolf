package com.howlingwerewolf.mixin;

import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    // The original call site is after vanilla's pickup delay and target-owner checks.
    @WrapOperation(method = "playerTouch", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean howling$pickup(Inventory inventory, ItemStack stack, Operation<Boolean> original,
                                   @Local(ordinal = 0) LocalIntRef pickedUpCount) {
        int before = stack.getCount();
        boolean added = WerewolfSurvivalRules.addPickup(inventory, stack, offered -> original.call(inventory, offered));
        int inserted = before - stack.getCount();
        if (added && inserted > 0) pickedUpCount.set(inserted);
        return added;
    }
}

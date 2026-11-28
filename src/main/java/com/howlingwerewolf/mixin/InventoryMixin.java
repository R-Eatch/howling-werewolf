package com.howlingwerewolf.mixin;

import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Inventory.class)
abstract class InventoryMixin {
    @ModifyReturnValue(method = "getFreeSlot", at = @At("RETURN"))
    private int howling$pickupFreeSlot(int slot) {
        return WerewolfSurvivalRules.unreservedFreeSlot((Inventory) (Object) this, slot);
    }

    @ModifyReturnValue(method = "getSlotWithRemainingSpace", at = @At("RETURN"))
    private int howling$pickupStackSlot(int slot, ItemStack incoming) {
        return WerewolfSurvivalRules.unreservedStackSlot((Inventory) (Object) this, slot, incoming);
    }
}

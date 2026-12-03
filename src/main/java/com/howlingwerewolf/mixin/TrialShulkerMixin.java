/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Shulker.class)
abstract class TrialShulkerMixin {
    @WrapOperation(method = "teleportSomewhere", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/border/WorldBorder;isWithinBounds(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean howling$keepTrialShulkerInsideWard(WorldBorder border, BlockPos pos, Operation<Boolean> original) {
        return original.call(border, pos)
                && StageTrialEncounters.allowsTeleport((Shulker) (Object) this, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }
}

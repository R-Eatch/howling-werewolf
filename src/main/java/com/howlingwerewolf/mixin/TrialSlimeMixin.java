/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Slime.class)
abstract class TrialSlimeMixin {
    @WrapOperation(method = "remove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean howling$trackSplitMagmaCube(Level level, Entity child, Operation<Boolean> original) {
        if (!((Object) this instanceof MagmaCube parent) || !(child instanceof MagmaCube magma)
                || !(level instanceof ServerLevel server) || !StageTrialEncounters.isTrialMob(parent)) {
            return original.call(level, child);
        }
        var altar = StageTrialEncounters.prepareSplitChild(parent, magma, server);
        if (altar == null || !original.call(level, child)) return false;
        altar.addStageMob(child.getUUID());
        return true;
    }
}

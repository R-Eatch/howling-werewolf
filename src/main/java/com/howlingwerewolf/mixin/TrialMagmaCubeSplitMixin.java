/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Slime.class)
abstract class TrialMagmaCubeSplitMixin {
    @Redirect(method = "remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean howlingwerewolf$spawnTrackedChild(Level level, Entity child) {
        if ((Object) this instanceof MagmaCube parent && child instanceof MagmaCube cube
                && level instanceof ServerLevel server && StageTrialEncounters.isTrialMob(parent)
                && !StageTrialEncounters.prepareMagmaCubeChild(parent, cube, server)) {
            return false;
        }
        return level.addFreshEntity(child);
    }
}

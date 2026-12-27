/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.howlingwerewolf.hunter.siege.VillageSiegeManager;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class TrialMobDimensionMixin {
    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/world/entity/Entity;", at = @At("HEAD"), cancellable = true)
    private void howling$stayInTrialDimension(TeleportTransition transition, CallbackInfoReturnable<Entity> cir) {
        Entity entity = (Entity) (Object) this;
        if (transition.newLevel() != entity.level()
                && (StageTrialEncounters.isTrialMob(entity) || HunterTrialManager.keepsInDimension(entity)
                    || HunterAlphaTrialManager.keepsInDimension(entity) || VillageSiegeManager.keepsInDimension(entity))) {
            cir.setReturnValue(null);
        }
    }
}

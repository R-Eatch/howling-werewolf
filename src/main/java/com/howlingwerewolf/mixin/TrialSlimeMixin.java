/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractCubeMob.class)
abstract class TrialSlimeMixin {
    @WrapOperation(method = "remove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/cubemob/AbstractCubeMob;convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;"))
    private <T extends Mob> Mob howling$trackSplitMagmaCube(AbstractCubeMob cube, EntityType<T> type,
            ConversionParams params, EntitySpawnReason reason, ConversionParams.AfterConversion<T> setup,
            Operation<Mob> original) {
        if (!(cube instanceof MagmaCube parent) || !(cube.level() instanceof ServerLevel level)
                || !StageTrialEncounters.isTrialMob(parent)) return original.call(cube, type, params, reason, setup);

        var altar = StageTrialEncounters.activeAltar(parent, level);
        if (altar == null) return null;
        ConversionParams.AfterConversion<T> trialSetup = child -> {
            setup.finalizeConversion(child);
            StageTrialEncounters.prepareSplitChild(parent, (MagmaCube) child, altar);
        };
        Mob child = original.call(cube, type, params, reason, trialSetup);
        if (child != null && level.getEntity(child.getUUID()) == child) altar.addStageMob(child.getUUID());
        return child;
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.entity.CompanionBeds;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BedBlock.class)
abstract class CompanionBedUseMixin {
    // Vanilla has resolved the bed head and entered the occupied branch after normal interaction checks.
    @Inject(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/BedBlock;kickVillagerOutOfBed(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"),
            cancellable = true)
    private void howlingwerewolf$yieldCompanionBed(BlockState state, Level level, BlockPos headPos,
                                                  Player player, InteractionHand hand, BlockHitResult hit,
                                                  CallbackInfoReturnable<InteractionResult> result) {
        if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator()
                || !(level instanceof ServerLevel serverLevel)) return;
        var occupants = level.getEntitiesOfClass(WerewolfCompanionEntity.class, new AABB(headPos),
                companion -> companion.isAlive() && companion.getSleepingPos().map(headPos::equals).orElse(false));
        if (occupants.isEmpty()) {
            if (!CompanionBeds.hasStaleOccupancy(serverLevel, headPos)) return;
            level.setBlock(headPos, level.getBlockState(headPos).setValue(BedBlock.OCCUPIED, false), Block.UPDATE_ALL);
        } else {
            occupants.forEach(companion -> companion.yieldBedTo(player, headPos));
        }
        serverPlayer.startSleepInBed(headPos).ifLeft(problem -> {
            if (problem.getMessage() != null) player.displayClientMessage(problem.getMessage(), true);
        });
        result.setReturnValue(InteractionResult.SUCCESS);
    }
}

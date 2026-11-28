/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

public final class CompanionBeds {
    /** A bed can outlive its non-saving companion. Wait for the chunk's saved occupants first. */
    public static boolean hasStaleOccupancy(ServerLevel level, BlockPos headPos) {
        return level.areEntitiesLoaded(ChunkPos.asLong(headPos))
                && level.getEntitiesOfClass(LivingEntity.class, new AABB(headPos),
                        entity -> entity.getSleepingPos().map(headPos::equals).orElse(false)).isEmpty();
    }

    private CompanionBeds() {}
}

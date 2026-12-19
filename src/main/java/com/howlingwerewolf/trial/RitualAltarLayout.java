/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial;

import com.howlingwerewolf.content.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Physical layout only. Looking up the four stands never loads chunks or checks recipes. */
public final class RitualAltarLayout {
    public static final int OUTER_DISTANCE = 3;
    public static final List<BlockPos> OUTER_OFFSETS = List.of(
            new BlockPos(0, 0, -OUTER_DISTANCE), new BlockPos(OUTER_DISTANCE, 0, 0),
            new BlockPos(0, 0, OUTER_DISTANCE), new BlockPos(-OUTER_DISTANCE, 0, 0));

    public static List<RitualAltarBlockEntity> findOuterAltars(ServerLevel level, BlockPos center) {
        List<RitualAltarBlockEntity> altars = new ArrayList<>(OUTER_OFFSETS.size());
        for (BlockPos offset : OUTER_OFFSETS) {
            BlockPos pos = center.offset(offset);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(ModBlocks.RITUAL_ALTAR.get())
                    || !(level.getBlockEntity(pos) instanceof RitualAltarBlockEntity altar)) return List.of();
            altars.add(altar);
        }
        return altars;
    }

    private RitualAltarLayout() {}
}

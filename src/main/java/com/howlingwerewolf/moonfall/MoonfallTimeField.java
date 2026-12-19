/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Local time is selective. Never re-enter the level ticker, AI, fluids, redstone or arbitrary machines. */
final class MoonfallTimeField {
    private static final int RADIUS = 12;
    private final List<BlockPos> plants = new ArrayList<>();
    private final List<BlockPos> hearths = new ArrayList<>();
    private int plantIndex;
    private int hearthIndex;
    private boolean scanned;

    void tick(ServerLevel level, BlockPos center, long age, long advance) {
        if (!level.hasChunkAt(center)) return;
        if (!scanned || age % 40 == 0) survey(level, center);
        if (advance <= 1) return;

        // A normal random tick samples one cell in 4096 per attempt. Bound the work even in a
        // dense farm or with a very high randomTickSpeed. Keep the world's zero setting intact.
        int rate = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        double chance = (advance - 1) * (double) rate / 4096;
        for (int i = 0; i < Math.min(96, plants.size()); i++) {
            if (plantIndex >= plants.size()) plantIndex = 0;
            BlockPos pos = plants.get(plantIndex++);
            if (level.getRandom().nextDouble() >= chance * strength(center, pos) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (plant(state) && level.hasChunksAt(pos.offset(-8, 0, -8), pos.offset(8, 0, 8))) {
                state.randomTick(level, pos, level.getRandom());
            }
        }

        // Only lit vanilla furnaces. The original ticker pays for fuel, recipes, XP and outputs.
        for (int i = 0; i < Math.min(12, hearths.size()); i++) {
            if (hearthIndex >= hearths.size()) hearthIndex = 0;
            BlockPos pos = hearths.get(hearthIndex++);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace)) continue;
            int extra = (int) Math.ceil(Math.min(20, Math.sqrt(advance - 1)) * strength(center, pos));
            for (int k = 0; k < extra && !furnace.isRemoved(); k++) {
                BlockState state = level.getBlockState(pos);
                if (!hearth(state) || !state.getValue(AbstractFurnaceBlock.LIT)) break;
                AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            }
        }
    }

    private void survey(ServerLevel level, BlockPos center) {
        plants.clear();
        hearths.clear();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -5, -RADIUS), center.offset(RADIUS, 5, RADIUS))) {
            if (pos.distSqr(center) > RADIUS * RADIUS || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (plant(state)) plants.add(pos.immutable());
            else if (hearth(state)) hearths.add(pos.immutable());
        }
        scanned = true;
    }

    private static double strength(BlockPos center, BlockPos pos) {
        return 1 - .78 * pos.distSqr(center) / (RADIUS * RADIUS);
    }

    private static boolean hearth(BlockState state) {
        return state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER);
    }

    private static boolean plant(BlockState state) {
        return state.isRandomlyTicking() && (state.getBlock() instanceof CropBlock
                || state.getBlock() instanceof SaplingBlock || state.is(Blocks.SUGAR_CANE)
                || state.is(Blocks.NETHER_WART) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.COCOA) || state.is(Blocks.BAMBOO) || state.is(Blocks.CACTUS));
    }
}

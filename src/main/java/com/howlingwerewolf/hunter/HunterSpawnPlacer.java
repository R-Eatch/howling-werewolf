/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared 4-tier surface spawn placement for Silver-Oath Hunter contract trials and Village Wolf Sieges.
 *
 * <p>Prevents werewolves and allied hunters from spawning atop or inside trees, on pitched roofs/fences,
 * underwater, or inside shallow caves/closed houses whenever valid surface ground exists:
 * <ol>
 *   <li><b>Pass 1 (Open-Sky Natural Ground)</b>: true sky-visible walkable ground (prefers near-ground elevation
 *       first so flat village rooftops are avoided; excludes leaves, logs, stairs, slabs, fences, walls,
 *       liquids, hazards, and 1x1 trapped pockets).</li>
 *   <li><b>Pass 2 (Under-Canopy Forest Floor)</b>: scans downward exclusively through tree canopy blocks
 *       (leaves/logs/giant mushrooms/foliage, never stone/planks roofs or cave ceilings) to place mobs on
 *       real forest ground with full scaled-AABB headroom and walkable exits.</li>
 *   <li><b>Pass 3 (Relaxed Hilly / Village Surface)</b>: expands vertical tolerance and permits stairs/slabs
 *       as surface terraces while still strictly rejecting leaves, logs, fences, walls, liquids, and hazards,
 *       backed by deterministic ring sweeps.</li>
 *   <li><b>Pass 4 (Emergency Fallback)</b>: for Village Sieges, falls back cleanly onto/around the Village Bell
 *       center ({@code center} / {@code center.above()}); for Contract Trials (e.g. underground caves), spirals
 *       outward around {@code center}.</li>
 * </ol>
 */
public final class HunterSpawnPlacer {
    private static final int MAX_CANOPY_SCAN_DEPTH = 32;
    private static final int RING_SWEEP_STEPS = 24;
    private static final Direction[] CARDINALS = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final int[] NEIGHBOR_DY = {0, 1, -1};
    private static final int[] FALLBACK_DY = {0, 1, -1, 2, -2, 3, -3, 4, -4};

    /**
     * Places {@code mob} around {@code center} using the 4-tier surface algorithm.
     * Call AFTER applying entity scale and {@link Mob#refreshDimensions()} so collision checks use final bounds.
     */
    public static boolean placeMob(ServerLevel level, BlockPos center, Mob mob,
                                   double minDist, double maxDist,
                                   int maxSurfaceDy, int relaxedSurfaceDy,
                                   double waveBaseAngle, int slotIndex, int slotCount,
                                   boolean allowCenterTopFallback) {
        RandomSource rng = level.getRandom();
        double sectorAngle = sectorAngle(waveBaseAngle, slotIndex, slotCount);
        double sectorHalf = Mth.PI / Math.max(2, slotCount);
        double innerMin = Math.max(3.5D, minDist * 0.5D);
        double midDist = (minDist + maxDist) * 0.5D;

        // Pass 1A: Open-sky natural ground near street/arena elevation (strongly avoids flat village rooftops).
        int streetDy = Math.min(3, maxSurfaceDy);
        if (tryRandomBand(level, center, mob, minDist, maxDist, 16, sectorAngle, sectorHalf,
                false, true, 2, streetDy, rng)) {
            return true;
        }
        // Pass 1B: Open-sky natural ground within full maxSurfaceDy across outer band, inner band, and ring sweep.
        if (tryRandomBand(level, center, mob, minDist, maxDist, 24, sectorAngle, sectorHalf,
                false, true, 2, maxSurfaceDy, rng)) {
            return true;
        }
        if (tryRandomBand(level, center, mob, innerMin, minDist, 16, sectorAngle, sectorHalf,
                false, true, 2, maxSurfaceDy, rng)) {
            return true;
        }
        if (tryDeterministicRing(level, center, mob, midDist, sectorAngle, false, true, 2, maxSurfaceDy)
                || tryDeterministicRing(level, center, mob, minDist, sectorAngle, false, true, 2, maxSurfaceDy)) {
            return true;
        }

        // Pass 2: Under-canopy forest floor (dense forests / dark oak / taiga) — never pierces stone/wood roofs.
        if (tryRandomBand(level, center, mob, minDist, maxDist, 28, sectorAngle, sectorHalf,
                true, true, 2, maxSurfaceDy, rng)) {
            return true;
        }
        if (tryRandomBand(level, center, mob, innerMin, minDist, 16, sectorAngle, sectorHalf,
                true, true, 2, maxSurfaceDy, rng)) {
            return true;
        }
        if (tryDeterministicRing(level, center, mob, midDist, sectorAngle, true, true, 2, maxSurfaceDy)
                || tryDeterministicRing(level, center, mob, minDist, sectorAngle, true, true, 2, maxSurfaceDy)) {
            return true;
        }

        // Pass 3: Relaxed hilly/terraced surface (expanded vertical span & allows stairs/slabs, still no trees/liquids).
        if (tryRandomBand(level, center, mob, minDist, maxDist, 20, sectorAngle, sectorHalf,
                false, false, 1, relaxedSurfaceDy, rng)
                || tryRandomBand(level, center, mob, minDist, maxDist, 20, sectorAngle, sectorHalf,
                        true, false, 1, relaxedSurfaceDy, rng)
                || tryRandomBand(level, center, mob, innerMin, minDist, 14, sectorAngle, sectorHalf,
                        false, false, 1, relaxedSurfaceDy, rng)
                || tryRandomBand(level, center, mob, innerMin, minDist, 14, sectorAngle, sectorHalf,
                        true, false, 1, relaxedSurfaceDy, rng)) {
            return true;
        }
        double[] sweepRadii = {midDist, minDist, innerMin};
        for (double r : sweepRadii) {
            if (tryDeterministicRing(level, center, mob, r, sectorAngle, false, false, 1, relaxedSurfaceDy)
                    || tryDeterministicRing(level, center, mob, r, sectorAngle, true, false, 1, relaxedSurfaceDy)) {
                return true;
            }
        }

        // Pass 4: Emergency fallback (Village Siege -> Village Bell center; Contract Trials -> spiral around center).
        return tryEmergencyFallback(level, center, mob, allowCenterTopFallback, rng.nextFloat() * 360.0F);
    }

    /** Computes evenly distributed sector angles around a full circle for wave members. */
    public static double sectorAngle(double baseAngle, int slotIndex, int slotCount) {
        int count = Math.max(1, slotCount);
        int idx = Math.floorMod(slotIndex, count);
        double raw = baseAngle + (idx * (double) Mth.TWO_PI / count);
        double wrapped = raw % (double) Mth.TWO_PI;
        return wrapped < 0.0D ? wrapped + Mth.TWO_PI : wrapped;
    }

    /** Classifies blocks that belong to tree canopies / trunks / giant mushrooms and must never be stood on. */
    public static boolean isTreeCanopyBlock(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.is(Blocks.MANGROVE_ROOTS)
                || state.is(Blocks.MUDDY_MANGROVE_ROOTS)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM);
    }

    /** Classifies hazardous ground or body-overlapping blocks that must not be chosen for spawning. */
    public static boolean isHazardBlock(BlockState state) {
        return state.is(BlockTags.FIRE)
                || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.WITHER_ROSE);
    }

    private static boolean tryRandomBand(ServerLevel level, BlockPos center, Mob mob,
                                         double minDist, double maxDist, int attempts,
                                         double sectorAngle, double sectorHalf,
                                         boolean underCanopy, boolean strictFloor,
                                         int requiredExits, int maxDy, RandomSource rng) {
        if (maxDist <= minDist) return false;
        int sectorAttempts = attempts / 2;
        for (int i = 0; i < attempts; i++) {
            double angle = i < sectorAttempts
                    ? sectorAngle + (rng.nextDouble() * 2.0D - 1.0D) * sectorHalf
                    : rng.nextDouble() * Mth.TWO_PI;
            double dist = minDist + rng.nextDouble() * (maxDist - minDist);
            int sx = Mth.floor(center.getX() + 0.5D + Math.cos(angle) * dist);
            int sz = Mth.floor(center.getZ() + 0.5D + Math.sin(angle) * dist);
            if (trySurfaceColumn(level, center, mob, sx, sz, underCanopy, strictFloor, requiredExits, maxDy)) {
                return true;
            }
        }
        return false;
    }

    private static boolean tryDeterministicRing(ServerLevel level, BlockPos center, Mob mob,
                                                double radius, double startAngle,
                                                boolean underCanopy, boolean strictFloor,
                                                int requiredExits, int maxDy) {
        for (int i = 0; i < RING_SWEEP_STEPS; i++) {
            double angle = startAngle + (i * (double) Mth.TWO_PI / RING_SWEEP_STEPS);
            int sx = Mth.floor(center.getX() + 0.5D + Math.cos(angle) * radius);
            int sz = Mth.floor(center.getZ() + 0.5D + Math.sin(angle) * radius);
            if (trySurfaceColumn(level, center, mob, sx, sz, underCanopy, strictFloor, requiredExits, maxDy)) {
                return true;
            }
        }
        return false;
    }

    private static boolean trySurfaceColumn(ServerLevel level, BlockPos center, Mob mob, int x, int z,
                                            boolean underCanopy, boolean strictFloor,
                                            int requiredExits, int maxDy) {
        int groundY = findNaturalGroundY(level, center.getY(), x, z, underCanopy);
        if (groundY == Integer.MIN_VALUE) return false;
        if (Math.abs(groundY - center.getY()) > maxDy) return false;
        float yaw = yawToward(x + 0.5D, z + 0.5D, center.getX() + 0.5D, center.getZ() + 0.5D);
        return tryPlaceAt(level, mob, x, groundY, z, yaw, strictFloor, requiredExits);
    }

    /**
     * Locates the natural surface Y at column {@code (x, z)}.
     * <ul>
     *   <li>When {@code underCanopy == false}: requires true open sky ({@code canSeeSky}) above the first
     *       non-herbaceous surface block.</li>
     *   <li>When {@code underCanopy == true}: descends strictly through air, herbaceous foliage, and tree
     *       canopy blocks (leaves/logs/mushrooms) without ever passing through stone/plank roofs or cave ceilings,
     *       returning the real forest floor beneath the canopy.</li>
     * </ul>
     */
    private static int findNaturalGroundY(ServerLevel level, int refY, int x, int z, boolean underCanopy) {
        BlockPos probe = new BlockPos(x, refY, z);
        if (!level.hasChunkAt(probe) || !level.getWorldBorder().isWithinBounds(probe)) return Integer.MIN_VALUE;

        int minY = level.getMinBuildHeight() + 2;
        int maxY = level.getMaxBuildHeight() - 3;
        int topY = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), maxY);
        if (topY <= minY) return Integer.MIN_VALUE;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, topY, z);
        if (!underCanopy) {
            int limit = Math.max(minY, topY - 8);
            while (cursor.getY() > limit) {
                cursor.setY(cursor.getY() - 1);
                BlockState state = level.getBlockState(cursor);
                if (!isAirOrHerbaceous(level, cursor, state)) {
                    int feetY = cursor.getY() + 1;
                    BlockPos feet = new BlockPos(x, feetY, z);
                    return level.canSeeSky(feet) ? feetY : Integer.MIN_VALUE;
                }
            }
            return Integer.MIN_VALUE;
        }

        // Under-canopy scan: descend only while seeing air/foliage or tree canopy blocks.
        boolean seenCanopy = false;
        int limit = Math.max(minY, topY - MAX_CANOPY_SCAN_DEPTH);
        while (cursor.getY() > limit) {
            cursor.setY(cursor.getY() - 1);
            BlockState state = level.getBlockState(cursor);
            if (isTreeCanopyBlock(state)) {
                seenCanopy = true;
                continue;
            }
            if (isAirOrHerbaceous(level, cursor, state)) {
                continue;
            }
            // Hit the first non-canopy solid or liquid block (either true ground, water, or a non-tree roof).
            return seenCanopy ? cursor.getY() + 1 : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean tryPlaceAt(ServerLevel level, Mob mob, int x, int y, int z, float yaw,
                                      boolean strictFloor, int requiredExits) {
        if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 3) return false;
        BlockPos feet = new BlockPos(x, y, z);
        if (!level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)) return false;

        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (!isValidWalkableFloor(level, below, floor, strictFloor)) return false;
        if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(below).isEmpty()) return false;

        mob.moveTo(x + 0.5D, y + 0.01D, z + 0.5D, yaw, 0.0F);
        AABB bounds = mob.getBoundingBox();
        if (!level.noCollision(mob) || level.containsAnyLiquid(bounds) || touchesTrappingBlock(level, bounds)) {
            return false;
        }
        if (!level.isUnobstructed(mob, Shapes.create(bounds))) {
            return false;
        }
        return requiredExits <= 0 || hasWalkableExits(level, feet, requiredExits);
    }

    private static boolean isValidWalkableFloor(ServerLevel level, BlockPos below, BlockState floor, boolean strictFloor) {
        if (floor.isAir() || isTreeCanopyBlock(floor) || isHazardBlock(floor)) return false;
        if (!level.getFluidState(below).isEmpty()) return false;
        if (floor.is(BlockTags.FENCES) || floor.is(BlockTags.FENCE_GATES) || floor.is(BlockTags.WALLS)
                || floor.is(BlockTags.DOORS) || floor.is(BlockTags.TRAPDOORS)
                || floor.is(Blocks.IRON_BARS) || floor.is(Blocks.BELL) || floor.is(Blocks.GLASS)) {
            return false;
        }
        if (strictFloor && (floor.is(BlockTags.STAIRS) || floor.is(BlockTags.SLABS))) {
            return false;
        }
        VoxelShape shape = floor.getCollisionShape(level, below);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.5D;
    }

    private static boolean isAirOrHerbaceous(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) return true;
        if (!state.getFluidState().isEmpty() || isTreeCanopyBlock(state) || isHazardBlock(state)) return false;
        return state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean touchesTrappingBlock(ServerLevel level, AABB bounds) {
        int minX = Mth.floor(bounds.minX + 1.0E-4D);
        int maxX = Mth.floor(bounds.maxX - 1.0E-4D);
        int minY = Mth.floor(bounds.minY + 1.0E-4D);
        int maxY = Mth.floor(bounds.maxY - 1.0E-4D);
        int minZ = Mth.floor(bounds.minZ + 1.0E-4D);
        int maxZ = Mth.floor(bounds.maxZ - 1.0E-4D);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (isTreeCanopyBlock(state) || isHazardBlock(state) || state.is(Blocks.COBWEB)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Ensures at least {@code requiredExits} cardinal neighbors have walkable ground & 2-block passable headroom. */
    private static boolean hasWalkableExits(ServerLevel level, BlockPos feet, int requiredExits) {
        int exits = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Direction dir : CARDINALS) {
            int nx = feet.getX() + dir.getStepX();
            int nz = feet.getZ() + dir.getStepZ();
            for (int dy : NEIGHBOR_DY) {
                int ny = feet.getY() + dy;
                cursor.set(nx, ny - 1, nz);
                BlockState floor = level.getBlockState(cursor);
                if (!isValidWalkableFloor(level, cursor, floor, false)) continue;

                cursor.set(nx, ny, nz);
                BlockState body0 = level.getBlockState(cursor);
                if (!isAirOrHerbaceous(level, cursor, body0)) continue;

                cursor.set(nx, ny + 1, nz);
                BlockState body1 = level.getBlockState(cursor);
                if (!isAirOrHerbaceous(level, cursor, body1)) continue;

                exits++;
                if (exits >= requiredExits) return true;
                break;
            }
        }
        return false;
    }

    private static boolean tryEmergencyFallback(ServerLevel level, BlockPos center, Mob mob,
                                                boolean allowCenterTopFallback, float yaw) {
        if (allowCenterTopFallback) {
            // Village Siege fallback: allow landing cleanly right on or atop the Village Bell center first.
            if (tryEmergencyAt(level, mob, center.getX(), center.getY(), center.getZ(), yaw, true)) return true;
            if (tryEmergencyAt(level, mob, center.getX(), center.getY() + 1, center.getZ(), yaw, true)) return true;
        }
        // Underground / enclosed arena spiral around center (prefer clean non-tree non-liquid floor first).
        for (BlockPos col : BlockPos.spiralAround(center, 5, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(col) || !level.getWorldBorder().isWithinBounds(col)) continue;
            for (int dy : FALLBACK_DY) {
                if (tryPlaceAt(level, mob, col.getX(), center.getY() + dy, col.getZ(), yaw, false, 0)) {
                    return true;
                }
            }
        }
        // Last resort: any collision-free non-lava supported spot near center (or center itself).
        for (BlockPos col : BlockPos.spiralAround(center, 4, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(col) || !level.getWorldBorder().isWithinBounds(col)) continue;
            for (int dy : FALLBACK_DY) {
                if (tryEmergencyAt(level, mob, col.getX(), center.getY() + dy, col.getZ(), yaw, allowCenterTopFallback)) {
                    return true;
                }
            }
        }
        return tryEmergencyAt(level, mob, center.getX(), center.getY(), center.getZ(), yaw, true);
    }

    private static boolean tryEmergencyAt(ServerLevel level, Mob mob, int x, int y, int z, float yaw, boolean allowBellFloor) {
        if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 3) return false;
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        if (floor.getCollisionShape(level, below).isEmpty()) return false;
        if (!allowBellFloor && floor.is(Blocks.BELL)) return false;
        if (level.getFluidState(pos).is(FluidTags.LAVA) || level.getFluidState(below).is(FluidTags.LAVA)) return false;
        mob.moveTo(x + 0.5D, y + 0.01D, z + 0.5D, yaw, 0.0F);
        return level.noCollision(mob);
    }

    private static float yawToward(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        if (dx * dx + dz * dz < 1.0E-6D) return 0.0F;
        return (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
    }

    private HunterSpawnPlacer() {}
}

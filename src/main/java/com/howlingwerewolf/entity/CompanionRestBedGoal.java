/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.entity;

import net.minecraft.world.level.ChunkPos;
import java.util.Map;
import java.util.HashMap;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.companion.CompanionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps a resting companion standing by during normal daytime, and sends it to a nearby free bed
 * whenever the player could normally sleep (nighttime or thunderstorms, respecting full-moon config).
 */
final class CompanionRestBedGoal extends Goal {
    static final int HORIZONTAL_RADIUS = 16;
    static final int VERTICAL_RADIUS = 4;
    private static final int SCAN_INTERVAL_TICKS = 40;
    private static final int WALK_TIMEOUT_TICKS = 240;
    private static final double WALK_SPEED = 0.85D;
    private static final double OWNER_DIALOGUE_RANGE_SQR = 24.0D * 24.0D;
    private static final double BED_REACH_HEAD_SQR = 2.25D * 2.25D;
    private static final double BED_REACH_FOOT_SQR = 1.65D * 1.65D;

    private final WerewolfCompanionEntity mob;
    @Nullable private BlockPos targetBed;
    private int scanCooldown;
    private int walkTicks;
    private boolean saidSleepThisPeriod;
    private boolean sleepingByGoal;
    private final Set<BlockPos> yieldedBeds = new HashSet<>();

    CompanionRestBedGoal(WerewolfCompanionEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    /** Matches vanilla player sleep hours: bed-capable dimension, night or thunderstorm, plus full-moon config. */
    private boolean isBedtime(ServerLevel level) {
        if (!level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, mob.blockPosition()).canSleep(level)) return false;
        if (HWConfig.PREVENT_FULL_MOON_SLEEP.get()
                && level.dimension() == Level.OVERWORLD
                && level.environmentAttributes().getDimensionValue(EnvironmentAttributes.MOON_PHASE)
                == net.minecraft.world.level.MoonPhase.FULL_MOON
                && Math.floorMod(level.getOverworldClockTime(), 24000L) >= 12000L) {
            return false;
        }
        return true;
    }

    @Nullable BlockPos claimedBed() {
        if (!mob.isResting()) return null;
        if (mob.isSleeping()) return mob.getSleepingPos().orElse(targetBed);
        return targetBed;
    }

    void markYieldedBed(BlockPos headPos) {
        yieldedBeds.add(headPos.immutable());
        if (headPos.equals(targetBed)) targetBed = null;
        sleepingByGoal = false;
        walkTicks = 0;
        scanCooldown = 20;
    }

    void clearTarget() {
        targetBed = null;
        walkTicks = 0;
        sleepingByGoal = false;
    }

    void resetSleepPeriodIfAwakeTime(ServerLevel level) {
        if ((saidSleepThisPeriod || !yieldedBeds.isEmpty()) && !isBedtime(level)) resetSleepPeriod();
    }

    private void resetSleepPeriod() {
        yieldedBeds.clear();
        saidSleepThisPeriod = false;
    }

    void onHurtWhileResting() {
        sleepingByGoal = false;
        targetBed = null;
        walkTicks = 0;
        scanCooldown = Math.max(scanCooldown, 100);
    }

    @Override public boolean canUse() { return mob.isResting(); }

    @Override public boolean canContinueToUse() { return mob.isResting(); }

    @Override public void start() {
        mob.setTarget(null);
        mob.setAggressive(false);
        mob.getNavigation().stop();
        targetBed = null;
        walkTicks = 0;
        scanCooldown = Math.floorMod(mob.getId(), SCAN_INTERVAL_TICKS);
    }

    @Override public void stop() {
        targetBed = null;
        walkTicks = 0;
        sleepingByGoal = false;
        mob.getNavigation().stop();
        if (mob.isSleeping()) mob.stopSleeping();
    }

    @Override public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        mob.setTarget(null);
        mob.setAggressive(false);

        if (!isBedtime(level)) {
            resetSleepPeriod();
            if (targetBed != null) {
                targetBed = null;
                walkTicks = 0;
                mob.getNavigation().stop();
            }
            if (mob.isSleeping()) {
                boolean naturalWake = sleepingByGoal
                        && mob.getSleepingPos().map(pos -> isBedHead(level, pos)).orElse(false);
                sleepingByGoal = false;
                mob.stopSleeping();
                mob.getNavigation().stop();
                if (naturalWake) sayToNearbyOwner(level, "sleep_wake");
            } else {
                sleepingByGoal = false;
                if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
            }
            return;
        }

        if (mob.isSleeping()) {
            boolean bedIntact = mob.getSleepingPos()
                    .filter(level::hasChunkAt)
                    .map(pos -> isBedHead(level, pos))
                    .orElse(false);
            if (!bedIntact) {
                sleepingByGoal = false;
                mob.stopSleeping();
                targetBed = null;
                scanCooldown = 20;
            } else {
                mob.getNavigation().stop();
            }
            return;
        }

        if (sleepingByGoal) {
            // Woken up externally during bedtime (for example, by damage).
            sleepingByGoal = false;
            targetBed = null;
            scanCooldown = Math.max(scanCooldown, 100);
        }

        if (targetBed != null) {
            if (!isUsableFreeBed(level, targetBed)) {
                targetBed = null;
                walkTicks = 0;
                mob.getNavigation().stop();
                scanCooldown = 10;
                return;
            }
            if (canDirectlyReachBed(level, targetBed)) {
                enterBed(level, targetBed);
                return;
            }
            walkTicks++;
            if (walkTicks > WALK_TIMEOUT_TICKS) {
                targetBed = null;
                walkTicks = 0;
                mob.getNavigation().stop();
                scanCooldown = SCAN_INTERVAL_TICKS;
                return;
            }
            if (mob.getNavigation().isDone() || walkTicks % 20 == 0) {
                Path path = createBedPath(level, targetBed);
                if (path == null) {
                    targetBed = null;
                    walkTicks = 0;
                    mob.getNavigation().stop();
                    scanCooldown = SCAN_INTERVAL_TICKS;
                } else {
                    mob.getNavigation().moveTo(path, WALK_SPEED);
                }
            }
            return;
        }

        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        if (--scanCooldown > 0) return;
        scanCooldown = SCAN_INTERVAL_TICKS;
        findAndStartBedApproach(level);
    }

    private void enterBed(ServerLevel level, BlockPos bedHead) {
        mob.getNavigation().stop();
        targetBed = null;
        walkTicks = 0;
        mob.startSleeping(bedHead);
        if (mob.isSleeping()) {
            sleepingByGoal = true;
            if (!saidSleepThisPeriod) {
                saidSleepThisPeriod = true;
                sayToNearbyOwner(level, "sleep_start");
            }
        }
    }

    private void findAndStartBedApproach(ServerLevel level) {
        BlockPos origin = mob.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        Set<BlockPos> claimedBeds = new HashSet<>();
        for (WerewolfCompanionEntity other : CompanionSavedData.get(level.getServer()).activeEntities()) {
            if (other == mob || !other.isAlive() || other.level() != level) continue;
            BlockPos claimed = other.claimedBed();
            if (claimed != null) claimedBeds.add(claimed);
        }
        Map<Long, Boolean> loadedChunks = new HashMap<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minY = Math.max(level.getMinY(), origin.getY() - VERTICAL_RADIUS);
        int maxY = Math.min(level.getMaxY(), origin.getY() + VERTICAL_RADIUS);
        for (int dx = -HORIZONTAL_RADIUS; dx <= HORIZONTAL_RADIUS; dx++) {
            for (int dz = -HORIZONTAL_RADIUS; dz <= HORIZONTAL_RADIUS; dz++) {
                if (dx * dx + dz * dz > HORIZONTAL_RADIUS * HORIZONTAL_RADIUS) continue;
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                long chunk = ChunkPos.pack(x >> 4, z >> 4);
                if (!loadedChunks.computeIfAbsent(chunk, ignored -> level.hasChunkAt(cursor.set(x, origin.getY(), z)))) continue;
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    if (!claimedBeds.contains(cursor) && isFreeBed(level, cursor)) {
                        candidates.add(cursor.immutable());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;
        candidates.sort(Comparator.comparingDouble(origin::distSqr));
        for (BlockPos candidate : candidates) {
            if (!isUsableFreeBed(level, candidate)) continue;
            if (canDirectlyReachBed(level, candidate)) {
                enterBed(level, candidate);
                return;
            }
            Path path = createBedPath(level, candidate);
            if (path != null) {
                targetBed = candidate;
                walkTicks = 0;
                mob.getNavigation().moveTo(path, WALK_SPEED);
                return;
            }
        }
    }

    private boolean isBedHead(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD;
    }

    private boolean isUsableFreeBed(ServerLevel level, BlockPos headPos) {
        return level.hasChunkAt(headPos) && isFreeBed(level, headPos) && !isClaimedByAnotherCompanion(level, headPos);
    }

    private boolean isFreeBed(ServerLevel level, BlockPos headPos) {
        BlockState state = level.getBlockState(headPos);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD
                || yieldedBeds.contains(headPos)
                || state.getValue(BedBlock.OCCUPIED) && !CompanionBeds.hasStaleOccupancy(level, headPos)) {
            return false;
        }
        return true;
    }

    private boolean isClaimedByAnotherCompanion(ServerLevel level, BlockPos headPos) {
        CompanionSavedData data = CompanionSavedData.get(level.getServer());
        for (WerewolfCompanionEntity other : data.activeEntities()) {
            if (other == mob || !other.isAlive() || other.level() != level) continue;
            BlockPos claimed = other.claimedBed();
            if (headPos.equals(claimed)) return true;
        }
        return false;
    }

    private boolean canDirectlyReachBed(ServerLevel level, BlockPos headPos) {
        if (Math.abs(mob.getY() - headPos.getY()) > 1.5D) return false;
        BlockState state = level.getBlockState(headPos);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD) return false;
        BlockPos footPos = headPos.relative(state.getValue(BedBlock.FACING).getOpposite());
        double distHead = mob.distanceToSqr(Vec3.atCenterOf(headPos));
        double distFoot = mob.distanceToSqr(Vec3.atCenterOf(footPos));
        if (distHead > BED_REACH_HEAD_SQR && distFoot > BED_REACH_FOOT_SQR) return false;
        // Require unobstructed line from eye to bed center so a companion cannot sleep through a solid wall.
        Vec3 targetPoint = distHead <= BED_REACH_HEAD_SQR ? Vec3.atCenterOf(headPos) : Vec3.atCenterOf(footPos);
        BlockHitResult hit = level.clip(new ClipContext(
                mob.getEyePosition(), targetPoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        if (hit.getType() == HitResult.Type.MISS) return true;
        BlockPos hitPos = hit.getBlockPos();
        return hitPos.equals(headPos) || hitPos.equals(footPos);
    }

    @Nullable
    private Path createBedPath(ServerLevel level, BlockPos headPos) {
        BlockState state = level.getBlockState(headPos);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD) return null;
        Path path = mob.getNavigation().createPath(headPos, 1);
        if (path != null && path.canReach()) return path;
        BlockPos footPos = headPos.relative(state.getValue(BedBlock.FACING).getOpposite());
        Path footPath = mob.getNavigation().createPath(footPos, 1);
        return footPath != null && footPath.canReach() ? footPath : null;
    }

    private void sayToNearbyOwner(ServerLevel level, String occasion) {
        ServerPlayer owner = mob.owner();
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != level) return;
        if (mob.distanceToSqr(owner) > OWNER_DIALOGUE_RANGE_SQR) return;
        mob.deferIdleDialogue();
        mob.sayTo(owner, occasion);
    }
}

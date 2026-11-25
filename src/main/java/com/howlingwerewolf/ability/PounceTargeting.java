package com.howlingwerewolf.ability;

import com.howlingwerewolf.WerewolfForm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class PounceTargeting {
    private static final double MIN_TRAVEL = 0.85;
    private static final double MAX_DROP = 12.0;
    private static final double MAX_RISE = 10.5;
    private static final double MAX_HORIZONTAL_LAUNCH = 3.55;
    private static final float HORIZONTAL_DRAG = 0.91F;
    private static final float VERTICAL_DRAG = 0.98F;

    /** Result of solving a pounce trajectory for launch or client arc preview. */
    public record Preview(boolean reachable, @Nullable Vec3 velocity, List<Vec3> arc, @Nullable Vec3 blockedAt) {}

    public static double range(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> 30;
            case BEAST -> 27;
            default -> 25;
        };
    }

    public static double impactRadius(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> 2.84;
            case BEAST -> 4.0;
            default -> 3.0;
        };
    }

    private static double[] candidateLifts(WerewolfForm form, double distance, double deltaY) {
        double preferred = switch (form) {
            case QUADRUPED -> 0.756;
            case BEAST -> 1.16;
            default -> 0.94;
        };
        double low = switch (form) {
            case QUADRUPED -> 0.50;
            case BEAST -> 0.62;
            default -> 0.56;
        };
        double high = switch (form) {
            case QUADRUPED -> 0.98;
            case BEAST -> 1.36;
            default -> 1.18;
        };
        double ultraLow = 0.44;

        if (deltaY > 2.2) {
            return new double[] { high, preferred, low };
        }
        if (distance < 7.5 && deltaY <= 1.2) {
            return new double[] { low, preferred, ultraLow, high };
        }
        return new double[] { preferred, low, high, ultraLow };
    }

    @Nullable
    public static Vec3 aim(Player player, WerewolfForm form) {
        Vec3 view = player.getViewVector(1);
        Vec3 eyes = player.getEyePosition();
        double limit = range(form);
        var hit = player.level().clip(new ClipContext(eyes, eyes.add(view.scale(limit + MAX_DROP)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 offset = hit.getLocation().subtract(player.position()).multiply(1, 0, 1);
        boolean hasHit = hit.getType() == HitResult.Type.BLOCK;
        double highest = switch (form) {
            case QUADRUPED -> 5.0;
            case BEAST -> 10.5;
            default -> 7.0;
        };

        Vec3 raw;
        if (hasHit && hit.getDirection() == Direction.UP && offset.lengthSqr() <= limit * limit) {
            raw = hit.getLocation();
        } else {
            double distance = Math.min(offset.length(), limit);
            if (hasHit && hit.getDirection().getAxis().isHorizontal()) distance = Math.max(0, distance - 0.45);
            if (offset.lengthSqr() < 0.001) return null;
            Vec3 horizDir = offset.normalize();
            Vec3 column = player.position().add(horizDir.scale(distance));

            // Anchor downward floor scan near the sightline height first so canopies overhead don't hijack ground aiming.
            double sightY = hasHit ? hit.getLocation().y : eyes.y + view.y * distance;
            double localTop = Math.min(sightY + 2.4, player.getY() + highest + 0.35);
            raw = floor(player, new Vec3(column.x, Math.max(localTop, player.getY() - MAX_DROP + 1.0), column.z),
                    column.subtract(0, MAX_DROP, 0));
            if (raw == null) {
                raw = floor(player, column.add(0, highest + 0.35, 0), column.subtract(0, MAX_DROP, 0));
            }
        }
        if (raw == null) return null;

        // First try the exact aimed point, then a tiny edge nudge away from adjacent walls.
        Vec3 nudged = nudgeClearLanding(player, raw);
        if (launchVelocity(player, form, nudged) != null) return nudged;
        if (!nudged.equals(raw) && launchVelocity(player, form, raw) != null) return raw;

        // Gentle short pullback (up to 1.5 blocks) so aiming at a curb, fence rim, or max-range lip stays fluid.
        Vec3 toPoint = raw.subtract(player.position()).multiply(1, 0, 1);
        double dist = toPoint.length();
        if (dist > MIN_TRAVEL + 0.6) {
            Vec3 dir = toPoint.scale(1.0 / dist);
            for (double pull : new double[] { 0.5, 1.0, 1.5 }) {
                double candidateDist = dist - pull;
                if (candidateDist < MIN_TRAVEL) break;
                Vec3 col = player.position().add(dir.scale(candidateDist));
                Vec3 candidate = floor(player, new Vec3(col.x, raw.y + 2.0, col.z), new Vec3(col.x, raw.y - 3.0, col.z));
                if (candidate == null) continue;
                Vec3 clean = nudgeClearLanding(player, candidate);
                if (launchVelocity(player, form, clean) != null) return clean;
            }
        }
        return nudged;
    }

    @Nullable
    public static Vec3 launchVelocity(Player player, WerewolfForm form, Vec3 target) {
        Preview solved = solve(player, form, target, false);
        return solved != null && solved.reachable() ? solved.velocity() : null;
    }

    @Nullable
    public static Preview preview(Player player, WerewolfForm form, Vec3 target) {
        return solve(player, form, target, true);
    }

    @Nullable
    private static Preview solve(Player player, WerewolfForm form, Vec3 target, boolean collectArc) {
        if (!Double.isFinite(target.x) || !Double.isFinite(target.y) || !Double.isFinite(target.z)) return null;
        Vec3 start = player.position();
        Vec3 delta = target.subtract(start);
        double distance = delta.horizontalDistance();
        if (distance < MIN_TRAVEL || distance > range(form) + 0.05 || delta.y < -MAX_DROP || delta.y > MAX_RISE) {
            return collectArc ? new Preview(false, null, fallbackArc(start, target), target) : null;
        }
        if (!player.level().getWorldBorder().isWithinBounds(BlockPos.containing(target))) return null;
        if (!player.level().hasChunkAt(BlockPos.containing(target))) return null;
        Vec3 support = floor(player, target.add(0, 0.30, 0), target.subtract(0, 0.30, 0));
        if (support == null || Math.abs(support.y - target.y) > 0.08
                || !player.level().getFluidState(BlockPos.containing(support.add(0, 0.05, 0))).isEmpty()) {
            return collectArc ? new Preview(false, null, fallbackArc(start, target), target) : null;
        }

        double gravity = player.getAttributeValue(Attributes.GRAVITY);
        boolean slowFalling = player.hasEffect(MobEffects.SLOW_FALLING);
        double[] lifts = candidateLifts(form, distance, delta.y);

        Preview bestFailure = null;
        for (double initialLift : lifts) {
            Attempt attempt = simulateArc(player, start, support, delta, initialLift, gravity, slowFalling, collectArc);
            if (attempt == null) continue;
            if (attempt.reachable) {
                return new Preview(true, attempt.velocity, attempt.arc, null);
            }
            if (collectArc && (bestFailure == null || attempt.progress > bestFailure.arc().size())) {
                bestFailure = new Preview(false, null, attempt.arc, attempt.blockedAt);
            }
        }
        if (!collectArc) return null;
        return bestFailure != null ? bestFailure : new Preview(false, null, fallbackArc(start, support), support);
    }

    private record Attempt(boolean reachable, @Nullable Vec3 velocity, List<Vec3> arc,
                           @Nullable Vec3 blockedAt, int progress) {}

    @Nullable
    private static Attempt simulateArc(Player player, Vec3 start, Vec3 support, Vec3 delta, double initialLift,
                                       double gravity, boolean slowFalling, boolean collectArc) {
        double speedY = initialLift;
        double height = 0;
        double speedScale = 1;
        double travelScale = 0;
        double[] heights = new double[PounceAbility.MAX_FLIGHT_TICKS];
        int landingStep = -1;

        for (int step = 0; step < heights.length; step++) {
            height += speedY;
            travelScale += speedScale;
            heights[step] = height;
            if (speedY < 0 && height <= delta.y && step != 0) {
                if (heights[step - 1] <= delta.y) return null;
                landingStep = step;
                break;
            }
            speedY = (speedY - (speedY <= 0 && slowFalling ? Math.min(gravity, 0.01) : gravity)) * VERTICAL_DRAG;
            speedScale *= HORIZONTAL_DRAG;
        }
        if (landingStep < 0 || travelScale <= 0.001) return null;

        double vx = delta.x / travelScale;
        double vz = delta.z / travelScale;
        if (Math.hypot(vx, vz) > MAX_HORIZONTAL_LAUNCH) return null;

        // Verify standing headroom strictly at the landing spot so the player never clips into a wall or ceiling.
        var landingBox = player.getBoundingBox().move(support.subtract(start)).move(0, 0.02, 0).deflate(0.03, 0.0, 0.03);
        boolean landingClear = !player.level().getBlockCollisions(player, landingBox).iterator().hasNext();

        List<Vec3> arc = collectArc ? new ArrayList<>(landingStep + 2) : List.of();
        if (collectArc) arc.add(start);

        Vec3 previous = start;
        double scale = 0;
        double stepScale = 1;
        for (int step = 0; step <= landingStep; step++) {
            scale += stepScale;
            double fraction = scale / travelScale;
            Vec3 point = step == landingStep ? support : new Vec3(
                    start.x + (support.x - start.x) * fraction,
                    start.y + heights[step],
                    start.z + (support.z - start.z) * fraction);

            int samples = Math.max(1, (int) Math.ceil(previous.distanceTo(point) / 0.45));
            for (int i = 1; i <= samples; i++) {
                Vec3 sample = previous.lerp(point, (double) i / samples);
                if (!player.level().hasChunkAt(BlockPos.containing(sample))) {
                    if (collectArc) arc.add(sample);
                    return new Attempt(false, null, arc, sample, step);
                }
                // Slight mid-air horizontal forgiveness prevents snagging on fence/stair corners by 0.01 blocks.
                var box = player.getBoundingBox().move(sample.subtract(start))
                        .move(0, step == landingStep ? 0.03 : 0.0, 0)
                        .deflate(0.06, 0.02, 0.06);
                if (player.level().getBlockCollisions(player, box).iterator().hasNext()) {
                    if (collectArc) arc.add(sample);
                    return new Attempt(false, null, arc, sample, step);
                }
            }
            if (collectArc) arc.add(point);
            previous = point;
            stepScale *= HORIZONTAL_DRAG;
        }
        if (!landingClear) {
            return new Attempt(false, null, arc, support, landingStep);
        }
        return new Attempt(true, new Vec3(vx, initialLift, vz), arc, null, landingStep + 1);
    }

    private static Vec3 nudgeClearLanding(Player player, Vec3 candidate) {
        if (hasStandingRoom(player, candidate)) return candidate;
        Vec3 blockCenter = new Vec3(Math.floor(candidate.x) + 0.5, candidate.y, Math.floor(candidate.z) + 0.5);
        Vec3 centerFloor = floor(player, blockCenter.add(0, 0.25, 0), blockCenter.subtract(0, 0.25, 0));
        if (centerFloor != null && Math.abs(centerFloor.y - candidate.y) <= 0.1 && hasStandingRoom(player, centerFloor)) {
            return centerFloor;
        }
        Vec3 back = player.position().subtract(candidate).multiply(1, 0, 1);
        if (back.lengthSqr() > 0.001) {
            Vec3 shifted = candidate.add(back.normalize().scale(0.35));
            Vec3 shiftedFloor = floor(player, shifted.add(0, 0.25, 0), shifted.subtract(0, 0.25, 0));
            if (shiftedFloor != null && Math.abs(shiftedFloor.y - candidate.y) <= 0.1 && hasStandingRoom(player, shiftedFloor)) {
                return shiftedFloor;
            }
        }
        return candidate;
    }

    private static boolean hasStandingRoom(Player player, Vec3 pos) {
        var box = player.getBoundingBox().move(pos.subtract(player.position())).move(0, 0.02, 0).deflate(0.03, 0.0, 0.03);
        return !player.level().getBlockCollisions(player, box).iterator().hasNext();
    }

    private static List<Vec3> fallbackArc(Vec3 start, Vec3 target) {
        List<Vec3> points = new ArrayList<>(13);
        double peak = Math.max(start.y, target.y) + Math.min(3.5, Math.max(1.2, start.distanceTo(target) * 0.18));
        for (int i = 0; i <= 12; i++) {
            double t = i / 12.0;
            double x = start.x + (target.x - start.x) * t;
            double z = start.z + (target.z - start.z) * t;
            double baseY = start.y + (target.y - start.y) * t;
            double arcY = 4.0 * t * (1.0 - t) * (peak - (start.y + target.y) * 0.5);
            points.add(new Vec3(x, baseY + Math.max(0.0, arcY), z));
        }
        return points;
    }

    @Nullable
    private static Vec3 floor(Player player, Vec3 from, Vec3 to) {
        var hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP ? hit.getLocation() : null;
    }

    private PounceTargeting() {}
}

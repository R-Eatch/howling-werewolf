/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared client/server targeting and parabolic arc validation for the Hunter's Wolfsbane Silver Snare (I key).
 * Mirrors Werewolf's PounceTargeting ergonomics: snaps smoothly onto terrain or an aimed enemy's feet
 * and verifies an unobstructed parabolic throw arc so clients can never throw snares through solid walls.
 */
public final class SnareTargeting {
    public static final double MAX_RANGE = 18.0D;
    public static final double SNARE_RADIUS = 4.5D;
    private static final double MAX_DROP = 12.0D;
    private static final double MAX_RISE = 8.0D;
    private static final int ARC_STEPS = 20;

    public record Preview(boolean reachable, List<Vec3> arc, @Nullable Vec3 blockedAt) {}

    @Nullable
    public static Vec3 aim(Player player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0F);
        Vec3 farEnd = eyes.add(view.scale(MAX_RANGE + 4.0D));

        // Check living entity hit first so aiming directly at a werewolf snaps the snare right beneath it.
        AABB searchBox = player.getBoundingBox().expandTowards(view.scale(MAX_RANGE)).inflate(1.2D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player, eyes, eyes.add(view.scale(MAX_RANGE)), searchBox,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != player,
                MAX_RANGE * MAX_RANGE);
        if (entityHit != null) {
            Vec3 feet = entityHit.getEntity().position();
            Vec3 snapped = floorBelow(player, feet.add(0, 1.0D, 0), feet.subtract(0, 6.0D, 0));
            return snapped != null ? snapped : feet;
        }

        var hit = player.level().clip(new ClipContext(eyes, farEnd,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 offset = hit.getLocation().subtract(player.position()).multiply(1, 0, 1);
        boolean hasHit = hit.getType() == HitResult.Type.BLOCK;

        if (hasHit && hit.getDirection() == Direction.UP
                && offset.lengthSqr() <= MAX_RANGE * MAX_RANGE
                && hit.getLocation().y <= player.getY() + MAX_RISE) {
            return hit.getLocation();
        }

        double dist = Math.min(offset.length(), MAX_RANGE);
        if (hasHit && hit.getDirection().getAxis().isHorizontal()) {
            dist = Math.max(0.5D, dist - 0.45D);
        }
        if (offset.lengthSqr() < 1.0E-4D) {
            return floorBelow(player, player.position().add(0, 1.2D, 0), player.position().subtract(0, MAX_DROP, 0));
        }
        Vec3 horizDir = offset.normalize();
        Vec3 col = player.position().add(horizDir.scale(dist));
        double sightY = hasHit ? hit.getLocation().y : eyes.y + view.y * dist;
        double topY = Math.min(sightY + 2.5D, player.getY() + MAX_RISE + 0.5D);
        Vec3 landed = floorBelow(player, new Vec3(col.x, Math.max(topY, player.getY() - MAX_DROP + 1.0D), col.z),
                col.subtract(0, MAX_DROP, 0));
        if (landed == null) {
            landed = floorBelow(player, col.add(0, MAX_RISE + 0.5D, 0), col.subtract(0, MAX_DROP, 0));
        }
        return landed;
    }

    /** Consistent hand/eye release point shared by aim preview, 3D projectile visuals, and server throw arcs. */
    public static Vec3 throwStart(Player player) {
        return player.getEyePosition().add(player.getLookAngle().scale(0.35D)).subtract(0, 0.18D, 0);
    }

    /** Evaluates a point along the parabolic silver-snare throw arc at normalized progress {@code t} in [0, 1]. */
    public static Vec3 arcPoint(Vec3 start, Vec3 target, double t) {
        Vec3 end = target.add(0, 0.18D, 0);
        double horizDist = Math.hypot(end.x - start.x, end.z - start.z);
        double arcHeight = Mth.clamp(0.75D + horizDist * 0.13D, 0.75D, 3.2D);
        double clampedT = Mth.clamp(t, 0.0D, 1.0D);
        double lift = 4.0D * arcHeight * clampedT * (1.0D - clampedT);
        return start.lerp(end, clampedT).add(0, lift, 0);
    }

    /** Deterministic parabolic flight duration in server ticks (5..15 ticks = 0.25s..0.75s) based on throw distance. */
    public static int flightTicks(Vec3 start, Vec3 target) {
        double dist = start.distanceTo(target);
        return Mth.clamp((int) Math.round(4.0D + dist * 0.62D), 5, 15);
    }

    /** Computes a parabolic silver-snare throw arc from the player's eye/hand to {@code target}. */
    public static Preview preview(Player player, Vec3 target) {
        Vec3 start = throwStart(player);
        Vec3 end = target.add(0, 0.18D, 0);

        List<Vec3> pts = new ArrayList<>(ARC_STEPS + 1);
        Vec3 prev = start;
        pts.add(start);
        for (int i = 1; i <= ARC_STEPS; i++) {
            double t = (double) i / ARC_STEPS;
            Vec3 next = arcPoint(start, target, t);
            var clip = player.level().clip(new ClipContext(prev, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (clip.getType() == HitResult.Type.BLOCK) {
                pts.add(clip.getLocation());
                return new Preview(false, pts, clip.getLocation());
            }
            pts.add(next);
            prev = next;
        }
        boolean inRange = player.position().distanceToSqr(target) <= (MAX_RANGE + 2.5D) * (MAX_RANGE + 2.5D);
        return new Preview(inRange, pts, inRange ? null : end);
    }

    /** Authoritative server validation: clamps distance & obstacle collisions so spoofed packets cannot cheat. */
    public static Vec3 resolveServerTarget(Player player, @Nullable Vec3 requested) {
        if (requested != null
                && Double.isFinite(requested.x) && Double.isFinite(requested.y) && Double.isFinite(requested.z)) {
            Vec3 delta = requested.subtract(player.position());
            double clampedY = Mth.clamp(delta.y, -MAX_DROP, MAX_RISE);
            Vec3 vertClamped = new Vec3(delta.x, clampedY, delta.z);
            double maxDist = MAX_RANGE + 2.0D;
            Vec3 clamped = vertClamped.lengthSqr() > maxDist * maxDist
                    ? player.position().add(vertClamped.normalize().scale(MAX_RANGE))
                    : player.position().add(vertClamped);
            Preview prev = preview(player, clamped);
            if (prev.reachable()) return clamped;
            if (prev.blockedAt() != null) return prev.blockedAt();
        }
        Vec3 aimed = aim(player);
        if (aimed != null) return aimed;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(MAX_RANGE));
        HitResult hit = player.level().clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    @Nullable
    private static Vec3 floorBelow(Player player, Vec3 from, Vec3 to) {
        var hit = player.level().clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP
                ? hit.getLocation() : null;
    }

    private SnareTargeting() {}
}

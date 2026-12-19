/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** Recent ground tracks for creatures the local scent wave has revealed. */
final class ClientScentFootprints {
    static final int TARGETS_PER_SAMPLE = 16;
    private static final int MAX_OBSERVED = 40;
    private static final int MAX_FOOTPRINTS = 112;
    private static final int LIFETIME = 52;
    private static final LinkedHashMap<Integer, Step> LAST_STEPS = new LinkedHashMap<>();
    private static final ArrayDeque<Footprint> FOOTPRINTS = new ArrayDeque<>();

    private record Step(Vec3 position, long seen, boolean left) {}
    private record Footprint(Vec3 position, Vec3 heading, int color, long placed, double size) {}

    static void clear() {
        LAST_STEPS.clear();
        FOOTPRINTS.clear();
    }

    static void expire(long now) {
        LAST_STEPS.values().removeIf(step -> now - step.seen > 8);
        FOOTPRINTS.removeIf(footprint -> now - footprint.placed >= LIFETIME);
    }

    static void observe(ClientLevel level, LivingEntity target, int color, long now) {
        int id = target.getId();
        if (!target.onGround() || target.isInWaterOrBubble() || target.isInLava()) {
            LAST_STEPS.remove(id);
            return;
        }
        Vec3 feet = target.position();
        Step previous = LAST_STEPS.remove(id);
        if (previous == null) {
            if (LAST_STEPS.size() >= MAX_OBSERVED) LAST_STEPS.remove(LAST_STEPS.keySet().iterator().next());
            LAST_STEPS.put(id, new Step(feet, now, true));
            return;
        }
        Vec3 movement = feet.subtract(previous.position).multiply(1, 0, 1);
        if (movement.horizontalDistanceSqr() < 0.43 * 0.43) {
            LAST_STEPS.put(id, new Step(previous.position, now, previous.left));
            return;
        }
        LAST_STEPS.put(id, new Step(feet, now, !previous.left));
        if (movement.horizontalDistanceSqr() > 4.0 * 4.0) return;
        Vec3 heading = movement.normalize();
        Vec3 side = UP.cross(heading);
        double size = Mth.clamp(target.getBbWidth() * 0.26, 0.12, 0.30);
        Vec3 offset = feet.add(side.scale(size * (previous.left ? -0.65 : 0.65)));
        BlockPos block = BlockPos.containing(offset.add(0, -0.04, 0));
        if (!level.hasChunkAt(block)) return;
        var shape = level.getBlockState(block).getCollisionShape(level, block);
        if (shape.isEmpty()) return;
        double ground = block.getY() + shape.max(Direction.Axis.Y);
        if (Math.abs(ground - feet.y) > 0.26) return;
        Vec3 point = new Vec3(offset.x, ground + 0.026, offset.z);
        if (FOOTPRINTS.size() >= MAX_FOOTPRINTS) FOOTPRINTS.removeFirst();
        FOOTPRINTS.addLast(new Footprint(point, heading, color, now, size));
        SkillParticles.mist(level, point.add(0, 0.08, 0), heading.scale(0.022).add(0, 0.062, 0),
                color, 0.45F, 0.38F, 16);
    }

    static boolean hasFootprints() { return !FOOTPRINTS.isEmpty(); }

    static void drawShader(org.joml.Matrix4f viewProj, Vec3 cam, double now) {
        double timeSec = now / 20.0;
        for (Footprint footprint : FOOTPRINTS) {
            if (footprint.position.distanceToSqr(cam) > 40.0 * 40.0) continue;
            double opacity = ClientSkillScenes.fade(now - footprint.placed, LIFETIME);
            com.howlingwerewolf.client.vfx.ScentVfx.scentFootprint(
                    viewProj, cam, footprint.position, footprint.heading, footprint.size, footprint.color, opacity, timeSec);
        }
    }

    static void draw(Mesh mesh, double now) {
        for (Footprint footprint : FOOTPRINTS) {
            double opacity = ClientSkillScenes.fade(now - footprint.placed, LIFETIME);
            double size = footprint.size;
            Vec3 heading = footprint.heading;
            Vec3 side = UP.cross(heading);
            Vec3 point = footprint.position;
            printMark(mesh, point.subtract(heading.scale(size * 0.19)), heading, side,
                    size * 0.56, size * 0.54, footprint.color, opacity * 0.55);
            for (int toe = 0; toe < 4; toe++) {
                double spacing = toe - 1.5;
                Vec3 pad = point.add(side.scale(spacing * size * 0.43))
                        .add(heading.scale(size * (0.72 - Math.abs(spacing) * 0.15)));
                printMark(mesh, pad, heading, side, size * 0.28, size * 0.20, footprint.color, opacity * 0.75);
            }
        }
    }

    private static void printMark(Mesh mesh, Vec3 center, Vec3 forward, Vec3 side, double length,
                                  double width, int color, double alpha) {
        Vec3 front = center.add(forward.scale(length)), back = center.subtract(forward.scale(length * 0.69));
        Vec3 left = center.add(side.scale(width)), right = center.subtract(side.scale(width));
        int core = tint(color, alpha), edge = tint(color, 0.16 * alpha);
        mesh.triangle(front, left, center, edge, edge, core);
        mesh.triangle(left, back, center, edge, edge, core);
        mesh.triangle(back, right, center, edge, edge, core);
        mesh.triangle(right, front, center, edge, edge, core);
    }

    private ClientScentFootprints() {}
}

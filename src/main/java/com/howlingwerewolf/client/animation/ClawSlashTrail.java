/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.network.SkillVisualPacket.ClawStrike;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Contact plane shared by ribbons and particles. All distances are visual, in blocks. */
public record ClawSlashTrail(Vec3 center, Vec3 normal, double span, Vec3 tangent, Vec3 transverse,
                             boolean thrust, double bend, double width) {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private ClawSlashTrail(Vec3 center, Vec3 normal, double span, double tilt, boolean reverse,
                           boolean thrust, double bend, double width) {
        this(center, normal, span, axis(normal, tilt).scale(reverse ? -1 : 1),
                axis(normal, tilt + Math.PI / 2), thrust, bend, width);
    }

    private static Vec3 axis(Vec3 normal, double tilt) {
        return UP.cross(normal).scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
    }

    public static int delay(WerewolfForm form, float phase) {
        float windup = WerewolfCombatMotion.attack(form).contactPhase;
        return Math.max(0, Math.round((windup - phase) * 6));
    }

    public static ClawSlashTrail atTarget(ClawStrike hit, Vec3 center, double targetWidth) {
        double span = switch (hit.form()) {
            case BEAST -> 1.40;
            case QUADRUPED -> .86;
            default -> 1.04;
        };
        span += Math.min(targetWidth * .22, .43);
        if (hit.has(ClawStrike.LONG_CLAWS)) span += .91;
        if (hit.has(ClawStrike.CRITICAL)) span *= 1.14;
        Vec3 face = center.subtract(hit.direction().scale(Mth.clamp(targetWidth * .54, .30, .92)));
        return contact(hit, face, span);
    }

    public static ClawSlashTrail contact(ClawStrike hit, Vec3 face, double span) {
        Vec3 forward = hit.direction();
        boolean left = hit.has(ClawStrike.REVERSE);
        if (hit.form() == WerewolfForm.QUADRUPED) {
            // One narrow forepaw travels into the target, offset towards its shoulder.
            Vec3 across = UP.cross(forward);
            return new ClawSlashTrail(face.add(across.scale(left ? .16 : -.16)), forward.cross(UP),
                    span * .58, -.13, false, true, .12, .082);
        }
        boolean beast = hit.form() == WerewolfForm.BEAST;
        double slope = beast ? .24 : .70;
        return new ClawSlashTrail(face, forward, span, left ? slope : -slope, left, false,
                beast ? .32 : .23, beast ? .185 : .112);
    }

    // The middle claw travels farthest. At mid-stroke the paw reaches the target's
    // surface, with the two ends curling back towards the caster.
    public Vec3 point(double u, double offset) {
        double t = u * 2 - 1;
        double arc = 1 - t * t;
        double length = span * (1 - Math.abs(offset) * .085);
        double distance = length * t;
        double height = bend * arc + offset * width * (thrust ? 1.1 : 1.65 + .25 * arc);
        double depth = thrust ? offset * width * (2.2 - .9 * u) : -t * t * span * .30;
        return center.add(tangent.x * distance + transverse.x * height + normal.x * depth,
                tangent.y * distance + transverse.y * height,
                tangent.z * distance + transverse.z * height + normal.z * depth);
    }
}

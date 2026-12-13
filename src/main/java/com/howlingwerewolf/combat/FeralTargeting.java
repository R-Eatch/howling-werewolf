/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Shared geometry and update cadence. The server alone chooses targets and performs attacks. */
public final class FeralTargeting {
    public static final double CHASE_RANGE = 24.0;
    private static final double STRIKE_RANGE = 1.5;
    static final int REFRESH_TICKS = 4;
    public static final int TARGET_TIMEOUT = REFRESH_TICKS * 2;

    public static boolean withinRange(Player player, LivingEntity target) {
        return player.distanceToSqr(target) <= CHASE_RANGE * CHASE_RANGE;
    }

    public static boolean inReach(Player player, LivingEntity target) {
        return closeEnough(player.getBoundingBox(), target.getBoundingBox()) && player.isWithinEntityInteractionRange(target, 0);
    }

    // The player's center lets tall werewolves hit small prey. Extended interaction reach cannot widen this limit.
    static boolean closeEnough(AABB player, AABB target) {
        return target.distanceToSqr(player.getCenter()) <= STRIKE_RANGE * STRIKE_RANGE;
    }

    private FeralTargeting() {}
}

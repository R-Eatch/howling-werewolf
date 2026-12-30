/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.ability;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.form.InstinctService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Checks common to both skill paths. Each path owns unlocks and duration modifiers. */
public final class SkillUse {
    private SkillUse() {}

    public static boolean canAct(Player player) {
        return player != null && player.isAlive() && !player.isSpectator();
    }

    public static boolean mayCast(ServerPlayer player, WerewolfData data, WerewolfAbility ability) {
        return canAct(player) && data.isWerewolf() && data.isTransformed()
                && data.hasAbility(ability) && !InstinctService.rejectSkill(player, data);
    }

    public static long remainingSeconds(long end, long now, boolean bypass) {
        return bypass || end <= now ? 0L : 1L + (end - now - 1L) / 20L;
    }
}

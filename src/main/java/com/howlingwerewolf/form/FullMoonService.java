/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.form;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.capability.WerewolfData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Lunar conditions are shared by both sides. Only the blessing depends on the buff setting. */
public final class FullMoonService {
    static boolean night(long dayTime) {
        long time = Math.floorMod(dayTime, 24000L);
        return time >= 13000L && time < 23000L;
    }

    static boolean fullMoonNight(boolean overworld, long dayTime, int phase) {
        return overworld && night(dayTime) && phase == 0;
    }

    public static boolean fullMoonNight(Player player) {
        return fullMoonNight(player.level());
    }

    public static boolean fullMoonNight(Level level) {
        return fullMoonNight(level.dimension() == Level.OVERWORLD, level.getOverworldClockTime(), level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.MOON_PHASE) == net.minecraft.world.level.MoonPhase.FULL_MOON ? 0 : 1);
    }

    // Beds are available before the transformation starts. Keep the separate dusk boundary.
    static boolean sleepLock(boolean overworld, long dayTime, int phase) {
        return overworld && phase == 0 && Math.floorMod(dayTime, 24000L) >= 12000L;
    }

    public static boolean blocksSleep(Level level) {
        return HWConfig.PREVENT_FULL_MOON_SLEEP.get()
                && sleepLock(level.dimension() == Level.OVERWORLD, level.getOverworldClockTime(), level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.MOON_PHASE) == net.minecraft.world.level.MoonPhase.FULL_MOON ? 0 : 1);
    }

    public static boolean hasBlessing(Player player, WerewolfData data) {
        return data.isTransformed() && data.moonBlessingEnabled() && fullMoonNight(player);
    }

    record CombatBonuses(double damage, double speed) {
        static final CombatBonuses NONE = new CombatBonuses(0, 0);
    }

    static CombatBonuses combatBonuses(Player player, WerewolfData data) {
        if (!hasBlessing(player, data)) return CombatBonuses.NONE;
        return new CombatBonuses(HWServerConfig.MOON_DAMAGE.get() - 1, HWServerConfig.MOON_SPEED.get() - 1);
    }

    static float extraHealing(Player player, WerewolfData data) {
        return hasBlessing(player, data) ? HWServerConfig.MOON_HEALING.get().floatValue() : 0;
    }

    static double huntingXpMultiplier(Player player, WerewolfData data) {
        return hasBlessing(player, data) ? HWServerConfig.MOON_XP.get() : 1.0;
    }

    public static int cooldown(Player player, WerewolfData data, int ticks) {
        return hasBlessing(player, data) ? (int) Math.round(ticks * HWServerConfig.MOON_COOLDOWN.get()) : ticks;
    }

    private FullMoonService() {}
}

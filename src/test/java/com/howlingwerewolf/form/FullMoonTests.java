/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.form;

import com.howlingwerewolf.HWServerConfig;

public final class FullMoonTests {
    public static void run() {
        if (HWServerConfig.SPEC != com.howlingwerewolf.HWConfig.SPEC || !HWServerConfig.ENABLE_BEAST_FORM.getDefault())
            throw new AssertionError("Global rules and default Beast Form");
        var view = new com.howlingwerewolf.capability.WerewolfData();
        if (!com.howlingwerewolf.HWConfig.ENABLE_MOONFALL.getDefault()) throw new AssertionError("Moonfall default");
        view.setSyncedRules(false, true, true);
        if (view.instinctEnabled() || !view.moonBlessingEnabled() || !view.moonfallEnabled()) throw new AssertionError("Server rules");
        view.setSyncedRules(true, false, false);
        if (!view.instinctEnabled() || view.moonBlessingEnabled() || view.moonfallEnabled()) throw new AssertionError("Updated server rules");
        var saved = view.serializeNBT();
        if (saved.contains("NetworkInstinct") || saved.contains("NetworkMoonBlessing") || saved.contains("NetworkMoonfall"))
            throw new AssertionError("Network settings leaked into player data");
        for (int day = 0; day < 8; day++) {
            for (int time : new int[]{0, 11999, 12000, 12999, 13000, 22999, 23000, 23999}) {
                long ticks = 24000L * day + time;
                if (FullMoonService.sleepLock(true, ticks, day) != (day == 0 && time >= 12000)
                        || FullMoonService.sleepLock(false, ticks, day))
                    throw new AssertionError("Full moon sleep window at " + ticks);
                boolean expected = day == 0 && time >= 13000 && time < 23000;
                if (FullMoonService.fullMoonNight(true, ticks, day) != expected
                        || FullMoonService.fullMoonNight(false, ticks, day))
                    throw new AssertionError("Full moon window at " + ticks);
            }
        }
        if (!HWServerConfig.ENABLE_FULL_MOON_BUFF.getDefault() || HWServerConfig.MOON_DAMAGE.getDefault() != 1.15
                || HWServerConfig.MOON_SPEED.getDefault() != 1.08 || HWServerConfig.MOON_HEALING.getDefault() != 0.5
                || HWServerConfig.MOON_XP.getDefault() != 1.5 || HWServerConfig.MOON_COOLDOWN.getDefault() != 0.8)
            throw new AssertionError("Full moon defaults");
        if (!HWServerConfig.ENABLE_INSTINCT.getDefault() || HWServerConfig.GAIN.getDefault() != 1.0)
            throw new AssertionError("Instinct defaults");
        com.electronwill.nightconfig.core.UnmodifiableConfig instinct = HWServerConfig.SPEC.getValues().get("instinct");
        if (!instinct.valueMap().keySet().equals(java.util.Set.of("enableInstinct", "gainMultiplier")))
            throw new AssertionError("Unexpected Instinct config entries: " + instinct.valueMap().keySet());
    }

    private FullMoonTests() {}
}

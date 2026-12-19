/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.form;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.capability.WerewolfData;

import java.util.Map;
import java.util.Set;

public final class FullMoonTests {
    public static void run() {
        if (HWServerConfig.SPEC != HWConfig.SPEC || !HWServerConfig.ENABLE_BEAST_FORM.getDefault())
            throw new AssertionError("Global rules and default Beast Form");
        var view = new WerewolfData();
        if (!HWConfig.ENABLE_MOONFALL.getDefault()) throw new AssertionError("Moonfall default");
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
        if (!HWServerConfig.ENABLE_FULL_MOON_BUFF.getDefault()) throw new AssertionError("Full moon blessing default");
        if (!HWServerConfig.ENABLE_INSTINCT.getDefault() || HWServerConfig.GAIN.getDefault() != 1.0)
            throw new AssertionError("Instinct defaults");
        UnmodifiableConfig instinct = HWServerConfig.SPEC.getValues().get("instinct");
        if (!instinct.valueMap().keySet().equals(Set.of("enableInstinct", "gainMultiplier")))
            throw new AssertionError("Unexpected Instinct config entries: " + instinct.valueMap().keySet());

        var legacyConfig = CommentedConfig.inMemory();
        legacyConfig.set("fullMoon.enableFullMoonBuff", false);
        legacyConfig.set("fullMoon.damageMultiplier", 2.0);
        legacyConfig.set("fullMoon.speedMultiplier", 1.5);
        legacyConfig.set("fullMoon.extraHealing", 2.0);
        legacyConfig.set("fullMoon.huntingXpMultiplier", 2.0);
        legacyConfig.set("fullMoon.cooldownMultiplier", 0.5);
        legacyConfig.set("gameplay.preventWerewolfFullMoonSleep", true);
        HWConfig.SPEC.correct(legacyConfig);
        CommentedConfig fullMoon = legacyConfig.get("fullMoon");
        if (!fullMoon.valueMap().equals(Map.of("enableFullMoonBuff", false))
                || !Boolean.TRUE.equals(legacyConfig.get("gameplay.preventWerewolfFullMoonSleep")))
            throw new AssertionError("Full moon config migration did not remove only the numeric settings");

        var instinctCap = CommentedConfig.inMemory();
        instinctCap.set("instinct.gainMultiplier", 10.0);
        HWConfig.SPEC.correct(instinctCap);
        if (!Double.valueOf(10.0).equals(instinctCap.get("instinct.gainMultiplier")))
            throw new AssertionError("Instinct gainMultiplier must allow 10.0");
        instinctCap.set("instinct.gainMultiplier", 10.5);
        HWConfig.SPEC.correct(instinctCap);
        if (!Double.valueOf(10.0).equals(instinctCap.get("instinct.gainMultiplier")))
            throw new AssertionError("Instinct gainMultiplier above 10.0 must clamp to 10.0, got "
                    + instinctCap.get("instinct.gainMultiplier"));
    }

    private FullMoonTests() {}
}

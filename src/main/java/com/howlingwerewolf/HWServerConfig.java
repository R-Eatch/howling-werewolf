/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

/** World settings synchronized by NeoForge. */
public final class HWServerConfig {
    public static final ModConfigSpec SPEC;
    public static final BooleanValue ENABLE_INSTINCT, ENABLE_FULL_MOON_BUFF, ENABLE_BEAST_FORM;
    public static final DoubleValue GAIN;
    public static final DoubleValue MOON_DAMAGE, MOON_SPEED, MOON_HEALING, MOON_XP, MOON_COOLDOWN;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("forms");
        ENABLE_BEAST_FORM = builder.comment("Allow Beast Form after the Alpha Trial. Disabling returns active Beasts to Werewolf Form.")
                .define("enableBeastForm", true);
        builder.pop();

        builder.push("instinct");
        ENABLE_INSTINCT = builder.comment("Enable Instinct. Disabling clears accumulated Instinct and its timers.")
                .define("enableInstinct", true);
        GAIN = builder.comment("Scales all Instinct gains. Recovery and the 15-second duration stay fixed.")
                .defineInRange("gainMultiplier", 1.0, 0.0, 100.0);
        builder.pop();

        builder.push("fullMoon");
        ENABLE_FULL_MOON_BUFF = builder.define("enableFullMoonBuff", true);
        MOON_DAMAGE = builder.defineInRange("damageMultiplier", 1.15, 1.0, 10.0);
        MOON_SPEED = builder.defineInRange("speedMultiplier", 1.08, 1.0, 3.0);
        MOON_HEALING = builder.comment("Additional health points every 50 ticks, including at Regeneration rank zero.")
                .defineInRange("extraHealing", 0.5, 0.0, 100.0);
        MOON_XP = builder.defineInRange("huntingXpMultiplier", 1.5, 0.0, 100.0);
        MOON_COOLDOWN = builder.defineInRange("cooldownMultiplier", 0.8, 0.0, 1.0);
        builder.pop();
        SPEC = builder.build();
    }

    private HWServerConfig() {}
}

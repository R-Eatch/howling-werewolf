/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

/** Forms, Instinct and full moon settings backed by howlingwerewolf-common.toml. */
public final class HWServerConfig {
    public static final ModConfigSpec SPEC = HWConfig.SPEC;
    public static final BooleanValue ENABLE_INSTINCT = HWConfig.ENABLE_INSTINCT;
    public static final BooleanValue ENABLE_FULL_MOON_BUFF = HWConfig.ENABLE_FULL_MOON_BUFF;
    public static final BooleanValue ENABLE_BEAST_FORM = HWConfig.ENABLE_BEAST_FORM;
    public static final DoubleValue GAIN = HWConfig.GAIN;
    public static final DoubleValue MOON_DAMAGE = HWConfig.MOON_DAMAGE;
    public static final DoubleValue MOON_SPEED = HWConfig.MOON_SPEED;
    public static final DoubleValue MOON_HEALING = HWConfig.MOON_HEALING;
    public static final DoubleValue MOON_XP = HWConfig.MOON_XP;
    public static final DoubleValue MOON_COOLDOWN = HWConfig.MOON_COOLDOWN;

    private HWServerConfig() {}
}

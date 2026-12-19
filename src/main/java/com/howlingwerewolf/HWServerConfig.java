/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;

/** Forms, Instinct and full moon settings backed by howlingwerewolf-common.toml. */
public final class HWServerConfig {
    public static final ForgeConfigSpec SPEC = HWConfig.SPEC;
    public static final BooleanValue ENABLE_INSTINCT = HWConfig.ENABLE_INSTINCT;
    public static final BooleanValue ENABLE_FULL_MOON_BUFF = HWConfig.ENABLE_FULL_MOON_BUFF;
    public static final BooleanValue ENABLE_BEAST_FORM = HWConfig.ENABLE_BEAST_FORM;
    public static final DoubleValue GAIN = HWConfig.GAIN;

    private HWServerConfig() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.content.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;

/** Registers custom DataComponents used by the Silver-Oath Hunter gear progression system. */
public final class HunterDataComponents {
    public static final ModRegistry<DataComponentType<?>> COMPONENTS =
            new ModRegistry<>(BuiltInRegistries.DATA_COMPONENT_TYPE);

    public static final Supplier<DataComponentType<HunterGearData>> HUNTER_GEAR =
            COMPONENTS.register("hunter_gear", () -> DataComponentType.<HunterGearData>builder()
                    .persistent(HunterGearData.CODEC)
                    .networkSynchronized(HunterGearData.STREAM_CODEC)
                    .build());

    public static void initialize() {}

    private HunterDataComponents() {}
}

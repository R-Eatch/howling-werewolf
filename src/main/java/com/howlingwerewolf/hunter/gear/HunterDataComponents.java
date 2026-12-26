/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers custom DataComponents used by the Silver-Oath Hunter gear progression system. */
public final class HunterDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, HowlingWerewolf.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HunterGearData>> HUNTER_GEAR =
            COMPONENTS.register("hunter_gear", () -> DataComponentType.<HunterGearData>builder()
                    .persistent(HunterGearData.CODEC)
                    .networkSynchronized(HunterGearData.STREAM_CODEC)
                    .build());

    private HunterDataComponents() {}
}

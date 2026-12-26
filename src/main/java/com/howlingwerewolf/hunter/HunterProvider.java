/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Player Silver-Oath Hunter capability provider.
 * Uses a revivable LazyOptional matching WerewolfProvider so dimension travel preserves HunterData.
 */
public final class HunterProvider implements ICapabilitySerializable<CompoundTag> {
    public static final ResourceLocation ID = new ResourceLocation(HowlingWerewolf.MOD_ID, "hunter_data");

    private final HunterData data = new HunterData();
    private LazyOptional<HunterData> optional = createOptional();

    private LazyOptional<HunterData> createOptional() {
        return LazyOptional.of(() -> data);
    }

    private LazyOptional<HunterData> liveOptional() {
        if (!optional.isPresent()) {
            optional = createOptional();
        }
        return optional;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == HunterCapabilities.HUNTER ? liveOptional().cast() : LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        return data.serializeNBT();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        data.deserializeNBT(nbt);
    }

    public void invalidate() {
        optional.invalidate();
    }
}

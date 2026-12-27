/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Decoupled block entity registry for Silver-Oath Hunter workstations. */
public final class HunterBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HowlingWerewolf.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SilverForgeBlockEntity>> SILVER_FORGE_ANVIL =
            BLOCK_ENTITIES.register("silver_forge_anvil", () -> new BlockEntityType<>(
                    SilverForgeBlockEntity::new, java.util.Set.of(HunterBlocks.SILVER_FORGE_ANVIL.get())));

    private HunterBlockEntities() {}
}

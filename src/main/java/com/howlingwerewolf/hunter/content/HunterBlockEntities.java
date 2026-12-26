/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Decoupled block entity registry for Silver-Oath Hunter workstations. */
public final class HunterBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, HowlingWerewolf.MOD_ID);

    public static final RegistryObject<BlockEntityType<SilverForgeBlockEntity>> SILVER_FORGE_ANVIL =
            BLOCK_ENTITIES.register("silver_forge_anvil", () -> BlockEntityType.Builder.of(
                    SilverForgeBlockEntity::new, HunterBlocks.SILVER_FORGE_ANVIL.get()).build(null));

    private HunterBlockEntities() {}
}

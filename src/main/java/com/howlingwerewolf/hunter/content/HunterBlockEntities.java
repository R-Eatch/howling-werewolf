/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.content.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.Supplier;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Decoupled block entity registry for Silver-Oath Hunter workstations. */
public final class HunterBlockEntities {
    public static final ModRegistry<BlockEntityType<?>> BLOCK_ENTITIES =
            new ModRegistry<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);

    public static final Supplier<BlockEntityType<SilverForgeBlockEntity>> SILVER_FORGE_ANVIL =
            BLOCK_ENTITIES.register("silver_forge_anvil", () -> net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(
                    SilverForgeBlockEntity::new, HunterBlocks.SILVER_FORGE_ANVIL.get()).build());

    public static void initialize() {}

    private HunterBlockEntities() {}
}

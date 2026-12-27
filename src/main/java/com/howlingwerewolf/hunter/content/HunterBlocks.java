/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.content.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.Supplier;
import com.howlingwerewolf.hunter.forge.SilverForgeAnvilBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Decoupled block registry for Silver-Oath Hunter workstations. */
public final class HunterBlocks {
    public static final ModRegistry.Blocks BLOCKS = new ModRegistry.Blocks();

    public static final Supplier<Block> SILVER_FORGE_ANVIL = BLOCKS.registerBlock("silver_forge_anvil",
            SilverForgeAnvilBlock::new, properties -> properties
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .pushReaction(PushReaction.IMMOVEABLE)
                    .noOcclusion());

    static {
        HunterItems.ITEMS.registerBlockItem(SILVER_FORGE_ANVIL::get, properties -> new BlockItem(
                SILVER_FORGE_ANVIL.get(), properties.useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));
    }

    public static void initialize() {}

    private HunterBlocks() {}
}

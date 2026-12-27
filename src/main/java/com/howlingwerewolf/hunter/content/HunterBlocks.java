/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.forge.SilverForgeAnvilBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Decoupled block registry for Silver-Oath Hunter workstations. */
public final class HunterBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HowlingWerewolf.MOD_ID);

    public static final DeferredBlock<SilverForgeAnvilBlock> SILVER_FORGE_ANVIL = BLOCKS.registerBlock("silver_forge_anvil",
            properties -> new SilverForgeAnvilBlock(properties
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .pushReaction(PushReaction.BLOCK)
                    .noOcclusion()));

    static {
        HunterItems.ITEMS.registerItem("silver_forge_anvil", properties -> new BlockItem(
                SILVER_FORGE_ANVIL.get(), properties.useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));
    }

    private HunterBlocks() {}
}

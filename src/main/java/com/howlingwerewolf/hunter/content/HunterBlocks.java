/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.forge.SilverForgeAnvilBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Decoupled block registry for Silver-Oath Hunter workstations. */
public final class HunterBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, HowlingWerewolf.MOD_ID);

    public static final RegistryObject<SilverForgeAnvilBlock> SILVER_FORGE_ANVIL = BLOCKS.register("silver_forge_anvil",
            () -> new SilverForgeAnvilBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .pushReaction(PushReaction.BLOCK)
                    .noOcclusion()));

    static {
        HunterItems.ITEMS.register("silver_forge_anvil", () -> new BlockItem(
                SILVER_FORGE_ANVIL.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    }

    private HunterBlocks() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

final class HunterCrossbowRender {
    private static final ResourceLocation HUNTER_TIER = ResourceLocation.fromNamespaceAndPath(
            HowlingWerewolf.MOD_ID, "hunter_tier");

    static void registerProperties() {
        ItemStack vanillaCrossbow = new ItemStack(Items.CROSSBOW);
        for (String name : List.of("pulling", "charged", "firework")) {
            var key = ResourceLocation.withDefaultNamespace(name);
            var vanilla = ItemProperties.getProperty(vanillaCrossbow, key);
            if (vanilla != null) {
                ItemProperties.register(ModItems.HUNTER_CROSSBOW.get(), key, vanilla::call);
            }
        }
        // Custom pull progress matching both forged reload affixes and Quick Charge enchantments.
        ItemProperties.register(ModItems.HUNTER_CROSSBOW.get(), ResourceLocation.withDefaultNamespace("pull"),
                (stack, level, entity, seed) -> {
                    if (entity == null || CrossbowItem.isCharged(stack)) return 0.0F;
                    int charge = Math.max(1, com.howlingwerewolf.content.HunterCrossbowItem.chargeTicks(stack, entity));
                    return (float) (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / (float) charge;
                });

        // Register hunter_tier predicate (0..3) on all ascending Hunter gear items for dynamic textures.
        for (Item item : List.of(
                ModItems.SILVER_SWORD.get(),
                ModItems.HUNTER_CROSSBOW.get(),
                ModItems.SILVERHIDE_HELMET.get(),
                ModItems.SILVERHIDE_CHESTPLATE.get(),
                ModItems.SILVERHIDE_LEGGINGS.get(),
                ModItems.SILVERHIDE_BOOTS.get())) {
            ItemProperties.register(item, HUNTER_TIER, (stack, level, entity, seed) -> (float) HunterForgeRules.getTier(stack));
        }
    }

    private HunterCrossbowRender() {}
}

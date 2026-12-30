/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.common;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.content.HunterItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;

/** Shared inventory and vanilla level costs. Quoting never consumes anything. */
public final class HunterPayment {
    private HunterPayment() {}

    public record MaterialCost(ItemLike item, int count) {
        public Item asItem() { return item.asItem(); }
    }

    public record Cost(List<MaterialCost> materials, int xpLevels) {
        public Cost {
            var grouped = new java.util.LinkedHashMap<Item, Integer>();
            for (var material : materials) {
                if (material.count() < 0) throw new IllegalArgumentException("Negative material cost");
                grouped.merge(material.asItem(), material.count(), Math::addExact);
            }
            materials = grouped.entrySet().stream().map(e -> new MaterialCost(e.getKey(), e.getValue())).toList();
            if (xpLevels < 0) throw new IllegalArgumentException("Negative XP cost");
        }
    }

    private static MaterialCost resolve(HunterCosts.Ingredient ingredient) {
        ItemLike item = switch (ingredient.material()) {
            case SILVER_INGOT -> ModItems.SILVER_INGOT.get();
            case WOLF_FANG -> HunterItems.WOLF_FANG.get();
            case AMETHYST_SHARD -> Items.AMETHYST_SHARD;
            case GLOWSTONE_DUST -> Items.GLOWSTONE_DUST;
            case DIAMOND -> Items.DIAMOND;
            case MOONBANE_PEARL -> ModItems.MOONBANE_PEARL.get();
            case SPYGLASS -> Items.SPYGLASS;
            case WOLFSBANE -> ModBlocks.WOLFSBANE.get();
            case CHAIN -> Items.IRON_CHAIN;
            case LUNAR_QUENCH_DUST -> HunterItems.LUNAR_QUENCH_DUST.get();
            case ECLIPSE_SILVER_CORE -> HunterItems.ECLIPSE_SILVER_CORE.get();
            case GLISTERING_MELON_SLICE -> Items.GLISTERING_MELON_SLICE;
            case WEREWOLF_PELT -> ModItems.WEREWOLF_PELT.get();
            case NETHER_STAR -> Items.NETHER_STAR;
            case SILVER_REPAIR_KIT -> HunterItems.SILVER_REPAIR_KIT.get();
        };
        return new MaterialCost(item, ingredient.count());
    }

    public static List<MaterialCost> resolve(List<HunterCosts.Ingredient> ingredients) {
        return ingredients.stream().map(HunterPayment::resolve).toList();
    }

    public static Cost skillUpgradeCost(HunterSkill skill, int currentLevel) {
        HunterCosts.Price price = HunterCosts.upgradeCost(skill, currentLevel);
        return new Cost(resolve(price.materials()), price.xpLevels());
    }

    public static int countItem(Inventory inventory, Item item) {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }

    public static boolean canAfford(Player player, Cost cost) {
        if (player.getAbilities().instabuild) return true;
        if (player.experienceLevel < cost.xpLevels()) return false;
        Inventory inv = player.getInventory();
        for (var material : cost.materials()) {
            if (countItem(inv, material.asItem()) < material.count()) return false;
        }
        return true;
    }

    public static boolean pay(Player player, Cost cost) {
        if (player.level().isClientSide() || !canAfford(player, cost)) return false;
        if (player.getAbilities().instabuild) return true;
        if (cost.xpLevels() > 0) {
            player.giveExperienceLevels(-cost.xpLevels());
        }
        Inventory inv = player.getInventory();
        for (MaterialCost mat : cost.materials()) {
            int remaining = mat.count();
            for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && s.is(mat.asItem())) {
                    int take = Math.min(remaining, s.getCount());
                    s.shrink(take);
                    remaining -= take;
                }
            }
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}

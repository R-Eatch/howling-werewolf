/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import net.minecraft.util.Util;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.howlingwerewolf.client.WerewolfGuideBook;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Chapters, item catalog, and live world-driven recipe lookup for the Silver-Oath Hunter Codex.
 * Mirrors WerewolfGuideBook's recipe architecture while remaining 100% decoupled.
 */
final class HunterCodexBook {
    record Chapter(String id, String titleKey, Supplier<ItemLike> icon) {}
    record ItemEntry(String id, Supplier<ItemLike> item, String descKey) {}
    enum Method { CRAFT, BREW }
    record ShownRecipe(Method method, List<List<ItemStack>> slots, ItemStack result) {}

    private static final String H = "screen.howlingwerewolf.hunter_handbook.";

    static final List<Chapter> CHAPTERS = List.of(
            new Chapter("awakening", H + "codex.awakening.title", ModItems.WOLFSBANE_POTION::get),
            new Chapter("trials", H + "tab.trials", HunterItems.CONTRACT_MOON_RECKONING::get),
            new Chapter("skills", H + "tab.skills", () -> Items.SPYGLASS),
            new Chapter("forge", H + "tab.forge", HunterBlocks.SILVER_FORGE_ANVIL::get),
            new Chapter("reputation", H + "tab.reputation", () -> Items.BELL),
            new Chapter("items", H + "codex.items.title", HunterItems.ECLIPSE_SILVER_CORE::get)
    );

    static final List<ItemEntry> ITEMS = List.of(
            new ItemEntry("silver_forge_anvil", HunterBlocks.SILVER_FORGE_ANVIL::get, H + "codex.item.silver_forge_anvil"),
            new ItemEntry("lunar_quench_dust", HunterItems.LUNAR_QUENCH_DUST::get, H + "codex.item.lunar_quench_dust"),
            new ItemEntry("silver_repair_kit", HunterItems.SILVER_REPAIR_KIT::get, H + "codex.item.silver_repair_kit"),
            new ItemEntry("contract_forest_purge", HunterItems.CONTRACT_FOREST_PURGE::get, "item.howlingwerewolf.contract_forest_purge.desc"),
            new ItemEntry("contract_tribe_crackdown", HunterItems.CONTRACT_TRIBE_CRACKDOWN::get, "item.howlingwerewolf.contract_tribe_crackdown.desc"),
            new ItemEntry("contract_moon_reckoning", HunterItems.CONTRACT_MOON_RECKONING::get, "item.howlingwerewolf.contract_moon_reckoning.desc"),
            new ItemEntry("wolf_fang", HunterItems.WOLF_FANG::get, H + "codex.item.wolf_fang"),
            new ItemEntry("eclipse_silver_core", HunterItems.ECLIPSE_SILVER_CORE::get, H + "codex.item.eclipse_silver_core"),
            new ItemEntry("silver_sword", ModItems.SILVER_SWORD::get, H + "codex.item.silver_sword"),
            new ItemEntry("hunter_crossbow", ModItems.HUNTER_CROSSBOW::get, H + "codex.item.hunter_crossbow"),
            new ItemEntry("silverhide", ModItems.SILVERHIDE::get, H + "codex.item.silverhide"),
            new ItemEntry("silverhide_helmet", ModItems.SILVERHIDE_HELMET::get, H + "codex.item.silverhide_helmet"),
            new ItemEntry("silverhide_chestplate", ModItems.SILVERHIDE_CHESTPLATE::get, H + "codex.item.silverhide_chestplate"),
            new ItemEntry("silverhide_leggings", ModItems.SILVERHIDE_LEGGINGS::get, H + "codex.item.silverhide_leggings"),
            new ItemEntry("silverhide_boots", ModItems.SILVERHIDE_BOOTS::get, H + "codex.item.silverhide_boots"),
            new ItemEntry("wolfsbane_potion", ModItems.WOLFSBANE_POTION::get, H + "codex.awakening.step1")
    );

    /** Reads live crafting recipes from the world's RecipeManager (so datapack overrides show automatically). */
    static List<ShownRecipe> recipes(ItemLike target) {
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        if (target.asItem() == ModItems.WOLFSBANE_POTION.get()) {
            return List.of(new ShownRecipe(
                    Method.BREW,
                    List.of(
                            List.of(new ItemStack(ModBlocks.WOLFSBANE.get())),
                            List.of(PotionContents.createItemStack(Items.POTION, Potions.AWKWARD))
                    ),
                    new ItemStack(target)
            ));
        }
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        ContextMap context = SlotDisplayContext.fromLevel(level);
        List<ShownRecipe> shown = new ArrayList<>();
        for (String name : List.of("silver_forge_anvil", "silver_sword", "hunter_crossbow", "silverhide_chestplate",
                "lunar_quench_dust", "silver_repair_kit", "contract_forest_purge", "contract_tribe_crackdown",
                "contract_moon_reckoning")) {
            Recipe<?> recipe = WerewolfGuideBook.bundled(name, ops);
            if (recipe == null) continue;
            for (RecipeDisplay display : recipe.display()) {
                ItemStack result = display.result().resolveForFirstStack(context);
                if (!result.is(target.asItem())) continue;
                int width;
                List<SlotDisplay> ingredients;
                if (display instanceof ShapedCraftingRecipeDisplay shaped && shaped.width() <= 3 && shaped.height() <= 3) {
                    width = shaped.width();
                    ingredients = shaped.ingredients();
                } else if (display instanceof ShapelessCraftingRecipeDisplay shapeless && shapeless.ingredients().size() <= 9) {
                    width = 3;
                    ingredients = shapeless.ingredients();
                } else continue;
                List<List<ItemStack>> slots = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) slots.add(List.of());
                for (int i = 0; i < ingredients.size(); i++) {
                    slots.set((i / width) * 3 + (i % width), ingredients.get(i).resolveForStacks(context));
                }
                shown.add(new ShownRecipe(Method.CRAFT, slots, result));
            }
        }
        return List.copyOf(shown);
    }

    static ItemStack cycle(List<ItemStack> choices) {
        return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (Util.getMillis() / 1000L % choices.size()));
    }

    private HunterCodexBook() {}
}

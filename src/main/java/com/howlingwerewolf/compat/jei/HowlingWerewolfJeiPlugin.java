package com.howlingwerewolf.compat.jei;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.AlphaWerewolfBadgeRecipe;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.WerewolfPotionBrewingRecipe;
import com.howlingwerewolf.content.WolfsbaneBrewingRecipe;
import com.howlingwerewolf.trial.MoonOathRitual;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.stream.IntStream;
import net.minecraftforge.common.brewing.BrewingRecipe;

import java.util.List;

/** Loaded by JEI's client-side plugin discovery. */
@JeiPlugin
public final class HowlingWerewolfJeiPlugin implements IModPlugin {
    private final ResourceLocation id = new ResourceLocation(HowlingWerewolf.MOD_ID, "jei");
    private List<IJeiBrewingRecipe> brews = List.of();

    @Override
    public ResourceLocation getPluginUid() { return id; }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new MoonOathJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(MoonOathJeiCategory.TYPE, List.of(MoonOathRitual.values()));
        IVanillaRecipeFactory factory = registration.getVanillaRecipeFactory();
        brews = List.of(brewingView(factory, new WolfsbaneBrewingRecipe()),
                brewingView(factory, new WerewolfPotionBrewingRecipe()));
        registration.addRecipes(RecipeTypes.BREWING, brews);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(MoonOathJeiCategory.TYPE,
                ModBlocks.CENTRAL_RITUAL_ALTAR.get(), ModBlocks.RITUAL_ALTAR.get());
    }

    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addCategoryExtension(AlphaWerewolfBadgeRecipe.class, BadgeCraftingExtension::new);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        // JEI 19 can assign both of our item-based potions the same ID when auto-detecting them.
        // Keep the named views above and hide equivalent auto-detected entries.
        var manager = runtime.getRecipeManager();
        var duplicates = manager.createRecipeLookup(RecipeTypes.BREWING).get()
                .filter(view -> brews.stream().anyMatch(brew -> duplicatesBrew(view, brew)))
                .toList();
        if (!duplicates.isEmpty()) manager.hideRecipes(RecipeTypes.BREWING, duplicates);
    }

    private static IJeiBrewingRecipe brewingView(IVanillaRecipeFactory factory, BrewingRecipe recipe) {
        ItemStack result = recipe.getOutput();
        var id = BuiltInRegistries.ITEM.getKey(result.getItem()).withPrefix("brewing/");
        return factory.createBrewingRecipe(List.of(recipe.getIngredient().getItems()),
                List.of(recipe.getInput().getItems()), result, id);
    }

    private static boolean sameStacks(List<ItemStack> left, List<ItemStack> right) {
        return left.size() == right.size() && IntStream.range(0, left.size())
                .allMatch(i -> ItemStack.matches(left.get(i), right.get(i)));
    }

    private static boolean duplicatesBrew(IJeiBrewingRecipe view, IJeiBrewingRecipe brew) {
        return !brew.getUid().equals(view.getUid())
                && ItemStack.matches(view.getPotionOutput(), brew.getPotionOutput())
                && sameStacks(view.getPotionInputs(), brew.getPotionInputs())
                && sameStacks(view.getIngredients(), brew.getIngredients());
    }

    private static final class BadgeCraftingExtension implements ICraftingCategoryExtension {
        private final AlphaWerewolfBadgeRecipe recipe;

        private BadgeCraftingExtension(AlphaWerewolfBadgeRecipe recipe) {
            this.recipe = recipe;
        }
        @Override
        public void setRecipe(IRecipeLayoutBuilder builder,
                              ICraftingGridHelper grid, IFocusGroup focuses) {
            grid.createAndSetInputs(builder, recipe.getIngredients().stream()
                    .map(ingredient -> List.of(ingredient.getItems())).toList(), 3, 3);
            grid.createAndSetOutputs(builder, List.of(recipe.getResultItem(RegistryAccess.EMPTY)))
                    .addRichTooltipCallback((slot, tooltip) ->
                            tooltip.add(Component.translatable("jei.howlingwerewolf.badge_arrangement")));
        }

        @Override
        public int getWidth() { return 3; }

        @Override
        public int getHeight() { return 3; }
    }
}

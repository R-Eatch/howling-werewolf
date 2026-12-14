package com.howlingwerewolf.compat.jei;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.stage.StageTrialType;
import com.howlingwerewolf.trial.MoonOathRitual;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.ItemLike;

final class MoonOathJeiCategory extends AbstractRecipeCategory<MoonOathRitual> {
    static final RecipeType<MoonOathRitual> TYPE =
            RecipeType.create(HowlingWerewolf.MOD_ID, "moon_oath_ritual", MoonOathRitual.class);

    private static final String TRANSLATION = "jei.howlingwerewolf.moon_oath.";
    private static final int CENTER_X = 21;
    private static final int CENTER_Y = 38;
    private static final int SLOT_SPACING = 19;
    private static final int REWARDS_Y = 85;
    private static final int DETAILS_X = 66;
    private static final int TEXT_COLOR = 0xFF333333;

    MoonOathJeiCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable(TRANSLATION + "title"),
                gui.createDrawableItemLike(ModBlocks.CENTRAL_RITUAL_ALTAR.get()), 214, 168);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MoonOathRitual ritual, IFocusGroup focuses) {
        // The brother ritual leaves its center pearl on the altar.
        var centerRole = ritual == MoonOathRitual.SUMMON_BROTHER ? RecipeIngredientRole.CATALYST : RecipeIngredientRole.INPUT;
        var centerSlot = builder.addSlot(centerRole, CENTER_X, CENTER_Y).setStandardSlotBackground();
        centerSlot.addItemLike(ritual.centerOffering());
        StageTrialType stage = StageTrialType.forRitual(ritual);
        if (stage != null) {
            centerSlot.addRichTooltipCallback((slot, tooltip) -> {
                tooltip.add(Component.translatable("screen.howlingwerewolf.skill_points", stage.skillReward()));
                tooltip.add(Component.translatable("screen.howlingwerewolf.tree_points", stage.treeReward()));
            });
        }
        for (int i = 0; i < MoonOathRitual.OUTER_OFFSETS.size(); i++) {
            BlockPos offset = MoonOathRitual.OUTER_OFFSETS.get(i);
            int x = CENTER_X + Integer.signum(offset.getX()) * SLOT_SPACING;
            int y = CENTER_Y + Integer.signum(offset.getZ()) * SLOT_SPACING;
            builder.addSlot(RecipeIngredientRole.INPUT, x, y).setStandardSlotBackground()
                    .addItemLike(ritual.outerOffering(i));
        }
        if (ritual == MoonOathRitual.ALPHA_TRIAL) {
            addFirstWinReward(builder, CENTER_X - SLOT_SPACING, ModItems.WEREWOLF_POTION.get());
            addFirstWinReward(builder, CENTER_X, ModItems.MOONBANE_PEARL.get());
            addFirstWinReward(builder, CENTER_X + SLOT_SPACING, ModItems.ALPHA_WEREWOLF_BADGE.get());
        }
    }

    private static void addFirstWinReward(IRecipeLayoutBuilder builder, int x, ItemLike reward) {
        builder.addSlot(RecipeIngredientRole.OUTPUT, x, REWARDS_Y).setStandardSlotBackground()
                .addRichTooltipCallback((slot, tooltip) ->
                        tooltip.add(Component.translatable(TRANSLATION + "alpha_trial.first_reward")))
                .addItemLike(reward);
    }

    @Override
    public ResourceLocation getRegistryName(MoonOathRitual ritual) {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "moon_oath/" + ritual.id());
    }

    @Override
    public void draw(MoonOathRitual ritual, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        String key = TRANSLATION + ritual.id();
        graphics.drawString(font, Component.translatable(key + ".title"), 2, 2, 0xFF49355D, false);

        StageTrialType stage = StageTrialType.forRitual(ritual);
        Component requirements = ritual == MoonOathRitual.SUMMON_BROTHER || ritual == MoonOathRitual.MOONFALL
                ? Component.translatable(key + ".requirements")
                : Component.translatable(key + ".requirements", stage == null ? AlphaTrialManager.MIN_LEVEL : stage.requiredLevel(),
                        (int) AlphaTrialManager.BARRIER_RADIUS);
        int detailsWidth = getWidth() - DETAILS_X;
        int y = drawWrapped(graphics, font, requirements, DETAILS_X, 16, detailsWidth);
        y = drawWrapped(graphics, font, Component.translatable(key + ".result"), DETAILS_X, y + 3, detailsWidth);

        int diagramBottom = ritual == MoonOathRitual.ALPHA_TRIAL ? REWARDS_Y + 20 : CENTER_Y + SLOT_SPACING + 20;
        drawWrapped(graphics, font, Component.translatable(TRANSLATION + "layout", MoonOathRitual.OUTER_DISTANCE),
                2, Math.max(y + 4, diagramBottom), getWidth() - 4);
    }

    private static int drawWrapped(GuiGraphics graphics, Font font, Component text, int x, int y, int width) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, TEXT_COLOR, false);
            y += font.lineHeight + 1;
        }
        return y;
    }
}

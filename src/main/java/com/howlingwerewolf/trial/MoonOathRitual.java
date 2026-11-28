package com.howlingwerewolf.trial;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.function.Supplier;

/** The altar layout and offerings shared by gameplay and recipe viewers. */
public enum MoonOathRitual {
    ALPHA_TRIAL("alpha_trial", ModItems.ALPHA_WEREWOLF_BADGE, ModItems.MOONBANE_PEARL),
    SUMMON_BROTHER("summon_brother", ModItems.MOONBANE_PEARL, ModBlocks.WOLFSBANE);

    public static final int OUTER_DISTANCE = 3;
    public static final List<BlockPos> OUTER_OFFSETS = List.of(
            new BlockPos(0, 0, -OUTER_DISTANCE), new BlockPos(OUTER_DISTANCE, 0, 0),
            new BlockPos(0, 0, OUTER_DISTANCE), new BlockPos(-OUTER_DISTANCE, 0, 0));

    private final String id;
    private final Supplier<? extends ItemLike> center;
    private final Supplier<? extends ItemLike> outer;

    MoonOathRitual(String id, Supplier<? extends ItemLike> center, Supplier<? extends ItemLike> outer) {
        this.id = id;
        this.center = center;
        this.outer = outer;
    }

    public String id() { return id; }

    public ItemLike offering(boolean central) {
        return (central ? center : outer).get();
    }

    public boolean matchesOffering(ItemStack stack, boolean central) {
        return stack.is(offering(central).asItem());
    }
}

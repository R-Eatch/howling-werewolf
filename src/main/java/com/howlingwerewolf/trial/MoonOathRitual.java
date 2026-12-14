package com.howlingwerewolf.trial;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The altar layout and offerings shared by gameplay and recipe viewers. */
public enum MoonOathRitual {
    ALPHA_TRIAL("alpha_trial", () -> ModItems.ALPHA_WEREWOLF_BADGE.get(), () -> ModItems.MOONBANE_PEARL.get()),
    SUMMON_BROTHER("summon_brother", () -> ModItems.MOONBANE_PEARL.get(), () -> ModBlocks.WOLFSBANE.get()),
    OVERWORLD_TRIAL("overworld_trial", () -> ModItems.MOONBANE_PEARL.get()),
    NETHER_TRIAL("nether_trial", () -> ModItems.MOONBANE_PEARL.get()),
    END_TRIAL("end_trial", () -> ModItems.MOONBANE_PEARL.get()),
    MOONFALL("moonfall", () -> Items.NETHER_STAR, () -> ModItems.MOONBANE_PEARL.get());

    public static final int OUTER_DISTANCE = 3;
    public static final List<BlockPos> OUTER_OFFSETS = List.of(
            new BlockPos(0, 0, -OUTER_DISTANCE), new BlockPos(OUTER_DISTANCE, 0, 0),
            new BlockPos(0, 0, OUTER_DISTANCE), new BlockPos(-OUTER_DISTANCE, 0, 0));

    private final String id;
    private final Supplier<? extends ItemLike> center;
    private final List<Supplier<? extends ItemLike>> outer;

    MoonOathRitual(String id, Supplier<? extends ItemLike> center) {
        this.id = id;
        this.center = center;
        outer = List.of();
    }

    MoonOathRitual(String id, Supplier<? extends ItemLike> center, Supplier<? extends ItemLike> repeated) {
        this.id = id;
        this.center = center;
        outer = List.of(repeated, repeated, repeated, repeated);
    }

    public String id() { return id; }

    public ItemLike centerOffering() { return center.get(); }
    public Item outerOffering(int index) {
        StageTrialType stage = StageTrialType.forRitual(this);
        return stage == null ? outer.get(index).get().asItem()
                : BuiltInRegistries.ITEM.get(stage.outerOfferings().get(index));
    }

    public boolean matchesOffering(ItemStack stack, boolean central) {
        return central ? stack.is(centerOffering().asItem())
                : java.util.stream.IntStream.range(0, OUTER_OFFSETS.size()).anyMatch(i -> stack.is(outerOffering(i)));
    }

    public static boolean acceptsOffering(ItemStack stack, boolean central) {
        return !stack.isEmpty() && java.util.Arrays.stream(values()).anyMatch(ritual -> ritual.matchesOffering(stack, central));
    }

    public boolean matchesOuterAltars(List<RitualAltarBlockEntity> altars) {
        if (altars.size() != OUTER_OFFSETS.size()) return false;
        List<Item> remaining = new ArrayList<>(OUTER_OFFSETS.size());
        for (int i = 0; i < OUTER_OFFSETS.size(); i++) remaining.add(outerOffering(i));
        for (RitualAltarBlockEntity altar : altars) {
            if (!remaining.remove(altar.getOffering().getItem())) return false;
        }
        return remaining.isEmpty();
    }

    public static List<RitualAltarBlockEntity> findOuterAltars(ServerLevel level, BlockPos center) {
        List<RitualAltarBlockEntity> altars = new ArrayList<>(OUTER_OFFSETS.size());
        for (BlockPos offset : OUTER_OFFSETS) {
            BlockPos pos = center.offset(offset);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(ModBlocks.RITUAL_ALTAR.get())
                    || !(level.getBlockEntity(pos) instanceof RitualAltarBlockEntity altar)) return List.of();
            altars.add(altar);
        }
        return altars;
    }
}

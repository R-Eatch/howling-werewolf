package com.howlingwerewolf.content;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class AlphaWerewolfBadgeItem extends Item {
    public AlphaWerewolfBadgeItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc2")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc3")
                .withStyle(ChatFormatting.GRAY));
    }
}

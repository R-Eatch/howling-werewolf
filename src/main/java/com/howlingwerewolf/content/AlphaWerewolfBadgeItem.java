package com.howlingwerewolf.content;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;


public final class AlphaWerewolfBadgeItem extends Item {
    public AlphaWerewolfBadgeItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc2")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.howlingwerewolf.alpha_werewolf_badge.desc3")
                .withStyle(ChatFormatting.GRAY));
    }
}

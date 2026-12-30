package com.howlingwerewolf.content;

import com.howlingwerewolf.identity.IdentityTransitions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;


public final class WerewolfPotionItem extends Item {
    public WerewolfPotionItem(Item.Properties properties) {
        super(properties.stacksTo(16).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.howlingwerewolf.werewolf_potion.desc")
                .withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.accept(Component.translatable("item.howlingwerewolf.werewolf_potion.desc2")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.howlingwerewolf.werewolf_potion.hunter_warning")
                .withStyle(ChatFormatting.RED));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        if (!level.isClientSide() && living instanceof ServerPlayer player) {
            if (!IdentityTransitions.drink(player, IdentityTransitions.Potion.WOLF)) return stack;
        }
        return WolfsbanePotionItem.consumeAndReturnBottle(stack, living);
    }
}

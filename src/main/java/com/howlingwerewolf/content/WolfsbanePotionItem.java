package com.howlingwerewolf.content;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;


public final class WolfsbanePotionItem extends Item {
    public WolfsbanePotionItem(Item.Properties properties) {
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
        tooltip.accept(Component.translatable("item.howlingwerewolf.wolfsbane_potion.desc")
                .withStyle(ChatFormatting.DARK_GREEN));
        tooltip.accept(Component.translatable("item.howlingwerewolf.wolfsbane_potion.desc2")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        if (!level.isClientSide() && living instanceof ServerPlayer player) {
            java.util.Optional<com.howlingwerewolf.capability.WerewolfData> optional = WerewolfApi.get(player);
            if (!optional.isPresent()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.data_unavailable")
                        .withStyle(ChatFormatting.RED));
                return stack;
            }
            optional.ifPresent(data -> {
                if (data.isWerewolf() || data.isInfected()) {
                    WerewolfFormService.resetAll(player, data);
                    player.sendSystemMessage(Component.translatable("message.howlingwerewolf.cured")
                            .withStyle(ChatFormatting.GREEN));
                } else if (!com.howlingwerewolf.HWConfig.isHunterPathEnabled()) {
                    player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                            .withStyle(ChatFormatting.GRAY));
                } else if (HunterApi.isHunter(player)) {
                    HunterService.grantWolfsbaneRefresher(player);
                } else if (!HunterService.awakenFromWolfsbane(player)) {
                    player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                            .withStyle(ChatFormatting.GRAY));
                }
            });
        }
        return consumeAndReturnBottle(stack, living);
    }

    static ItemStack consumeAndReturnBottle(ItemStack stack, LivingEntity living) {
        if (living instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) {
                return bottle;
            }
            if (!player.getInventory().add(bottle)) {
                player.drop(bottle, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        return stack;
    }
}

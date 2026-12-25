package com.howlingwerewolf.content;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class WerewolfPotionItem extends Item {
    public WerewolfPotionItem() {
        super(new Item.Properties().stacksTo(16));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.howlingwerewolf.werewolf_potion.desc")
                .withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("item.howlingwerewolf.werewolf_potion.desc2")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.howlingwerewolf.werewolf_potion.hunter_warning")
                .withStyle(ChatFormatting.RED));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        if (!level.isClientSide && living instanceof ServerPlayer player) {
            java.util.Optional<com.howlingwerewolf.capability.WerewolfData> optional = WerewolfApi.get(player);
            if (!optional.isPresent()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.data_unavailable")
                        .withStyle(ChatFormatting.RED));
                return stack;
            }
            optional.ifPresent(data -> {
                if (data.isWerewolf()) {
                    player.sendSystemMessage(Component.translatable("message.howlingwerewolf.already_werewolf")
                            .withStyle(ChatFormatting.GRAY));
                } else if (HunterApi.isHunter(player)) {
                    // 1st Werewolf Potion neutralizes Wolfsbane and reverts the Hunter to an ordinary human.
                    HunterService.breakOath(player, true);
                } else {
                    // If the Hunter path is disabled and the player held a frozen oath, clear it to avoid hybrid state.
                    HunterService.breakOath(player, false);
                    WerewolfFormService.awakenFromPotion(player, data);
                    player.sendSystemMessage(Component.translatable("message.howlingwerewolf.potion_awakened")
                            .withStyle(ChatFormatting.DARK_PURPLE));
                }
            });
        }
        return WolfsbanePotionItem.consumeAndReturnBottle(stack, living);
    }
}

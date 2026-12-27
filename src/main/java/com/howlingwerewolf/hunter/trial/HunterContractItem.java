/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.trial;

import com.howlingwerewolf.hunter.HunterTrialType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Contract scroll used by Silver-Oath Hunters at night to initiate a promotion trial. */
public final class HunterContractItem extends Item {
    private final HunterTrialType trial;

    public HunterContractItem(HunterTrialType trial, Item.Properties properties) {
        super(properties.stacksTo(16).rarity(trial == HunterTrialType.MOON_RECKONING ? Rarity.EPIC : Rarity.RARE));
        this.trial = trial;
    }

    public HunterTrialType trial() {
        return trial;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.howlingwerewolf.contract_" + trial.id() + ".desc")
                .withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.translatable("item.howlingwerewolf.hunter_contract.use_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (HunterTrialManager.tryStart(serverPlayer, trial)) {
                if (!serverPlayer.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return InteractionResult.CONSUME;
            }
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }
}

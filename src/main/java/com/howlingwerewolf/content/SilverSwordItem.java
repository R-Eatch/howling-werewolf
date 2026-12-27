/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * Silver Sword item supporting shield-like Right-Click blocking once ascended to Tier 4 (Sovereign Eclipse).
 * Tiers 0-3 pass right-click through cleanly so offhand shields, crossbows, and items behave identically to vanilla.
 */
public final class SilverSwordItem extends Item {
    public static final int GUARD_USE_DURATION = 72000;

    public SilverSwordItem(Properties properties) {
        super(properties.sword(ToolMaterial.IRON, 3.0F, -2.4F));
    }

    public static boolean canBlockWith(Player player, ItemStack stack) {
        if (player == null || stack == null || !stack.is(ModItems.SILVER_SWORD.get())) return false;
        int gearTier = HunterForgeRules.getTier(stack);
        if (gearTier < HunterTier.MAX_WEAPON_TIER) return false;
        boolean blockAllowed = HunterApi.get(player)
                .map(com.howlingwerewolf.hunter.HunterData::tier4SwordBlockEnabled)
                .orElseGet(HunterApi::isTier4BlockEnabledOnCurrentSide);
        if (!blockAllowed) return false;
        if (!HunterApi.canUseEquipmentTier(player, gearTier)) return false;
        return !player.getCooldowns().isOnCooldown(stack);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return HunterApi.isTier4BlockEnabledOnCurrentSide() && HunterForgeRules.getTier(stack) >= HunterTier.MAX_WEAPON_TIER
                ? ItemUseAnimation.BLOCK : ItemUseAnimation.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        boolean blockAllowed = entity instanceof Player player
                ? HunterApi.get(player).map(com.howlingwerewolf.hunter.HunterData::tier4SwordBlockEnabled)
                        .orElseGet(HunterApi::isTier4BlockEnabledOnCurrentSide)
                : HunterApi.isTier4BlockEnabledOnCurrentSide();
        return blockAllowed && HunterForgeRules.getTier(stack) >= HunterTier.MAX_WEAPON_TIER
                ? GUARD_USE_DURATION : 0;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int gearTier = HunterForgeRules.getTier(stack);
        if (gearTier < HunterTier.MAX_WEAPON_TIER) {
            return InteractionResult.PASS;
        }
        boolean blockAllowed = HunterApi.get(player)
                .map(com.howlingwerewolf.hunter.HunterData::tier4SwordBlockEnabled)
                .orElseGet(HunterApi::isTier4BlockEnabledOnCurrentSide);
        if (!blockAllowed) {
            return InteractionResult.PASS;
        }
        // Yield mainhand guard when offhand holds an actively usable item (food, potions, shield, crossbow, blocks).
        if (hand == InteractionHand.MAIN_HAND) {
            ItemStack offhand = player.getOffhandItem();
            if (!offhand.isEmpty() && (offhand.getUseAnimation() != ItemUseAnimation.NONE
                    || offhand.has(net.minecraft.core.component.DataComponents.FOOD)
                    || offhand.getItem() instanceof net.minecraft.world.item.BlockItem)) {
                return InteractionResult.PASS;
            }
        }
        if (!HunterApi.canUseEquipmentTier(player, gearTier)) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                HunterEquipmentEvents.notifyTierBlocked(sp, gearTier);
            }
            return InteractionResult.FAIL;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }
}

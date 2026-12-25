/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Silver Sword item supporting shield-like Right-Click blocking once ascended to Tier 4 (Sovereign Eclipse).
 * Tiers 0-3 pass right-click through cleanly so offhand shields, crossbows, and items behave identically to vanilla.
 */
public final class SilverSwordItem extends SwordItem {
    public static final int GUARD_USE_DURATION = 72000;

    public SilverSwordItem(Tier tier, Properties properties) {
        super(tier, properties);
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
        return !player.getCooldowns().isOnCooldown(stack.getItem());
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return HunterApi.isTier4BlockEnabledOnCurrentSide() && HunterForgeRules.getTier(stack) >= HunterTier.MAX_WEAPON_TIER
                ? UseAnim.BLOCK : UseAnim.NONE;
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int gearTier = HunterForgeRules.getTier(stack);
        if (gearTier < HunterTier.MAX_WEAPON_TIER) {
            return InteractionResultHolder.pass(stack);
        }
        boolean blockAllowed = HunterApi.get(player)
                .map(com.howlingwerewolf.hunter.HunterData::tier4SwordBlockEnabled)
                .orElseGet(HunterApi::isTier4BlockEnabledOnCurrentSide);
        if (!blockAllowed) {
            return InteractionResultHolder.pass(stack);
        }
        // Yield mainhand guard when offhand holds an actively usable item (food, potions, shield, crossbow, blocks).
        if (hand == InteractionHand.MAIN_HAND) {
            ItemStack offhand = player.getOffhandItem();
            if (!offhand.isEmpty() && (offhand.getUseAnimation() != UseAnim.NONE
                    || offhand.has(net.minecraft.core.component.DataComponents.FOOD)
                    || offhand.getItem() instanceof net.minecraft.world.item.BlockItem)) {
                return InteractionResultHolder.pass(stack);
            }
        }
        if (!HunterApi.canUseEquipmentTier(player, gearTier)) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                HunterEquipmentEvents.notifyTierBlocked(sp, gearTier);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
}

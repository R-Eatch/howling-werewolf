/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.content;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Silver Sword item supporting shield-like Right-Click blocking once ascended to Tier 4 (Sovereign Eclipse),
 * plus dynamic Tier 1-4 max durability via Forge's {@link #getMaxDamage(ItemStack)}.
 */
public final class SilverSwordItem extends SwordItem {
    public static final int GUARD_USE_DURATION = 72000;

    public SilverSwordItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        int tier = HunterForgeRules.getTier(stack);
        if (tier <= 0) return super.getMaxDamage(stack);
        int scaled = HunterForgeRules.maxDurabilityFor(stack, tier);
        return scaled > 0 ? scaled : super.getMaxDamage(stack);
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
    public int getUseDuration(ItemStack stack) {
        return HunterApi.isTier4BlockEnabledOnCurrentSide() && HunterForgeRules.getTier(stack) >= HunterTier.MAX_WEAPON_TIER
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
                    || offhand.isEdible()
                    || offhand.getItem() instanceof BlockItem)) {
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

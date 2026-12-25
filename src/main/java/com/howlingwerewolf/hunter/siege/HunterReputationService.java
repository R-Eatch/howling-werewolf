/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.siege;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Applies Silver-Oath Reputation trade discounts cleanly without leaking between players:
 * - Villagers: applies additive discount only when MerchantMenu opens (preserving vanilla zombie-cure/gossip
 *   discounts). Villager.stopTrading resets prices before PlayerContainerEvent.Close.
 * - Silver-Oath Moonwardens: strips any prior rep-gated shelves before re-populating per-visitor so
 *   non-hunters never see high-reputation stock.
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterReputationService {
    private record ActiveVillagerDiscount(Villager villager, List<OfferDelta> deltas) {}
    private record OfferDelta(MerchantOffer offer, int appliedDelta) {}

    private static final Map<ServerPlayer, Villager> PENDING_VILLAGER = new WeakHashMap<>();
    private static final Map<ServerPlayer, ActiveVillagerDiscount> ACTIVE_VILLAGER_DISCOUNTS = new WeakHashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void captureVillagerInteraction(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)
                || (player.isSecondaryUseActive()
                        && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()))) return;
        if (!(event.getTarget() instanceof Villager villager) || !villager.isAlive()
                || villager.isBaby() || villager.isSleeping() || villager.isTrading()) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data != null && data.isHunter() && data.hasDiscountCharges()) {
            PENDING_VILLAGER.put(player, villager);
        } else {
            PENDING_VILLAGER.remove(player);
        }
    }

    @SubscribeEvent
    public static void onMerchantMenuOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getContainer() instanceof MerchantMenu)) {
            PENDING_VILLAGER.remove(player);
            return;
        }
        Villager villager = PENDING_VILLAGER.remove(player);
        if (villager == null || !villager.isAlive() || villager.getTradingPlayer() != player) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || !data.isHunter() || !data.hasDiscountCharges()) return;

        restoreActiveVillagerDiscount(player);
        float rate = data.villagerDiscountRate();
        List<OfferDelta> applied = new ArrayList<>();
        for (MerchantOffer offer : villager.getOffers()) {
            int baseCount = offer.getBaseCostA().getCount();
            if (baseCount <= 1) continue;
            int currentCost = offer.getCostA().getCount();
            if (currentCost <= 1) continue;
            int reduction = Math.max(1, Math.round(baseCount * rate));
            int delta = Math.min(currentCost - 1, reduction);
            if (delta > 0) {
                offer.addToSpecialPriceDiff(-delta);
                applied.add(new OfferDelta(offer, delta));
            }
        }
        if (!applied.isEmpty()) {
            ACTIVE_VILLAGER_DISCOUNTS.put(player, new ActiveVillagerDiscount(villager, applied));
        }
    }

    /** Consumes 1 siege discount charge on a discounted vanilla Villager trade; refreshes offers live on 0. */
    @SubscribeEvent
    public static void onVillagerTrade(TradeWithVillagerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getAbstractVillager() instanceof Villager villager)) return;
        ActiveVillagerDiscount active = ACTIVE_VILLAGER_DISCOUNTS.get(player);
        if (active == null || active.villager() != villager) return;
        boolean discountedOffer = active.deltas().stream().anyMatch(d -> d.offer() == event.getMerchantOffer());
        if (!discountedOffer) return;

        HunterData data = HunterApi.get(player).orElse(null);
        boolean consumed = data != null && data.consumeDiscountCharge();
        if (consumed) {
            HunterNetwork.sync(player, data);
            notifyDiscountCharge(player, data);
        }
        if (!consumed || !data.hasDiscountCharges()) {
            restoreActiveVillagerDiscount(player);
            if (player.containerMenu instanceof MerchantMenu menu) {
                player.sendMerchantOffers(menu.containerId, villager.getOffers(),
                        villager.getVillagerData().getLevel(), villager.getVillagerXp(),
                        villager.showProgressBar(), villager.canRestock());
            }
        }
    }

    /** Consumes 1 siege discount charge & persists Hunter offer uses on Moonwarden trade; refreshes live on 0 or disable. */
    public static void onWardenTradeCompleted(ServerPlayer player, SettlementLeaderEntity warden, MerchantOffer offer) {
        onWardenTradeCompleted(player, warden, offer, null);
    }

    public static void onWardenTradeCompleted(ServerPlayer player, SettlementLeaderEntity warden, MerchantOffer offer,
                                              @org.jetbrains.annotations.Nullable Map<String, Integer> hunterOfferUses) {
        if (hunterOfferUses != null) {
            String key = hunterOfferKey(offer);
            if (key != null) {
                hunterOfferUses.put(key, Math.min(offer.getMaxUses(), offer.getUses()));
            }
        }
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || !data.isHunter()) {
            for (MerchantOffer o : warden.getOffers()) {
                o.resetSpecialPriceDiff();
            }
            if (player.containerMenu instanceof MerchantMenu) {
                player.closeContainer();
            }
            return;
        }
        if (offer.getSpecialPriceDiff() >= 0) return;
        boolean consumed = data.consumeDiscountCharge();
        if (consumed) {
            HunterNetwork.sync(player, data);
            notifyDiscountCharge(player, data);
        }
        if (!consumed || !data.hasDiscountCharges()) {
            for (MerchantOffer o : warden.getOffers()) {
                o.resetSpecialPriceDiff();
            }
            if (player.containerMenu instanceof MerchantMenu menu) {
                player.sendMerchantOffers(menu.containerId, warden.getOffers(),
                        1, 0, warden.showProgressBar(), warden.canRestock());
            }
        }
    }

    private static void notifyDiscountCharge(ServerPlayer player, HunterData data) {
        int remaining = data.getDiscountCharges();
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.discount_used",
                    remaining, data.maxDiscountCharges()).withStyle(ChatFormatting.AQUA), true);
        } else {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.discount_exhausted")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    @SubscribeEvent
    public static void onMerchantMenuClose(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restoreActiveVillagerDiscount(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PENDING_VILLAGER.remove(player);
            restoreActiveVillagerDiscount(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : new ArrayList<>(ACTIVE_VILLAGER_DISCOUNTS.keySet())) {
            restoreActiveVillagerDiscount(player);
        }
        PENDING_VILLAGER.clear();
        ACTIVE_VILLAGER_DISCOUNTS.clear();
    }

    private static void restoreActiveVillagerDiscount(ServerPlayer player) {
        ActiveVillagerDiscount active = ACTIVE_VILLAGER_DISCOUNTS.remove(player);
        // Only undo our discount while the same trade session is still active. Adding
        // it back after vanilla reset would charge the next customer a premium.
        if (active == null || active.villager().getTradingPlayer() != player) return;
        for (OfferDelta delta : active.deltas()) {
            delta.offer().addToSpecialPriceDiff(delta.appliedDelta());
        }
    }

    /** Returns true for direct material-for-material Pelt <-> Fang swaps (kept fixed so discounts never create a loop). */
    private static boolean isHunterBarterOffer(MerchantOffer offer) {
        ItemStack costA = offer.getBaseCostA();
        ItemStack result = offer.getResult();
        return (costA.is(ModItems.WEREWOLF_PELT.get()) && result.is(HunterItems.WOLF_FANG.get()))
                || (costA.is(HunterItems.WOLF_FANG.get()) && result.is(ModItems.WEREWOLF_PELT.get()));
    }

    private static @org.jetbrains.annotations.Nullable String hunterOfferKey(MerchantOffer offer) {
        ItemStack costA = offer.getBaseCostA();
        ItemStack result = offer.getResult();
        if (costA.is(ModItems.WEREWOLF_PELT.get()) && result.is(HunterItems.WOLF_FANG.get())) return "pelt_to_fang";
        if (costA.is(HunterItems.WOLF_FANG.get()) && result.is(ModItems.WEREWOLF_PELT.get())) return "fang_to_pelt";
        if (costA.is(ModItems.SILVER_INGOT.get()) && result.is(HunterItems.LUNAR_QUENCH_DUST.get())) return "silver_to_dust";
        if (costA.is(HunterItems.WOLF_FANG.get()) && result.is(HunterItems.SILVER_REPAIR_KIT.get())) return "fang_to_kit";
        if (result.is(HunterBlocks.SILVER_FORGE_ANVIL.get().asItem())) return "rep1_anvil";
        if (costA.is(Items.EMERALD) && result.is(HunterItems.LUNAR_QUENCH_DUST.get())) return "rep1_dust";
        if (costA.is(Items.EMERALD) && result.is(HunterItems.SILVER_REPAIR_KIT.get())) return "rep1_kit";
        if (result.is(HunterItems.CONTRACT_FOREST_PURGE.get())) return "rep2_contract1";
        if (result.is(HunterItems.CONTRACT_TRIBE_CRACKDOWN.get())) return "rep2_contract2";
        if (costA.is(Items.EMERALD) && result.is(HunterItems.WOLF_FANG.get())) return "rep4_fang";
        if (result.is(HunterItems.CONTRACT_MOON_RECKONING.get())) return "rep4_contract3";
        return null;
    }

    private static void addTrackedOffer(MerchantOffers offers, MerchantOffer offer,
                                        @org.jetbrains.annotations.Nullable Map<String, Integer> hunterOfferUses) {
        if (hunterOfferUses != null) {
            String key = hunterOfferKey(offer);
            if (key != null) {
                int used = Math.clamp(hunterOfferUses.getOrDefault(key, 0), 0, offer.getMaxUses());
                for (int i = 0; i < used; i++) {
                    offer.increaseUses();
                }
            }
        }
        offers.add(offer);
    }

    /** Prepares Moonwarden offers dynamically per visitor — never leaks exclusive shelves to non-hunters. */
    public static void prepareWardenOffers(ServerPlayer visitor, MerchantOffers offers) {
        prepareWardenOffers(visitor, offers, null);
    }

    public static void prepareWardenOffers(ServerPlayer visitor, MerchantOffers offers,
                                           @org.jetbrains.annotations.Nullable Map<String, Integer> hunterOfferUses) {
        Set<Item> exclusiveItems = Set.of(
                HunterBlocks.SILVER_FORGE_ANVIL.get().asItem(),
                HunterItems.LUNAR_QUENCH_DUST.get(),
                HunterItems.SILVER_REPAIR_KIT.get(),
                HunterItems.CONTRACT_FOREST_PURGE.get(),
                HunterItems.CONTRACT_TRIBE_CRACKDOWN.get(),
                HunterItems.WOLF_FANG.get(),
                HunterItems.CONTRACT_MOON_RECKONING.get());
        offers.removeIf(o -> exclusiveItems.contains(o.getResult().getItem()) || isHunterBarterOffer(o));
        for (MerchantOffer offer : offers) {
            offer.resetSpecialPriceDiff();
        }

        HunterData data = HunterApi.get(visitor).orElse(null);
        if (data == null || !data.isHunter()) return;

        // Hunter-exclusive drop-rate balanced barter & field-supply offers (available to all Silver-Oath Hunters):
        // Pelts (50% + Looting) are more plentiful than Fangs (50-60% fixed), so 3 Pelts -> 1 Fang and 2 Fangs -> 3 Pelts.
        // Round-trip 6 Pelts -> 2 Fangs -> 3 Pelts is strictly non-profitable and exempt from reputation discounts.
        addTrackedOffer(offers, new MerchantOffer(
                new ItemCost(ModItems.WEREWOLF_PELT.get(), 3), Optional.empty(),
                new ItemStack(HunterItems.WOLF_FANG.get(), 1), 6, 0, 0.0F), hunterOfferUses);
        addTrackedOffer(offers, new MerchantOffer(
                new ItemCost(HunterItems.WOLF_FANG.get(), 2), Optional.empty(),
                new ItemStack(ModItems.WEREWOLF_PELT.get(), 3), 6, 0, 0.0F), hunterOfferUses);
        addTrackedOffer(offers, new MerchantOffer(
                new ItemCost(ModItems.SILVER_INGOT.get(), 4),
                Optional.of(new ItemCost(Items.EMERALD, 2)),
                new ItemStack(HunterItems.LUNAR_QUENCH_DUST.get(), 2), 4, 0, 0.0F), hunterOfferUses);
        addTrackedOffer(offers, new MerchantOffer(
                new ItemCost(HunterItems.WOLF_FANG.get(), 2),
                Optional.of(new ItemCost(ModItems.SILVER_INGOT.get(), 2)),
                new ItemStack(HunterItems.SILVER_REPAIR_KIT.get(), 1), 4, 0, 0.0F), hunterOfferUses);

        int rep = data.getReputationLevel();
        if (rep >= 1) {
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 16), Optional.empty(),
                    new ItemStack(HunterBlocks.SILVER_FORGE_ANVIL.get(), 1), 1, 0, 0.0F), hunterOfferUses);
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 8), Optional.empty(),
                    new ItemStack(HunterItems.LUNAR_QUENCH_DUST.get(), 2), 4, 0, 0.0F), hunterOfferUses);
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 10), Optional.empty(),
                    new ItemStack(HunterItems.SILVER_REPAIR_KIT.get(), 2), 4, 0, 0.0F), hunterOfferUses);
        }
        if (rep >= 2) {
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 10), Optional.empty(),
                    new ItemStack(HunterItems.CONTRACT_FOREST_PURGE.get(), 1), 2, 0, 0.0F), hunterOfferUses);
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 18), Optional.empty(),
                    new ItemStack(HunterItems.CONTRACT_TRIBE_CRACKDOWN.get(), 1), 2, 0, 0.0F), hunterOfferUses);
        }
        if (rep >= 4) {
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 12), Optional.empty(),
                    new ItemStack(HunterItems.WOLF_FANG.get(), 2), 3, 0, 0.0F), hunterOfferUses);
            addTrackedOffer(offers, new MerchantOffer(new ItemCost(Items.EMERALD, 24),
                    Optional.of(new ItemCost(ModItems.MOONBANE_PEARL.get(), 1)),
                    new ItemStack(HunterItems.CONTRACT_MOON_RECKONING.get(), 1), 2, 0, 0.0F), hunterOfferUses);
        }

        if (data.hasDiscountCharges()) {
            applyDiscount(offers, data.wardenDiscountRate());
        }
    }

    public static void applyDiscount(MerchantOffers offers, float discountRate) {
        if (discountRate <= 0.001F) return;
        for (MerchantOffer offer : offers) {
            if (isHunterBarterOffer(offer)) continue;
            int baseCount = offer.getBaseCostA().getCount();
            if (baseCount <= 1) continue;
            int reduction = Math.max(1, Math.round(baseCount * discountRate));
            int clamped = Math.min(baseCount - 1, reduction);
            offer.setSpecialPriceDiff(-clamped);
        }
    }

    private HunterReputationService() {}
}

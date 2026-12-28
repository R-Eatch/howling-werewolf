package com.howlingwerewolf.entity;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.WerewolfTrades.MerchantRole;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;

final class WerewolfTrades {
    private static final ResourceKey<TradeSet> POOL = ResourceKey.create(Registries.TRADE_SET,
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "werewolf_brother"));

    enum MerchantRole {
        WARDEN(2, 2, 0, 0, 1, 4, 3, 2, 1),
        CHIEF(2, 2, 0, 0, 2, 5, 4, 2, 1),
        BROTHER(3, 3, 2, 1, 3, 12, 8, 4, 3);

        final int resources, pelts, trophies, trailSupplies, specials;
        final int resourceUses, peltUses, pearlUses, potionUses;

        MerchantRole(int resources, int pelts, int trophies, int trailSupplies, int specials,
                     int resourceUses, int peltUses, int pearlUses, int potionUses) {
            this.resources = resources;
            this.pelts = pelts;
            this.trophies = trophies;
            this.trailSupplies = trailSupplies;
            this.specials = specials;
            this.resourceUses = resourceUses;
            this.peltUses = peltUses;
            this.pearlUses = pearlUses;
            this.potionUses = potionUses;
        }
    }

    private enum Category { RESOURCE, BUY_PELT, SELL_PELT, TROPHY, TRAIL_SUPPLY, PEARL, POTION }

    private record Trade(MerchantOffer offer, Category category, MerchantRole specialty) {
        MerchantOffer forRole(MerchantRole role) {
            if (role == MerchantRole.BROTHER) return offer.copy();
            int maxUses = switch (category) {
                case RESOURCE, TRAIL_SUPPLY -> role.resourceUses;
                case BUY_PELT, SELL_PELT, TROPHY -> role.peltUses;
                case PEARL -> role.pearlUses;
                case POTION -> role.potionUses;
            };
            return new MerchantOffer(offer.getItemCostA(), offer.getItemCostB(), offer.getResult().copy(),
                    maxUses, offer.getXp(), offer.getPriceMultiplier());
        }
    }

    static void draw(AbstractVillager merchant, ServerLevel level, MerchantOffers offers, MerchantRole role) {
        var pool = level.registryAccess().lookupOrThrow(Registries.TRADE_SET).getOptional(POOL).orElse(null);
        if (pool == null) return;
        var context = new LootContext.Builder(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, merchant.position())
                .withParameter(LootContextParams.THIS_ENTITY, merchant)
                .withParameter(LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED, Unit.INSTANCE)
                .create(LootContextParamSets.VILLAGER_TRADE)).create(pool.randomSequence());
        int limit = role == MerchantRole.BROTHER ? pool.calculateNumberOfTrades(context) : role.resources + role.pelts + role.specials;
        if (limit <= 0) return;

        List<Trade> resources = new ArrayList<>();
        List<Trade> buys = new ArrayList<>();
        List<Trade> sells = new ArrayList<>();
        List<Trade> trophies = new ArrayList<>();
        List<Trade> supplies = new ArrayList<>();
        boolean hunters = HWConfig.isHunterPathEnabled();
        List<Trade> specials = new ArrayList<>();
        for (var entry : pool.trades()) {
            var offer = entry.value().getOffer(context);
            if (offer == null) continue;
            Trade trade = classify(offer);
            switch (trade.category()) {
                case RESOURCE -> resources.add(trade);
                case BUY_PELT -> buys.add(trade);
                case SELL_PELT -> sells.add(trade);
                case TROPHY -> {
                    if (role == MerchantRole.BROTHER && (hunters || offer.getResult().is(ModItems.SILVERHIDE.get()))) trophies.add(trade);
                }
                case TRAIL_SUPPLY -> {
                    if (role == MerchantRole.BROTHER) supplies.add(trade);
                }
                case PEARL, POTION -> {
                    if (trade.specialty() == null || trade.specialty() == role || role == MerchantRole.BROTHER) specials.add(trade);
                }
            }
        }

        RandomSource random = context.getRandom();
        List<Trade> all = new ArrayList<>();
        if (pool.allowDuplicates() && role == MerchantRole.BROTHER) {
            all.addAll(resources);
            all.addAll(buys);
            all.addAll(sells);
            all.addAll(trophies);
            all.addAll(supplies);
            all.addAll(specials);
        }
        // Reserve both directions even when an external trade set reduces the requested count.
        add(offers, buys, role, random, limit);
        add(offers, sells, role, random, limit);
        for (int i = 0; i < role.resources; i++) add(offers, resources, role, random, limit);
        if (role.pelts == 3) {
            List<Trade> extra = (buys.isEmpty() || (!sells.isEmpty() && random.nextBoolean())) ? sells : buys;
            add(offers, extra, role, random, limit);
        }
        int draws = Math.min(role.trophies, trophies.size());
        for (int i = 0; i < draws; i++) add(offers, trophies, role, random, limit);
        for (int i = 0; i < role.trailSupplies + role.trophies - draws; i++) add(offers, supplies, role, random, limit);
        for (int i = 0; i < role.specials; i++) add(offers, specials, role, random, limit);
        if (offers.size() >= limit) return;

        List<Trade> remaining = new ArrayList<>(resources);
        remaining.addAll(buys);
        remaining.addAll(sells);
        remaining.addAll(trophies);
        remaining.addAll(supplies);
        remaining.addAll(specials);
        while (!remaining.isEmpty() && offers.size() < limit) add(offers, remaining, role, random, limit);
        if (!all.isEmpty()) {
            while (offers.size() < limit) offers.add(all.get(random.nextInt(all.size())).forRole(role));
        }
    }

    private static Trade classify(MerchantOffer offer) {
        var output = offer.getResult();
        var input = offer.getBaseCostA();
        if (input.is(HunterItems.WOLF_FANG.get()) || output.is(HunterItems.WOLF_FANG.get())
                || output.is(HunterItems.SILVER_REPAIR_KIT.get()) || output.is(HunterItems.LUNAR_QUENCH_DUST.get())
                || output.is(ModItems.SILVERHIDE.get())) return new Trade(offer, Category.TROPHY, MerchantRole.BROTHER);
        if (output.is(Items.AMETHYST_SHARD) || output.is(Items.GLOWSTONE_DUST)
                || output.is(Items.BLAZE_POWDER) || output.is(Items.COOKED_BEEF)) {
            return new Trade(offer, Category.TRAIL_SUPPLY, MerchantRole.BROTHER);
        }
        if (output.is(ModItems.WEREWOLF_PELT.get())) {
            return new Trade(offer, Category.BUY_PELT,
                    input.is(ModItems.SILVER_INGOT.get()) ? MerchantRole.WARDEN
                            : input.is(ModBlocks.WOLFSBANE.get().asItem()) ? MerchantRole.CHIEF : null);
        }
        if (input.is(ModItems.WEREWOLF_PELT.get())) {
            return new Trade(offer, Category.SELL_PELT,
                    output.is(ModItems.SILVER_INGOT.get()) ? MerchantRole.WARDEN
                            : output.is(ModBlocks.WOLFSBANE.get().asItem()) ? MerchantRole.CHIEF : null);
        }
        if (output.is(ModItems.MOONBANE_PEARL.get())) {
            return new Trade(offer, Category.PEARL, input.is(ModBlocks.WOLFSBANE.get().asItem()) ? MerchantRole.CHIEF : null);
        }
        if (output.is(ModItems.WEREWOLF_POTION.get())) return new Trade(offer, Category.POTION, MerchantRole.CHIEF);
        if (output.is(ModItems.WOLFSBANE_POTION.get())) return new Trade(offer, Category.POTION, MerchantRole.WARDEN);
        if (output.is(ModItems.SILVER_INGOT.get())) return new Trade(offer, Category.RESOURCE, MerchantRole.WARDEN);
        if (output.is(ModBlocks.WOLFSBANE.get().asItem())) return new Trade(offer, Category.RESOURCE, MerchantRole.CHIEF);
        return new Trade(offer, Category.RESOURCE, null);
    }

    private static void add(MerchantOffers offers, List<Trade> pool, MerchantRole role, RandomSource random, int limit) {
        if (offers.size() >= limit || pool.isEmpty()) return;
        int totalWeight = 0;
        for (Trade trade : pool) totalWeight += weight(trade, role);
        int pick = random.nextInt(totalWeight);
        for (int i = 0; i < pool.size(); i++) {
            pick -= weight(pool.get(i), role);
            if (pick < 0) {
                offers.add(pool.remove(i).forRole(role));
                return;
            }
        }
        offers.add(pool.remove(pool.size() - 1).forRole(role));
    }

    private static int weight(Trade trade, MerchantRole role) {
        if (role == MerchantRole.BROTHER) return 1;
        if (role == MerchantRole.WARDEN) return trade.specialty() == MerchantRole.WARDEN ? 2 : 1;
        return (trade.category() == Category.PEARL || (trade.specialty() == MerchantRole.CHIEF && trade.category() != Category.POTION)) ? 2 : 1;
    }

    private WerewolfTrades() {}
}

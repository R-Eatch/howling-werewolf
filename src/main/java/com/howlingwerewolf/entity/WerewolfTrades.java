package com.howlingwerewolf.entity;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.content.HunterItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

final class WerewolfTrades {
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

    private record Trade(Category category, Supplier<? extends ItemLike> input, int inputCount,
                         Supplier<? extends ItemLike> extra, int extraCount, Supplier<? extends ItemLike> output,
                         int outputCount, MerchantRole specialty, boolean hunterPathOnly) {
        MerchantOffer offer(MerchantRole role) {
            int uses = switch (category) {
                case RESOURCE, TRAIL_SUPPLY -> role.resourceUses;
                case BUY_PELT, SELL_PELT, TROPHY -> role.peltUses;
                case PEARL -> role.pearlUses;
                case POTION -> role.potionUses;
            };
            Optional<ItemCost> second = extra == null ? Optional.empty() : Optional.of(new ItemCost(extra.get(), extraCount));
            return new MerchantOffer(new ItemCost(input.get(), inputCount), second, new ItemStack(output.get(), outputCount), uses, 0, 0.0F);
        }
    }

    private static final List<Trade> TRADES = List.of(
            trade(Category.RESOURCE, () -> Items.EMERALD, 6, ModItems.SILVER_INGOT, 4, MerchantRole.WARDEN),
            trade(Category.RESOURCE, () -> Items.IRON_INGOT, 16, ModItems.SILVER_INGOT, 2, MerchantRole.WARDEN),
            trade(Category.RESOURCE, ModBlocks.WOLFSBANE, 4, ModItems.SILVER_INGOT, 2, MerchantRole.WARDEN),
            trade(Category.RESOURCE, ModItems.SILVER_INGOT, 4, ModBlocks.WOLFSBANE, 2, MerchantRole.CHIEF),
            trade(Category.RESOURCE, () -> Items.EMERALD, 4, ModBlocks.WOLFSBANE, 4, MerchantRole.CHIEF),
            trade(Category.BUY_PELT, ModBlocks.WOLFSBANE, 4, ModItems.WEREWOLF_PELT, 1, MerchantRole.CHIEF),
            trade(Category.BUY_PELT, ModItems.SILVER_INGOT, 4, ModItems.WEREWOLF_PELT, 1, MerchantRole.WARDEN),
            trade(Category.SELL_PELT, ModItems.WEREWOLF_PELT, 1, ModBlocks.WOLFSBANE, 2, MerchantRole.CHIEF),
            trade(Category.SELL_PELT, ModItems.WEREWOLF_PELT, 1, ModItems.SILVER_INGOT, 2, MerchantRole.WARDEN),
            // Summoned Werewolf Merchant expanded trophy & Hunter-craft barter pool (strictly non-arbitrageable).
            hunterTrade(Category.TROPHY, ModItems.WEREWOLF_PELT, 3, null, 0, HunterItems.WOLF_FANG, 1),
            hunterTrade(Category.TROPHY, HunterItems.WOLF_FANG, 2, null, 0, ModItems.WEREWOLF_PELT, 3),
            hunterTrade(Category.TROPHY, () -> Items.EMERALD, 8, null, 0, HunterItems.WOLF_FANG, 1),
            hunterTrade(Category.TROPHY, HunterItems.WOLF_FANG, 2, null, 0, ModItems.SILVER_INGOT, 3),
            hunterTrade(Category.TROPHY, ModItems.SILVER_INGOT, 4, () -> Items.EMERALD, 3, HunterItems.LUNAR_QUENCH_DUST, 2),
            hunterTrade(Category.TROPHY, HunterItems.WOLF_FANG, 2, ModItems.SILVER_INGOT, 3, HunterItems.SILVER_REPAIR_KIT, 1),
            trade(Category.TROPHY, () -> Items.EMERALD, 10, ModItems.SILVERHIDE, 2, MerchantRole.BROTHER),
            // Summoned Werewolf Merchant wilderness catalyst & trail ration pool.
            trade(Category.TRAIL_SUPPLY, () -> Items.EMERALD, 4, () -> Items.AMETHYST_SHARD, 4, MerchantRole.BROTHER),
            trade(Category.TRAIL_SUPPLY, () -> Items.EMERALD, 4, () -> Items.GLOWSTONE_DUST, 4, MerchantRole.BROTHER),
            trade(Category.TRAIL_SUPPLY, () -> Items.EMERALD, 3, () -> Items.BLAZE_POWDER, 4, MerchantRole.BROTHER),
            trade(Category.TRAIL_SUPPLY, () -> Items.EMERALD, 2, () -> Items.COOKED_BEEF, 6, MerchantRole.BROTHER),
            new Trade(Category.PEARL, () -> Items.EMERALD, 12, ModBlocks.WOLFSBANE, 4, ModItems.MOONBANE_PEARL, 1, null, false),
            new Trade(Category.PEARL, ModBlocks.WOLFSBANE, 6, () -> Items.DIAMOND, 1, ModItems.MOONBANE_PEARL, 1, MerchantRole.CHIEF, false),
            new Trade(Category.POTION, ModBlocks.WOLFSBANE, 4, () -> Items.EMERALD, 2, ModItems.WEREWOLF_POTION, 1, MerchantRole.CHIEF, false),
            new Trade(Category.POTION, ModItems.SILVER_INGOT, 4, () -> Items.EMERALD, 2, ModItems.WOLFSBANE_POTION, 1, MerchantRole.WARDEN, false));

    static void draw(MerchantOffers offers, MerchantRole role, RandomSource random) {
        boolean hunterEnabled = HWConfig.isHunterPathEnabled();
        List<Trade> resources = new ArrayList<>();
        List<Trade> buys = new ArrayList<>();
        List<Trade> sells = new ArrayList<>();
        List<Trade> trophies = new ArrayList<>();
        List<Trade> trailSupplies = new ArrayList<>();
        List<Trade> specials = new ArrayList<>();
        for (Trade trade : TRADES) {
            if (trade.hunterPathOnly() && !hunterEnabled) continue;
            switch (trade.category()) {
                case RESOURCE -> resources.add(trade);
                case BUY_PELT -> buys.add(trade);
                case SELL_PELT -> sells.add(trade);
                case TROPHY -> {
                    if (trade.specialty() == role) trophies.add(trade);
                }
                case TRAIL_SUPPLY -> {
                    if (trade.specialty() == role) trailSupplies.add(trade);
                }
                case PEARL, POTION -> {
                    if (trade.specialty() == null || trade.specialty() == role || role == MerchantRole.BROTHER) specials.add(trade);
                }
            }
        }
        for (int i = 0; i < role.resources && !resources.isEmpty(); i++) offers.add(take(resources, role, random));
        if (!buys.isEmpty()) offers.add(take(buys, role, random));
        if (!sells.isEmpty()) offers.add(take(sells, role, random));
        if (role.pelts == 3) {
            List<Trade> extraPelt = random.nextBoolean() ? buys : sells;
            if (!extraPelt.isEmpty()) offers.add(take(extraPelt, role, random));
        }
        int trophyDraws = 0;
        for (int i = 0; i < role.trophies && !trophies.isEmpty(); i++) {
            offers.add(take(trophies, role, random));
            trophyDraws++;
        }
        int trailQuota = role.trailSupplies + Math.max(0, role.trophies - trophyDraws);
        for (int i = 0; i < trailQuota && !trailSupplies.isEmpty(); i++) {
            offers.add(take(trailSupplies, role, random));
        }
        for (int i = 0; i < role.specials && !specials.isEmpty(); i++) offers.add(take(specials, role, random));
    }

    private static MerchantOffer take(List<Trade> pool, MerchantRole role, RandomSource random) {
        int totalWeight = 0;
        for (Trade trade : pool) totalWeight += weight(trade, role);
        int pick = random.nextInt(totalWeight);
        for (int i = 0; i < pool.size(); i++) {
            pick -= weight(pool.get(i), role);
            if (pick < 0) return pool.remove(i).offer(role);
        }
        return pool.remove(pool.size() - 1).offer(role);
    }

    private static int weight(Trade trade, MerchantRole role) {
        if (role == MerchantRole.BROTHER) return 1;
        if (role == MerchantRole.WARDEN) return trade.specialty() == MerchantRole.WARDEN ? 2 : 1;
        return (trade.category() == Category.PEARL || (trade.specialty() == MerchantRole.CHIEF && trade.category() != Category.POTION)) ? 2 : 1;
    }

    private static Trade trade(Category category, Supplier<? extends ItemLike> input, int inputCount,
                               Supplier<? extends ItemLike> output, int outputCount, MerchantRole specialty) {
        return new Trade(category, input, inputCount, null, 0, output, outputCount, specialty, false);
    }

    private static Trade hunterTrade(Category category, Supplier<? extends ItemLike> input, int inputCount,
                                     Supplier<? extends ItemLike> extra, int extraCount,
                                     Supplier<? extends ItemLike> output, int outputCount) {
        return new Trade(category, input, inputCount, extra, extraCount, output, outputCount, MerchantRole.BROTHER, true);
    }

    private WerewolfTrades() {}
}

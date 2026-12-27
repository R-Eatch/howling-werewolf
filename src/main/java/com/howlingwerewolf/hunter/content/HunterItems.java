/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.trial.HunterContractItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.util.function.Supplier;

/** Decoupled registry for Silver-Oath Hunter materials and promotion contracts. */
public final class HunterItems {
    public static final ModRegistry.Items ITEMS = new ModRegistry.Items();

    /** Mid/late-game drop from Feral Werewolves, Tribe Werewolves, Chiefs, and Siege Leaders. */
    public static final Supplier<Item> WOLF_FANG = ITEMS.register("wolf_fang",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Endgame core dropped by the Tier 3 Hunter promotion boss and high-tier siege bosses. */
    public static final Supplier<Item> ECLIPSE_SILVER_CORE = ITEMS.register("eclipse_silver_core",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    /** Silver-moon tempering powder consumed at the Tempering Anvil to reroll pending affixes. */
    public static final Supplier<Item> LUNAR_QUENCH_DUST = ITEMS.register("lunar_quench_dust",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Field-craft silver repair kit consumed at the Tempering Anvil to mend Tier 1+ Hunter gear. */
    public static final Supplier<Item> SILVER_REPAIR_KIT = ITEMS.register("silver_repair_kit",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final Supplier<HunterContractItem> CONTRACT_FOREST_PURGE = ITEMS.register("contract_forest_purge",
            () -> new HunterContractItem(HunterTrialType.FOREST_PURGE));

    public static final Supplier<HunterContractItem> CONTRACT_TRIBE_CRACKDOWN = ITEMS.register("contract_tribe_crackdown",
            () -> new HunterContractItem(HunterTrialType.TRIBE_CRACKDOWN));

    public static final Supplier<HunterContractItem> CONTRACT_MOON_RECKONING = ITEMS.register("contract_moon_reckoning",
            () -> new HunterContractItem(HunterTrialType.MOON_RECKONING));

    public static void initialize() {}

    private HunterItems() {}
}

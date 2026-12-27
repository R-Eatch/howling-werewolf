/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.content;

import com.howlingwerewolf.content.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.Supplier;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.trial.HunterContractItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Decoupled registry for Silver-Oath Hunter materials and promotion contracts. */
public final class HunterItems {
    public static final ModRegistry.Items ITEMS = new ModRegistry.Items();

    /** Mid/late-game drop from Feral Werewolves, Tribe Werewolves, Chiefs, and Siege Leaders. */
    public static final Supplier<Item> WOLF_FANG = ITEMS.registerItem("wolf_fang", properties -> new Item(properties.rarity(Rarity.UNCOMMON)));

    /** Endgame core dropped by the Tier 3 Hunter promotion boss and high-tier siege bosses. */
    public static final Supplier<Item> ECLIPSE_SILVER_CORE = ITEMS.registerItem("eclipse_silver_core", properties -> new Item(properties.rarity(Rarity.RARE).fireResistant()));

    /** Silver-moon tempering powder consumed at the Tempering Anvil to reroll pending affixes. */
    public static final Supplier<Item> LUNAR_QUENCH_DUST = ITEMS.registerItem("lunar_quench_dust", properties -> new Item(properties.rarity(Rarity.UNCOMMON)));

    /** Field-craft silver repair kit consumed at the Tempering Anvil to mend Tier 1+ Hunter gear. */
    public static final Supplier<Item> SILVER_REPAIR_KIT = ITEMS.registerItem("silver_repair_kit", properties -> new Item(properties.rarity(Rarity.UNCOMMON)));

    public static final Supplier<HunterContractItem> CONTRACT_FOREST_PURGE = ITEMS.registerItem("contract_forest_purge", properties -> new HunterContractItem(HunterTrialType.FOREST_PURGE, properties));

    public static final Supplier<HunterContractItem> CONTRACT_TRIBE_CRACKDOWN = ITEMS.registerItem("contract_tribe_crackdown", properties -> new HunterContractItem(HunterTrialType.TRIBE_CRACKDOWN, properties));

    public static final Supplier<HunterContractItem> CONTRACT_MOON_RECKONING = ITEMS.registerItem("contract_moon_reckoning", properties -> new HunterContractItem(HunterTrialType.MOON_RECKONING, properties));

    public static void initialize() {}

    private HunterItems() {}
}

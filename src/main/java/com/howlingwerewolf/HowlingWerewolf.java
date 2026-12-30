/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;
import com.howlingwerewolf.content.*;
import com.howlingwerewolf.event.*;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.HunterMenus;
import com.howlingwerewolf.hunter.gear.HunterDataComponents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.capability.ModAttachments;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

public final class HowlingWerewolf implements ModInitializer {
    public static final String MOD_ID = "howlingwerewolf";
    public static final Logger LOGGER = LogUtils.getLogger();
    @Override public void onInitialize() {
        HWConfig.load();
        HunterNetwork.invalidateTuning();
        HWConfig.warnProgressionLimits();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            HWConfig.load();
            HunterNetwork.invalidateTuning();
            HWConfig.warnProgressionLimits();
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.END_DATA_PACK_RELOAD
                .register((server, manager, success) -> {
                    if (success) {
                        HWConfig.load();
                        HunterNetwork.invalidateTuning();
                        HWConfig.warnProgressionLimits();
                        FabricEvents.reloadHunterConfig(server);
                        for (var player : server.getPlayerList().getPlayers()) {
                            com.howlingwerewolf.capability.WerewolfApi.get(player).ifPresent(data -> ModNetwork.sync(player, data));
                        }
                    }
                });
        ModItems.ITEMS.getClass();
        ModBlocks.BLOCKS.getClass();
        ModEntities.ENTITIES.getClass();
        ModBlockEntities.BLOCK_ENTITIES.getClass();
        ModRecipes.SERIALIZERS.getClass();
        ModPlacementModifiers.PLACEMENT_MODIFIERS.getClass();
        ModStructures.TYPES.getClass();
        com.howlingwerewolf.content.DoubleLootCount.register();
        ModSounds.initialize();
        ModAttachments.initialize();
        HunterDataComponents.initialize();
        HunterBlocks.initialize();
        HunterItems.initialize();
        HunterBlockEntities.initialize();
        HunterMenus.initialize();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ModRegistry.id("main"), FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.howlingwerewolf"))
            .icon(() -> new ItemStack(ModItems.MOONBANE_PEARL.get()))
            .displayItems((parameters, output) -> {
                ModItems.ITEMS_LIST.forEach(item -> output.accept(item.get()));
                output.accept(HunterBlocks.SILVER_FORGE_ANVIL.get());
                output.accept(HunterItems.WOLF_FANG.get());
                output.accept(HunterItems.ECLIPSE_SILVER_CORE.get());
                output.accept(HunterItems.LUNAR_QUENCH_DUST.get());
                output.accept(HunterItems.SILVER_REPAIR_KIT.get());
                output.accept(HunterItems.CONTRACT_FOREST_PURGE.get());
                output.accept(HunterItems.CONTRACT_TRIBE_CRACKDOWN.get());
                output.accept(HunterItems.CONTRACT_MOON_RECKONING.get());
                output.accept(ModBlocks.SILVER_ORE.get()); output.accept(ModBlocks.DEEPSLATE_SILVER_ORE.get());
                output.accept(ModBlocks.WOLFSBANE.get()); output.accept(ModBlocks.RITUAL_ALTAR.get());
                output.accept(ModBlocks.CENTRAL_RITUAL_ALTAR.get());
            }).build());
        addToVanillaCreativeTabs();
        ModEntityEvents.register();
        ModNetwork.register();
        com.howlingwerewolf.moonfall.MoonfallRitual.register();
        FabricEvents.register();
        com.howlingwerewolf.companion.CompanionEvents.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            com.howlingwerewolf.command.WerewolfCommands.register(dispatcher);
        });
    }

    /** Fabric pages modded tabs after the vanilla ones, so the first page also lists every item by category. */
    private static void addToVanillaCreativeTabs() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            entries.accept(ModItems.SILVER_INGOT.get()); entries.accept(ModItems.MOONBANE_PEARL.get());
            entries.accept(ModItems.ALPHA_WEREWOLF_BADGE.get());
            entries.accept(ModItems.WEREWOLF_PELT.get());
            entries.accept(ModItems.SILVERHIDE.get());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.accept(ModItems.SILVER_SWORD.get());
            entries.accept(ModItems.HUNTER_CROSSBOW.get());
            entries.accept(ModItems.SILVERHIDE_HELMET.get());
            entries.accept(ModItems.SILVERHIDE_CHESTPLATE.get());
            entries.accept(ModItems.SILVERHIDE_LEGGINGS.get());
            entries.accept(ModItems.SILVERHIDE_BOOTS.get());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
            entries.accept(ModItems.WOLFSBANE_POTION.get()); entries.accept(ModItems.WEREWOLF_POTION.get());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> {
            entries.accept(ModItems.WEREWOLF_SPAWN_EGG.get()); entries.accept(ModItems.HUNTER_SPAWN_EGG.get());
            entries.accept(ModItems.ALPHA_WEREWOLF_SPAWN_EGG.get());
            entries.accept(ModItems.HUNTER_CAPTAIN_SPAWN_EGG.get());
            entries.accept(ModItems.TRIBE_CHIEF_SPAWN_EGG.get());
            entries.accept(ModItems.TRIBE_WEREWOLF_SPAWN_EGG.get());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> {
            entries.accept(ModBlocks.SILVER_ORE.get()); entries.accept(ModBlocks.DEEPSLATE_SILVER_ORE.get());
            entries.accept(ModBlocks.WOLFSBANE.get());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            entries.accept(ModBlocks.RITUAL_ALTAR.get()); entries.accept(ModBlocks.CENTRAL_RITUAL_ALTAR.get());
        });
    }
}

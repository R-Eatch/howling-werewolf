/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModBlockEntities;
import com.howlingwerewolf.content.ModBiomeModifiers;
import com.howlingwerewolf.content.ModPlacementModifiers;
import com.howlingwerewolf.content.ModRecipes;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.content.ModStructures;
import com.howlingwerewolf.content.WerewolfPotionBrewingRecipe;
import com.howlingwerewolf.content.WolfsbaneBrewingRecipe;
import com.howlingwerewolf.capability.ModAttachments;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.HunterMenus;
import com.howlingwerewolf.hunter.gear.HunterDataComponents;
import com.howlingwerewolf.trial.stage.StageTrialController;
import com.howlingwerewolf.event.ModEntityEvents;
import com.howlingwerewolf.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(HowlingWerewolf.MOD_ID)
public final class HowlingWerewolf {
    public static final String MOD_ID = "howlingwerewolf";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.howlingwerewolf"))
                    .icon(() -> new ItemStack(ModItems.MOONBANE_PEARL.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SILVER_INGOT.get());
                        output.accept(ModItems.MOONBANE_PEARL.get());
                        output.accept(ModItems.SILVER_SWORD.get());
                        output.accept(ModItems.HUNTER_CROSSBOW.get());
                        output.accept(ModItems.WEREWOLF_PELT.get());
                        output.accept(ModItems.SILVERHIDE.get());
                        output.accept(ModItems.SILVERHIDE_HELMET.get());
                        output.accept(ModItems.SILVERHIDE_CHESTPLATE.get());
                        output.accept(ModItems.SILVERHIDE_LEGGINGS.get());
                        output.accept(ModItems.SILVERHIDE_BOOTS.get());
                        output.accept(ModItems.WOLFSBANE_POTION.get());
                        output.accept(ModItems.WEREWOLF_POTION.get());
                        output.accept(ModItems.ALPHA_WEREWOLF_BADGE.get());
                        output.accept(ModItems.WEREWOLF_SPAWN_EGG.get());
                        output.accept(ModItems.HUNTER_SPAWN_EGG.get());
                        output.accept(ModItems.ALPHA_WEREWOLF_SPAWN_EGG.get());
                        output.accept(ModItems.HUNTER_CAPTAIN_SPAWN_EGG.get());
                        output.accept(ModItems.TRIBE_CHIEF_SPAWN_EGG.get());
                        output.accept(ModItems.TRIBE_WEREWOLF_SPAWN_EGG.get());
                        output.accept(ModBlocks.SILVER_ORE.get());
                        output.accept(ModBlocks.DEEPSLATE_SILVER_ORE.get());
                        output.accept(ModBlocks.WOLFSBANE.get());
                        output.accept(ModBlocks.RITUAL_ALTAR.get());
                        output.accept(ModBlocks.CENTRAL_RITUAL_ALTAR.get());
                        output.accept(HunterBlocks.SILVER_FORGE_ANVIL.get());
                        output.accept(HunterItems.WOLF_FANG.get());
                        output.accept(HunterItems.ECLIPSE_SILVER_CORE.get());
                        output.accept(HunterItems.LUNAR_QUENCH_DUST.get());
                        output.accept(HunterItems.SILVER_REPAIR_KIT.get());
                        output.accept(HunterItems.CONTRACT_FOREST_PURGE.get());
                        output.accept(HunterItems.CONTRACT_TRIBE_CRACKDOWN.get());
                        output.accept(HunterItems.CONTRACT_MOON_RECKONING.get());
                    }).build());

    public HowlingWerewolf(IEventBus modBus, ModContainer modContainer) {
        ModItems.ITEMS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        HunterDataComponents.COMPONENTS.register(modBus);
        HunterBlocks.BLOCKS.register(modBus);
        HunterBlockEntities.BLOCK_ENTITIES.register(modBus);
        HunterItems.ITEMS.register(modBus);
        HunterMenus.MENUS.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModPlacementModifiers.PLACEMENT_MODIFIERS.register(modBus);
        ModStructures.TYPES.register(modBus);
        com.howlingwerewolf.content.DoubleLootCount.TYPES.register(modBus);
        ModBiomeModifiers.BIOME_MODIFIER_SERIALIZERS.register(modBus);
        ModAttachments.ATTACHMENT_TYPES.register(modBus);
        StageTrialController.registerTickets(modBus);
        TABS.register(modBus);
        modBus.addListener(ModEntityEvents::registerSpawnPlacements);
        modBus.addListener(ModNetwork::register);
        NeoForge.EVENT_BUS.addListener(ModEntityEvents::filterPotentialSpawns);
        NeoForge.EVENT_BUS.addListener(HowlingWerewolf::registerBrewingRecipes);
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading event) -> {
            if (event.getConfig().getSpec() != HWConfig.SPEC) return;
            HWConfig.migrateIfNeeded();
            HWConfig.refreshFearImmunity();
        });
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading event) -> {
            if (event.getConfig().getSpec() != HWConfig.SPEC) return;
            HWConfig.migrateIfNeeded();
            HWConfig.refreshFearImmunity();
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) return;
            // File watchers may reload off-thread. Refresh the clients watching each player, too.
            server.execute(() -> {
                if (!HWConfig.isHunterSkillsEnabled()) {
                    com.howlingwerewolf.hunter.ability.HunterAbilityService.clearActiveEffects();
                }
                for (var player : server.getPlayerList().getPlayers()) {
                    com.howlingwerewolf.capability.WerewolfApi.get(player)
                            .ifPresent(data -> ModNetwork.sync(player, data));
                    com.howlingwerewolf.hunter.HunterApi.get(player).ifPresent(hunterData -> {
                        hunterData.clearLockedSkillBuffs();
                        if (!hunterData.hasSkill(com.howlingwerewolf.hunter.HunterSkill.SILVER_SNARE)) {
                            com.howlingwerewolf.hunter.ability.HunterAbilityService.clearCasterSnares(player.getUUID());
                        }
                        if (!hunterData.hunterPathEnabled()) {
                            com.howlingwerewolf.hunter.siege.HunterReputationService.revokeHunterOffers(player);
                        }
                        com.howlingwerewolf.hunter.gear.HunterEquipmentEvents.refreshEquippedGearAttributes(player);
                        com.howlingwerewolf.hunter.network.HunterNetwork.sync(player, hunterData);
                    });
                }
                if (!HWConfig.isHunterSkillsEnabled()) {
                    com.howlingwerewolf.hunter.ability.HunterAbilityService.clearActiveEffects();
                }
                for (var player : server.getPlayerList().getPlayers()) {
                    HunterApi.get(player).ifPresent(data -> {
                        data.clearLockedSkillBuffs();
                        if (!data.hasSkill(com.howlingwerewolf.hunter.HunterSkill.SILVER_SNARE)) {
                            com.howlingwerewolf.hunter.ability.HunterAbilityService.clearCasterSnares(player.getUUID());
                        }
                        if (!data.hunterPathEnabled()) {
                            com.howlingwerewolf.hunter.siege.HunterReputationService.revokeHunterOffers(player);
                        }
                        com.howlingwerewolf.hunter.gear.HunterEquipmentEvents.refreshEquippedGearAttributes(player);
                        com.howlingwerewolf.hunter.network.HunterNetwork.sync(player, data);
                    });
                }
            });
        });
        modContainer.registerConfig(ModConfig.Type.COMMON, HWConfig.SPEC, MOD_ID + "-common.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, HWClientConfig.SPEC, MOD_ID + "-client.toml");
    }

    private static void registerBrewingRecipes(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addRecipe(new WolfsbaneBrewingRecipe());
        event.getBuilder().addRecipe(new WerewolfPotionBrewingRecipe());
    }
}

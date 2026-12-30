/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.DoubleLootCount;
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
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.event.ModEntityEvents;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

@Mod(HowlingWerewolf.MOD_ID)
public final class HowlingWerewolf {
    public static final String MOD_ID = "howlingwerewolf";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = TABS.register("main", () ->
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
                        output.accept(com.howlingwerewolf.hunter.content.HunterBlocks.SILVER_FORGE_ANVIL.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.WOLF_FANG.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.ECLIPSE_SILVER_CORE.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.LUNAR_QUENCH_DUST.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.SILVER_REPAIR_KIT.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.CONTRACT_FOREST_PURGE.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.CONTRACT_TRIBE_CRACKDOWN.get());
                        output.accept(com.howlingwerewolf.hunter.content.HunterItems.CONTRACT_MOON_RECKONING.get());
                    }).build());

    public HowlingWerewolf() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        ModStructures.TYPES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModPlacementModifiers.PLACEMENT_MODIFIERS.register(modBus);
        DoubleLootCount.TYPES.register(modBus);
        ModBiomeModifiers.BIOME_MODIFIER_SERIALIZERS.register(modBus);
        com.howlingwerewolf.hunter.content.HunterBlocks.BLOCKS.register(modBus);
        com.howlingwerewolf.hunter.content.HunterBlockEntities.BLOCK_ENTITIES.register(modBus);
        com.howlingwerewolf.hunter.content.HunterItems.ITEMS.register(modBus);
        com.howlingwerewolf.hunter.forge.HunterMenus.MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(this::commonSetup);
        modBus.addListener((net.minecraftforge.fml.event.config.ModConfigEvent.Loading event) -> {
            if (event.getConfig().getSpec() != HWConfig.SPEC) return;
            HWConfig.migrateIfNeeded();
            HWConfig.refreshFearImmunity();
            com.howlingwerewolf.hunter.network.HunterNetwork.invalidateTuning();
            HWConfig.warnProgressionLimits();
        });
        modBus.addListener((net.minecraftforge.fml.event.config.ModConfigEvent.Reloading event) -> {
            if (event.getConfig().getSpec() != HWConfig.SPEC) return;
            HWConfig.migrateIfNeeded();
            HWConfig.refreshFearImmunity();
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) return;
            // File watchers may reload off-thread. Refresh the clients watching each player, too.
            server.execute(() -> {
                com.howlingwerewolf.hunter.network.HunterNetwork.invalidateTuning();
                HWConfig.warnProgressionLimits();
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
            });
        });
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, HWConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HWClientConfig.SPEC, MOD_ID + "-client.toml");
        MinecraftForge.EVENT_BUS.addListener(ModEntityEvents::filterPotentialSpawns);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            ModEntityEvents.registerSpawnPlacements();
            BrewingRecipeRegistry.addRecipe(new WolfsbaneBrewingRecipe());
            BrewingRecipeRegistry.addRecipe(new WerewolfPotionBrewingRecipe());
        });
    }
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModBlockEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void registerHunterItemProperties(net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent event) {
        com.howlingwerewolf.hunter.client.HunterItemModelProperties.register(event);
    }

    public static final ModelLayerLocation QUADRUPED_WEREWOLF_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "quadruped_werewolf"), "main");
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "howlingwerewolf"));
    public static final KeyMapping OPEN_PROGRESSION = new KeyMapping(
            "key.howlingwerewolf.open_progression", InputConstants.Type.KEYSYM, InputConstants.KEY_K,
            KEY_CATEGORY);
    public static final KeyMapping TRANSFORM = new KeyMapping(
            "key.howlingwerewolf.transform", InputConstants.Type.KEYSYM, InputConstants.KEY_J,
            KEY_CATEGORY);
    public static final KeyMapping OPEN_COMPANIONS = new KeyMapping(
            "key.howlingwerewolf.open_companions", InputConstants.Type.KEYSYM, InputConstants.KEY_C,
            KEY_CATEGORY);
    public static final KeyMapping OPEN_SKILL_WHEEL = new KeyMapping(
            "key.howlingwerewolf.skill_wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT,
            KEY_CATEGORY);
    public static final KeyMapping BEAST_MODE = new KeyMapping(
            "key.howlingwerewolf.beast_mode", InputConstants.Type.KEYSYM, InputConstants.KEY_H,
            KEY_CATEGORY);
    public static final KeyMapping QUADRUPED_MODE = new KeyMapping(
            "key.howlingwerewolf.quadruped_mode", InputConstants.Type.KEYSYM, InputConstants.KEY_G,
            KEY_CATEGORY);
    public static final KeyMapping NIGHT_VISION = new KeyMapping(
            "key.howlingwerewolf.night_vision", InputConstants.Type.KEYSYM, InputConstants.KEY_V,
            KEY_CATEGORY);
    public static final KeyMapping SUMMON_WOLF_SPIRIT = new KeyMapping(
            "key.howlingwerewolf.summon_wolf_spirit", InputConstants.Type.KEYSYM, InputConstants.KEY_N,
            KEY_CATEGORY);
    public static final KeyMapping BLOODY_BITE = new KeyMapping(
            "key.howlingwerewolf.bloody_bite", InputConstants.Type.KEYSYM, InputConstants.KEY_B,
            KEY_CATEGORY);
    public static final KeyMapping POUNCE = new KeyMapping(
            "key.howlingwerewolf.pounce", InputConstants.Type.KEYSYM, InputConstants.KEY_Z, KEY_CATEGORY);
    public static final KeyMapping SCENT_TRACKING = new KeyMapping(
            "key.howlingwerewolf.scent_tracking", InputConstants.Type.KEYSYM, InputConstants.KEY_X, KEY_CATEGORY);
    public static final KeyMapping MOONBLOOD_SURGE = new KeyMapping(
            "key.howlingwerewolf.moonblood_surge", InputConstants.Type.KEYSYM, InputConstants.KEY_R,
            KEY_CATEGORY);
    public static final KeyMapping SEISMIC_HOWL = new KeyMapping(
            "key.howlingwerewolf.seismic_howl", InputConstants.Type.KEYSYM, InputConstants.KEY_Y,
            KEY_CATEGORY);

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(PunchyCompat::register);
    }

    @SubscribeEvent
    public static void registerSkinReloadListener(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "werewolf_skins"), new WerewolfSkinCatalog());
        Identifier models = Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "modern_models");
        event.addListener(models, new ModernModelResources());
        event.addDependency(net.neoforged.neoforge.client.resources.VanillaClientListeners.TEXTURES, models);
        event.addDependency(models, net.neoforged.neoforge.client.resources.VanillaClientListeners.ENTITY_RENDERER);
        Identifier hunters = Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_models");
        event.addListener(hunters, new HunterModelResources());
        event.addDependency(hunters, net.neoforged.neoforge.client.resources.VanillaClientListeners.ENTITY_RENDERER);
        event.addListener(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "dynamic_animations"),
                new com.howlingwerewolf.client.animation.DynamicAnimationResources());
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PROGRESSION);
        event.register(OPEN_SKILL_WHEEL);
        event.register(OPEN_COMPANIONS);
        event.register(TRANSFORM);
        event.register(BEAST_MODE);
        event.register(QUADRUPED_MODE);
        event.register(NIGHT_VISION);
        event.register(SUMMON_WOLF_SPIRIT);
        event.register(BLOODY_BITE);
        event.register(POUNCE);
        event.register(SCENT_TRACKING);
        event.register(MOONBLOOD_SURGE);
        event.register(SEISMIC_HOWL);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(com.howlingwerewolf.hunter.forge.HunterMenus.SILVER_FORGE.get(),
                com.howlingwerewolf.hunter.client.SilverForgeScreen::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(QUADRUPED_WEREWOLF_LAYER,
                QuadrupedWerewolfModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (var skinModel : event.getSkins()) {
            event.getPlayerRenderer(skinModel).addLayer(new ModernPlayerOverlayLayer(event.getPlayerRenderer(skinModel)));
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HUNTER.get(), HunterRenderer::new);
        event.registerEntityRenderer(ModEntities.ALPHA_WEREWOLF.get(), AlphaWerewolfRenderer::new);
        event.registerEntityRenderer(ModEntities.ALPHA_MINION.get(), AlphaMinionRenderer::new);
        event.registerEntityRenderer(ModEntities.WEREWOLF.get(), WerewolfEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.WEREWOLF_COMPANION.get(), CompanionRenderer::new);
        event.registerEntityRenderer(ModEntities.HUNTER_CAPTAIN.get(), HunterCaptainRenderer::new);
        event.registerEntityRenderer(ModEntities.TRIBE_CHIEF.get(), TribeChiefRenderer::new);
        event.registerEntityRenderer(ModEntities.TRIBE_WEREWOLF.get(), context -> new WerewolfNpcRenderer<>(context,
                com.howlingwerewolf.WerewolfForm.WEREWOLF, 0.55F) {});
        event.registerEntityRenderer(ModEntities.SQUAD_HEALING_POTION.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RITUAL_ALTAR.get(),
                RitualAltarRenderer::new);
        event.registerBlockEntityRenderer(com.howlingwerewolf.hunter.content.HunterBlockEntities.SILVER_FORGE_ANVIL.get(),
                com.howlingwerewolf.hunter.client.SilverForgeAnvilRenderer::new);
    }

    @SubscribeEvent
    public static void preparePlayerRenderers(EntityRenderersEvent.AddLayers event) {
        ClientForgeEvents.initializeRenderers(event.getContext());
    }

    @SubscribeEvent
    public static void registerRenderStateModifiers(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new com.google.common.reflect.TypeToken<
                WerewolfLivingRenderer<net.minecraft.world.entity.LivingEntity,
                        net.minecraft.client.renderer.entity.state.HumanoidRenderState, ?>>() {},
                (entity, state) -> state.setRenderData(WerewolfRenderData.KEY, WerewolfRenderData.forEntity(entity, state.partialTick)));
        event.registerAvatarEntityModifier(new net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier() {
            @Override
            public <T extends net.minecraft.world.entity.Avatar & net.minecraft.client.entity.ClientAvatarEntity>
                    void accept(T avatar, net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
                if (avatar instanceof net.minecraft.client.player.AbstractClientPlayer player) {
                    var data = WerewolfRenderData.forEntity(player, state.partialTick);
                    ClientForgeEvents.extractMouthItem(player, data.mouthItem());
                    state.setRenderData(WerewolfRenderData.KEY, data);
                    if (data.preview()) {
                        state.nameTag = null;
                        state.scoreText = null;
                    } else if (data.perceptionSuffix() != null && state.nameTag != null) {
                        state.nameTag = state.nameTag.copy().append(data.perceptionSuffix());
                    }
                }
            }
        });
    }

    private ClientModEvents() {}
}

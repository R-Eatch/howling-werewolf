package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModBlockEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModEvents {
    public static final ModelLayerLocation HUNTER_LAYER = new ModelLayerLocation(
            new ResourceLocation(HowlingWerewolf.MOD_ID, "hunter"), "main");
    public static final ModelLayerLocation QUADRUPED_WEREWOLF_LAYER = new ModelLayerLocation(
            new ResourceLocation(HowlingWerewolf.MOD_ID, "quadruped_werewolf"), "main");
    public static final KeyMapping OPEN_PROGRESSION = new KeyMapping(
            "key.howlingwerewolf.open_progression", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
            "key.categories.howlingwerewolf");
    public static final KeyMapping TRANSFORM = new KeyMapping(
            "key.howlingwerewolf.transform", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J,
            "key.categories.howlingwerewolf");
    public static final KeyMapping BEAST_MODE = new KeyMapping(
            "key.howlingwerewolf.beast_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H,
            "key.categories.howlingwerewolf");
    public static final KeyMapping QUADRUPED_MODE = new KeyMapping(
            "key.howlingwerewolf.quadruped_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G,
            "key.categories.howlingwerewolf");
    public static final KeyMapping NIGHT_VISION = new KeyMapping(
            "key.howlingwerewolf.night_vision", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
            "key.categories.howlingwerewolf");
    public static final KeyMapping SUMMON_WOLF_SPIRIT = new KeyMapping(
            "key.howlingwerewolf.summon_wolf_spirit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N,
            "key.categories.howlingwerewolf");
    public static final KeyMapping BLOODY_BITE = new KeyMapping(
            "key.howlingwerewolf.bloody_bite", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
            "key.categories.howlingwerewolf");
    public static final KeyMapping POUNCE = new KeyMapping(
            "key.howlingwerewolf.pounce", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z,
            "key.categories.howlingwerewolf");
    public static final KeyMapping SCENT_TRACKING = new KeyMapping(
            "key.howlingwerewolf.scent_tracking", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
            "key.categories.howlingwerewolf");
    public static final KeyMapping MOONBLOOD_SURGE = new KeyMapping(
            "key.howlingwerewolf.moonblood_surge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
            "key.categories.howlingwerewolf");
    public static final KeyMapping SEISMIC_HOWL = new KeyMapping(
            "key.howlingwerewolf.seismic_howl", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y,
            "key.categories.howlingwerewolf");
    public static final KeyMapping OPEN_COMPANIONS = new KeyMapping(
            "key.howlingwerewolf.open_companions", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            "key.categories.howlingwerewolf");
    public static final KeyMapping OPEN_SKILL_WHEEL = new KeyMapping(
            "key.howlingwerewolf.skill_wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT,
            "key.categories.howlingwerewolf");

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(PunchyCompat::register);
        event.enqueueWork(HunterCrossbowRender::registerProperties);
        event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(
                com.howlingwerewolf.hunter.forge.HunterMenus.SILVER_FORGE.get(),
                com.howlingwerewolf.hunter.client.SilverForgeScreen::new));
    }

    @SubscribeEvent
    public static void registerSkinReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new ModernModelResources());
        event.registerReloadListener(new com.howlingwerewolf.client.animation.DynamicAnimationResources());
        event.registerReloadListener(new WerewolfSkinCatalog());
        event.registerReloadListener(new HunterModelResources());
    }

    @SubscribeEvent
    public static void registerSkillOverlay(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("skill_effects", (forgeGui, graphics, partialTick, width, height) ->
                ClientSkillScreenEffects.draw(graphics, partialTick));
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PROGRESSION);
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
        event.register(OPEN_SKILL_WHEEL);
        event.register(OPEN_COMPANIONS);
        event.register(com.howlingwerewolf.hunter.client.HunterClientEvents.OPEN_HANDBOOK);
        event.register(com.howlingwerewolf.hunter.client.HunterClientEvents.SKILL_HAWKEYE);
        event.register(com.howlingwerewolf.hunter.client.HunterClientEvents.SKILL_SILVER_SNARE);
        event.register(com.howlingwerewolf.hunter.client.HunterClientEvents.SKILL_MOON_JUDGMENT);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HUNTER_LAYER, HunterModel::fallbackLayer);
        event.registerLayerDefinition(QUADRUPED_WEREWOLF_LAYER,
                QuadrupedWerewolfModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (var skinModel : event.getSkins()) {
            if (event.getSkin(skinModel) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new ModernPlayerOverlayLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HUNTER.get(), HunterRenderer::new);
        event.registerEntityRenderer(ModEntities.ALPHA_WEREWOLF.get(), AlphaWerewolfRenderer::new);
        event.registerEntityRenderer(ModEntities.ALPHA_MINION.get(),
                context -> new WerewolfNpcRenderer<com.howlingwerewolf.entity.AlphaMinionEntity>(context, com.howlingwerewolf.WerewolfForm.QUADRUPED, 0.5F));
        event.registerEntityRenderer(ModEntities.WEREWOLF.get(), WerewolfEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.WEREWOLF_COMPANION.get(), CompanionRenderer::new);
        event.registerEntityRenderer(ModEntities.HUNTER_CAPTAIN.get(), HunterCaptainRenderer::new);
        event.registerEntityRenderer(ModEntities.TRIBE_CHIEF.get(), TribeChiefRenderer::new);
        event.registerEntityRenderer(ModEntities.TRIBE_WEREWOLF.get(), context -> new WerewolfNpcRenderer<>(context,
                com.howlingwerewolf.WerewolfForm.WEREWOLF, 0.55F));
        event.registerEntityRenderer(ModEntities.SQUAD_HEALING_POTION.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RITUAL_ALTAR.get(),
                RitualAltarRenderer::new);
        event.registerBlockEntityRenderer(com.howlingwerewolf.hunter.content.HunterBlockEntities.SILVER_FORGE_ANVIL.get(),
                com.howlingwerewolf.hunter.client.SilverForgeAnvilRenderer::new);
    }

    private ClientModEvents() {}
}

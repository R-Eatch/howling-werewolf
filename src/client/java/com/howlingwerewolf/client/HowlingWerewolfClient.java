package com.howlingwerewolf.client;
import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.hunter.client.ClientHunterAlphaVisuals;
import com.howlingwerewolf.hunter.client.HunterClientEvents;
import com.howlingwerewolf.hunter.client.HunterClientPacketHandlers;
import com.howlingwerewolf.hunter.client.HunterItemModelProperties;
import com.howlingwerewolf.hunter.client.HunterSkillVisuals;
import com.howlingwerewolf.hunter.client.SilverForgeAnvilRenderer;
import com.howlingwerewolf.hunter.client.SilverForgeScreen;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.forge.HunterMenus;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterCuePacket;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import com.howlingwerewolf.hunter.network.SyncHunterDataPacket;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.howlingwerewolf.network.*;
public final class HowlingWerewolfClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ClientConfigurationNetworking.registerGlobalReceiver(ModNetwork.Protocol.TYPE, (packet, context) -> {});
        ClientModEvents.initialize();
        HunterClientEvents.register();
        HunterItemModelProperties.register();
        SilverForgeBlockEntity.registerClientTicker(ClientHunterAlphaVisuals::trackAnvil);
        MenuScreens.register(HunterMenus.SILVER_FORGE.get(), SilverForgeScreen::new);
        BlockEntityRendererRegistry.register(HunterBlockEntities.SILVER_FORGE_ANVIL.get(), SilverForgeAnvilRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
                HunterEquipmentEvents.appendGearTooltip(stack, Minecraft.getInstance().player, lines));
        ClientPlayNetworking.registerGlobalReceiver(SyncHunterDataPacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(HunterCuePacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterClientPacketHandlers.applyCue(packet)));
        ClientPlayNetworking.registerGlobalReceiver(HunterSkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterSkillVisuals.receive(packet)));
        com.howlingwerewolf.moonfall.client.ClientMoonfall.register();
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> PunchyCompat.register());
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::clientTick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            var client = Minecraft.getInstance();
            var camera = context.gameRenderer().mainCamera();
            var pose = context.poseStack();
            var collector = context.submitNodeCollector();
            float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            com.howlingwerewolf.moonfall.client.ClientMoonfall.render(pose, camera, collector, partialTick);
            ClientPounceTarget.draw(pose, camera, collector);
            ClientSkillGeometry.submit(pose, collector, ClientSkillVisuals.extract(camera, client.level, partialTick));
            HunterClientEvents.drawWorld(camera, pose, collector, partialTick);
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, ModRegistry.id("skill_effects"),
                (gui, delta) -> ClientSkillScreenEffects.draw(gui, delta.getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.addLast(ModRegistry.id("skill_wheel"),
                (gui, delta) -> com.howlingwerewolf.client.wheel.ClientSkillWheel.render(gui, delta.getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, ModRegistry.id("instinct"),
                (gui, delta) -> ClientInstinct.draw(gui, delta.getGameTimeDeltaPartialTick(false)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.InstinctSyncPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.applyInstinct(packet)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.FeralPursuitPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.pursue(packet.targetId())));
        ClientPlayNetworking.registerGlobalReceiver(PerceptionPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPerception.accept(packet)));
        ClientPlayNetworking.registerGlobalReceiver(SkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.skillVisual(packet)));
        ClientPlayNetworking.registerGlobalReceiver(SyncWerewolfDataPacket.TYPE,(packet,context) -> context.client().execute(() -> ClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(CompanionViewPacket.TYPE,(packet,context) -> context.client().execute(() -> ClientPacketHandlers.companionView(packet)));
        ClientPlayNetworking.registerGlobalReceiver(BadgeActivationPacket.TYPE,(packet,context) -> context.client().execute(ClientPacketHandlers::showBadgeActivation));
    }
}

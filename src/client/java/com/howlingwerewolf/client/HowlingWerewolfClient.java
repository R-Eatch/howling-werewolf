package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.hunter.client.HunterClientEvents;
import com.howlingwerewolf.hunter.client.HunterClientPacketHandlers;
import com.howlingwerewolf.hunter.client.HunterSkillVisuals;
import com.howlingwerewolf.hunter.client.SilverForgeAnvilRenderer;
import com.howlingwerewolf.hunter.client.SilverForgeScreen;
import com.howlingwerewolf.hunter.content.HunterBlockEntities;
import com.howlingwerewolf.hunter.forge.HunterMenus;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterCuePacket;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import com.howlingwerewolf.hunter.network.SyncHunterDataPacket;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import com.howlingwerewolf.network.BadgeActivationPacket;
import com.howlingwerewolf.network.CompanionViewPacket;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SyncWerewolfDataPacket;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;

import java.util.concurrent.CompletableFuture;

public final class HowlingWerewolfClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientLoginNetworking.registerGlobalReceiver(ModNetwork.PROTOCOL_QUERY, (client, handler, buf, callbacks) -> {
            var response = PacketByteBufs.create();
            response.writeInt(ModNetwork.PROTOCOL_NUMBER);
            return CompletableFuture.completedFuture(response);
        });
        ClientModEvents.initialize();
        HunterClientEvents.register();
        com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity.registerClientTicker(
                com.howlingwerewolf.hunter.client.ClientHunterAlphaVisuals::trackAnvil);
        MenuScreens.register(HunterMenus.SILVER_FORGE.get(), SilverForgeScreen::new);
        BlockEntityRenderers.register(HunterBlockEntities.SILVER_FORGE_ANVIL.get(), SilverForgeAnvilRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
                HunterEquipmentEvents.appendGearTooltip(stack, Minecraft.getInstance().player, lines));
        ClientPlayNetworking.registerGlobalReceiver(SyncHunterDataPacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(HunterCuePacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterClientPacketHandlers.applyCue(packet)));
        ClientPlayNetworking.registerGlobalReceiver(HunterSkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> HunterSkillVisuals.receive(packet)));
        ClientSkillDepth.initialize();
        com.howlingwerewolf.moonfall.client.ClientMoonfall.register();
        HunterCrossbowRender.registerProperties();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ClientSkillDepth::capture);
        WorldRenderEvents.LAST.register(ClientSkillDepth::draw);
        HudRenderCallback.EVENT.register((graphics, time) ->
                ClientSkillScreenEffects.draw(graphics, time.getGameTimeDeltaPartialTick(false)));
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            HWClientConfig.visualStyle();
            PunchyCompat.register();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ClientSkillDepth.close());
        HudRenderCallback.EVENT.register((graphics, time) -> ClientInstinct.draw(graphics, time.getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((graphics, time) ->
                com.howlingwerewolf.client.wheel.ClientSkillWheel.render(graphics, time.getGameTimeDeltaPartialTick(false)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.InstinctSyncPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.applyInstinct(packet)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.FeralPursuitPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.pursue(packet.targetId())));
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::clientTick);
        ClientPlayNetworking.registerGlobalReceiver(SyncWerewolfDataPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(CompanionViewPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.companionView(packet)));
        ClientPlayNetworking.registerGlobalReceiver(BadgeActivationPacket.TYPE, (packet, context) ->
                context.client().execute(ClientPacketHandlers::showBadgeActivation));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.PerceptionPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPerception.accept(packet)));
        ClientPlayNetworking.registerGlobalReceiver(SkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.skillVisual(packet)));
    }
}

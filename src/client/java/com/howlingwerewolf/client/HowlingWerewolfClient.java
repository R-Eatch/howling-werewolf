package com.howlingwerewolf.client;
import com.howlingwerewolf.content.ModRegistry;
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
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, ModRegistry.id("skill_effects"),
                (gui, delta) -> ClientSkillScreenEffects.draw(gui, delta.getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, ModRegistry.id("instinct"),
                (gui, delta) -> ClientInstinct.draw(gui, delta.getGameTimeDeltaPartialTick(false)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.InstinctSyncPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.applyInstinct(packet)));
        ClientPlayNetworking.registerGlobalReceiver(com.howlingwerewolf.network.FeralPursuitPacket.TYPE, (packet, ctx) ->
                ctx.client().execute(() -> ClientPacketHandlers.pursue(packet.targetId())));
        ClientPlayNetworking.registerGlobalReceiver(SkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.skillVisual(packet)));
        ClientPlayNetworking.registerGlobalReceiver(SyncWerewolfDataPacket.TYPE,(packet,context) -> context.client().execute(() -> ClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(CompanionViewPacket.TYPE,(packet,context) -> context.client().execute(() -> ClientPacketHandlers.companionView(packet)));
        ClientPlayNetworking.registerGlobalReceiver(BadgeActivationPacket.TYPE,(packet,context) -> context.client().execute(ClientPacketHandlers::showBadgeActivation));
    }
}

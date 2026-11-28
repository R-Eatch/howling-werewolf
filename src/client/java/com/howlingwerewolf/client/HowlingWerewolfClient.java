package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.network.BadgeActivationPacket;
import com.howlingwerewolf.network.CompanionViewPacket;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SyncWerewolfDataPacket;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public final class HowlingWerewolfClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientModEvents.initialize();
        HunterCrossbowRender.registerProperties();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ClientSkillDepth::capture);
        WorldRenderEvents.LAST.register(context -> {
            ClientPounceTarget.draw(context.matrixStack(), context.camera());
            ClientSkillDepth.draw(context);
        });
        HudRenderCallback.EVENT.register((graphics, time) ->
                ClientSkillScreenEffects.draw(graphics, time.getGameTimeDeltaPartialTick(false)));
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            HWClientConfig.visualStyle();
            PunchyCompat.register();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ClientSkillDepth.close());
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::clientTick);
        ClientPlayNetworking.registerGlobalReceiver(SyncWerewolfDataPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.applySync(packet)));
        ClientPlayNetworking.registerGlobalReceiver(CompanionViewPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.companionView(packet)));
        ClientPlayNetworking.registerGlobalReceiver(BadgeActivationPacket.TYPE, (packet, context) ->
                context.client().execute(ClientPacketHandlers::showBadgeActivation));
        ClientPlayNetworking.registerGlobalReceiver(SkillVisualPacket.TYPE, (packet, context) ->
                context.client().execute(() -> ClientPacketHandlers.skillVisual(packet)));
    }
}

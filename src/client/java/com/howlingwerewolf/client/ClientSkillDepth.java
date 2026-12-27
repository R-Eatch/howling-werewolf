/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.vfx.SkillPostFrame;
import com.howlingwerewolf.client.vfx.SkillShaderEngine;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL30;

/** Keeps world cues above clouds while still testing against the world depth. */
final class ClientSkillDepth {
    private static TextureTarget worldDepth;
    private static TextureTarget cloudDepth;
    private static boolean captured;

    static void initialize() {
        CoreShaderRegistrationCallback.EVENT.register(SkillShaderEngine::registerShaders);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientSkillDepth::close));
    }

    static void capture(WorldRenderContext context) {
        captured = false;
        Minecraft client = Minecraft.getInstance();
        // Fabulous keeps clouds in its own target. Fast and Fancy write cloud depth to the main target.
        if (context.advancedTranslucency() || client.options.getCloudsType() == CloudStatus.OFF
                || !ClientSkillVisuals.hasActiveWorldCues()) return;
        RenderTarget main = client.getMainRenderTarget();
        if (GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) return;
        worldDepth = sizedTarget(worldDepth, main);
        cloudDepth = sizedTarget(cloudDepth, main);
        worldDepth.copyDepthFrom(main);
        main.bindWrite(false);
        captured = true;
    }

    static void draw(WorldRenderContext context) {
        var pose = context.matrixStack();
        if (pose == null) return;
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false);
        Minecraft client = Minecraft.getInstance();
        if (ClientEffectStyle.current().usesWorldGeometry() && client.level != null) {
            SkillPostFrame.beginWorldFrame(context.camera().getPosition(), (client.level.getGameTime() + partialTick) / 20.0);
            ClientSkillScreenEffects.feedPost(client, partialTick);
            ClientInstinct.feedPost(client, partialTick);
        }
        ClientPounceTarget.draw(context, partialTick);
        RenderTarget main = client.getMainRenderTarget();
        if (!captured || GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) {
            drawEffects(context, partialTick);
            return;
        }
        captured = false;
        cloudDepth.copyDepthFrom(main);
        main.copyDepthFrom(worldDepth);
        main.bindWrite(false);
        try {
            drawEffects(context, partialTick);
        } finally {
            main.copyDepthFrom(cloudDepth);
            main.bindWrite(false);
        }
    }

    private static void drawEffects(WorldRenderContext context, float partialTick) {
        ClientSkillVisuals.draw(context, partialTick);
        com.howlingwerewolf.hunter.client.HunterClientEvents.drawWorld(context, partialTick);
        SkillPostFrame.renderAfterLevel(context);
    }

    private static TextureTarget sizedTarget(TextureTarget target, RenderTarget main) {
        if (target == null) return new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        return target;
    }

    static void close() {
        SkillPostFrame.release();
        if (worldDepth != null) worldDepth.destroyBuffers();
        if (cloudDepth != null) cloudDepth.destroyBuffers();
        worldDepth = cloudDepth = null;
        captured = false;
    }

    private ClientSkillDepth() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;

/** Keeps world cues above clouds while still testing against the world depth. */
final class ClientSkillDepth {
    private static TextureTarget worldDepth;
    private static TextureTarget cloudDepth;
    private static boolean captured;

    static void capture(WorldRenderContext context) {
        captured = false;
        Minecraft client = Minecraft.getInstance();
        // Fabulous keeps clouds in its own target. Fast and Fancy write cloud depth to the main target.
        if (context.advancedTranslucency() || client.options.getCloudsType() == CloudStatus.OFF
                || !ClientSkillVisuals.hasActiveWorldCues()) return;
        RenderTarget main = client.getMainRenderTarget();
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
        if (!captured) {
            ClientSkillVisuals.draw(pose, context.camera(), partialTick);
            return;
        }
        captured = false;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        cloudDepth.copyDepthFrom(main);
        main.copyDepthFrom(worldDepth);
        main.bindWrite(false);
        try {
            ClientSkillVisuals.draw(pose, context.camera(), partialTick);
        } finally {
            main.copyDepthFrom(cloudDepth);
            main.bindWrite(false);
        }
    }

    private static TextureTarget sizedTarget(TextureTarget target, RenderTarget main) {
        if (target == null) return new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        return target;
    }

    static void close() {
        if (worldDepth != null) worldDepth.destroyBuffers();
        if (cloudDepth != null) cloudDepth.destroyBuffers();
        worldDepth = cloudDepth = null;
        captured = false;
    }

    private ClientSkillDepth() {}
}

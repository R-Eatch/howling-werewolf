/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL30;

import java.io.IOException;

import static com.howlingwerewolf.client.ClientMoonfall.smooth;
import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** Celestial dome, ground engraving, eclipsing disc and a depth-aware pass before the player's hands. */
final class MoonfallRenderer {
    private static final RenderType.TransparencyStateShard LIGHT = new RenderType.TransparencyStateShard(
            "moonfall_light", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });
    private static final Pass SKY = new Pass("moonfall_sky", true, false);
    private static final Pass DIAL = new Pass("moonfall_dial", false, false);
    private static final Pass MOON = new Pass("moonfall", false, false);
    private static final Pass LIGHTING = new Pass("moonfall_light", true, true);
    private static final MultiBufferSource.BufferSource QUADS = MultiBufferSource.immediate(new ByteBufferBuilder(1024));
    private static TextureTarget scene;

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, path);
    }

    private static final class Pass {
        private final String name;
        private final RenderType layer;
        private ShaderInstance shader;

        Pass(String name, boolean fullscreen, boolean composite) {
            this.name = name;
            var builder = RenderType.CompositeState.builder()
                    .setShaderState(new RenderType.ShaderStateShard(() -> shader))
                    .setTransparencyState(composite ? RenderType.NO_TRANSPARENCY : LIGHT)
                    .setCullState(RenderType.NO_CULL)
                    .setDepthTestState(fullscreen ? RenderType.NO_DEPTH_TEST : RenderType.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE);
            if (name.equals("moonfall")) {
                builder.setTextureState(new RenderType.TextureStateShard(asset("textures/effect/moonfall.png"), true, false));
            }
            layer = RenderType.create("howlingwerewolf_" + name, DefaultVertexFormat.POSITION_TEX,
                    VertexFormat.Mode.QUADS, 256, false, false, builder.createCompositeState(false));
        }

        void register(RegisterShadersEvent event) {
            shader = null;
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(), asset(name),
                        DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
            } catch (IOException | RuntimeException e) {
                HowlingWerewolf.LOGGER.warn("Cannot load {}. Using reduced Moonfall effects.", name, e);
            }
        }

        void quad(Matrix4f matrix, Vector4f frame, Vec3 center, Vec3 x, Vec3 y, float span) {
            shader.safeGetUniform("Transform").set(matrix);
            shader.safeGetUniform("Frame").set(frame.x, frame.y, frame.z, frame.w);
            var out = QUADS.getBuffer(layer);
            for (int corner = 0; corner < 4; corner++) {
                int u = corner == 0 || corner == 3 ? -1 : 1;
                int v = corner < 2 ? -1 : 1;
                Vec3 point = center.add(x.scale(u)).add(y.scale(v));
                out.addVertex((float) point.x, (float) point.y, (float) point.z).setUv(u * span, v * span);
            }
            QUADS.endBatch(layer);
        }
    }

    static void register(RegisterShadersEvent event) {
        SKY.register(event);
        DIAL.register(event);
        MOON.register(event);
        LIGHTING.register(event);
    }

    static boolean ready() {
        return MOON.shader != null && DIAL.shader != null && SKY.shader != null;
    }

    static void draw(RenderLevelStageEvent event, Vec3 origin, double t, double fade, float sun, double turns) {
        Stage stage = event.getStage();
        if (!ready()) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vec3 base = origin.subtract(eye);
        var view = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        var frame = new Vector4f((float) t, (float) fade, (float) (sun * TAU), (float) turns);
        if (stage == Stage.AFTER_SKY) {
            SKY.quad(view.invert(), frame, Vec3.ZERO, EAST, UP, 1);
            return;
        }

        double release = smooth(29.94, 30.55, t);
        double depart = smooth(33.75, 37, t);
        double height = 1.17 + 1.55 * smooth(0, 5, t) + .79 * smooth(5, 24, t)
                - .83 * smooth(26, 29.9, t) + 1.62 * release + depart * 11;
        Vec3 focus = origin.add(0, height, 0);
        Vec3 relative = focus.subtract(eye);
        double radius = (.15 + .61 * smooth(0, 5, t) + .44 * smooth(5, 26, t))
                * (1 - .93 * smooth(27, 29.85, t)) + release * 1.66 + depart * .88;
        if (stage == Stage.AFTER_LEVEL) {
            if (LIGHTING.shader != null && ClientEffectStyle.current().usesScreenEffects()) {
                relight(view, frame, base, relative, radius);
            }
            return;
        }

        // Terrain depth occludes each layer. Draw the orbiting mechanism behind the opaque moon.
        if (t < 35) DIAL.quad(view, frame, base.add(0, .786, 0), EAST.scale(4), SOUTH.scale(4), 4);
        drawLayers(event.getPoseStack(), camera,
                layers -> MoonfallGeometry.draw(layers, origin, focus, eye, t, fade, frame.z));
        double distance = relative.length();
        if (distance < .24) return;
        Vec3 normal = relative.normalize();
        Vec3 right = normal.cross(UP);
        right = right.lengthSqr() < .0001 ? EAST : right.normalize();
        Vec3 up = right.cross(normal).normalize();
        frame.y *= (float) (smooth(.24, radius + .27, distance) * (1 - depart));
        MOON.quad(view, frame, relative, right.scale(radius * 3), up.scale(radius * 3), 3);
    }

    // Copy both attachments before sampling. Reading a texture still bound for drawing is undefined.
    private static void relight(Matrix4f view, Vector4f frame, Vec3 base, Vec3 core, double radius) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        if (!main.useDepth || main.width <= 0 || main.height <= 0
                || GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) return;
        int previousColor = RenderSystem.getShaderTexture(0);
        int previousDepth = RenderSystem.getShaderTexture(1);
        try {
            if (scene == null || scene.width != main.width || scene.height != main.height
                    || scene.isStencilEnabled() != main.isStencilEnabled()) {
                release();
                scene = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                if (main.isStencilEnabled()) scene.enableStencil();
                scene.setFilterMode(GL30.GL_LINEAR);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, scene.width, scene.height,
                    GL30.GL_COLOR_BUFFER_BIT | GL30.GL_DEPTH_BUFFER_BIT, GL30.GL_NEAREST);
            main.bindWrite(false);
            RenderSystem.setShaderTexture(0, scene.getColorTextureId());
            RenderSystem.setShaderTexture(1, scene.getDepthTextureId());
            var clip = view.transform(new Vector4f((float) core.x, (float) core.y, (float) core.z, 1));
            LIGHTING.shader.safeGetUniform("Beacon").set(clip.x, clip.y, clip.z, clip.w);
            LIGHTING.shader.safeGetUniform("Altar").set((float) base.x, (float) base.y, (float) base.z, (float) (core.y - base.y));
            frame.z = (float) radius;
            LIGHTING.quad(view.invert(), frame, Vec3.ZERO, EAST, UP, 1);
        } finally {
            main.bindWrite(false);
            RenderSystem.setShaderTexture(0, previousColor);
            RenderSystem.setShaderTexture(1, previousDepth);
        }
    }

    static void release() {
        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        }
    }

    private MoonfallRenderer() {}
}

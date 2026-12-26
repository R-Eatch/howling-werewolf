/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.moonfall.client.ClientMoonfall;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.howlingwerewolf.client.vfx.SkillShaderEngine.b;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.g;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.r;

/**
 * Per-frame collector and single-pass AFTER_LEVEL post-processor for Enhanced VFX.
 * Performs depth-reconstructed dynamic terrain relighting (up to 4 point lights),
 * dual 3D spatial shockwave refraction with RGB dispersion, 3D terrain-contour scent sonar,
 * radial god-rays/bloom, and organic procedural screen atmosphere.
 *
 * Automatically skips FBO blit when Iris/Oculus or custom shaderpacks redirect the active FBO,
 * letting the lightweight GUI fallback take over cleanly with zero artifacts.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class SkillPostFrame {
    private record PointLight(Vec3 worldPos, double radius, int rgb, double intensity, double score) {}
    private record Shockwave(Vec3 worldPos, double radius, double strength, double thickness, double chromatic, int mode) {}

    private static final List<PointLight> LIGHTS = new ArrayList<>(12);
    private static final List<Shockwave> WAVES = new ArrayList<>(6);

    private static Vec3 scentOrigin = Vec3.ZERO;
    private static double scentRadius;
    private static double scentIntensity;
    private static double scentMaxRange = 24.0;
    private static boolean scentTargetMode;
    private static boolean scentFullMoon;

    private static float moonbloodIntensity;
    private static float heartbeatPulse;
    private static float crashFrost;
    private static float pounceWind;

    private static float instinctIntensity;
    private static float instinctFeral;
    private static float instinctPulse;
    private static float scentEdge;

    private static float flashR, flashG, flashB, flashIntensity;
    private static Vec3 godRayWorldPos;
    private static float godRayStrength;
    private static float bloomStrength;

    private static Vec3 frameCamPos = Vec3.ZERO;
    private static double frameTimeSec;
    private static Matrix4f frameViewProj;
    private static boolean hasPendingFrame;
    private static boolean renderedPostThisFrame;
    private static TextureTarget sceneCopy;

    public static void beginWorldFrame(Vec3 camPos, double timeSec) {
        beginWorldFrame(camPos, timeSec, null);
    }

    public static void beginWorldFrame(Vec3 camPos, double timeSec, Matrix4f viewProj) {
        LIGHTS.clear();
        WAVES.clear();
        scentIntensity = 0.0;
        moonbloodIntensity = 0.0F;
        heartbeatPulse = 0.0F;
        crashFrost = 0.0F;
        pounceWind = 0.0F;
        instinctIntensity = 0.0F;
        instinctFeral = 0.0F;
        instinctPulse = 0.0F;
        scentEdge = 0.0F;
        flashR = flashG = flashB = flashIntensity = 0.0F;
        godRayWorldPos = null;
        godRayStrength = 0.0F;
        bloomStrength = 0.0F;
        frameCamPos = camPos;
        frameTimeSec = timeSec;
        frameViewProj = viewProj == null ? null : new Matrix4f(viewProj);
        hasPendingFrame = true;
        renderedPostThisFrame = false;
    }

    public static void addLight(Vec3 worldPos, double radius, int rgb, double intensity) {
        if (intensity <= 0.004 || radius <= 0.2) return;
        double d2 = worldPos.distanceToSqr(frameCamPos);
        if (d2 > (radius + 48.0) * (radius + 48.0)) return;
        double score = intensity * radius / (1.0 + Math.sqrt(d2) * 0.14);
        LIGHTS.add(new PointLight(worldPos, radius, rgb, intensity, score));
        bloomStrength = Math.max(bloomStrength, (float) Math.min(1.6, intensity * 0.55));
    }

    public static void addShockwave(Vec3 worldPos, double radius, double strength, double thickness, double chromatic, int mode) {
        if (strength <= 0.005) return;
        if (worldPos.distanceToSqr(frameCamPos) > 64.0 * 64.0) return;
        WAVES.add(new Shockwave(worldPos, radius, strength, thickness, chromatic, mode));
        bloomStrength = Math.max(bloomStrength, (float) Math.min(1.8, strength * 0.95));
    }

    public static void addGodRay(Vec3 worldPos, double strength) {
        if (strength <= godRayStrength) return;
        godRayWorldPos = worldPos;
        godRayStrength = (float) Math.min(2.0, strength);
        bloomStrength = Math.max(bloomStrength, (float) Math.min(1.8, strength * 0.85));
    }

    public static void setScentRadar(Vec3 origin, double radius, double maxRange, double intensity, boolean targetMode, boolean fullMoon) {
        if (intensity <= scentIntensity) return;
        scentOrigin = origin;
        scentRadius = radius;
        scentMaxRange = maxRange;
        scentIntensity = intensity;
        scentTargetMode = targetMode;
        scentFullMoon = fullMoon;
    }

    public static void setScreenMoonblood(double intensity, double beat) {
        moonbloodIntensity = (float) Math.max(moonbloodIntensity, Mth.clamp(intensity, 0.0, 1.2));
        heartbeatPulse = (float) Math.max(heartbeatPulse, Mth.clamp(beat, 0.0, 1.5));
    }

    public static void setScreenCrashFrost(double frost) {
        crashFrost = (float) Math.max(crashFrost, Mth.clamp(frost, 0.0, 1.2));
    }

    public static void setScreenPounceWind(double wind) {
        pounceWind = (float) Math.max(pounceWind, Mth.clamp(wind, 0.0, 1.2));
    }

    public static void setScreenInstinct(double intensity, boolean feral, double pulse) {
        instinctIntensity = (float) Math.max(instinctIntensity, Mth.clamp(intensity, 0.0, 1.2));
        if (feral) instinctFeral = 1.0F;
        instinctPulse = (float) Math.max(instinctPulse, Mth.clamp(pulse, 0.0, 1.5));
    }

    public static void setScreenScentEdge(double edge, boolean targetMode) {
        scentEdge = (float) Math.max(scentEdge, Mth.clamp(edge, 0.0, 1.0));
        if (scentIntensity <= 0.001) scentTargetMode = targetMode;
    }

    public static void addScreenFlash(int rgb, double intensity) {
        if (intensity <= 0.003) return;
        float w = (float) Mth.clamp(intensity, 0.0, 1.4);
        if (w > flashIntensity) {
            flashR = r(rgb);
            flashG = g(rgb);
            flashB = b(rgb);
            flashIntensity = w;
        }
        bloomStrength = Math.max(bloomStrength, w * 0.9F);
    }

    /** True if the GPU AFTER_LEVEL shader handled screen-edge effects this frame (so 2D GUI skips redundant edges). */
    public static boolean renderedPostThisFrame() {
        return renderedPostThisFrame;
    }

    private static boolean hasWork() {
        return !LIGHTS.isEmpty() || !WAVES.isEmpty() || scentIntensity > 0.002
                || moonbloodIntensity > 0.003 || crashFrost > 0.003 || pounceWind > 0.003
                || instinctIntensity > 0.003 || scentEdge > 0.003 || flashIntensity > 0.003
                || godRayStrength > 0.005 || bloomStrength > 0.005;
    }

    // Forge 1.20.1 passes GameRenderer's projection PoseStack into AFTER_LEVEL instead of the camera view pose.
    static Matrix4f resolveAfterLevelViewProj(Matrix4f projection, Matrix4f cachedViewProj, Matrix3f inverseViewRotation) {
        if (cachedViewProj != null) {
            return new Matrix4f(cachedViewProj);
        }
        return new Matrix4f(projection).mul(new Matrix4f(inverseViewRotation).invert());
    }

    @SubscribeEvent
    public static void renderAfterLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Matrix4f cached = frameViewProj;
        frameViewProj = null;
        renderedPostThisFrame = false;
        if (!hasPendingFrame) return;
        hasPendingFrame = false;
        if (!ClientEffectStyle.current().usesScreenEffects() || !SkillShaderEngine.postReady() || !hasWork()) return;

        var main = Minecraft.getInstance().getMainRenderTarget();
        if (!main.useDepth || main.width <= 0 || main.height <= 0
                || GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        Matrix4f viewProj = resolveAfterLevelViewProj(
                event.getProjectionMatrix(), cached, RenderSystem.getInverseViewRotationMatrix());
        Matrix4f invViewProj = new Matrix4f(viewProj).invert();

        int previousColor = RenderSystem.getShaderTexture(0);
        int previousDepth = RenderSystem.getShaderTexture(1);
        try {
            if (sceneCopy == null || sceneCopy.width != main.width || sceneCopy.height != main.height
                    || sceneCopy.isStencilEnabled() != main.isStencilEnabled()) {
                release();
                sceneCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                if (main.isStencilEnabled()) sceneCopy.enableStencil();
                sceneCopy.setFilterMode(GL30.GL_LINEAR);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, sceneCopy.width, sceneCopy.height,
                    GL30.GL_COLOR_BUFFER_BIT | GL30.GL_DEPTH_BUFFER_BIT, GL30.GL_NEAREST);
            main.bindWrite(false);

            RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
            RenderSystem.setShaderTexture(1, sceneCopy.getDepthTextureId());

            ShaderInstance s = SkillShaderEngine.POST.shader;
            s.safeGetUniform("Transform").set(invViewProj);
            s.safeGetUniform("ViewProjection").set(viewProj);
            float aspect = (float) main.width / Math.max(1.0F, (float) main.height);
            s.safeGetUniform("Frame").set((float) frameTimeSec, 1.0F, ClientMoonfall.isActive() ? 1.0F : 0.0F, aspect);

            // Upload top 4 prioritized dynamic world point lights
            LIGHTS.sort(Comparator.comparingDouble(PointLight::score).reversed());
            for (int i = 0; i < 4; i++) {
                String pName = "LightPos" + i;
                String cName = "LightCol" + i;
                if (i < LIGHTS.size()) {
                    PointLight l = LIGHTS.get(i);
                    Vec3 rel = l.worldPos.subtract(camPos);
                    s.safeGetUniform(pName).set((float) rel.x, (float) rel.y, (float) rel.z, (float) l.radius);
                    s.safeGetUniform(cName).set(r(l.rgb), g(l.rgb), b(l.rgb), (float) l.intensity);
                } else {
                    s.safeGetUniform(pName).set(0.0F, 0.0F, 0.0F, 1.0F);
                    s.safeGetUniform(cName).set(0.0F, 0.0F, 0.0F, 0.0F);
                }
            }

            // Upload top 2 strongest shockwaves
            WAVES.sort(Comparator.comparingDouble(Shockwave::strength).reversed());
            for (int i = 0; i < 2; i++) {
                String pName = "WavePos" + i;
                String qName = "WaveParam" + i;
                if (i < WAVES.size()) {
                    Shockwave w = WAVES.get(i);
                    Vec3 rel = w.worldPos.subtract(camPos);
                    s.safeGetUniform(pName).set((float) rel.x, (float) rel.y, (float) rel.z, (float) w.radius);
                    s.safeGetUniform(qName).set((float) w.strength, (float) w.thickness, (float) w.chromatic, (float) w.mode);
                } else {
                    s.safeGetUniform(pName).set(0.0F, 0.0F, 0.0F, 0.0F);
                    s.safeGetUniform(qName).set(0.0F, 1.0F, 0.0F, 0.0F);
                }
            }

            // Scent 3D terrain radar sweep
            Vec3 sRel = scentOrigin.subtract(camPos);
            s.safeGetUniform("ScentOrigin").set((float) sRel.x, (float) sRel.y, (float) sRel.z, (float) scentRadius);
            s.safeGetUniform("ScentParam").set((float) scentIntensity, (float) scentMaxRange,
                    scentTargetMode ? 1.0F : 0.0F, scentFullMoon ? 1.0F : 0.0F);

            // Screen atmosphere & radial god-rays
            s.safeGetUniform("ScreenA").set(moonbloodIntensity, heartbeatPulse, crashFrost, pounceWind);
            s.safeGetUniform("ScreenB").set(instinctIntensity, instinctFeral, instinctPulse, scentEdge);
            s.safeGetUniform("FlashCol").set(flashR, flashG, flashB, flashIntensity);

            float rayU = 0.5F, rayV = 0.5F, rayStr = 0.0F;
            if (godRayWorldPos != null && godRayStrength > 0.005F) {
                Vec3 rel = godRayWorldPos.subtract(camPos);
                Vector4f clip = viewProj.transform(new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F));
                if (clip.w > 0.15F) {
                    rayU = clip.x / clip.w * 0.5F + 0.5F;
                    rayV = clip.y / clip.w * 0.5F + 0.5F;
                    if (rayU > -0.25F && rayU < 1.25F && rayV > -0.25F && rayV < 1.25F) {
                        rayStr = godRayStrength;
                    }
                }
            }
            s.safeGetUniform("FlashDir").set(rayU, rayV, rayStr, bloomStrength);

            SkillShaderEngine.drawFullscreenPost();
            renderedPostThisFrame = true;
        } finally {
            main.bindWrite(false);
            RenderSystem.setShaderTexture(0, previousColor);
            RenderSystem.setShaderTexture(1, previousDepth);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        release();
    }

    public static void release() {
        frameViewProj = null;
        hasPendingFrame = false;
        renderedPostThisFrame = false;
        if (sceneCopy != null) {
            sceneCopy.destroyBuffers();
            sceneCopy = null;
            var mc = Minecraft.getInstance();
            if (mc != null && mc.getMainRenderTarget() != null) {
                mc.getMainRenderTarget().bindWrite(false);
            }
        }
    }

    private SkillPostFrame() {}
}

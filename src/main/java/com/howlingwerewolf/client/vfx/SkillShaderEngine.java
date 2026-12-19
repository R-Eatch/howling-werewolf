/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.HowlingWerewolf;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.EAST;
import static com.howlingwerewolf.client.ClientSkillGeometry.TAU;
import static com.howlingwerewolf.client.ClientSkillGeometry.UP;

/**
 * Core GLSL shader engine for Howling Werewolf's Enhanced VFX.
 * All world passes use Premultiplied Radiance (ONE, ONE_MINUS_SRC_ALPHA) so dark obsidian/abyssal
 * cores can occlude bright terrain while incandescent edges, coronas, and plasma bloom freely.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SkillShaderEngine {
    public static final int SIGIL_ASTROLABE = 0;
    public static final int SIGIL_FRACTURE = 1;
    public static final int SIGIL_VORTEX = 2;
    public static final int SIGIL_RETICLE = 3;
    public static final int SIGIL_PAWPRINT = 4;
    public static final int SIGIL_WOUND = 5;

    public static final int CELESTIAL_BLOODMOON = 0;
    public static final int CELESTIAL_MOONFIRE = 1;
    public static final int CELESTIAL_FULLMOON = 2;
    public static final int CELESTIAL_NETHER = 3;
    public static final int CELESTIAL_END = 4;
    public static final int CELESTIAL_BROTHER = 5;
    public static final int CELESTIAL_CROWN_HEART = 6;
    public static final int CELESTIAL_TRIUMPH_SUN = 7;

    public static final int SLASH_CLAW = 0;
    public static final int SLASH_FANG = 1;
    public static final int SLASH_FLIGHT = 2;
    public static final int SLASH_HELIX = 3;

    public static final int FIELD_BARRIER = 0;
    public static final int FIELD_DOME = 1;
    public static final int FIELD_PILLAR = 2;
    public static final int FIELD_SCENT = 3;
    public static final int FIELD_AURORA = 4;

    private static final RenderType.TransparencyStateShard PREMULTIPLIED = new RenderType.TransparencyStateShard(
            "hw_premultiplied_radiance", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    static final Pass SIGIL = new Pass("hw_sigil", false, false, null);
    static final Pass CELESTIAL = new Pass("hw_celestial", false, false, asset("textures/effect/moonfall.png"));
    static final Pass SLASH = new Pass("hw_slash", false, false, null);
    static final Pass FIELD = new Pass("hw_field", false, false, null);
    static final Pass POST = new Pass("hw_post", true, true, null);

    private static final MultiBufferSource.BufferSource BUFFERS =
            MultiBufferSource.immediate(new BufferBuilder(65_536));

    private static ResourceLocation asset(String path) {
        return new ResourceLocation(HowlingWerewolf.MOD_ID, path);
    }

    static final class Pass {
        final String name;
        final RenderType layer;
        ShaderInstance shader;

        Pass(String name, boolean fullscreen, boolean composite, ResourceLocation texture) {
            this.name = name;
            var builder = RenderType.CompositeState.builder()
                    .setShaderState(new RenderType.ShaderStateShard(() -> shader))
                    .setCullState(RenderType.NO_CULL)
                    .setWriteMaskState(RenderType.COLOR_WRITE);
            if (!composite) builder.setTransparencyState(PREMULTIPLIED);
            if (fullscreen) builder.setDepthTestState(RenderType.NO_DEPTH_TEST);
            if (texture != null) {
                builder.setTextureState(new RenderType.TextureStateShard(texture, true, false));
            }
            this.layer = RenderType.create("howlingwerewolf_" + name, DefaultVertexFormat.POSITION_TEX,
                    VertexFormat.Mode.QUADS, 4096, false, false, builder.createCompositeState(false));
        }

        void register(RegisterShadersEvent event) {
            shader = null;
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(), asset(name),
                        DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
            } catch (IOException | RuntimeException e) {
                HowlingWerewolf.LOGGER.warn("Cannot load Enhanced VFX shader {}. Falling back to reduced geometry.", name, e);
            }
        }
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        SIGIL.register(event);
        CELESTIAL.register(event);
        SLASH.register(event);
        FIELD.register(event);
        POST.register(event);
    }

    public static boolean ready() {
        return SIGIL.shader != null && CELESTIAL.shader != null && SLASH.shader != null && FIELD.shader != null;
    }

    public static boolean postReady() {
        return POST.shader != null;
    }

    static float r(int rgb) { return ((rgb >> 16) & 255) / 255.0F; }
    static float g(int rgb) { return ((rgb >> 8) & 255) / 255.0F; }
    static float b(int rgb) { return (rgb & 255) / 255.0F; }

    private static double smooth(double edge0, double edge1, double x) {
        double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    // -------------------------------------------------------------------------
    // 1. Planar Arcane Sigil / Fracture / Vortex / Reticle / Pawprint / Wound
    // -------------------------------------------------------------------------
    public static void drawSigil(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, Vec3 axisX, Vec3 axisY,
            double radius, double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        if (SIGIL.shader == null || opacity <= 0.002 || radius <= 0.02) return;
        Vec3 rel = center.subtract(camPos);
        if (rel.lengthSqr() > 112.0 * 112.0) return;

        ShaderInstance s = SIGIL.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, (float) progress, (float) mode);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) extraA);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), (float) extraB);

        Vec3 rx = axisX.scale(radius);
        Vec3 ry = axisY.scale(radius);
        VertexConsumer out = BUFFERS.getBuffer(SIGIL.layer);
        emitQuad(out,
                rel.subtract(rx).subtract(ry), -1.0F, -1.0F,
                rel.add(rx).subtract(ry), 1.0F, -1.0F,
                rel.add(rx).add(ry), 1.0F, 1.0F,
                rel.subtract(rx).add(ry), -1.0F, 1.0F);
        BUFFERS.endBatch(SIGIL.layer);
    }

    public static void drawGroundSigil(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, double radius, double yawRad,
            double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        double c = Math.cos(yawRad), s = Math.sin(yawRad);
        Vec3 x = new Vec3(c, 0.0, s);
        Vec3 y = new Vec3(-s, 0.0, c);
        drawSigil(viewProj, camPos, center, x, y, radius, timeSec, opacity, progress, mode, colorA, extraA, colorB, extraB);
    }

    // -------------------------------------------------------------------------
    // 2. Multi-Theme Mythic Celestial Core & Eclipse Billboard
    // -------------------------------------------------------------------------
    public static void drawCelestial(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, double radius,
            double timeSec, double opacity, double phase, int theme,
            int colorA, double pulse, int colorB, double heraldStrength) {
        if (CELESTIAL.shader == null || opacity <= 0.002 || radius <= 0.02) return;
        Vec3 rel = center.subtract(camPos);
        double dist = rel.length();
        if (dist < 0.24 || dist > 128.0) return;

        Vec3 normal = rel.scale(1.0 / dist);
        Vec3 right = normal.cross(UP);
        right = right.lengthSqr() < 1.0E-5 ? EAST : right.normalize();
        Vec3 up = right.cross(normal).normalize();
        double vis = opacity * smooth(0.24, radius + 0.30, dist);
        if (vis <= 0.002) return;

        ShaderInstance s = CELESTIAL.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) vis, (float) phase, (float) theme);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) pulse);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), (float) heraldStrength);

        double span = radius * 3.0;
        Vec3 rx = right.scale(span);
        Vec3 ry = up.scale(span);
        VertexConsumer out = BUFFERS.getBuffer(CELESTIAL.layer);
        emitQuad(out,
                rel.subtract(rx).subtract(ry), -3.0F, -3.0F,
                rel.add(rx).subtract(ry), 3.0F, -3.0F,
                rel.add(rx).add(ry), 3.0F, 3.0F,
                rel.subtract(rx).add(ry), -3.0F, 3.0F);
        BUFFERS.endBatch(CELESTIAL.layer);
    }

    // -------------------------------------------------------------------------
    // 3. Curved 3D Slash Ribbon / Spectral Flight Trail / Helical Stream
    // -------------------------------------------------------------------------
    public static void drawSlashRibbon(
            Matrix4f viewProj, Vec3 camPos, List<Vec3> spine, List<Vec3> normals, double[] halfWidths,
            double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        int count = spine.size();
        if (SLASH.shader == null || opacity <= 0.002 || count < 2) return;

        ShaderInstance s = SLASH.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, (float) progress, (float) mode);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) extraA);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), (float) extraB);

        VertexConsumer out = BUFFERS.getBuffer(SLASH.layer);
        for (int i = 0; i < count - 1; i++) {
            float u0 = i / (float) (count - 1);
            float u1 = (i + 1) / (float) (count - 1);
            Vec3 p0 = spine.get(i).subtract(camPos);
            Vec3 p1 = spine.get(i + 1).subtract(camPos);
            Vec3 w0 = normals.get(i).scale(halfWidths[i]);
            Vec3 w1 = normals.get(i + 1).scale(halfWidths[i + 1]);
            emitQuad(out,
                    p0.subtract(w0), u0, -1.0F,
                    p1.subtract(w1), u1, -1.0F,
                    p1.add(w1), u1, 1.0F,
                    p0.add(w0), u0, 1.0F);
        }
        BUFFERS.endBatch(SLASH.layer);
    }

    /** Draws a crossed dual-ribbon along a 3D curve so energy streams stay lush from every camera angle. */
    public static void drawCrossedStream(
            Matrix4f viewProj, Vec3 camPos, List<Vec3> spine, double radius,
            double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        int count = spine.size();
        if (SLASH.shader == null || opacity <= 0.002 || count < 2) return;

        ShaderInstance s = SLASH.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, (float) progress, (float) mode);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) extraA);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), (float) extraB);

        VertexConsumer out = BUFFERS.getBuffer(SLASH.layer);
        for (int i = 0; i < count - 1; i++) {
            float u0 = i / (float) (count - 1);
            float u1 = (i + 1) / (float) (count - 1);
            Vec3 a = spine.get(i).subtract(camPos);
            Vec3 b = spine.get(i + 1).subtract(camPos);
            Vec3 seg = b.subtract(a);
            if (seg.lengthSqr() < 1.0E-6) continue;
            Vec3 dir = seg.normalize();
            Vec3 sx = Math.abs(dir.y) > 0.92 ? dir.cross(EAST).normalize() : dir.cross(UP).normalize();
            Vec3 sy = dir.cross(sx).normalize();
            double w0 = radius * (0.28 + 0.72 * Math.sin(Math.PI * u0));
            double w1 = radius * (0.28 + 0.72 * Math.sin(Math.PI * u1));
            Vec3 dx0 = sx.scale(w0), dx1 = sx.scale(w1);
            Vec3 dy0 = sy.scale(w0), dy1 = sy.scale(w1);
            emitQuad(out, a.subtract(dx0), u0, -1.0F, b.subtract(dx1), u1, -1.0F, b.add(dx1), u1, 1.0F, a.add(dx0), u0, 1.0F);
            emitQuad(out, a.subtract(dy0), u0, -1.0F, b.subtract(dy1), u1, -1.0F, b.add(dy1), u1, 1.0F, a.add(dy0), u0, 1.0F);
        }
        BUFFERS.endBatch(SLASH.layer);
    }

    /** Draws a sculpted 3D spectral blood-crystal jaw (all fangs batched in one draw call!). */
    public static void drawBiteJaws(
            Matrix4f viewProj, Vec3 camPos, Vec3 faceCenter, Vec3 side, Vec3 strike,
            double width, double height, double gap,
            double timeSec, double opacity, double snapFlare, int colorA, int colorB) {
        if (SLASH.shader == null || opacity <= 0.002) return;

        ShaderInstance s = SLASH.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, 1.0F, (float) SLASH_FANG);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), 0.0F);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), (float) snapFlare);

        VertexConsumer out = BUFFERS.getBuffer(SLASH.layer);
        for (int jaw : new int[]{-1, 1}) {
            for (int i = -4; i <= 4; i++) {
                double curve = i / 4.0;
                boolean canine = Math.abs(i) == 2;
                double toothLen = height * (canine ? 0.44 : (Math.abs(i) == 1 ? 0.30 : 0.26)) * (1.0 - 0.24 * Math.abs(curve));
                double toothRad = width * (canine ? 0.090 : 0.068);
                Vec3 root = faceCenter.add(side.scale(i * width * 0.165))
                        .add(strike.scale(width * 0.68 * curve * curve))
                        .add(0.0, jaw * (gap + height * (0.24 - 0.13 * curve * curve)), 0.0)
                        .subtract(camPos);
                // Slightly curved predatory inward hook toward tip
                Vec3 mid = root.add(0.0, -jaw * toothLen * 0.54, 0.0).add(strike.scale(toothRad * 0.55));
                Vec3 tip = root.add(0.0, -jaw * toothLen, 0.0).add(strike.scale(toothRad * 1.15));

                Vec3[] ring0 = {
                        root.subtract(side.scale(toothRad)),
                        root.subtract(strike.scale(toothRad * 0.92)),
                        root.add(side.scale(toothRad)),
                        root.add(strike.scale(toothRad * 1.12))
                };
                double midR = toothRad * 0.54;
                Vec3[] ring1 = {
                        mid.subtract(side.scale(midR)),
                        mid.subtract(strike.scale(midR * 0.88)),
                        mid.add(side.scale(midR)),
                        mid.add(strike.scale(midR * 1.05))
                };
                for (int f = 0; f < 4; f++) {
                    int n = (f + 1) & 3;
                    float u0 = f * 0.25F, u1 = (f + 1) * 0.25F;
                    emitQuad(out, ring0[f], u0, 0.0F, ring0[n], u1, 0.0F, ring1[n], u1, 0.55F, ring1[f], u0, 0.55F);
                    emitQuad(out, ring1[f], u0, 0.55F, ring1[n], u1, 0.55F, tip, (u0 + u1) * 0.5F, 1.0F, tip, (u0 + u1) * 0.5F, 1.0F);
                }
            }
        }
        BUFFERS.endBatch(SLASH.layer);
    }

    // -------------------------------------------------------------------------
    // 4. 3D Volumetric Fields: Hex Barrier, Shockwave Dome, Sky Pillar, Scent Wall
    // -------------------------------------------------------------------------
    public static void drawBarrierCylinder(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, int colorA, int colorB, Vec3 playerPos, double proxRadius) {
        if (FIELD.shader == null || opacity <= 0.002) return;
        Vec3 rel = center.subtract(camPos);
        Vec3 focusRel = playerPos.subtract(camPos);
        float circ = (float) (TAU * radius);

        ShaderInstance s = FIELD.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, 0.0F, (float) FIELD_BARRIER);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), circ);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), 0.0F);
        s.safeGetUniform("Focus").set((float) focusRel.x, (float) focusRel.y, (float) focusRel.z, (float) proxRadius);

        int segs = 72;
        VertexConsumer out = BUFFERS.getBuffer(FIELD.layer);
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            double a0 = TAU * u0, a1 = TAU * u1;
            Vec3 b0 = rel.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius);
            Vec3 b1 = rel.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius);
            emitQuad(out, b0, u0, 0.0F, b1, u1, 0.0F, b1.add(0.0, height, 0.0), u1, 1.0F, b0.add(0.0, height, 0.0), u0, 1.0F);
        }
        BUFFERS.endBatch(FIELD.layer);
    }

    public static void drawDomeShell(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, double progress, int colorA, int colorB, boolean frostShatter) {
        if (FIELD.shader == null || opacity <= 0.002 || radius <= 0.05) return;
        Vec3 rel = center.subtract(camPos);

        ShaderInstance s = FIELD.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, (float) progress, (float) FIELD_DOME);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) radius);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), frostShatter ? 1.0F : 0.0F);
        s.safeGetUniform("Focus").set(0.0F, 0.0F, 0.0F, 1.0F);

        int segs = 40, bands = 10;
        VertexConsumer out = BUFFERS.getBuffer(FIELD.layer);
        for (int band = 0; band < bands; band++) {
            float v0 = band / (float) bands;
            float v1 = (band + 1) / (float) bands;
            double lat0 = Math.PI * 0.5 * v0;
            double lat1 = Math.PI * 0.5 * v1;
            double r0 = radius * Math.cos(lat0), r1 = radius * Math.cos(lat1);
            double y0 = height * Math.sin(lat0), y1 = height * Math.sin(lat1);
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                double a0 = TAU * u0, a1 = TAU * u1;
                Vec3 p0 = rel.add(Math.cos(a0) * r0, y0, Math.sin(a0) * r0);
                Vec3 p1 = rel.add(Math.cos(a1) * r0, y0, Math.sin(a1) * r0);
                Vec3 p2 = rel.add(Math.cos(a1) * r1, y1, Math.sin(a1) * r1);
                Vec3 p3 = rel.add(Math.cos(a0) * r1, y1, Math.sin(a0) * r1);
                emitQuad(out, p0, u0, v0, p1, u1, v0, p2, u1, v1, p3, u0, v1);
            }
        }
        BUFFERS.endBatch(FIELD.layer);
    }

    public static void drawEnergyPillar(
            Matrix4f viewProj, Vec3 camPos, Vec3 base, double radiusBottom, double radiusTop, double height,
            double timeSec, double opacity, int colorA, int colorB, boolean firstPerson, Vec3 viewForward) {
        if (FIELD.shader == null || opacity <= 0.002 || height <= 0.1) return;
        Vec3 rel = base.subtract(camPos);
        double hollow = firstPerson ? 0.95 : 0.0;
        double rb = radiusBottom + hollow;
        double rt = radiusTop + hollow;

        ShaderInstance s = FIELD.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, 0.0F, (float) FIELD_PILLAR);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) height);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), firstPerson ? 1.0F : 0.0F);
        s.safeGetUniform("Focus").set((float) viewForward.x, 0.0F, (float) viewForward.z, 1.0F);

        int segs = 28, stacks = 6;
        VertexConsumer out = BUFFERS.getBuffer(FIELD.layer);
        for (int st = 0; st < stacks; st++) {
            float v0 = st / (float) stacks;
            float v1 = (st + 1) / (float) stacks;
            double r0 = Mth.lerp(v0, rb, rt);
            double r1 = Mth.lerp(v1, rb, rt);
            double y0 = height * v0;
            double y1 = height * v1;
            double twist0 = v0 * 0.45;
            double twist1 = v1 * 0.45;
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                double a0 = TAU * u0, a1 = TAU * u1;
                Vec3 p0 = rel.add(Math.cos(a0 + twist0) * r0, y0, Math.sin(a0 + twist0) * r0);
                Vec3 p1 = rel.add(Math.cos(a1 + twist0) * r0, y0, Math.sin(a1 + twist0) * r0);
                Vec3 p2 = rel.add(Math.cos(a1 + twist1) * r1, y1, Math.sin(a1 + twist1) * r1);
                Vec3 p3 = rel.add(Math.cos(a0 + twist1) * r1, y1, Math.sin(a0 + twist1) * r1);
                emitQuad(out, p0, u0, v0, p1, u1, v0, p2, u1, v1, p3, u0, v1);
            }
        }
        BUFFERS.endBatch(FIELD.layer);
    }

    public static void drawScentCurtain(
            Matrix4f viewProj, Vec3 camPos, Vec3 origin, double radius, double[] groundY,
            double wallHeight, double timeSec, double opacity, int colorA, int colorB,
            boolean fullMoon, boolean rain) {
        if (FIELD.shader == null || opacity <= 0.002 || groundY.length < 8) return;
        float flags = (fullMoon ? 1.0F : 0.0F) + (rain ? 2.0F : 0.0F);

        ShaderInstance s = FIELD.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, 0.0F, (float) FIELD_SCENT);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) radius);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), flags);
        s.safeGetUniform("Focus").set(0.0F, 0.0F, 0.0F, 1.0F);

        int segs = groundY.length;
        VertexConsumer out = BUFFERS.getBuffer(FIELD.layer);
        for (int i = 0; i < segs; i++) {
            int next = (i + 1) % segs;
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            double a0 = TAU * u0, a1 = TAU * u1;
            double y0 = groundY[i] + 0.05 + 0.07 * Math.sin(a0 * 5.0 - timeSec * 4.8);
            double y1 = groundY[next] + 0.05 + 0.07 * Math.sin(a1 * 5.0 - timeSec * 4.8);
            Vec3 b0 = new Vec3(origin.x + radius * Math.cos(a0) - camPos.x, y0 - camPos.y, origin.z + radius * Math.sin(a0) - camPos.z);
            Vec3 b1 = new Vec3(origin.x + radius * Math.cos(a1) - camPos.x, y1 - camPos.y, origin.z + radius * Math.sin(a1) - camPos.z);
            emitQuad(out, b0, u0, 0.0F, b1, u1, 0.0F, b1.add(0.0, wallHeight, 0.0), u1, 1.0F, b0.add(0.0, wallHeight, 0.0), u0, 1.0F);
        }
        BUFFERS.endBatch(FIELD.layer);
    }

    /** Undulating 3D Northern-Lights aurora borealis curtain ring suspended overhead. */
    public static void drawAuroraRing(
            Matrix4f viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, int colorA, int colorB) {
        if (FIELD.shader == null || opacity <= 0.002 || radius <= 0.2) return;
        Vec3 rel = center.subtract(camPos);

        ShaderInstance s = FIELD.shader;
        s.safeGetUniform("Transform").set(viewProj);
        s.safeGetUniform("Frame").set((float) timeSec, (float) opacity, 0.0F, (float) FIELD_AURORA);
        s.safeGetUniform("ColorA").set(r(colorA), g(colorA), b(colorA), (float) radius);
        s.safeGetUniform("ColorB").set(r(colorB), g(colorB), b(colorB), 0.0F);
        s.safeGetUniform("Focus").set(0.0F, 0.0F, 0.0F, 1.0F);

        int segs = 64;
        VertexConsumer out = BUFFERS.getBuffer(FIELD.layer);
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            double a0 = TAU * u0, a1 = TAU * u1;
            double r0 = radius + 0.65 * Math.sin(a0 * 3.0 + timeSec * 0.75) + 0.30 * Math.cos(a0 * 5.0 - timeSec * 1.1);
            double r1 = radius + 0.65 * Math.sin(a1 * 3.0 + timeSec * 0.75) + 0.30 * Math.cos(a1 * 5.0 - timeSec * 1.1);
            double yOff0 = 0.42 * Math.sin(a0 * 4.0 - timeSec * 0.9);
            double yOff1 = 0.42 * Math.sin(a1 * 4.0 - timeSec * 0.9);
            double topFlare = 1.18;
            Vec3 b0 = rel.add(Math.cos(a0) * r0, yOff0, Math.sin(a0) * r0);
            Vec3 b1 = rel.add(Math.cos(a1) * r1, yOff1, Math.sin(a1) * r1);
            Vec3 t0 = rel.add(Math.cos(a0 + 0.06) * r0 * topFlare, yOff0 + height, Math.sin(a0 + 0.06) * r0 * topFlare);
            Vec3 t1 = rel.add(Math.cos(a1 + 0.06) * r1 * topFlare, yOff1 + height, Math.sin(a1 + 0.06) * r1 * topFlare);
            emitQuad(out, b0, u0, 0.0F, b1, u1, 0.0F, t1, u1, 1.0F, t0, u0, 1.0F);
        }
        BUFFERS.endBatch(FIELD.layer);
    }

    static void emitQuad(
            VertexConsumer out,
            Vec3 p0, float u0, float v0,
            Vec3 p1, float u1, float v1,
            Vec3 p2, float u2, float v2,
            Vec3 p3, float u3, float v3) {
        out.vertex((float) p0.x, (float) p0.y, (float) p0.z).uv(u0, v0).endVertex();
        out.vertex((float) p1.x, (float) p1.y, (float) p1.z).uv(u1, v1).endVertex();
        out.vertex((float) p2.x, (float) p2.y, (float) p2.z).uv(u2, v2).endVertex();
        out.vertex((float) p3.x, (float) p3.y, (float) p3.z).uv(u3, v3).endVertex();
    }

    static void drawFullscreenPost() {
        VertexConsumer out = BUFFERS.getBuffer(POST.layer);
        out.vertex(-1.0F, -1.0F, 0.0F).uv(-1.0F, -1.0F).endVertex();
        out.vertex(1.0F, -1.0F, 0.0F).uv(1.0F, -1.0F).endVertex();
        out.vertex(1.0F, 1.0F, 0.0F).uv(1.0F, 1.0F).endVertex();
        out.vertex(-1.0F, 1.0F, 0.0F).uv(-1.0F, 1.0F).endVertex();
        // In 1.20.1 NO_DEPTH_TEST leaves the current state unchanged.
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        if (depthTest) RenderSystem.disableDepthTest();
        try {
            BUFFERS.endBatch(POST.layer);
        } finally {
            if (depthTest) RenderSystem.enableDepthTest();
        }
    }

    private SkillShaderEngine() {}
}

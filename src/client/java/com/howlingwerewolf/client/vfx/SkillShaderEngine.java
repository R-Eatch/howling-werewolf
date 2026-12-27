/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.ClientSkillGeometry;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import net.minecraft.util.Mth;
import java.util.List;
import java.util.ArrayList;
import static com.howlingwerewolf.client.ClientSkillGeometry.EAST;
import static com.howlingwerewolf.client.ClientSkillGeometry.UP;
import static com.howlingwerewolf.client.ClientSkillGeometry.TAU;


/** Immutable material values are captured together with each set of quads. */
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

    private static final RenderType SIGIL = layer("hw_sigil", false);
    private static final RenderType CELESTIAL = layer("hw_celestial", true);
    private static final RenderType SLASH = layer("hw_slash", false);
    private static final RenderType FIELD = layer("hw_field", false);

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, name);
    }

    private static RenderType layer(String name, boolean textured) {
        var pipeline = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/" + name)).withFragmentShader(id("core/" + name))
                .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                .withCull(false);
        if (textured) pipeline.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        var setup = RenderSetup.builder(pipeline.build());
        if (textured) setup.withTexture("Sampler0", id("textures/effect/moonfall.png"));
        return RenderType.create("howlingwerewolf_" + name, setup.createRenderSetup());
    }


    private record Vertex(Vec3 p, float u, float v) {}
    private record Draw(RenderType layer, float[] frame, float[] a, float[] b, float[] focus, List<Vertex> vertices) {}

    public static final class Batch {
        private final Vec3 camera;
        private final List<Draw> draws = new ArrayList<>();
        public Batch(Vec3 camera) { this.camera = camera; }

        private List<Vertex> mesh(RenderType layer, float[] frame, float[] a, float[] b, float[] focus) {
            var vertices = new ArrayList<Vertex>();
            draws.add(new Draw(layer, frame, a, b, focus, vertices));
            return vertices;
        }

        public void submit(PoseStack pose, SubmitNodeCollector collector) {
            for (var d : draws) {
                if (d.vertices.isEmpty()) continue;
                collector.submitCustomGeometry(pose, d.layer, (transform, out) -> {
                    int time = Math.round(d.frame[0] * 64) & 32767;
                    int phase = (int) d.frame[3] * 4096 + Mth.clamp(Math.round(d.frame[2] * 2048), 0, 4095);
                    int xy = pair(d.focus[0], d.focus[1]), zw = pair(d.focus[2], d.focus[3]);
                    for (var v : d.vertices) {
                        out.addVertex(transform, (float) v.p.x, (float) v.p.y, (float) v.p.z)
                                .setColor(d.a[0], d.a[1], d.a[2], Mth.clamp(d.frame[1], 0, 1))
                                .setUv(pack(v.u, time), pack(v.v, phase))
                                .setUv1(Math.round(d.a[3] * 128), Math.round(d.b[3] * 128))
                                .setUv2(xy, zw).setNormal(d.b[0], d.b[1], d.b[2]);
                    }
                });
            }
        }

        // Two 15-bit fields per UV component. Keep the float finite and normal on all GPUs.
        private static float pack(float uv, int data) {
            int encoded = Mth.clamp(Math.round(uv * 1024) + 16384, 0, 32767);
            return Float.intBitsToFloat(0x20000000 + (data << 15) + encoded);
        }

        private static int pair(float x, float y) {
            return Mth.clamp(Math.round(x * 8) + 128, 0, 255) | (Mth.clamp(Math.round(y * 8) + 128, 0, 255) << 8);
        }

        public void addLight(Vec3 pos, double radius, int rgb, double power) {
            if (power <= .01) return;
            drawGroundSigil(this, camera, pos.add(0, .03, 0), radius * .28, 0, 0,
                    Math.min(.14, power * .07), .5, SIGIL_VORTEX, rgb, 0, rgb, 0);
        }

        public void addGodRay(Vec3 pos, double strength) {
            if (strength <= .01) return;
            drawGroundSigil(this, camera, pos, 2.8, 0, 0, strength * .18, .5, SIGIL_ASTROLABE, 0xFFE8A9, 0, 0xFFFFFF, 0);
        }

        public void addShockwave(Vec3 pos, double radius, double strength, double thickness, double chromatic, int mode) {
            int color = mode == 1 ? 0xFF456C : 0xBDDCFF;
            drawGroundSigil(this, camera, pos, radius, 0, 0, Math.min(.5, strength), .6,
                    SIGIL_FRACTURE, color, thickness, 0xFFFFFF, chromatic);
        }

        void setScentRadar(Vec3 pos, double radius, double range, double intensity, boolean marked, boolean moon) {
            int color = marked ? 0xFFE987 : 0x8ED6FF;
            drawGroundSigil(this, camera, pos, Math.min(radius, range), 0, 0, intensity * .18,
                    .5, SIGIL_RETICLE, color, 0, 0xFFFFFF, moon ? 1 : 0);
        }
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
            Batch viewProj, Vec3 camPos, Vec3 center, Vec3 axisX, Vec3 axisY,
            double radius, double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        if (opacity <= 0.002 || radius <= 0.02) return;
        Vec3 rel = center.subtract(camPos);
        if (rel.lengthSqr() > 112.0 * 112.0) return;

        float[] frame = {(float) timeSec, (float) opacity, (float) progress, (float) mode};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) extraA};
        float[] secondary = {r(colorB), g(colorB), b(colorB), (float) extraB};

        Vec3 rx = axisX.scale(radius);
        Vec3 ry = axisY.scale(radius);
        var out = viewProj.mesh(SIGIL, frame, primary, secondary, new float[4]);
        emitQuad(out,
                rel.subtract(rx).subtract(ry), -1.0F, -1.0F,
                rel.add(rx).subtract(ry), 1.0F, -1.0F,
                rel.add(rx).add(ry), 1.0F, 1.0F,
                rel.subtract(rx).add(ry), -1.0F, 1.0F);
    }

    public static void drawGroundSigil(
            Batch viewProj, Vec3 camPos, Vec3 center, double radius, double yawRad,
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
            Batch viewProj, Vec3 camPos, Vec3 center, double radius,
            double timeSec, double opacity, double phase, int theme,
            int colorA, double pulse, int colorB, double heraldStrength) {
        if (opacity <= 0.002 || radius <= 0.02) return;
        Vec3 rel = center.subtract(camPos);
        double dist = rel.length();
        if (dist < 0.24 || dist > 128.0) return;

        Vec3 normal = rel.scale(1.0 / dist);
        Vec3 right = normal.cross(UP);
        right = right.lengthSqr() < 1.0E-5 ? EAST : right.normalize();
        Vec3 up = right.cross(normal).normalize();
        double vis = opacity * smooth(0.24, radius + 0.30, dist);
        if (vis <= 0.002) return;

        float[] frame = {(float) timeSec, (float) vis, (float) phase, (float) theme};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) pulse};
        float[] secondary = {r(colorB), g(colorB), b(colorB), (float) heraldStrength};

        double span = radius * 3.0;
        Vec3 rx = right.scale(span);
        Vec3 ry = up.scale(span);
        var out = viewProj.mesh(CELESTIAL, frame, primary, secondary, new float[4]);
        emitQuad(out,
                rel.subtract(rx).subtract(ry), -3.0F, -3.0F,
                rel.add(rx).subtract(ry), 3.0F, -3.0F,
                rel.add(rx).add(ry), 3.0F, 3.0F,
                rel.subtract(rx).add(ry), -3.0F, 3.0F);
    }

    // -------------------------------------------------------------------------
    // 3. Curved 3D Slash Ribbon / Spectral Flight Trail / Helical Stream
    // -------------------------------------------------------------------------
    public static void drawSlashRibbon(
            Batch viewProj, Vec3 camPos, List<Vec3> spine, List<Vec3> normals, double[] halfWidths,
            double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        int count = spine.size();
        if (opacity <= 0.002 || count < 2) return;

        float[] frame = {(float) timeSec, (float) opacity, (float) progress, (float) mode};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) extraA};
        float[] secondary = {r(colorB), g(colorB), b(colorB), (float) extraB};

        var out = viewProj.mesh(SLASH, frame, primary, secondary, new float[4]);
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
    }

    /** Draws a crossed dual-ribbon along a 3D curve so energy streams stay lush from every camera angle. */
    public static void drawCrossedStream(
            Batch viewProj, Vec3 camPos, List<Vec3> spine, double radius,
            double timeSec, double opacity, double progress, int mode,
            int colorA, double extraA, int colorB, double extraB) {
        int count = spine.size();
        if (opacity <= 0.002 || count < 2) return;

        float[] frame = {(float) timeSec, (float) opacity, (float) progress, (float) mode};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) extraA};
        float[] secondary = {r(colorB), g(colorB), b(colorB), (float) extraB};

        var out = viewProj.mesh(SLASH, frame, primary, secondary, new float[4]);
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
    }

    /** Draws a sculpted 3D spectral blood-crystal jaw (all fangs batched in one draw call!). */
    public static void drawBiteJaws(
            Batch viewProj, Vec3 camPos, Vec3 faceCenter, Vec3 side, Vec3 strike,
            double width, double height, double gap,
            double timeSec, double opacity, double snapFlare, int colorA, int colorB) {
        if (opacity <= 0.002) return;

        float[] frame = {(float) timeSec, (float) opacity, 1.0F, (float) SLASH_FANG};
        float[] primary = {r(colorA), g(colorA), b(colorA), 0.0F};
        float[] secondary = {r(colorB), g(colorB), b(colorB), (float) snapFlare};

        var out = viewProj.mesh(SLASH, frame, primary, secondary, new float[4]);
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
    }

    // -------------------------------------------------------------------------
    // 4. 3D Volumetric Fields: Hex Barrier, Shockwave Dome, Sky Pillar, Scent Wall
    // -------------------------------------------------------------------------
    public static void drawBarrierCylinder(
            Batch viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, int colorA, int colorB, Vec3 playerPos, double proxRadius) {
        if (opacity <= 0.002) return;
        Vec3 rel = center.subtract(camPos);
        Vec3 focusRel = playerPos.subtract(camPos);
        float circ = (float) (TAU * radius);

        float[] frame = {(float) timeSec, (float) opacity, 0.0F, (float) FIELD_BARRIER};
        float[] primary = {r(colorA), g(colorA), b(colorA), circ};
        float[] secondary = {r(colorB), g(colorB), b(colorB), 0.0F};
        float[] focusData = {(float) focusRel.x, (float) focusRel.y, (float) focusRel.z, (float) proxRadius};

        int segs = 72;
        var out = viewProj.mesh(FIELD, frame, primary, secondary, focusData);
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            double a0 = TAU * u0, a1 = TAU * u1;
            Vec3 b0 = rel.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius);
            Vec3 b1 = rel.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius);
            emitQuad(out, b0, u0, 0.0F, b1, u1, 0.0F, b1.add(0.0, height, 0.0), u1, 1.0F, b0.add(0.0, height, 0.0), u0, 1.0F);
        }
    }

    public static void drawDomeShell(
            Batch viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, double progress, int colorA, int colorB, boolean frostShatter) {
        if (opacity <= 0.002 || radius <= 0.05) return;
        Vec3 rel = center.subtract(camPos);

        float[] frame = {(float) timeSec, (float) opacity, (float) progress, (float) FIELD_DOME};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) radius};
        float[] secondary = {r(colorB), g(colorB), b(colorB), frostShatter ? 1.0F : 0.0F};
        float[] focusData = {0.0F, 0.0F, 0.0F, 1.0F};

        int segs = 40, bands = 10;
        var out = viewProj.mesh(FIELD, frame, primary, secondary, focusData);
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
    }

    public static void drawEnergyPillar(
            Batch viewProj, Vec3 camPos, Vec3 base, double radiusBottom, double radiusTop, double height,
            double timeSec, double opacity, int colorA, int colorB, boolean firstPerson, Vec3 viewForward) {
        if (opacity <= 0.002 || height <= 0.1) return;
        Vec3 rel = base.subtract(camPos);
        double hollow = firstPerson ? 0.95 : 0.0;
        double rb = radiusBottom + hollow;
        double rt = radiusTop + hollow;

        float[] frame = {(float) timeSec, (float) opacity, 0.0F, (float) FIELD_PILLAR};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) height};
        float[] secondary = {r(colorB), g(colorB), b(colorB), firstPerson ? 1.0F : 0.0F};
        float[] focusData = {(float) viewForward.x, 0.0F, (float) viewForward.z, 1.0F};

        int segs = 28, stacks = 6;
        var out = viewProj.mesh(FIELD, frame, primary, secondary, focusData);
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
    }

    public static void drawScentCurtain(
            Batch viewProj, Vec3 camPos, Vec3 origin, double radius, double[] groundY,
            double wallHeight, double timeSec, double opacity, int colorA, int colorB,
            boolean fullMoon, boolean rain) {
        if (opacity <= 0.002 || groundY.length < 8) return;
        float flags = (fullMoon ? 1.0F : 0.0F) + (rain ? 2.0F : 0.0F);

        float[] frame = {(float) timeSec, (float) opacity, 0.0F, (float) FIELD_SCENT};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) radius};
        float[] secondary = {r(colorB), g(colorB), b(colorB), flags};
        float[] focusData = {0.0F, 0.0F, 0.0F, 1.0F};

        int segs = groundY.length;
        var out = viewProj.mesh(FIELD, frame, primary, secondary, focusData);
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
    }

    /** Undulating 3D Northern-Lights aurora borealis curtain ring suspended overhead. */
    public static void drawAuroraRing(
            Batch viewProj, Vec3 camPos, Vec3 center, double radius, double height,
            double timeSec, double opacity, int colorA, int colorB) {
        if (opacity <= 0.002 || radius <= 0.2) return;
        Vec3 rel = center.subtract(camPos);

        float[] frame = {(float) timeSec, (float) opacity, 0.0F, (float) FIELD_AURORA};
        float[] primary = {r(colorA), g(colorA), b(colorA), (float) radius};
        float[] secondary = {r(colorB), g(colorB), b(colorB), 0.0F};
        float[] focusData = {0.0F, 0.0F, 0.0F, 1.0F};

        int segs = 64;
        var out = viewProj.mesh(FIELD, frame, primary, secondary, focusData);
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
    }

    static void emitQuad(
            List<Vertex> out,
            Vec3 p0, float u0, float v0,
            Vec3 p1, float u1, float v1,
            Vec3 p2, float u2, float v2,
            Vec3 p3, float u3, float v3) {
        out.add(new Vertex(p0, u0, v0));
        out.add(new Vertex(p1, u1, v1));
        out.add(new Vertex(p2, u2, v2));
        out.add(new Vertex(p3, u3, v3));
    }

    private SkillShaderEngine() {}
}

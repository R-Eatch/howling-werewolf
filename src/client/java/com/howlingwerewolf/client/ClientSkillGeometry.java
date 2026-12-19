/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.vfx.SkillShaderEngine.Batch;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Depth-tested, color-only geometry using vanilla's position/color shader. */
public final class ClientSkillGeometry {
    private static final RenderType LAYER = RenderTypes.debugQuads();
    private static final RenderType GLOW = RenderType.create("howlingwerewolf_skill_glow", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "pipeline/skill_glow"))
                    .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                    .withCull(false)
                    .build()).createRenderSetup());

    static final int BLOOD = 0xC81D2E;
    static final int DARK_BLOOD = 0x5A0B14;
    static final int MOON_WHITE = 0xF5E6EA;
    static final int CRASH_GRAY = 0x6E737D;
    static final int SILVER = 0xDCEBFF;
    static final int AMBER = 0xE6B85C;
    static final int CYAN = 0x4CE0F5;
    public static final int ICE = 0xD8FBFF;
    public static final Vec3 UP = new Vec3(0, 1, 0);
    public static final double TAU = 2.0 * Math.PI;

    public record Layers(Mesh aura, Mesh glow, Vec3 viewForward, Batch effects) {}

    public record Frame(List<Vertex> aura, List<Vertex> glow, Batch effects) {}

    public static Frame extract(Camera camera, Consumer<Layers> draw) {
        Vec3 view = camera.position();
        var forward = camera.forwardVector();
        Vec3 heading = new Vec3(forward.x(), 0, forward.z()).normalize();
        Mesh aura = new Mesh(view, false);
        Mesh glow = new Mesh(view, true);
        var effects = new Batch(view);
        draw.accept(new Layers(aura, glow, heading, effects));
        return new Frame(aura.snapshot(), glow.snapshot(), effects);
    }

    public static void submit(PoseStack pose, SubmitNodeCollector collector, Frame frame) {
        if (frame == null) return;
        submit(pose, collector, LAYER, frame.aura());
        submit(pose, collector, GLOW, frame.glow());
        frame.effects().submit(pose, collector);
    }

    private static void submit(PoseStack pose, SubmitNodeCollector collector, RenderType layer, List<Vertex> vertices) {
        if (vertices.isEmpty()) return;
        // Only the vertex snapshot reaches the render pass.
        collector.submitCustomGeometry(pose, layer, (transform, out) -> {
            for (Vertex vertex : vertices) {
                out.addVertex(transform, vertex.x(), vertex.y(), vertex.z()).setColor(vertex.color());
            }
        });
    }

    public record Vertex(float x, float y, float z, int color) {}

    public static final class Mesh {
        private final List<Vertex> vertices = new ArrayList<>();
        private final Vec3 camera;
        private final boolean additive;

        Mesh(Vec3 camera, boolean additive) {
            this.camera = camera;
            this.additive = additive;
        }

        List<Vertex> snapshot() {
            return List.copyOf(vertices);
        }

        public void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
            vertex(a, ca);
            vertex(b, cb);
            vertex(c, cc);
            vertex(d, cd);
        }

        public void triangle(Vec3 a, Vec3 b, Vec3 c, int ca, int cb, int cc) {
            quad(a, b, c, c, ca, cb, cc, cc);
        }

        private void vertex(Vec3 point, int color) {
            if (additive) {
                // Vanilla additive blending uses ONE/ONE. Fade the light's RGB before submission.
                int alpha = color >>> 24;
                int red = (color >> 16 & 255) * alpha / 255;
                int green = (color >> 8 & 255) * alpha / 255;
                int blue = (color & 255) * alpha / 255;
                color = alpha << 24 | red << 16 | green << 8 | blue;
            }
            vertices.add(new Vertex((float) (point.x - camera.x), (float) (point.y - camera.y),
                    (float) (point.z - camera.z), color));
        }
    }

    public static int tint(int rgb, double opacity) {
        int alpha = Mth.clamp((int) Math.round(opacity * 255.0), 0, 255);
        return (alpha << 24) | rgb;
    }

    public static void ring(Mesh mesh, Vec3 center, Vec3 x, Vec3 y, double radius, double width,
                     int color, double opacity, int segments) {
        Vec3 last = x;
        for (int i = 1; i <= segments; i++) {
            double angle = TAU * i / segments;
            Vec3 direction = x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
            feather(mesh, center.add(last.scale(radius)), center.add(direction.scale(radius)),
                    last, direction, width, color, color, opacity, opacity);
            last = direction;
        }
    }

    public static final Vec3 EAST = new Vec3(1, 0, 0);
    public static final Vec3 SOUTH = new Vec3(0, 0, 1);

    public static void ring(Mesh mesh, Vec3 center, double radius, double width, int color, double opacity) {
        ring(mesh, center, EAST, SOUTH, radius, width, color, opacity, 48);
    }

    /** A curved band with pointed tips, usable on the ground or in a tilted plane. */
    public static void crescent(Mesh mesh, Vec3 center, Vec3 x, Vec3 y, double radius, double width,
                         double angle, double span, int color, double opacity, int segments) {
        Vec3 lastNormal = x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
        double lastWidth = 0;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments;
            double heading = angle + span * t;
            Vec3 normal = x.scale(Math.cos(heading)).add(y.scale(Math.sin(heading)));
            double taper = Math.sin(Math.PI * t);
            double nextWidth = width * taper;
            Vec3 a = center.add(lastNormal.scale(radius)), b = center.add(normal.scale(radius));
            feather(mesh, a, b, lastNormal.scale(lastWidth), normal.scale(nextWidth), 1,
                    color, color, opacity * Math.sin(Math.PI * (i - 1) / segments), opacity * taper);
            lastNormal = normal;
            lastWidth = nextWidth;
        }
    }

    /** A crossed strip keeps the center of a beam visible from opposing view angles. */
    public static void beam(Mesh mesh, Vec3 from, Vec3 to, double width, int color, double start, double end) {
        Vec3 axis = to.subtract(from).normalize();
        Vec3 x = Math.abs(axis.y) > 0.94 ? axis.cross(EAST).normalize() : axis.cross(UP).normalize();
        Vec3 y = axis.cross(x);
        feather(mesh, from, to, x, x, width, color, color, start, end);
        feather(mesh, from, to, y, y, width, color, color, start, end);
    }

    public static void sigil(Layers layers, Vec3 center, double radius, int points, double time,
                      int color, int light, double opacity) {
        if (opacity <= 0 || radius <= 0.01) return;
        Mesh glow = layers.glow, aura = layers.aura;
        double rotation = time * 0.043;
        ring(aura, center, radius * 0.89, radius * 0.30, color, opacity * 0.36);
        ring(glow, center, radius, radius * 0.038, light, opacity * 0.78);
        ring(glow, center.add(0, 0.022, 0), radius * 0.86, radius * 0.038, color, opacity);
        Vec3 inner = center.add(0, 0.065, 0);
        for (int i = 0; i < points; i++) {
            double angle = TAU * i / points - rotation * 1.25;
            double tip = TAU * (i + 2) / points - rotation * 1.25;
            Vec3 a = radial(inner, radius * 0.80, angle, 0);
            Vec3 b = radial(inner, radius * 0.80, tip, 0);
            lineOnPlane(glow, a, b, radius * 0.044, light, opacity * 0.70);
            glint(glow, a, radius * 0.065, light, opacity * 0.90);
        }
        for (int i = 0; i < 36; i++) {
            double angle = TAU * i / 36 + rotation;
            lineOnPlane(glow, radial(center, radius * 0.97, angle, 0),
                    radial(center, radius * (i % 3 == 0 ? 0.87 : 0.92), angle, 0),
                    radius * 0.027, light, opacity * (i % 3 == 0 ? 0.84 : 0.52));
        }
        for (int i = 0; i < 8; i++) {
            double angle = TAU * i / 8 + rotation;
            Vec3 moon = radial(center, radius * 1.075, angle, 0.075);
            double size = radius * 0.055;
            for (int j = 0; j < 12; j++) {
                double a = TAU * j / 12 + angle;
                double b = a + TAU / 12;
                Vec3 rim = radial(moon, size, a, 0);
                Vec3 next = radial(moon, size, b, 0);
                Vec3 terminator = moon.add(Math.cos(angle) * size * (4 - i) / 5.0, 0,
                        Math.sin(angle) * size * (4 - i) / 5.0);
                if (i == 4 || Math.cos(a - angle) > (i - 4) / 3.9) {
                    glow.triangle(rim, next, terminator, tint(light, opacity * 0.76),
                            tint(light, opacity * 0.76), tint(color, opacity * 0.35));
                } else {
                    lineOnPlane(glow, rim, next, radius * 0.018, light, opacity * 0.52);
                }
            }
        }
    }

    public static void lineOnPlane(Mesh mesh, Vec3 a, Vec3 b, double width, int color, double opacity) {
        ribbon(mesh, a, b, UP.cross(b.subtract(a)).normalize(), width, color, color, opacity);
    }

    public static void glint(Mesh glow, Vec3 point, double size, int color, double opacity) {
        beam(glow, point.add(0, -size, 0), point, size * 0.42, color, 0, opacity);
        beam(glow, point, point.add(0, size, 0), size * 0.42, color, opacity, 0);
        lineOnPlane(glow, point.add(-size * 0.55, 0, 0), point.add(size * 0.55, 0, 0),
                size * 0.10, color, opacity * 0.68);
    }

    public static void helix(Layers layers, Vec3 from, Vec3 to, double radius, double arc, double time,
                      int color, int light, double opacity, int segments) {
        if (from.distanceToSqr(to) < 0.001 || opacity <= 0) return;
        Vec3 axis = to.subtract(from).normalize();
        Vec3 x = Math.abs(axis.y) > 0.94 ? EAST : axis.cross(UP).normalize();
        Vec3 y = axis.cross(x);
        for (int strand = 0; strand < 2; strand++) {
            Vec3 previous = from;
            Vec3 previousSide = x;
            double previousOpacity = 0.0;
            for (int i = 1; i <= segments; i++) {
                double t = i / (double) segments;
                double envelope = Math.sin(Math.PI * t);
                double spin = (strand == 0 ? 1 : -1) * TAU * (t * 2.3 - time * 0.047) + strand * Math.PI;
                Vec3 side = x.scale(Math.cos(spin)).add(y.scale(Math.sin(spin)));
                Vec3 point = from.lerp(to, t).add(0, arc * envelope, 0).add(side.scale(radius * envelope));
                double brightness = opacity * envelope * (0.72 + 0.28 * Math.sin(t * 25.0 - time * 0.6));
                feather(layers.aura, previous, point, previousSide, side, radius * 0.77,
                        color, color, previousOpacity * 0.42, brightness * 0.42);
                feather(layers.glow, previous, point, previousSide, side, radius * 0.32,
                        color, strand == 0 ? light : color, previousOpacity, brightness);
                previous = point;
                previousSide = side;
                previousOpacity = brightness;
            }
        }
    }

    public static void column(Layers layers, Vec3 feet, double height, double radius, double time,
                       int color, int light, double opacity, boolean firstPerson) {
        if (opacity <= 0) return;
        double hollow = firstPerson ? 1.10 : 0;
        int base = tint(color, opacity * (firstPerson ? 0.08 : 0.26));
        int top = tint(color, 0);
        for (int i = 0; i < 16; i++) {
            double a = TAU * i / 16 + time * 0.025, b = a + TAU / 16;
            Vec3 lowA = radial(feet, radius + hollow, a, 0), lowB = radial(feet, radius + hollow, b, 0);
            Vec3 highA = radial(feet, radius * 0.46 + hollow, a + 0.18, height);
            Vec3 highB = radial(feet, radius * 0.46 + hollow, b + 0.18, height);
            if (firstPerson && inReticleSector(layers, lowA.lerp(lowB, 0.5), 0.84)) continue;
            layers.aura.quad(lowA, lowB, highB, highA, base, base, top, top);
        }
        if (firstPerson) {
            // Keep the bright center away from the eye and put the highlights on the outer strands.
            for (int i = 0; i < 5; i++) {
                Vec3 side = radial(feet, radius + hollow, TAU * i / 5 + time * 0.07, 0);
                if (inReticleSector(layers, side, 0.89)) continue;
                helix(layers, side, side.add(0, height * 0.82, 0), radius * 0.32, 0, time + i,
                        color, light, opacity * 0.52, 22);
            }
        } else {
            beam(layers.glow, feet, feet.add(0, height, 0), radius * 0.66, light, opacity * 0.90, 0);
            beam(layers.glow, feet, feet.add(0, height * 0.76, 0), radius * 1.65, color, opacity * 0.55, 0);
            helix(layers, feet, feet.add(0, height, 0), radius * 1.42, 0, time, color, light, opacity, 40);
        }
    }

    private static boolean inReticleSector(Layers layers, Vec3 point, double cosine) {
        Vec3 direction = point.subtract(layers.glow.camera).multiply(1, 0, 1).normalize();
        return direction.dot(layers.viewForward) > cosine;
    }

    public static void orb(Layers layers, Vec3 center, double radius, double time, int color, int light,
                    double opacity, int orbits) {
        if (radius < 0.01 || opacity <= 0) return;
        for (int band = 0; band < 8; band++) {
            double low = Math.PI * band / 8 - Math.PI / 2;
            double high = low + Math.PI / 8;
            for (int index = 0; index < 16; index++) {
                double a = TAU * index / 16 + time * 0.12, b = a + TAU / 16;
                Vec3 p = spherePoint(center, radius, a, low), q = spherePoint(center, radius, b, low);
                Vec3 r = spherePoint(center, radius, b, high), t = spherePoint(center, radius, a, high);
                double glimmer = 0.5 + 0.5 * Math.cos(index * 2.37 + band * 1.63 - time * 0.13);
                int base = tint(color, opacity * (0.21 + glimmer * 0.25));
                int highlight = tint(light, opacity * (0.06 + glimmer * 0.16));
                layers.aura.quad(p, q, r, t, base, base, base, base);
                layers.glow.triangle(p, r, t, highlight, highlight, tint(color, 0));
                if (orbits > 0 && index % 2 == 0) beam(layers.glow, p, t, 0.027 * radius, light,
                        opacity * 0.24, opacity * 0.43);
            }
        }
        for (int i = 0; i < orbits; i++) {
            orbit(layers.glow, center, radius * (1.25 + i * 0.15), time * (i % 2 == 0 ? 1 : -1),
                    i * TAU / Math.max(1, orbits), (i % 2 == 0 ? 1 : -1) * (0.32 + i * 0.32),
                    i % 2 == 0 ? light : color, opacity * 0.69);
        }
    }

    public static void orbit(Mesh glow, Vec3 center, double radius, double time, double heading, double tilt,
                      int light, double opacity) {
        double rotation = heading + time * 0.052;
        Vec3 x = new Vec3(Math.cos(rotation), 0, Math.sin(rotation));
        Vec3 y = UP.cross(x).scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
        ring(glow, center, x, y, radius, 0.052 + radius * 0.019, light, opacity * 0.56, 36);
        for (int i = 0; i < 3; i++) {
            double angle = TAU * i / 3 + time * 0.17;
            Vec3 point = center.add(x.scale(radius * Math.cos(angle))).add(y.scale(radius * Math.sin(angle)));
            glint(glow, point, 0.065 + radius * 0.048, light, opacity);
        }
    }

    private static Vec3 spherePoint(Vec3 center, double radius, double heading, double latitude) {
        return radial(center, radius * Math.cos(latitude), heading, radius * Math.sin(latitude));
    }

    public static void dome(Layers layers, Vec3 center, double radius, double height, int color, int light, double opacity) {
        if (opacity <= 0 || radius < 0.02) return;
        for (int band = 0; band < 5; band++) {
            double a = Math.PI * band / 10, b = a + Math.PI / 10;
            double ra = radius * Math.cos(a), rb = radius * Math.cos(b);
            double ya = height * Math.sin(a), yb = height * Math.sin(b);
            int low = tint(color, opacity * (0.22 - band * 0.034));
            int high = tint(color, opacity * (0.19 - band * 0.034));
            for (int i = 0; i < 40; i++) {
                double heading = TAU * i / 40, next = heading + TAU / 40;
                Vec3 p = radial(center, ra, heading, ya), q = radial(center, ra, next, ya);
                Vec3 r = radial(center, rb, next, yb), t = radial(center, rb, heading, yb);
                layers.aura.quad(p, q, r, t, low, low, high, high);
                if (i % 4 == 0) beam(layers.glow, p, t, 0.054, light,
                        opacity * (0.58 - band * 0.10), opacity * (0.48 - band * 0.10));
            }
            if (band % 2 == 0) ring(layers.glow, center.add(0, ya, 0), ra, 0.12, light, opacity * (0.65 - band * 0.08));
        }
    }

    public static void fissures(Mesh glow, Vec3 feet, double radius, int rays, int color, double opacity) {
        for (int i = 0; i < rays; i++) {
            double heading = TAU * i / rays + Math.sin(i * 2.714) * 0.19;
            double length = radius * (0.74 + 0.24 * Math.cos(i * 2.8));
            Vec3 last = radial(feet, length * 0.14, heading, 0.015);
            for (int j = 1; j <= 5; j++) {
                Vec3 point = radial(feet, length * (j + 0.5) / 5.5,
                        heading + Math.sin(j * 8.13 + i * 21.5) * 0.087, 0.015);
                lineOnPlane(glow, last, point, 0.17 - j * 0.022, color, opacity * (1.0 - j * 0.13));
                if (j == 2 || j == 3) {
                    Vec3 branch = radial(feet, length * (j + 1.6) / 5.5, heading + (j == 2 ? 0.18 : -0.21), 0.017);
                    lineOnPlane(glow, point, branch, 0.051, color, opacity * 0.39);
                }
                last = point;
            }
        }
    }

    public static void terrainRing(Mesh mesh, ClientLevel level, Vec3 origin, double radius, double width,
                            int color, double alpha, int segments) {
        Vec3 last = ringSample(level, origin, radius, 0.0);
        for (int i = 1; i <= segments; i++) {
            double angle = TAU * i / segments;
            Vec3 point = ringSample(level, origin, radius, angle);
            Vec3 oldRadial = new Vec3(Math.cos(angle - TAU / segments), 0, Math.sin(angle - TAU / segments));
            Vec3 newRadial = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            feather(mesh, last, point, oldRadial, newRadial, width, color, color, alpha, alpha);
            last = point;
        }
    }

    private static Vec3 ringSample(ClientLevel level, Vec3 origin, double radius, double angle) {
        Vec3 point = radial(origin, radius, angle, 0);
        return new Vec3(point.x, ClientScentTracking.surfaceY(level, point.x, origin.y, point.z) + 0.028, point.z);
    }

    public static void scentWave(Mesh mesh, Vec3 origin, double radius, double range, double age,
                          boolean marked, boolean moon, boolean rain, double[] ground) {
        double falloff = 1.0 - 0.64 * Mth.clamp(radius / range, 0.0, 1.0);
        int lead = marked ? CYAN : SILVER, echo = marked ? ICE : AMBER;
        int segments = ground.length;
        double lastAlpha = scentAlpha(0.0, age, rain, falloff);
        Vec3 last = scentPoint(origin, radius, age, 0.0, ground[0]);
        for (int i = 1; i <= segments; i++) {
            double angle = TAU * i / segments;
            Vec3 point = scentPoint(origin, radius, age, angle, ground[i % segments]);
            double alpha = scentAlpha(angle, age, rain, falloff);
            mesh.quad(last.add(0, -0.07, 0), point.add(0, -0.07, 0), point, last,
                    tint(echo, 0), tint(echo, 0), tint(lead, alpha), tint(lead, lastAlpha));
            double mist = rain ? 0.34 : 0.20;
            mesh.quad(last, point, point.add(0, mist, 0), last.add(0, mist, 0),
                    tint(lead, lastAlpha), tint(lead, alpha), tint(echo, 0), tint(echo, 0));
            Vec3 oldRadial = new Vec3(Math.cos(angle - TAU / segments), 0, Math.sin(angle - TAU / segments));
            Vec3 newRadial = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            feather(mesh, last, point, oldRadial, newRadial, rain ? 0.54 : 0.39, echo, lead,
                    lastAlpha * 0.64, alpha * 0.64);
            if (moon && i % 8 == 0) {
                double twinkle = 0.5 + 0.5 * Math.sin(i * 2.7 + age * 0.55);
                Vec3 shimmer = point.add(newRadial.scale(0.33)).add(0, 0.10 + twinkle * 0.21, 0);
                crescent(mesh, shimmer, UP.cross(newRadial), UP, 0.075 + twinkle * 0.10, 0.037,
                        angle - age * 0.08, 3.6, SILVER, falloff * (0.41 + 0.35 * twinkle), 9);
                star(mesh, shimmer.add(0, 0.14, 0), newRadial, 0.033 + twinkle * 0.055,
                        falloff * (0.17 + 0.35 * twinkle));
            }
            last = point;
            lastAlpha = alpha;
        }
    }

    private static Vec3 scentPoint(Vec3 center, double radius, double age, double angle, double y) {
        return new Vec3(center.x + radius * Math.cos(angle),
                y + 0.19 + 0.10 * Math.sin(angle * 5.0 - age * 0.24),
                center.z + radius * Math.sin(angle));
    }

    private static double scentAlpha(double angle, double age, boolean rain, double falloff) {
        double breakUp = rain ? 0.24 + 0.76 * Math.pow(0.5 + 0.5 * Math.sin(angle * 27.0 - age * 0.83), 2.0) : 1.0;
        return falloff * breakUp * (0.27 + 0.12 * Math.sin(angle * 9.0 - age * 0.6));
    }

    private static void star(Mesh mesh, Vec3 point, Vec3 radial, double size, double alpha) {
        Vec3 tangent = UP.cross(radial);
        for (Vec3 axis : new Vec3[]{radial, tangent}) {
            Vec3 x = axis.scale(size * 0.62);
            Vec3 y = UP.scale(size);
            int edge = tint(ICE, 0), core = tint(MOON_WHITE, alpha);
            mesh.triangle(point.subtract(x), point.add(y), point, edge, edge, core);
            mesh.triangle(point.add(y), point.add(x), point, edge, edge, core);
            mesh.triangle(point.add(x), point.subtract(y), point, edge, edge, core);
            mesh.triangle(point.subtract(y), point.subtract(x), point, edge, edge, core);
        }
    }

    public static void quarryThread(Mesh mesh, ClientLevel level, Vec3 feet, Vec3 quarry, double clock) {
        Vec3 horizontal = quarry.subtract(feet).multiply(1.0, 0.0, 1.0);
        double length = Math.min(11.5, horizontal.length() - 0.25);
        if (length <= 1.2) return;
        Vec3 forward = horizontal.normalize();
        Vec3 side = UP.cross(forward);
        Vec3 last = threadPoint(level, feet, forward, side, 0.85, clock);
        double lastAlpha = 0.0;
        for (int i = 1; i <= 22; i++) {
            double t = i / 22.0;
            double distance = Mth.lerp(t, 0.85, length);
            Vec3 point = threadPoint(level, feet, forward, side, distance, clock);
            double alpha = Math.sin(Math.PI * t) * (0.16 + 0.11 * Math.sin(distance * 2.1 - clock * 0.33));
            feather(mesh, last, point, side, side, 0.24, CYAN, ICE, lastAlpha, alpha);
            feather(mesh, last, point, UP, UP, 0.12, CYAN, ICE, lastAlpha * 0.80, alpha * 0.80);
            last = point;
            lastAlpha = alpha;
        }
    }

    private static Vec3 threadPoint(ClientLevel level, Vec3 feet, Vec3 forward, Vec3 side, double distance, double time) {
        Vec3 point = feet.add(forward.scale(distance)).add(side.scale(Math.sin(distance * 1.27 - time * 0.20) * 0.36));
        double y = ClientScentTracking.surfaceY(level, point.x, feet.y, point.z);
        return new Vec3(point.x, y + 0.28 + Math.sin(distance * 1.8 - time * 0.21) * 0.12, point.z);
    }

    public static void ribbon(Mesh mesh, Vec3 a, Vec3 b, Vec3 side, double width, int edge, int core, double alpha) {
        feather(mesh, a, b, side, side, width, edge, core, alpha, alpha);
    }

    public static void feather(Mesh mesh, Vec3 a, Vec3 b, Vec3 sideA, Vec3 sideB, double width,
                                int edge, int core, double alphaA, double alphaB) {
        Vec3 da = sideA.scale(width / 2), db = sideB.scale(width / 2);
        int ca = tint(core, alphaA), cb = tint(core, alphaB), clear = tint(edge, 0);
        mesh.quad(a.subtract(da), b.subtract(db), b, a, clear, clear, cb, ca);
        mesh.quad(a, b, b.add(db), a.add(da), ca, cb, clear, clear);
    }

    public static Vec3 radial(Vec3 origin, double radius, double angle, double y) {
        return origin.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    private ClientSkillGeometry() {}
}

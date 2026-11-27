/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Depth-tested, color-only geometry using vanilla's position/color shader. */
final class ClientSkillGeometry {
    static final RenderType LAYER = RenderType.create("howlingwerewolf_skill_visual", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 8192, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderType.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderType.NO_CULL)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .createCompositeState(false));

    static final int BLOOD = 0xC81D2E;
    static final int DARK_BLOOD = 0x5A0B14;
    static final int MOON_WHITE = 0xF5E6EA;
    static final int CRASH_GRAY = 0x6E737D;
    static final int SILVER = 0xDCEBFF;
    static final int AMBER = 0xE6B85C;
    static final int CYAN = 0x4CE0F5;
    static final int ICE = 0xD8FBFF;
    private static final int FANG = 0xEDF4FF;
    private static final int TEAR = 0xD91E2A;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double TAU = 2.0 * Math.PI;

    record Mesh(VertexConsumer out, Matrix4f pose, Vec3 camera) {
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
            vertex(a, ca);
            vertex(b, cb);
            vertex(c, cc);
            vertex(d, cd);
        }

        void triangle(Vec3 a, Vec3 b, Vec3 c, int ca, int cb, int cc) {
            quad(a, b, c, c, ca, cb, cc, cc);
        }

        private void vertex(Vec3 point, int color) {
            out.addVertex(pose, (float) (point.x - camera.x), (float) (point.y - camera.y),
                    (float) (point.z - camera.z)).setColor(color);
        }
    }

    static int tint(int rgb, double opacity) {
        int alpha = Mth.clamp((int) Math.round(opacity * 255.0), 0, 255);
        return (alpha << 24) | rgb;
    }

    static void moonblood(Mesh mesh, ClientLevel level, Vec3 feet, double age, boolean resonance, boolean localFirstPerson) {
        double life = resonance ? 10.0 : 16.0;
        double progress = Mth.clamp(age / life, 0.0, 1.0);
        double spread = 1.0 - (1.0 - progress) * (1.0 - progress);
        double radius = 0.42 + (resonance ? 1.65 : 4.15) * spread;
        double fade = (1.0 - progress) * Math.min(1.0, 0.45 + age * 0.55);
        terrainRing(mesh, level, feet, radius, resonance ? 0.28 : 0.50, BLOOD, fade * 0.38, 32);
        terrainRing(mesh, level, feet.add(0, 0.018, 0), radius * 0.96, 0.12, MOON_WHITE, fade * 0.27, 32);
        if (!resonance && age < 11.0) moonbloodColumn(mesh, feet, age, localFirstPerson);
    }

    private static void moonbloodColumn(Mesh mesh, Vec3 feet, double age, boolean localFirstPerson) {
        double progress = age / 11.0;
        double energy = (1.0 - progress) * (1.0 - progress);
        double base = 0.23;
        double height = 5.6 - 1.75 * progress;
        double radius = 0.14 + 0.48 * energy;
        double cameraDistance = Math.hypot(mesh.camera.x - feet.x, mesh.camera.z - feet.z);
        double cameraFade = localFirstPerson ? Mth.clamp(cameraDistance / 1.5, 0.20, 1.0) : 1.0;
        int bottom = tint(DARK_BLOOD, energy * 0.25 * cameraFade);
        int middle = tint(BLOOD, energy * 0.20 * Math.sqrt(cameraFade));
        int top = tint(DARK_BLOOD, 0.0);
        for (int i = 0; i < 10; i++) {
            double a = TAU * i / 10.0 + age * 0.09;
            double b = TAU * (i + 1) / 10.0 + age * 0.09;
            Vec3 lowA = radial(feet, radius, a, base), lowB = radial(feet, radius, b, base);
            Vec3 midA = radial(feet, radius * 0.61, a + 0.18, height * 0.66 + base);
            Vec3 midB = radial(feet, radius * 0.61, b + 0.18, height * 0.66 + base);
            Vec3 highA = radial(feet, 0.05, a, height + base), highB = radial(feet, 0.05, b, height + base);
            mesh.quad(lowA, lowB, midB, midA, bottom, bottom, middle, middle);
            mesh.quad(midA, midB, highB, highA, middle, middle, top, top);
        }
    }

    static void resonance(Mesh mesh, Vec3 from, Vec3 to, double age, boolean localFirstPerson) {
        Vec3 delta = to.subtract(from);
        if (delta.lengthSqr() < 0.04) return;
        Vec3 side = UP.cross(delta).normalize();
        double start = localFirstPerson ? Math.min(0.45, 1.25 / delta.length()) : 0.0;
        double fade = 1.0 - Mth.clamp(age / 10.0, 0.0, 1.0);
        Vec3 last = resonancePoint(from, delta, side, start, age);
        for (int i = 1; i <= 20; i++) {
            double t = Mth.lerp(i / 20.0, start, 1.0);
            Vec3 point = resonancePoint(from, delta, side, t, age);
            double glint = 0.65 + 0.35 * Math.sin(t * 22.0 - age * 0.75);
            ribbon(mesh, last, point, side, 0.024 + 0.044 * fade, DARK_BLOOD, BLOOD, fade * glint * 0.40);
            last = point;
        }
    }

    private static Vec3 resonancePoint(Vec3 from, Vec3 delta, Vec3 side, double t, double age) {
        double envelope = Math.sin(Math.PI * t);
        return from.add(delta.scale(t)).add(0, 0.48 * envelope, 0)
                .add(side.scale(0.18 * envelope * Math.sin(t * 15.0 - age * 0.4)));
    }

    static void jaw(Mesh mesh, Vec3 center, Vec3 strike, double width, double height, double age) {
        double close = Mth.clamp(age / 3.0, 0.0, 1.0);
        double gap = 0.055 + 0.40 * height * (1.0 - close) * (1.0 - close);
        double fade = 1.0 - Mth.clamp((age - 3.0) / 5.0, 0.0, 1.0);
        Vec3 side = UP.cross(strike).normalize();
        Vec3 face = center.add(strike.scale(-width * 0.49));
        for (int i = -3; i <= 3; i++) {
            double offset = i * width * 0.18;
            double curve = Math.abs(i / 3.0);
            Vec3 root = face.add(side.scale(offset)).add(strike.scale(width * 0.28 * curve * curve));
            double tooth = height * (Math.abs(i) == 2 ? 0.34 : 0.22) * (1.0 - 0.24 * curve);
            fang(mesh, root.add(0, gap + tooth, 0), side, strike, width * 0.065, -tooth, fade);
            fang(mesh, root.add(0, -gap - tooth * 0.82, 0), side, strike, width * 0.061, tooth * 0.82, fade);
        }
        if (age < 3.0) return;
        Vec3 line = face.add(strike.scale(-0.06));
        Vec3 last = line.add(side.scale(-width * 0.77));
        for (int i = 1; i <= 7; i++) {
            double x = (i / 7.0 * 2.0 - 1.0) * width * 0.77;
            Vec3 point = line.add(side.scale(x)).add(0, Math.sin(i * 4.3) * height * 0.048, 0);
            ribbon(mesh, last, point, UP, 0.034 + 0.065 * fade, TEAR, FANG,
                    fade * (0.40 + 0.35 * Math.sin(Math.PI * (i - 0.5) / 7.0)));
            last = point;
        }
    }

    private static void fang(Mesh mesh, Vec3 root, Vec3 side, Vec3 strike, double width, double height, double fade) {
        Vec3 left = root.add(side.scale(-width)), right = root.add(side.scale(width));
        Vec3 rim = root.add(strike.scale(-width * 0.63));
        Vec3 back = root.add(strike.scale(width * 0.68));
        Vec3 tip = rim.add(0, height, 0).add(strike.scale(width * 0.61));
        int blood = tint(TEAR, fade * 0.37), edge = tint(FANG, fade * 0.72), point = tint(FANG, fade * 0.88);
        mesh.triangle(left, rim, tip, blood, edge, point);
        mesh.triangle(rim, right, tip, edge, blood, point);
        mesh.triangle(right, back, tip, blood, tint(DARK_BLOOD, fade * 0.38), edge);
        mesh.triangle(back, left, tip, tint(DARK_BLOOD, fade * 0.38), blood, edge);
    }

    static void terrainRing(Mesh mesh, ClientLevel level, Vec3 origin, double radius, double width,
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

    static void scentWave(Mesh mesh, Vec3 origin, double radius, double range, double age,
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
                star(mesh, point.add(0, 0.18 + twinkle * 0.24, 0), newRadial, 0.035 + twinkle * 0.085,
                        falloff * (0.17 + 0.37 * twinkle));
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

    static void quarryThread(Mesh mesh, ClientLevel level, Vec3 feet, Vec3 quarry, double clock) {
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

    private static void ribbon(Mesh mesh, Vec3 a, Vec3 b, Vec3 side, double width, int edge, int core, double alpha) {
        feather(mesh, a, b, side, side, width, edge, core, alpha, alpha);
    }

    private static void feather(Mesh mesh, Vec3 a, Vec3 b, Vec3 sideA, Vec3 sideB, double width,
                                int edge, int core, double alphaA, double alphaB) {
        Vec3 da = sideA.scale(width / 2), db = sideB.scale(width / 2);
        int ca = tint(core, alphaA), cb = tint(core, alphaB), clear = tint(edge, 0);
        mesh.quad(a.subtract(da), b.subtract(db), b, a, clear, clear, cb, ca);
        mesh.quad(a, b, b.add(db), a.add(da), ca, cb, clear, clear);
    }

    private static Vec3 radial(Vec3 origin, double radius, double angle, double y) {
        return origin.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    private ClientSkillGeometry() {}
}

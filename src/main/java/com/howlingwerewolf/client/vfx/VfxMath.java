/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.WerewolfForm;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/**
 * Pure, loader-independent math, palettes, curve builders, and 3D sculptural geometry primitives
 * shared across CombatVfx, TransformVfx, PounceVfx, ScentVfx, and RitualVfx.
 */
public final class VfxMath {
    public static final int CRIMSON = 0xD6162B;
    public static final int SCARLET = 0xFF3A4E;
    public static final int BLOOD_WHITE = 0xFFE6EE;
    public static final int DARK_BLOOD = 0x5A0B14;
    public static final int SOUL_BLUE = 0x537CFF;
    public static final int SOUL_WHITE = 0xC9F3FF;
    public static final int BEAST_PURPLE = 0x811C91;
    public static final int FROST = 0xD6E2EE;
    public static final int SILVER = 0xDCEBFF;
    public static final int AMBER = 0xE6B85C;
    public static final int CYAN = 0x4CE0F5;
    public static final int OVERWORLD_COL = 0x76D4FF;
    public static final int OVERWORLD_LIT = 0xF0FAFF;
    public static final int NETHER_COL = 0xFF5A1F;
    public static final int NETHER_LIT = 0xFFD984;
    public static final int END_COL = 0x9B4DFF;
    public static final int END_LIT = 0xECD2FF;
    public static final int BROTHER_COL = 0xAE80F1;
    public static final int BROTHER_LIT = 0xA9FFE4;
    public static final int GOLD_COL = 0xF0B243;
    public static final int GOLD_LIT = 0xFFF4D4;
    public static final int MOONFIRE_COL = 0x8CC8FF;
    public static final int MOONFIRE_LIT = 0xF4FAFF;

    public static double fade(double age, double duration) {
        return Mth.clamp(1.0 - age / duration, 0.0, 1.0);
    }

    public static double ease(double amount) {
        double x = Mth.clamp(amount, 0.0, 1.0);
        return 1.0 - (1.0 - x) * (1.0 - x);
    }

    public static double smooth(double edge0, double edge1, double x) {
        double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    public static int formColor(WerewolfForm form) {
        return switch (form) {
            case HUMAN -> SILVER;
            case WEREWOLF -> 0x6895DD;
            case QUADRUPED -> 0x4CE0D0;
            case BEAST -> BEAST_PURPLE;
        };
    }

    public static int formLight(WerewolfForm form) {
        return switch (form) {
            case HUMAN -> 0xF3F8FF;
            case WEREWOLF -> SILVER;
            case QUADRUPED -> ICE;
            case BEAST -> 0xFF4D6D;
        };
    }

    public static int realmColor(byte kind, int fallback) {
        return switch (kind) {
            case 1 -> OVERWORLD_COL;
            case 2 -> NETHER_COL;
            case 3 -> END_COL;
            default -> fallback;
        };
    }

    public static int realmLight(byte kind, int fallback) {
        return switch (kind) {
            case 1 -> OVERWORLD_LIT;
            case 2 -> NETHER_LIT;
            case 3 -> END_LIT;
            default -> fallback;
        };
    }

    public static Vec3 horizontalDir(Vec3 dir) {
        Vec3 h = dir.multiply(1.0, 0.0, 1.0);
        return h.lengthSqr() < 1.0E-5 ? EAST : h.normalize();
    }

    public static Vec3 rotateY(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    public static Vec3 rotateX(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
    }

    public static Vec3 rotateZ(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
    }

    public static List<Vec3> buildArcSpine(Vec3 from, Vec3 to, double arcHeight, double wobble, double phase, int segs) {
        List<Vec3> pts = new ArrayList<>(segs + 1);
        Vec3 delta = to.subtract(from);
        Vec3 dir = delta.lengthSqr() < 1e-6 ? EAST : delta.normalize();
        Vec3 side = Math.abs(dir.y) > 0.92 ? dir.cross(EAST).normalize() : dir.cross(UP).normalize();
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs;
            double env = Math.sin(Math.PI * t);
            Vec3 p = from.lerp(to, t)
                    .add(0.0, arcHeight * env, 0.0)
                    .add(side.scale(Math.sin(t * TAU * 1.5 - phase) * wobble * env));
            pts.add(p);
        }
        return pts;
    }

    public static List<Vec3> buildVerticalHelix(Vec3 base, double height, double radius, double phase, int segs) {
        List<Vec3> pts = new ArrayList<>(segs + 1);
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs;
            double env = Math.sin(Math.PI * t);
            double a = phase + t * TAU * 2.1;
            pts.add(radial(base, radius * (0.45 + 0.55 * env), a, height * t));
        }
        return pts;
    }

    public static void shards3D(Mesh glow, Vec3 center, double age, double radius, double spread,
                                int color, int light, int count, int duration) {
        double f = fade(age, duration);
        if (f <= 0.01) return;
        for (int i = 0; i < count; i++) {
            double heading = i * 2.39996323;
            double height = -0.88 + 1.76 * ((i * 7) % count) / Math.max(1, count - 1);
            double dist = radius + spread * ease(age / duration) * (0.58 + 0.42 * Math.cos(i * 3.7));
            Vec3 dir = radial(Vec3.ZERO, Math.sqrt(Math.max(0.0, 1.0 - height * height)), heading, height);
            Vec3 tip = center.add(dir.scale(dist));
            Vec3 tail = center.add(dir.scale(Math.max(0.1, dist - 0.52 * f)));
            int c = (i % 3 == 0) ? light : color;
            beam(glow, tail, tip, 0.045 + 0.03 * f, c, 0.0, f * 0.92);
            glint(glow, tip, 0.09 + 0.08 * (0.5 + 0.5 * Math.cos(i * 11.0 + age)), light, f * 0.85);
        }
    }

    public static void orbitRing(Mesh glow, Vec3 center, double radius, double time, double heading, double tilt,
                                 int light, double opacity) {
        double rot = heading + time * 0.055;
        Vec3 x = new Vec3(Math.cos(rot), 0.0, Math.sin(rot));
        Vec3 y = UP.cross(x).scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
        ring(glow, center, x, y, radius, 0.05 + radius * 0.018, light, opacity * 0.56, 36);
        for (int i = 0; i < 3; i++) {
            double a = TAU * i / 3.0 + time * 0.18;
            Vec3 p = center.add(x.scale(radius * Math.cos(a))).add(y.scale(radius * Math.sin(a)));
            glint(glow, p, 0.07 + radius * 0.05, light, opacity);
        }
    }

    /** Clean translucent Minecraft-style faceted octahedron crystal (e.g. Overworld Prism / Silver Moonstone). */
    public static void drawOctahedron(Layers layers, Vec3 center, double radiusX, double radiusY,
                                      double yaw, double tiltX, int faceCol, int edgeCol, double opacity) {
        if (opacity <= 0.01) return;
        Vec3 top = center.add(rotateY(rotateX(new Vec3(0.0, radiusY, 0.0), tiltX), yaw));
        Vec3 bot = center.add(rotateY(rotateX(new Vec3(0.0, -radiusY, 0.0), tiltX), yaw));
        Vec3[] eq = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double a = i * TAU / 4.0;
            Vec3 p = new Vec3(Math.cos(a) * radiusX, 0.0, Math.sin(a) * radiusX);
            eq[i] = center.add(rotateY(rotateX(p, tiltX), yaw));
        }
        int topTint = tint(edgeCol, opacity * 0.34);
        int midTint = tint(faceCol, opacity * 0.24);
        int botTint = tint(faceCol, opacity * 0.14);
        for (int i = 0; i < 4; i++) {
            Vec3 a = eq[i], b = eq[(i + 1) & 3];
            layers.aura().quad(a, b, top, top, midTint, midTint, topTint, topTint);
            layers.aura().quad(b, a, bot, bot, midTint, midTint, botTint, botTint);
            beam(layers.glow(), a, top, 0.032, edgeCol, opacity * 0.45, opacity * 0.85);
            beam(layers.glow(), a, bot, 0.026, faceCol, opacity * 0.42, opacity * 0.30);
            beam(layers.glow(), a, b, 0.030, edgeCol, opacity * 0.72, opacity * 0.72);
        }
    }

    /** Clean End-Crystal-style rotating wireframe glass cube (12 luminous edges + sheer tinted faces). */
    public static void drawWireCube(Layers layers, Vec3 center, double halfSize,
                                    double rotX, double rotY, double rotZ,
                                    int faceCol, int edgeCol, double edgeWidth, double opacity) {
        if (opacity <= 0.01) return;
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double x = ((i & 1) == 0 ? -1 : 1) * halfSize;
            double y = ((i & 2) == 0 ? -1 : 1) * halfSize;
            double z = ((i & 4) == 0 ? -1 : 1) * halfSize;
            Vec3 p = rotateZ(rotateY(rotateX(new Vec3(x, y, z), rotX), rotY), rotZ);
            v[i] = center.add(p);
        }
        int fill = tint(faceCol, opacity * 0.10);
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 2, 6, 4}, {1, 5, 7, 3}, {2, 3, 7, 6}, {0, 4, 5, 1}};
        for (int[] f : faces) {
            layers.aura().quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill, fill, fill, fill);
        }
        int[][] edges = {
                {0, 1}, {1, 3}, {3, 2}, {2, 0},
                {4, 5}, {5, 7}, {7, 6}, {6, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] e : edges) {
            beam(layers.glow(), v[e[0]], v[e[1]], edgeWidth, edgeCol, opacity * 0.78, opacity * 0.78);
        }
    }

    private VfxMath() {}
}

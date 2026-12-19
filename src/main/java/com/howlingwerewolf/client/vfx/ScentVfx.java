/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.howlingwerewolf.client.vfx.SkillShaderEngine.Batch;

import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.vfx.SkillShaderEngine.*;
import static com.howlingwerewolf.client.vfx.VfxMath.*;

/**
 * Scent Tracking Enhanced VFX (Terrain-Hugging Sonar Curtain, 3D Depth Contour Radar,
 * Analytical Wolf Pawprints, and Quarry Thread). Clean, readable, and loader-independent.
 */
public final class ScentVfx {
    public static void scentWave(Batch vp, Vec3 cam, Vec3 origin, double radius, double range, double age,
                                 boolean marked, boolean fullMoon, boolean rain, double[] groundY) {
        double timeSec = age / 20.0;
        double falloff = 1.0 - 0.62 * Mth.clamp(radius / Math.max(1.0, range), 0.0, 1.0);
        int lead = marked ? CYAN : SILVER;
        int echo = marked ? ICE : AMBER;
        drawScentCurtain(vp, cam, origin, radius, groundY, rain ? 0.95 : 0.72,
                timeSec, falloff * 0.92, lead, echo, fullMoon, rain);
        vp.setScentRadar(origin.add(0.0, 0.9, 0.0), radius, range, falloff * 0.95, marked, fullMoon);
    }

    public static void scentFootprint(Batch vp, Vec3 cam, Vec3 pos, Vec3 heading, double size,
                                      int color, double opacity, double timeSec) {
        Vec3 forward = horizontalDir(heading);
        Vec3 right = UP.cross(forward).normalize();
        drawSigil(vp, cam, pos, right, forward, size * 1.75, timeSec, opacity * 0.92, 0.5,
                SIGIL_PAWPRINT, color, 0.0, ICE, 0.0);
    }

    public static void quarryThread(Batch vp, Vec3 cam, List<Vec3> path, double timeSec) {
        drawCrossedStream(vp, cam, path, 0.16, timeSec, 0.72, 0.5, SLASH_FLIGHT, CYAN, 0.0, ICE, 0.0);
    }

    private ScentVfx() {}
}

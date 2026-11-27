/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.event.WerewolfGameplayEvents;
import com.howlingwerewolf.client.ClientSkillGeometry.Mesh;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** Local presentation in the outside edge of the viewport and the camera's render-only offsets. */
final class ClientSkillScreenEffects {
    private static final int HEARTBEAT_INTERVAL = 36;
    private static double viewFov = 70.0;

    static void tick(Minecraft mc) {
        if (!active(mc) || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        long end = ClientSkillVisuals.moonbloodEnd(mc.player);
        long age = now - end + WerewolfGameplayEvents.MOONBLOOD_SURGE_TICKS;
        if (now >= end || age < HEARTBEAT_INTERVAL || age % HEARTBEAT_INTERVAL != 0) return;
        float volume = age < WerewolfGameplayEvents.MOONBLOOD_RESISTANCE_III_TICKS ? 0.20F : 0.10F;
        mc.level.playLocalSound(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, volume, 0.72F, false);
    }

    static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        Minecraft mc = Minecraft.getInstance();
        if (active(mc) && event.getCamera().getEntity() == mc.player && !mc.player.isScoping()) {
            double age = ClientSkillVisuals.burstAge(mc.level.getGameTime() + event.getPartialTick());
            if (age < 12.0) {
                double attack = Math.min(1.0, age * 1.8 + 0.35);
                double recovery = 1.0 - age / 12.0;
                event.setFOV(event.getFOV() * (1.0 + 0.042 * attack * recovery * recovery * Math.cos(age * 0.30)));
            }
        }
        viewFov = event.getFOV();
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || event.getCamera().getEntity() != mc.player) return;
        double age = ClientSkillVisuals.biteAge(mc.level.getGameTime() + event.getPartialTick());
        if (age >= 3.0) return;
        double recoil = Math.sin((age + 0.20) * Math.PI / 1.55) * (1.0 - age / 3.0);
        event.setPitch(event.getPitch() + (float) (0.66 * recoil));
        event.setRoll(event.getRoll() + (float) (0.14 * recoil));
    }

    static void draw(GuiGraphics gui, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || mc.options.hideGui) return;
        double now = mc.level.getGameTime() + partialTick;
        long surgeEnd = ClientSkillVisuals.moonbloodEnd(mc.player);
        boolean surge = now < surgeEnd;
        double crash = ClientSkillVisuals.crashAge(now);
        ScentTracking.Mode scent = ClientScentTracking.activeMode();
        if (!surge && crash >= 14.0 && scent == null) return;

        gui.flush();
        var buffers = mc.renderBuffers().bufferSource();
        var layer = RenderType.guiOverlay();
        Mesh mesh = new Mesh(buffers.getBuffer(layer), gui.pose().last().pose(), Vec3.ZERO);
        double width = gui.guiWidth(), height = gui.guiHeight();
        if (scent != null) {
            boolean marked = scent == ScentTracking.Mode.TARGET;
            double breath = 0.5 + 0.5 * Math.sin(now * 0.13);
            edge(mesh, width, height, 0.067, marked ? CYAN : SILVER, 0.029 + 0.028 * breath);
            LivingEntity quarry = ClientScentTracking.nearestQuarry();
            if (marked && quarry != null) drawDirection(mesh, mc, quarry, width, height, partialTick, breath);
        }
        if (surge) {
            double age = now - surgeEnd + WerewolfGameplayEvents.MOONBLOOD_SURGE_TICKS;
            double phase = Math.max(0.0, age) % HEARTBEAT_INTERVAL;
            double beat = Math.exp(-Math.pow((phase - 2.0) / 3.2, 2.0))
                    + 0.60 * Math.exp(-Math.pow((phase - 8.0) / 3.6, 2.0));
            int color = 0x3F0710;
            double strength = age < WerewolfGameplayEvents.MOONBLOOD_RESISTANCE_III_TICKS ? 1.0 : 0.52;
            edge(mesh, width, height, 0.096, color, strength * (0.125 + 0.18 * beat));
        }
        if (crash < 14.0) {
            double fade = 1.0 - crash / 14.0;
            edge(mesh, width, height, 0.085, CRASH_GRAY, 0.15 * fade * fade);
        }
        buffers.endBatch(layer);
    }

    private static boolean active(Minecraft mc) {
        return HWClientConfig.skillScreenEffects() && mc.screen == null && mc.level != null && mc.player != null
                && mc.player.isAlive() && mc.getCameraEntity() == mc.player;
    }

    private static void edge(Mesh mesh, double width, double height, double inset, int color, double opacity) {
        Vec3[] corners = { new Vec3(0, 0, 0), new Vec3(width, 0, 0), new Vec3(width, height, 0), new Vec3(0, height, 0) };
        Vec3 center = new Vec3(width / 2, height / 2, 0);
        int rim = tint(color, opacity), mid = tint(color, opacity * 0.27), clear = tint(color, 0.0);
        for (int i = 0; i < 4; i++) {
            Vec3 a = corners[i], b = corners[(i + 1) % 4];
            Vec3 innerA = a.lerp(center, inset * 0.42), innerB = b.lerp(center, inset * 0.42);
            mesh.quad(a, b, innerB, innerA, rim, rim, mid, mid);
            mesh.quad(innerA, innerB, b.lerp(center, inset), a.lerp(center, inset), mid, mid, clear, clear);
        }
    }

    private static void drawDirection(Mesh mesh, Minecraft mc, LivingEntity quarry, double width, double height,
                                      float partialTick, double breath) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 relative = quarry.getPosition(partialTick).add(0, quarry.getBbHeight() * 0.55, 0)
                .subtract(camera.getPosition());
        var forward = camera.getLookVector();
        var left = camera.getLeftVector();
        var up = camera.getUpVector();
        double depth = relative.x * forward.x + relative.y * forward.y + relative.z * forward.z;
        double x = -(relative.x * left.x + relative.y * left.y + relative.z * left.z);
        double y = -(relative.x * up.x + relative.y * up.y + relative.z * up.z);
        double vertical = Math.tan(Math.toRadians(viewFov) * 0.5);
        double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        if (depth > 0.0 && Math.abs(x) < depth * vertical * aspect && Math.abs(y) < depth * vertical) return;
        if (depth <= 0.0 && Math.abs(x) + Math.abs(y) < relative.length() * 0.06) y = 1.0;
        double direction = Math.atan2(y, x);
        Vec3 center = new Vec3(width / 2, height / 2, 0);
        double opacity = 0.055 + 0.075 * breath;
        double span = 0.31;
        Vec3 last = edgeAt(center, direction - span);
        int lastColor = tint(CYAN, 0.0), clear = lastColor;
        for (int i = 1; i <= 20; i++) {
            double t = i / 20.0;
            Vec3 point = edgeAt(center, direction + (t * 2.0 - 1.0) * span);
            int color = tint(CYAN, opacity * Mth.sin((float) (Math.PI * t)));
            mesh.quad(last, point, point.lerp(center, 0.094), last.lerp(center, 0.094),
                    lastColor, color, clear, clear);
            last = point;
            lastColor = color;
        }
    }

    private static Vec3 edgeAt(Vec3 center, double angle) {
        double x = Math.cos(angle), y = Math.sin(angle);
        double scale = Math.min(center.x / Math.abs(x), center.y / Math.abs(y));
        return center.add(x * scale, y * scale, 0);
    }

    private ClientSkillScreenEffects() {}
}

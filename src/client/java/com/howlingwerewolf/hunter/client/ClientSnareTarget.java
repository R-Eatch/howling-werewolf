/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.ClientSkillGeometry;
import com.howlingwerewolf.client.vfx.SkillShaderEngine;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.ability.SnareTargeting;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Two-stage ground-targeting aiming overlay for the Hunter's Wolfsbane Silver Snare (I key),
 * mirroring Werewolf's ClientPounceTarget feel:
 * - Press [I] to enter aiming mode with a 4.5-block terrain-hugging hexagonal silver-teal reticle + parabolic arc
 * - Left-click to throw the Silver Snare to the exact aimed landing spot
 * - Right-click or press [I] again to cancel cleanly without triggering cooldown
 */
public final class ClientSnareTarget {
    private static final int SEGMENTS = 48;
    private static final int TINT_REACHABLE = 0x4CEBD8;
    private static final int TINT_REACHABLE_ACCENT = 0xE2FCFF;
    private static final int TINT_BLOCKED = 0xFF5247;
    private static final int TINT_BLOCKED_ACCENT = 0xFFAC84;

    private static LocalPlayer caster;
    private static Vec3 point;
    private static boolean reachable;
    private static List<Vec3> previewArc = List.of();
    private static Vec3 blockedAt;
    private static final float[] RING_OFFSETS = new float[SEGMENTS + 1];
    private static final BlockPos.MutableBlockPos SAMPLE_POS = new BlockPos.MutableBlockPos();
    private static boolean consumeHeldAttack;

    public static boolean active() {
        return caster != null;
    }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (cancel() || player == null || mc.screen != null || !player.isAlive() || player.isSpectator()) return;
        var data = HunterApi.get(player).orElse(null);
        if (data == null) return;
        if (data.hasHunterOath() && !data.hunterPathEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.isHunter()) return;
        if (!data.skillsEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.hasSkill(HunterSkill.SILVER_SNARE)) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_locked",
                    HunterSkill.SILVER_SNARE.requiredTier()).withStyle(ChatFormatting.RED), true);
            return;
        }
        long remaining = data.cooldownEnd(HunterSkill.SILVER_SNARE) - player.level().getGameTime();
        if (!data.isNoCooldown() && remaining > 0L) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_cooldown",
                    (int) Math.ceil(remaining / 20.0D)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        caster = player;
        update();
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.snare_aiming",
                mc.options.keyAttack.getTranslatedKeyMessage(),
                mc.options.keyUse.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA), true);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyAttack.isDown()) consumeHeldAttack = false;
        if (caster == null) return;
        if (mc.player != caster || mc.screen != null || !caster.isAlive() || caster.isSpectator()
                || !HunterApi.get(caster).map(d -> d.isHunter() && d.skillsEnabled() && d.hasSkill(HunterSkill.SILVER_SNARE)).orElse(false)) {
            cancel();
        } else {
            update();
        }
    }

    private static void update() {
        point = SnareTargeting.aim(caster);
        if (point == null) {
            reachable = false;
            previewArc = List.of();
            blockedAt = null;
            return;
        }
        SnareTargeting.Preview prev = SnareTargeting.preview(caster, point);
        reachable = prev.reachable();
        previewArc = prev.arc();
        blockedAt = prev.blockedAt();
        sampleRingHeights(caster.level(), point, currentSnareRadius());
    }

    private static float currentSnareRadius() {
        if (caster == null) return (float) SnareTargeting.SNARE_RADIUS;
        int lvl = HunterApi.get(caster).map(d -> d.getSkillLevel(HunterSkill.SILVER_SNARE)).orElse(1);
        return (float) HunterSkillRules.snare(lvl).radius();
    }

    private static void sampleRingHeights(Level level, Vec3 center, float radius) {
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = Math.TAU * i / SEGMENTS;
            double sx = center.x + Math.cos(angle) * radius;
            double sz = center.z + Math.sin(angle) * radius;
            RING_OFFSETS[i] = localGroundOffset(level, sx, center.y, sz);
        }
        RING_OFFSETS[SEGMENTS] = RING_OFFSETS[0];
    }

    private static float localGroundOffset(Level level, double x, double baseY, double z) {
        int bx = Mth.floor(x);
        int by = Mth.floor(baseY);
        int bz = Mth.floor(z);
        SAMPLE_POS.set(bx, by, bz);
        if (!level.hasChunkAt(SAMPLE_POS)) return 0.0F;
        if (!level.getBlockState(SAMPLE_POS).getCollisionShape(level, SAMPLE_POS).isEmpty()) {
            SAMPLE_POS.set(bx, by + 1, bz);
            if (level.getBlockState(SAMPLE_POS).getCollisionShape(level, SAMPLE_POS).isEmpty()) {
                return Mth.clamp((float) ((by + 1) - baseY), -1.1F, 1.15F);
            }
            return 0.15F;
        }
        for (int dy = 1; dy <= 2; dy++) {
            SAMPLE_POS.set(bx, by - dy, bz);
            if (!level.getBlockState(SAMPLE_POS).getCollisionShape(level, SAMPLE_POS).isEmpty()) {
                return Mth.clamp((float) ((by - dy + 1) - baseY), -1.15F, 1.1F);
            }
        }
        return 0.0F;
    }

    public static boolean confirm() {
        if (caster == null) return false;
        consumeHeldAttack = true;
        update();
        if (!reachable || point == null) {
            caster.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.snare_invalid")
                    .withStyle(ChatFormatting.RED), true);
            return true;
        }
        ClientPlayNetworking.send(new UseHunterSkillPacket(HunterSkill.SILVER_SNARE, point));
        cancel();
        return true;
    }

    public static boolean cancel() {
        if (caster == null) return false;
        caster = null;
        point = null;
        reachable = false;
        previewArc = List.of();
        blockedAt = null;
        return true;
    }

    public static boolean isAiming() { return caster != null; }

    public static boolean consumesAttack() { return caster != null || consumeHeldAttack; }

    public static void draw(WorldRenderContext event, float partialTick) {
        if (point == null || caster == null || event == null) return;
        PoseStack poses = event.matrixStack();
        Camera camera = event.camera();
        Vec3 camPos = camera.getPosition();
        float radius = currentSnareRadius();
        double timeSec = (caster.level().getGameTime() + partialTick) / 20.0D;
        int tint = reachable ? TINT_REACHABLE : TINT_BLOCKED;
        int accent = reachable ? TINT_REACHABLE_ACCENT : TINT_BLOCKED_ACCENT;
        float pulse = 0.5F + 0.5F * Mth.sin((float) (timeSec * 3.8D));

        // 1. In Enhanced mode, draw luminous shader trajectory stream along the parabolic arc
        boolean shaderArc = ClientEffectStyle.current().usesWorldGeometry() && SkillShaderEngine.ready();
        if (shaderArc && previewArc.size() >= 2) {
            Matrix4f viewProj = new Matrix4f(event.projectionMatrix()).mul(event.positionMatrix());
            List<Vec3> lifted = new ArrayList<>(previewArc.size());
            for (Vec3 p : previewArc) lifted.add(p.add(0.0D, 0.08D, 0.0D));
            SkillShaderEngine.drawCrossedStream(
                    viewProj, camPos, lifted, 0.085, timeSec, 0.90, 0.5,
                    SkillShaderEngine.SLASH_FLIGHT, tint, 0.0, accent, 0.0);
        }

        // 2. Terrain-hugging 4.5-block hexagonal snare landing zone + 6 vertical pillar markers (+ fallback arc)
        var buffers = ClientSkillGeometry.EFFECT_BUFFERS;
        var layer = ClientSkillGeometry.LAYER;
        VertexConsumer vertices = buffers.getBuffer(layer);

        Vec3 center = point.subtract(camPos).add(0, 0.035D, 0);
        poses.pushPose();
        poses.translate(center.x, center.y, center.z);
        drawSnareReticle(vertices, poses.last().pose(), radius, tint, accent, pulse, (float) timeSec);
        poses.popPose();

        if (previewArc.size() >= 2) {
            poses.pushPose();
            poses.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f worldMatrix = poses.last().pose();
            if (!shaderArc) {
                drawTrajectoryArc(vertices, worldMatrix, camPos, previewArc, tint, accent, pulse);
            }
            if (!reachable && blockedAt != null) {
                drawBlockedMarker(vertices, worldMatrix, blockedAt, tint, accent, pulse);
            }
            poses.popPose();
        }
        buffers.endBatch(layer);
    }

    private static void drawSnareReticle(VertexConsumer out, Matrix4f matrix, float radius,
                                         int tint, int accent, float pulse, float timeSec) {
        float wallHeight = 0.42F + 0.12F * pulse;
        int wallBottomAlpha = 118 + (int) (36 * pulse);
        int fillOuterAlpha = 48 + (int) (18 * pulse);

        for (int seg = 0; seg < SEGMENTS; seg++) {
            double from = Math.TAU * seg / SEGMENTS;
            double to = Math.TAU * (seg + 1) / SEGMENTS;
            float y0 = RING_OFFSETS[seg];
            float y1 = RING_OFFSETS[seg + 1];

            arcSloped(out, matrix, from, to, 0.0F, radius * 0.88F, 0.0F, 0.0F, y0 * 0.85F, y1 * 0.85F, tint, 12, fillOuterAlpha);
            arcSloped(out, matrix, from, to, radius * 0.93F, radius, y0 * 0.96F, y1 * 0.96F, y0, y1, tint, 220, 248);

            float x0 = (float) Math.cos(from) * radius;
            float z0 = (float) Math.sin(from) * radius;
            float x1 = (float) Math.cos(to) * radius;
            float z1 = (float) Math.sin(to) * radius;
            quad(out, matrix, x0, y0, z0, x1, y1, z1, x1, y1 + wallHeight, z1, x0, y0 + wallHeight, z0,
                    tint, wallBottomAlpha, 0);
        }

        // Rotating hexagonal silver snare rune inscribed inside the 4.5-block trap circle + 6 pillar previews
        float rot = timeSec * 0.55F;
        float hexR = radius * 0.92F;
        for (int i = 0; i < 6; i++) {
            double a0 = rot + Math.TAU * i / 6.0D;
            double a1 = rot + Math.TAU * (i + 1) / 6.0D;
            int idx0 = Math.floorMod((int) Math.round((a0 / Math.TAU) * SEGMENTS), SEGMENTS);
            int idx1 = Math.floorMod((int) Math.round((a1 / Math.TAU) * SEGMENTS), SEGMENTS);
            float y0 = RING_OFFSETS[idx0] + 0.04F;
            float y1 = RING_OFFSETS[idx1] + 0.04F;
            float x0 = (float) Math.cos(a0) * hexR;
            float z0 = (float) Math.sin(a0) * hexR;
            float x1 = (float) Math.cos(a1) * hexR;
            float z1 = (float) Math.sin(a1) * hexR;
            // Hexagonal chord strip on the ground
            float dx = x1 - x0, dz = z1 - z0;
            float len = Math.max(0.001F, Mth.sqrt(dx * dx + dz * dz));
            float nx = -dz / len * 0.055F;
            float nz = dx / len * 0.055F;
            quad(out, matrix, x0 - nx, y0, z0 - nz, x0 + nx, y0, z0 + nz,
                    x1 + nx, y1, z1 + nz, x1 - nx, y1, z1 - nz, accent, 195, 195);
            // Vertical silver-snare corner pillar preview
            float pH = 1.05F + 0.25F * pulse;
            float pW = 0.045F;
            quad(out, matrix, x0 - pW, y0, z0, x0 + pW, y0, z0, x0 + pW * 0.35F, y0 + pH, z0, x0 - pW * 0.35F, y0 + pH, z0,
                    accent, 195, 0);
            quad(out, matrix, x0, y0, z0 - pW, x0, y0, z0 + pW, x0, y0 + pH, z0 + pW * 0.35F, x0, y0 + pH, z0 - pW * 0.35F,
                    accent, 195, 0);
        }

        // Central landing beacon diamond + pin
        float pinH = 0.90F + 0.18F * pulse;
        float pinW = 0.05F;
        quad(out, matrix, -pinW, 0.02F, 0, pinW, 0.02F, 0, pinW * 0.35F, pinH, 0, -pinW * 0.35F, pinH, 0, accent, 220, 0);
        quad(out, matrix, 0, 0.02F, -pinW, 0, 0.02F, pinW, 0, pinH, pinW * 0.35F, 0, pinH, -pinW * 0.35F, accent, 220, 0);
    }

    private static void drawTrajectoryArc(VertexConsumer out, Matrix4f matrix, Vec3 camPos,
                                          List<Vec3> arc, int tint, int accent, float pulse) {
        int last = arc.size() - 1;
        for (int i = 0; i < last; i++) {
            Vec3 a = arc.get(i);
            Vec3 b = arc.get(i + 1);
            if (i == 0 && a.distanceToSqr(camPos) < 1.8D) a = a.lerp(b, 0.45D);
            Vec3 segEnd = a.lerp(b, 0.78D);
            Vec3 segDir = segEnd.subtract(a);
            if (segDir.lengthSqr() < 1.0E-5D) continue;
            Vec3 mid = a.lerp(segEnd, 0.5D);
            Vec3 side = segDir.cross(camPos.subtract(mid));
            if (side.lengthSqr() < 1.0E-6D) side = new Vec3(0, 1, 0);
            side = side.normalize().scale(0.044D);
            float t = (float) i / Math.max(1, last);
            int alpha = (int) ((135 + 65 * Mth.sin(t * Mth.PI)) * (0.85F + 0.15F * pulse));
            int color = (i & 1) == 0 ? tint : accent;
            quad(out, matrix,
                    (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z),
                    (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z),
                    (float) (segEnd.x + side.x), (float) (segEnd.y + side.y), (float) (segEnd.z + side.z),
                    (float) (segEnd.x - side.x), (float) (segEnd.y - side.y), (float) (segEnd.z - side.z),
                    color, alpha, alpha);
        }
    }

    private static void drawBlockedMarker(VertexConsumer out, Matrix4f matrix, Vec3 pos, int tint, int accent, float pulse) {
        float d = 0.24F + 0.04F * pulse;
        float t = 0.055F;
        float cx = (float) pos.x, cy = (float) pos.y + 0.45F, cz = (float) pos.z;
        quad(out, matrix, cx - d, cy - d - t, cz, cx + d, cy + d - t, cz, cx + d, cy + d + t, cz, cx - d, cy - d + t, cz, accent, 240, 240);
        quad(out, matrix, cx - d, cy + d - t, cz, cx + d, cy - d - t, cz, cx + d, cy - d + t, cz, cx - d, cy + d + t, cz, tint, 240, 240);
        quad(out, matrix, cx, cy - d - t, cz - d, cx, cy + d - t, cz + d, cx, cy + d + t, cz + d, cx, cy - d + t, cz - d, accent, 240, 240);
        quad(out, matrix, cx, cy + d - t, cz - d, cx, cy - d - t, cz + d, cx, cy - d + t, cz + d, cx, cy + d + t, cz - d, tint, 240, 240);
    }

    private static void arcSloped(VertexConsumer out, Matrix4f matrix, double from, double to,
                                  float inner, float outer, float inY0, float inY1, float outY0, float outY1,
                                  int tint, int insideAlpha, int rimAlpha) {
        float c0 = (float) Math.cos(from), s0 = (float) Math.sin(from);
        float c1 = (float) Math.cos(to), s1 = (float) Math.sin(to);
        posColor(out, matrix, c0 * inner, inY0, s0 * inner, tint, insideAlpha);
        posColor(out, matrix, c0 * outer, outY0, s0 * outer, tint, rimAlpha);
        posColor(out, matrix, c1 * outer, outY1, s1 * outer, tint, rimAlpha);
        posColor(out, matrix, c1 * inner, inY1, s1 * inner, tint, insideAlpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             int tint, int alphaA, int alphaB) {
        posColor(out, matrix, x0, y0, z0, tint, alphaA);
        posColor(out, matrix, x1, y1, z1, tint, alphaA);
        posColor(out, matrix, x2, y2, z2, tint, alphaB);
        posColor(out, matrix, x3, y3, z3, tint, alphaB);
    }

    private static void posColor(VertexConsumer out, Matrix4f matrix, float x, float y, float z, int tint, int alpha) {
        out.addVertex(matrix, x, y, z).setColor(tint >> 16 & 255, tint >> 8 & 255, tint & 255, alpha);
    }

    private ClientSnareTarget() {}
}

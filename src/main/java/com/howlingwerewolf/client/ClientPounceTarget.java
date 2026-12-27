package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.ability.PounceTargeting;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.InstinctRules;
import com.howlingwerewolf.network.PounceTargetPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.howlingwerewolf.network.ModNetwork;
import org.joml.Matrix4f;

import java.util.List;

public final class ClientPounceTarget {
    private static final int SEGMENTS = 64;
    private static final int TINT_REACHABLE = 0x5CEEFF;
    private static final int TINT_REACHABLE_ACCENT = 0xC4F9FF;
    private static final int TINT_BLOCKED = 0xFF5247;
    private static final int TINT_BLOCKED_ACCENT = 0xFFAC84;

    private static LocalPlayer caster;
    private static WerewolfForm form;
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
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (cancel() || player == null || minecraft.screen != null || !player.onGround() || PounceAbility.invalid(player)) return;
        var data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.hasAbility(WerewolfAbility.POUNCE) || !data.isTransformed()) return;
        if (InstinctRules.blocksSkills(player, data)) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.instinct.skill_locked"), true);
            return;
        }
        long remaining = data.getPounceCooldownEnd() - player.level().getGameTime();
        if (!data.isNoCooldown() && remaining > 0) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.pounce_cooldown", (remaining + 19) / 20), true);
            return;
        }
        caster = player;
        form = data.getForm();
        update();
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.pounce_aiming",
                minecraft.options.keyAttack.getTranslatedKeyMessage(),
                minecraft.options.keyUse.getTranslatedKeyMessage()), true);
    }

    static void tick() {
        var minecraft = Minecraft.getInstance();
        if (!minecraft.options.keyAttack.isDown()) consumeHeldAttack = false;
        if (caster == null) return;
        if (minecraft.player != caster || minecraft.screen != null || !caster.onGround() || PounceAbility.invalid(caster)
                || !WerewolfApi.get(caster).map(data -> data.getForm() == form && data.hasAbility(WerewolfAbility.POUNCE)
                        && !InstinctRules.blocksSkills(caster, data)).orElse(false)) {
            cancel();
        } else {
            update();
        }
    }

    private static void update() {
        point = PounceTargeting.aim(caster, form);
        if (point == null) {
            reachable = false;
            previewArc = List.of();
            blockedAt = null;
            return;
        }
        PounceTargeting.Preview preview = PounceTargeting.preview(caster, form, point);
        reachable = preview != null && preview.reachable();
        previewArc = preview != null ? preview.arc() : List.of();
        blockedAt = preview != null ? preview.blockedAt() : null;
        sampleRingHeights(caster.level(), point, (float) PounceTargeting.impactRadius(form));
    }

    private static void sampleRingHeights(Level level, Vec3 center, float radius) {
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = (2.0 * Math.PI) * i / SEGMENTS;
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
        if (!reachable) {
            caster.displayClientMessage(Component.translatable("message.howlingwerewolf.pounce_invalid"), true);
            return true;
        }
        ModNetwork.CHANNEL.sendToServer(new PounceTargetPacket(point));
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

    public static boolean consumesAttack() { return caster != null || consumeHeldAttack; }

    public static void draw(net.minecraftforge.client.event.RenderLevelStageEvent event, float partialTick) {
        if (point == null || caster == null || event == null) return;
        PoseStack poses = event.getPoseStack();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        float radius = (float) PounceTargeting.impactRadius(form);
        double timeSec = (caster.level().getGameTime() + partialTick) / 20.0;

        if (ClientEffectStyle.current().usesWorldGeometry()
                && com.howlingwerewolf.client.vfx.SkillShaderEngine.ready()) {
            Matrix4f viewProj = new Matrix4f(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
            com.howlingwerewolf.client.vfx.PounceVfx.reticle(
                    viewProj, camPos, point, radius, timeSec, reachable);
            int tint = reachable ? TINT_REACHABLE : TINT_BLOCKED;
            int accent = reachable ? TINT_REACHABLE_ACCENT : TINT_BLOCKED_ACCENT;
            if (previewArc.size() >= 2) {
                java.util.List<Vec3> lifted = new java.util.ArrayList<>(previewArc.size());
                for (Vec3 p : previewArc) lifted.add(p.add(0.0, 0.24, 0.0));
                com.howlingwerewolf.client.vfx.SkillShaderEngine.drawCrossedStream(
                        viewProj, camPos, lifted, 0.095, timeSec, 0.85, 0.5,
                        com.howlingwerewolf.client.vfx.SkillShaderEngine.SLASH_FLIGHT, tint, 0.0, accent, 0.0);
            }
            if (!reachable && blockedAt != null) {
                var buffers = ClientSkillGeometry.EFFECT_BUFFERS;
                var layer = ClientSkillGeometry.LAYER;
                VertexConsumer vertices = buffers.getBuffer(layer);
                poses.pushPose();
                poses.translate(-camPos.x, -camPos.y, -camPos.z);
                float pulse = 0.5F + 0.5F * Mth.sin((float) (timeSec * 3.0));
                drawBlockedMarker(vertices, poses.last().pose(), blockedAt, tint, accent, pulse);
                poses.popPose();
                buffers.endBatch(layer);
            }
            return;
        }
        draw(poses, camera);
    }

    public static void draw(PoseStack poses, Camera camera) {
        if (point == null || caster == null || poses == null) return;
        Vec3 camPos = camera.getPosition();
        float radius = (float) PounceTargeting.impactRadius(form);
        int tint = reachable ? TINT_REACHABLE : TINT_BLOCKED;
        int accent = reachable ? TINT_REACHABLE_ACCENT : TINT_BLOCKED_ACCENT;
        float time = (caster.level().getGameTime() % 24000L) * 0.14F;
        float pulse = 0.5F + 0.5F * Mth.sin(time);

        var buffers = ClientSkillGeometry.EFFECT_BUFFERS;
        var layer = ClientSkillGeometry.LAYER;
        VertexConsumer vertices = buffers.getBuffer(layer);

        // 1. Terrain-hugging landing reticle + translucent rising halo wall + central pulsing beacon pin
        Vec3 center = point.subtract(camPos).add(0, 0.032, 0);
        poses.pushPose();
        poses.translate(center.x, center.y, center.z);
        Matrix4f ringMatrix = poses.last().pose();
        drawReticle(vertices, ringMatrix, radius, tint, accent, pulse);
        poses.popPose();

        // 2. Smooth 3D trajectory ribbon arc from caster toward landing point (or obstacle block)
        if (previewArc.size() >= 2) {
            poses.pushPose();
            poses.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f worldMatrix = poses.last().pose();
            drawTrajectoryArc(vertices, worldMatrix, camPos, previewArc, tint, accent, pulse);
            if (!reachable && blockedAt != null) {
                drawBlockedMarker(vertices, worldMatrix, blockedAt, tint, accent, pulse);
            }
            poses.popPose();
        }

        buffers.endBatch(layer);
    }

    private static void drawReticle(VertexConsumer out, Matrix4f matrix, float radius, int tint, int accent, float pulse) {
        float wallHeight = 0.46F + 0.10F * pulse;
        int wallBottomAlpha = 128 + (int) (36 * pulse);
        int innerFillOuterAlpha = 58 + (int) (18 * pulse);

        for (int segment = 0; segment < SEGMENTS; segment++) {
            double from = (2.0 * Math.PI) * segment / SEGMENTS;
            double to = (2.0 * Math.PI) * (segment + 1) / SEGMENTS;
            float y0 = RING_OFFSETS[segment];
            float y1 = RING_OFFSETS[segment + 1];
            float midY0 = y0 * 0.85F;
            float midY1 = y1 * 0.85F;

            // Luminous translucent ground disc
            arcSloped(out, matrix, from, to, 0.0F, radius * 0.86F, 0.0F, 0.0F, midY0, midY1, tint, 16, innerFillOuterAlpha);
            // Crisp inner structural ring
            arcSloped(out, matrix, from, to, radius * 0.86F, radius * 0.90F, midY0, midY1, y0 * 0.92F, y1 * 0.92F, accent, 175, 195);
            // Bold outer landing rim
            arcSloped(out, matrix, from, to, radius * 0.93F, radius, y0 * 0.95F, y1 * 0.95F, y0, y1, tint, 232, 250);

            // Translucent rising cylindrical aura wall along outer edge (keeps reticle readable over grass and slopes)
            float x0 = (float) Math.cos(from) * radius;
            float z0 = (float) Math.sin(from) * radius;
            float x1 = (float) Math.cos(to) * radius;
            float z1 = (float) Math.sin(to) * radius;
            quad(out, matrix, x0, y0, z0, x1, y1, z1, x1, y1 + wallHeight, z1, x0, y0 + wallHeight, z0,
                    tint, wallBottomAlpha, 0);

            // Eight crisp compass ticks pointing inward
            if (segment % 8 == 0) {
                double tickFrom = from - 0.032;
                double tickTo = from + 0.032;
                arcSloped(out, matrix, tickFrom, tickTo, radius * 0.72F, radius * 0.93F,
                        y0 * 0.72F, y0 * 0.72F, y0 * 0.95F, y0 * 0.95F, accent, 185, 245);
            }
        }

        // Center pulsing double-diamond target
        float outerDiamond = 0.24F + 0.04F * pulse;
        float innerDiamond = 0.12F + 0.02F * pulse;
        for (int side = 0; side < 4; side++) {
            double from = (2.0 * Math.PI) * side / 4;
            double to = from + (2.0 * Math.PI) / 4;
            arcSloped(out, matrix, from, to, innerDiamond, outerDiamond, 0.02F, 0.02F, 0.02F, 0.02F, accent, 210, 250);
            arcSloped(out, matrix, from, to, 0.0F, innerDiamond, 0.02F, 0.02F, 0.02F, 0.02F, tint, 155, 200);
        }

        // Vertical lunar beacon pin at exact touchdown point
        float pinHeight = 0.82F + 0.16F * pulse;
        float pinHalf = 0.045F;
        quad(out, matrix, -pinHalf, 0.02F, 0, pinHalf, 0.02F, 0, pinHalf * 0.35F, pinHeight, 0, -pinHalf * 0.35F, pinHeight, 0,
                accent, 215, 0);
        quad(out, matrix, 0, 0.02F, -pinHalf, 0, 0.02F, pinHalf, 0, pinHeight, pinHalf * 0.35F, 0, pinHeight, -pinHalf * 0.35F,
                accent, 215, 0);
    }

    private static void drawTrajectoryArc(VertexConsumer out, Matrix4f matrix, Vec3 camPos,
                                          List<Vec3> arc, int tint, int accent, float pulse) {
        int last = arc.size() - 1;
        for (int i = 0; i < last; i++) {
            Vec3 a = arc.get(i).add(0, 0.22, 0);
            Vec3 b = arc.get(i + 1).add(0, 0.22, 0);
            // Skip tiny slice right under the player's own eyes so first-person view stays clean
            if (i == 0 && a.distanceToSqr(camPos) < 2.2) {
                a = a.lerp(b, 0.45);
            }
            // Subtle dashed cadence: draw 72% of each segment for sleek moving-air feel
            Vec3 segEnd = a.lerp(b, 0.78);
            Vec3 segDir = segEnd.subtract(a);
            if (segDir.lengthSqr() < 1.0E-5) continue;
            Vec3 mid = a.lerp(segEnd, 0.5);
            Vec3 toCam = camPos.subtract(mid);
            Vec3 side = segDir.cross(toCam);
            if (side.lengthSqr() < 1.0E-6) side = new Vec3(0, 1, 0);
            side = side.normalize().scale(0.048);

            float t = (float) i / Math.max(1, last);
            int alpha = (int) ((130 + 65 * Mth.sin(t * Mth.PI)) * (0.85F + 0.15F * pulse));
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
        float cx = (float) pos.x;
        float cy = (float) pos.y + 0.55F;
        float cz = (float) pos.z;
        // Crisp 3D crossed X where the jump path collides with an obstacle
        quad(out, matrix, cx - d, cy - d - t, cz, cx + d, cy + d - t, cz, cx + d, cy + d + t, cz, cx - d, cy - d + t, cz, accent, 240, 240);
        quad(out, matrix, cx - d, cy + d - t, cz, cx + d, cy - d - t, cz, cx + d, cy - d + t, cz, cx - d, cy + d + t, cz, tint, 240, 240);
        quad(out, matrix, cx, cy - d - t, cz - d, cx, cy + d - t, cz + d, cx, cy + d + t, cz + d, cx, cy - d + t, cz - d, accent, 240, 240);
        quad(out, matrix, cx, cy + d - t, cz - d, cx, cy - d - t, cz + d, cx, cy - d + t, cz + d, cx, cy + d + t, cz - d, tint, 240, 240);
    }

    private static void arcSloped(VertexConsumer out, Matrix4f matrix, double from, double to,
                                  float inner, float outer, float inY0, float inY1, float outY0, float outY1,
                                  int tint, int insideAlpha, int rimAlpha) {
        float c0 = (float) Math.cos(from);
        float s0 = (float) Math.sin(from);
        float c1 = (float) Math.cos(to);
        float s1 = (float) Math.sin(to);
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
        out.vertex(matrix, x, y, z)
                .color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, alpha).endVertex();
    }

    private ClientPounceTarget() {}
}

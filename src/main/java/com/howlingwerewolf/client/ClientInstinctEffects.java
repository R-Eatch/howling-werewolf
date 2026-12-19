/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Locale;

final class ClientInstinctEffects {
    private static final ResourceLocation INSTINCT_ICON =
            new ResourceLocation(HowlingWerewolf.MOD_ID, "textures/gui/moon/instinct.png");
    private static final RenderType GAUGE_LAYER = RenderType.create("howlingwerewolf_instinct_gauge",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 2048, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderType.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderType.NO_CULL)
                    .setDepthTestState(RenderType.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderType.COLOR_WRITE)
                    .createCompositeState(false));

    private static Stage previous = Stage.COMPOSED;
    private static int elapsed;
    private static int growlAt;

    static void tick(Minecraft mc, Stage stage) {
        if (stage != previous) {
            boolean rising = stage.ordinal() > previous.ordinal();
            previous = stage;
            elapsed = 0;
            growlAt = 10;
            if (rising && HWClientConfig.instinctVisuals()) {
                mc.player.displayClientMessage(Component.translatable("message.howlingwerewolf.instinct."
                        + stage.name().toLowerCase(Locale.ROOT)), true);
            }
        }
        if (stage == Stage.COMPOSED) return;
        elapsed++;
        if (!HWClientConfig.instinctAudio()) return;
        if (stage == Stage.RESTLESS) {
            if (elapsed >= growlAt) {
                play(mc, SoundEvents.WOLF_GROWL, 0.36F, 0.68F);
                growlAt = elapsed + 120 + mc.player.getRandom().nextInt(100);
            } else if (elapsed % 56 == 28) {
                play(mc, SoundEvents.WOLF_PANT, 0.26F, 0.65F);
            }
        } else if (stage == Stage.BLOODLUST && elapsed % 22 == 1) {
            play(mc, SoundEvents.WARDEN_HEARTBEAT, 0.32F, 0.84F);
        }
    }

    private static void play(Minecraft mc, SoundEvent sound, float volume, float pitch) {
        mc.level.playLocalSound(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    static void feedPost(Minecraft mc, WerewolfData data, Stage stage, float partialTick) {
        if (stage == Stage.COMPOSED || !HWClientConfig.instinctVisuals()) return;
        if (data.isTransformed() && (stage == Stage.BLOODLUST || stage == Stage.FERAL)) {
            double pulse = Math.exp(-Math.pow(((elapsed + partialTick) % 22 - 4) / 3, 2));
            boolean feral = stage == Stage.FERAL;
            com.howlingwerewolf.client.vfx.SkillPostFrame.setScreenInstinct(feral ? 1.0 : 0.65, feral, pulse);
        }
    }

    static void draw(GuiGraphics gui, Minecraft mc, WerewolfData data, Stage stage, float partialTick) {
        if (stage == Stage.COMPOSED || !HWClientConfig.instinctVisuals()) return;
        double clock = elapsed + partialTick;
        double pulse = Math.exp(-Math.pow((clock % 22.0 - 4.0) / 3.0, 2.0));
        if (data.isTransformed() && (stage == Stage.BLOODLUST || stage == Stage.FERAL)
                && !com.howlingwerewolf.client.vfx.SkillPostFrame.renderedPostThisFrame()) {
            ClientSkillScreenEffects.instinct(gui, pulse, stage == Stage.FERAL);
        }

        int accent = switch (stage) {
            case RESTLESS -> 0xFFFFC65C;
            case BLOODLUST -> 0xFFFF4B42;
            case FERAL -> 0xFFFF3D52;
            case PRIMAL_FURY -> 0xFF66EAFF;
            default -> 0xFFFFFFFF;
        };
        int highlight = switch (stage) {
            case RESTLESS -> 0xFFFFF0C4;
            case BLOODLUST -> 0xFFFFCFC8;
            case FERAL -> 0xFFFFE6E0;
            case PRIMAL_FURY -> 0xFFE8FDFF;
            default -> 0xFFFFFFFF;
        };

        long now = mc.level.getGameTime();
        float fraction;
        int secondsLeft = 0;
        if (stage.timed()) {
            double remainingTicks = Math.max(0.0, (data.instinct().end() - now) - partialTick);
            fraction = Mth.clamp((float) (remainingTicks / InstinctState.DURATION_TICKS), 0.0F, 1.0F);
            secondsLeft = (int) Math.max(0, (data.instinct().end() - now + 19) / 20);
        } else {
            fraction = Mth.clamp((float) (data.instinct().valueAt(now) / 100.0), 0.0F, 1.0F);
        }

        // Leave space for an offhand item and the attack indicator on either side of the hotbar.
        float jitterX = stage == Stage.FERAL ? Mth.sin((float) (clock * 1.9)) * 0.45F * (float) pulse : 0.0F;
        float jitterY = stage == Stage.FERAL ? Mth.cos((float) (clock * 2.3)) * 0.35F * (float) pulse : 0.0F;
        float radius = 10.6F;
        String text = secondsLeft + "s";
        int textW = mc.font.width(text);
        int pillW = Math.max(20, textW + 8);
        float rightMargin = radius + (stage.timed() ? 3.5F + pillW : 0) + 3;
        float cx = Math.min(gui.guiWidth() / 2.0F + 126.0F + jitterX, gui.guiWidth() - rightMargin);
        float cy = gui.guiHeight() - 12.0F + jitterY;

        var graphics = new MoonGraphics(gui);
        float breath = stage == Stage.RESTLESS
                ? 0.25F + 0.12F * Mth.sin((float) (clock * 0.14))
                : 0.34F + 0.34F * (float) pulse;

        // 1. Subtle ambient stage halo behind frosted dial
        MoonUi.glow(graphics, cx, cy, radius * (1.72F + 0.16F * breath), MoonUi.alpha(accent, 0.26F + 0.16F * breath));

        // 2. Frosted dark obsidian dial with subtle metallic hairline rim & recessed inner core
        MoonUi.disc(graphics, cx, cy, radius + 0.65F, 0x7A48445C);
        MoonUi.disc(graphics, cx, cy, radius, 0xDC111019);
        MoonUi.disc(graphics, cx, cy, radius - 2.15F, 0xEA0B0A12);

        // 3. Smooth anti-aliased radial track & live progress/countdown arc (single draw call)
        gui.flush();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer arcOut = buffers.getBuffer(GAUGE_LAYER);
        Matrix4f pose = gui.pose().last().pose();
        float trackR = radius - 1.05F;
        drawRadialArc(arcOut, pose, cx, cy, trackR, 1.15F, 0.0F, 1.0F, 0x523E3B50, 0x523E3B50);
        if (fraction > 0.005F) {
            int arcStart = MoonUi.mix(accent, highlight, 0.12F);
            int arcEnd = MoonUi.mix(accent, highlight, stage == Stage.FERAL ? 0.55F : 0.36F);
            drawRadialArc(arcOut, pose, cx, cy, trackR, 1.40F, 0.0F, fraction, arcStart, arcEnd);
        }
        // GuiGraphics.flush enables depth testing. The 1.20.1 NO_DEPTH_TEST shard leaves it unchanged.
        RenderSystem.disableDepthTest();
        try {
            buffers.endBatch(GAUGE_LAYER);
        } finally {
            RenderSystem.enableDepthTest();
        }

        // Crisp glowing leading dot at the progress arc head
        if (fraction > 0.015F) {
            float headAngle = -Mth.HALF_PI + fraction * Mth.TWO_PI;
            float hx = cx + Mth.cos(headAngle) * trackR;
            float hy = cy + Mth.sin(headAngle) * trackR;
            MoonUi.glow(graphics, hx, hy, 2.7F, MoonUi.alpha(accent, 0.55F));
            MoonUi.disc(graphics, hx, hy, 1.15F, highlight);
        }

        // 4. Crisp 4x-supersampled modern claw-crescent emblem (gentle heartbeat scale on active stages)
        float iconScale = 1.0F + (stage == Stage.RESTLESS ? 0.0F : 0.065F * (float) pulse);
        float iconSize = 14.2F * iconScale;
        int iconTint = MoonUi.mix(accent, highlight, stage == Stage.FERAL ? 0.38F + 0.25F * (float) pulse : 0.24F);
        drawIcon(graphics, cx + 0.45F, cy + 0.70F, iconSize, 0x8A05040A);
        drawIcon(graphics, cx, cy, iconSize, iconTint);

        // 5. Sleek frosted countdown pill beside the gauge during Feral / Primal Fury
        if (stage.timed()) {
            int pillH = 13;
            int px = Math.round(cx + radius + 3.5F);
            int py = Math.round(cy - pillH * 0.5F);
            int borderCol = MoonUi.alpha(accent, 0.58F + 0.26F * (float) pulse);
            MoonUi.round(graphics, px - 1, py - 1, pillW + 2, pillH + 2, 5, borderCol);
            MoonUi.round(graphics, px, py, pillW, pillH, 4, 0xDC111019);
            graphics.text(mc.font, text, px + (pillW - textW) / 2, py + 3, highlight, false);
        }
    }

    private static void drawIcon(MoonGraphics graphics, float cx, float cy, float size, int color) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(cx - size * 0.5F, cy - size * 0.5F);
        pose.scale(size / 128.0F, size / 128.0F);
        graphics.blit(INSTINCT_ICON, 0, 0, 0, 0, 128, 128, 128, 128, 128, 128, color);
        pose.popMatrix();
    }

    /** Anti-aliased clockwise radial arc starting at 12 o'clock (-PI/2), with soft feathered edges. */
    private static void drawRadialArc(VertexConsumer out, Matrix4f pose, float cx, float cy, float radius,
                                      float thickness, float startFrac, float endFrac, int startCol, int endCol) {
        float span = Mth.clamp(endFrac - startFrac, 0.0F, 1.0F);
        if (span <= 0.001F) return;
        int steps = Math.max(8, Math.round(48 * span));
        float half = thickness * 0.5F;
        float feather = 0.55F;
        float rOut = radius + half + feather;
        float rHi = radius + half;
        float rLo = radius - half;
        float rIn = Math.max(0.5F, radius - half - feather);

        float prevA = -Mth.HALF_PI + startFrac * Mth.TWO_PI;
        float prevCos = Mth.cos(prevA), prevSin = Mth.sin(prevA);
        int prevCol = startCol;
        int prevClear = prevCol & 0x00FFFFFF;

        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            float a = -Mth.HALF_PI + (startFrac + span * t) * Mth.TWO_PI;
            float c = Mth.cos(a), s = Mth.sin(a);
            int col = MoonUi.mix(startCol, endCol, t);
            int clear = col & 0x00FFFFFF;

            // Core solid band
            arcQuad(out, pose, cx, cy, prevCos, prevSin, c, s, rLo, rHi, prevCol, col, prevCol, col);
            // Soft outer AA feather
            arcQuad(out, pose, cx, cy, prevCos, prevSin, c, s, rHi, rOut, prevCol, col, prevClear, clear);
            // Soft inner AA feather
            arcQuad(out, pose, cx, cy, prevCos, prevSin, c, s, rIn, rLo, prevClear, clear, prevCol, col);

            prevCos = c;
            prevSin = s;
            prevCol = col;
            prevClear = clear;
        }
    }

    private static void arcQuad(VertexConsumer out, Matrix4f pose, float cx, float cy,
                                float c0, float s0, float c1, float s1, float r0, float r1,
                                int innerA, int innerB, int outerA, int outerB) {
        emit(out, pose, cx + c0 * r0, cy + s0 * r0, innerA);
        emit(out, pose, cx + c1 * r0, cy + s1 * r0, innerB);
        emit(out, pose, cx + c1 * r1, cy + s1 * r1, outerB);
        emit(out, pose, cx + c0 * r1, cy + s0 * r1, outerA);
    }

    private static void emit(VertexConsumer out, Matrix4f pose, float x, float y, int argb) {
        out.vertex(pose, x, y, 0.0F)
                .color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).endVertex();
    }

    private ClientInstinctEffects() {}
}

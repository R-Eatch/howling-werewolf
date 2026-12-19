/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.util.Mth;
import com.howlingwerewolf.capability.InstinctState;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Locale;

final class ClientInstinctEffects {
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
                mc.gui.hud.setOverlayMessage(Component.translatable("message.howlingwerewolf.instinct."
                        + stage.name().toLowerCase(Locale.ROOT)), false);
            }
        }
        if (stage == Stage.COMPOSED) return;
        elapsed++;
        if (!HWClientConfig.instinctAudio()) return;
        if (stage == Stage.RESTLESS) {
            if (elapsed >= growlAt) {
                play(mc, com.howlingwerewolf.content.ModSounds.classicWolfSounds().growlSound().value(), 0.36F, 0.68F);
                growlAt = elapsed + 120 + mc.player.getRandom().nextInt(100);
            } else if (elapsed % 56 == 28) {
                play(mc, com.howlingwerewolf.content.ModSounds.classicWolfSounds().pantSound().value(), 0.26F, 0.65F);
            }
        } else if (stage == Stage.BLOODLUST && elapsed % 22 == 1) {
            play(mc, SoundEvents.WARDEN_HEARTBEAT, 0.32F, 0.84F);
        }
    }

    private static void play(Minecraft mc, SoundEvent sound, float volume, float pitch) {
        mc.level.playLocalSound(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    static void draw(GuiGraphicsExtractor gui, Minecraft mc, WerewolfData data, Stage stage, float partialTick) {
        if (stage == Stage.COMPOSED || !HWClientConfig.instinctVisuals()) return;
        double clock = elapsed + partialTick;
        double pulse = Math.exp(-Math.pow((clock % 22.0 - 4.0) / 3.0, 2.0));
        if (data.isTransformed() && (stage == Stage.BLOODLUST || stage == Stage.FERAL)) {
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

        var graphics = gui;
        float breath = stage == Stage.RESTLESS
                ? 0.25F + 0.12F * Mth.sin((float) (clock * 0.14))
                : 0.34F + 0.34F * (float) pulse;

        // 1. Subtle ambient stage halo behind frosted dial
        MoonUi.glow(graphics, cx, cy, radius * (1.72F + 0.16F * breath), MoonUi.alpha(accent, 0.26F + 0.16F * breath));

        // 2. Frosted dark obsidian dial with subtle metallic hairline rim & recessed inner core
        MoonUi.disc(graphics, cx, cy, radius + 0.65F, 0x7A48445C);
        MoonUi.disc(graphics, cx, cy, radius, 0xDC111019);
        MoonUi.disc(graphics, cx, cy, radius - 2.15F, 0xEA0B0A12);

        float track = radius - 1.05F;
        MoonUi.circle(gui, cx, cy, track, 1.15F, 0x523E3B50);
        for (int i = 0; i < fraction * 48; i++) {
            float a = (i / 48F - .25F) * Mth.TWO_PI;
            float b = (Math.min(fraction, (i + 1) / 48F) - .25F) * Mth.TWO_PI;
            MoonUi.line(gui, cx + track * Mth.cos(a), cy + track * Mth.sin(a),
                    cx + track * Mth.cos(b), cy + track * Mth.sin(b), 1.5F, MoonUi.mix(accent, highlight, i / 64F));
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

    private static void drawIcon(GuiGraphicsExtractor gui, float x, float y, float size, int color) {
        MoonUi.textured(gui, net.minecraft.resources.Identifier.fromNamespaceAndPath("howlingwerewolf", "textures/gui/moon/instinct.png"),
                x - size / 2, y - size / 2, size, size, 0, 0, 128, 128, 128, color);
    }

    private ClientInstinctEffects() {}
}

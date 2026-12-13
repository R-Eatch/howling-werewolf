/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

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
        if (data.isTransformed() && (stage == Stage.BLOODLUST || stage == Stage.FERAL)) {
            double pulse = Math.exp(-Math.pow(((elapsed + partialTick) % 22 - 4) / 3, 2));
            ClientSkillScreenEffects.instinct(gui, pulse, stage == Stage.FERAL);
        }
        int color = switch (stage) {
            case RESTLESS -> 0xFFFFC65C;
            case BLOODLUST -> 0xFFFF5347;
            case FERAL -> 0xFFFFB3A7;
            case PRIMAL_FURY -> 0xFF8BEBFF;
            default -> 0xFFFFFFFF;
        };
        // Leave space for an offhand item and the attack indicator on either side of the hotbar.
        int x = gui.guiWidth() / 2 + 125, y = gui.guiHeight() - 12;
        var graphics = gui;
        MoonUi.disc(graphics, x, y, 10, 0xB019151E);
        for (int i = -1; i <= 1; i++) {
            float base = x + 4 * i;
            int tip = y - (i == 0 ? 7 : 5);
            MoonUi.line(graphics, base - 2, y + 5, base + 1, y - 2, 2.2F, color);
            MoonUi.line(graphics, base + 1, y - 2, base + 1.5F, tip, 1.1F, color);
        }
        if (stage.timed()) {
            long remaining = data.instinct().end() - mc.level.getGameTime();
            gui.text(mc.font, Long.toString(Math.max(0, (remaining + 19) / 20)), x + 12, y - 4, color);
        }
    }

    private ClientInstinctEffects() {}
}

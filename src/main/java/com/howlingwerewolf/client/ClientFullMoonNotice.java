/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ClientFullMoonNotice {
    private static final int DURATION = 60;
    private static int moonTicks;

    static void tick(boolean blessed) {
        moonTicks = blessed ? Math.min(DURATION, moonTicks + 1) : 0;
    }

    static void draw(GuiGraphics gui, Minecraft mc, float partialTick) {
        if (moonTicks == 0 || moonTicks >= DURATION) return;
        var g = new MoonGraphics(gui);
        // Use a separate line so a simultaneous stage warning cannot replace the moon cue.
        float alpha = Math.min(1, (DURATION - moonTicks - partialTick) / 12);
        if (alpha < 0.02F) return;
        var text = Component.translatable("message.howlingwerewolf.full_moon_buff");
        int width = mc.font.width(text), center = gui.guiWidth() / 2, top = gui.guiHeight() - 89;
        MoonUi.round(g, center - width / 2 - 7, top, width + 14, 17, 6, MoonUi.alpha(0xD3152239, alpha));
        MoonUi.centered(g, mc.font, text, center, top + 4, MoonUi.alpha(0xFFD6ECFF, alpha));
    }

    private ClientFullMoonNotice() {}
}

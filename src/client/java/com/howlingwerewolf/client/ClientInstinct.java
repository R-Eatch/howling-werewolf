/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.form.InstinctRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Resolve the local player once per event. Movement and visual preferences are independent. */
final class ClientInstinct {
    private static WerewolfData current(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) return null;
        return WerewolfApi.get(mc.player).filter(WerewolfData::isWerewolf).orElse(null);
    }

    static void tick(Minecraft mc) {
        if (mc.isPaused()) return;
        var data = current(mc);
        Stage stage = data != null && data.isTransformed() ? InstinctRules.stage(mc.player, data) : Stage.COMPOSED;
        ClientFeralMovement.tick(stage == Stage.FERAL);
        ClientInstinctEffects.tick(mc, stage);
        ClientFullMoonNotice.tick(data != null && FullMoonService.hasBlessing(mc.player, data));
    }

    static void feedPost(Minecraft mc, float partialTick) {
        if (mc.options.hideGui) return;
        var data = current(mc);
        if (data == null) return;
        ClientInstinctEffects.feedPost(mc, data, InstinctRules.stage(mc.player, data), partialTick);
    }

    static void draw(GuiGraphics gui, float partialTick) {
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        var data = current(mc);
        if (data == null) return;
        ClientInstinctEffects.draw(gui, mc, data, InstinctRules.stage(mc.player, data), partialTick);
        ClientFullMoonNotice.draw(gui, mc, partialTick);
    }

    private ClientInstinct() {}
}

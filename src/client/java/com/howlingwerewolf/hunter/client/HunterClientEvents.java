/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.client.animation.HunterClientAnimator;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.lwjgl.glfw.GLFW;

/**
 * Decoupled client input, animation ticker, first-person pose hook, and sleek active-skill HUD
 * for the Silver-Oath Hunter path. Default handbook key is Y as requested.
 */
public final class HunterClientEvents {
    private static final String CATEGORY = "key.categories.howlingwerewolf.hunter";

    public static final KeyMapping OPEN_HANDBOOK = new KeyMapping(
            "key.howlingwerewolf.hunter.handbook", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    public static final KeyMapping SKILL_HAWKEYE = new KeyMapping(
            "key.howlingwerewolf.hunter.hawkeye", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY);
    public static final KeyMapping SKILL_SILVER_SNARE = new KeyMapping(
            "key.howlingwerewolf.hunter.silver_snare", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);
    public static final KeyMapping SKILL_MOON_JUDGMENT = new KeyMapping(
            "key.howlingwerewolf.hunter.moon_judgment", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);

    public static void register() {
        KeyBindingHelper.registerKeyBinding(OPEN_HANDBOOK);
        KeyBindingHelper.registerKeyBinding(SKILL_HAWKEYE);
        KeyBindingHelper.registerKeyBinding(SKILL_SILVER_SNARE);
        KeyBindingHelper.registerKeyBinding(SKILL_MOON_JUDGMENT);
        ClientTickEvents.END_CLIENT_TICK.register(HunterClientEvents::onClientTick);
        HudRenderCallback.EVENT.register((graphics, time) -> onRenderHud(graphics, time.getGameTimeDeltaPartialTick(false)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(HunterClientPacketHandlers::onLogout));
    }

    public static void onClientTick(Minecraft mc) {
        HunterClientPacketHandlers.applyPendingSyncs();
        HunterSkillVisuals.tick();
        ClientHunterAlphaVisuals.tick();
        ClientSnareTarget.tick();
        if (mc.player == null || mc.level == null) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            HunterClientAnimator.tick(p);
        }
        while (OPEN_HANDBOOK.consumeClick()) {
            mc.setScreen(new HunterHandbookScreen());
        }
        while (SKILL_HAWKEYE.consumeClick()) {
            HunterData data = HunterApi.get(mc.player).orElse(null);
            if (data != null && data.hasHunterOath() && !data.hunterPathEnabled()) {
                mc.player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
            } else if (data != null && data.isHunter() && !data.skillsEnabled()) {
                mc.player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
            } else if (data != null && data.isHunter()) {
                ClientPlayNetworking.send(new UseHunterSkillPacket(HunterSkill.HAWKEYE));
            }
        }
        while (SKILL_SILVER_SNARE.consumeClick()) {
            ClientSnareTarget.toggle();
        }
        while (SKILL_MOON_JUDGMENT.consumeClick()) {
            HunterData data = HunterApi.get(mc.player).orElse(null);
            if (data != null && data.hasHunterOath() && !data.hunterPathEnabled()) {
                mc.player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
            } else if (data != null && data.isHunter() && !data.skillsEnabled()) {
                mc.player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
            } else if (data != null && data.isHunter()) {
                ClientPlayNetworking.send(new UseHunterSkillPacket(HunterSkill.MOON_JUDGMENT));
            }
        }
    }

    public static void drawWorld(WorldRenderContext context, float partial) {
        ClientSnareTarget.draw(context, partial);
        HunterSkillVisuals.renderWorld(context, partial);
        ClientHunterAlphaVisuals.renderWorld(context, partial);
    }

    private static void onRenderHud(GuiGraphics graphics, float partial) {
        HunterSkillVisuals.drawScreenEdge(graphics, partial);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || !com.howlingwerewolf.HWClientConfig.hunterHudOverlay()) return;
        HunterData data = HunterApi.get(mc.player).orElse(null);
        if (data == null || !data.isHunter() || !data.skillsEnabled() || data.getTierLevel() <= 0) return;

        long now = mc.level.getGameTime();
        boolean hawk = data.isHawkeyeActive(now);
        boolean judge = data.isJudgmentActive(now);
        if (!hawk && !judge) return;

        int x = 12;
        int y = mc.getWindow().getGuiScaledHeight() - 44;
        if (judge) {
            int secs = Math.max(1, (int) Math.ceil((data.getJudgmentExpireTime() - now) / 20.0D));
            Component label = Component.translatable("hud.howlingwerewolf.hunter.judgment", secs);
            int w = mc.font.width(label) + 18;
            SilverUi.round(graphics, x, y, w, 16, 8, 0xD8151A26);
            SilverUi.disc(graphics, x + 8, y + 8, 3.2F, SilverUi.GOLD_BRIGHT);
            graphics.drawString(mc.font, label, x + 14, y + 4, SilverUi.GOLD_BRIGHT, false);
            y -= 20;
        }
        if (hawk) {
            int secs = Math.max(1, (int) Math.ceil((data.getHawkeyeExpireTime() - now) / 20.0D));
            Component label = Component.translatable("hud.howlingwerewolf.hunter.hawkeye",
                    data.getHawkeyeCharges(), secs);
            int w = mc.font.width(label) + 18;
            SilverUi.round(graphics, x, y, w, 16, 8, 0xD8151A26);
            SilverUi.disc(graphics, x + 8, y + 8, 3.2F, SilverUi.SILVER_BRIGHT);
            graphics.drawString(mc.font, label, x + 14, y + 4, SilverUi.SILVER_BRIGHT, false);
        }
    }

    private HunterClientEvents() {}
}

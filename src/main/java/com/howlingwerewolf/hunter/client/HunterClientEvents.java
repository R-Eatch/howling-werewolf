/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.client.animation.HunterClientAnimator;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import com.howlingwerewolf.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Decoupled client input, animation ticker, first-person pose hook, and sleek active-skill HUD
 * for the Silver-Oath Hunter path. Default handbook key is Y as requested.
 * KeyMappings are registered on the MOD bus from ClientModEvents.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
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

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        HunterClientPacketHandlers.onLogout();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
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
                ModNetwork.CHANNEL.sendToServer(new UseHunterSkillPacket(HunterSkill.HAWKEYE));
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
                ModNetwork.CHANNEL.sendToServer(new UseHunterSkillPacket(HunterSkill.MOON_JUDGMENT));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderHand(RenderHandEvent event) {
        if (event.isCanceled()) return;
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        HunterClientAnimator.applyFirstPersonPose(player, event.getHand(),
                event.getItemStack(), event.getPoseStack(), event.getPartialTick());
    }

    /**
     * On Forge 1.20.1, world geometry renders in AFTER_PARTICLES right after ClientForgeEvents initializes
     * SkillPostFrame.beginWorldFrame so view-projection matrices avoid V^2 double-rotation and Hunter
     * Alpha Trial lights/god-rays/shockwaves are included in AFTER_LEVEL post-processing.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            float partial = event.getPartialTick();
            ClientSnareTarget.draw(event, partial);
            HunterSkillVisuals.renderWorld(event, partial);
            ClientHunterAlphaVisuals.renderWorld(event, partial);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        HunterSkillVisuals.applyFov(event);
    }

    @SubscribeEvent
    public static void onComputeCamera(ViewportEvent.ComputeCameraAngles event) {
        HunterSkillVisuals.applyCamera(event);
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        float partial = event.getPartialTick();
        HunterSkillVisuals.drawScreenEdge(event.getGuiGraphics(), partial);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || !com.howlingwerewolf.HWClientConfig.hunterHudOverlay()) return;
        HunterData data = HunterApi.get(mc.player).orElse(null);
        if (data == null || !data.isHunter() || !data.skillsEnabled() || data.getTierLevel() <= 0) return;

        long now = mc.level.getGameTime();
        boolean hawk = data.isHawkeyeActive(now);
        boolean judge = data.isJudgmentActive(now);
        if (!hawk && !judge) return;

        GuiGraphics graphics = event.getGuiGraphics();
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

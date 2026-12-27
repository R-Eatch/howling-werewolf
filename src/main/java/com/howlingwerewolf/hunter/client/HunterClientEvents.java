/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.client.animation.HunterClientAnimator;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import com.howlingwerewolf.client.ClientSkillGeometry;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Decoupled client input, animation ticker, first-person pose hook, and sleek active-skill HUD
 * for the Silver-Oath Hunter path. Default handbook key is Y as requested.
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class HunterClientEvents {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter"));

    public static final KeyMapping OPEN_HANDBOOK = new KeyMapping(
            "key.howlingwerewolf.hunter.handbook", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    public static final KeyMapping SKILL_HAWKEYE = new KeyMapping(
            "key.howlingwerewolf.hunter.hawkeye", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY);
    public static final KeyMapping SKILL_SILVER_SNARE = new KeyMapping(
            "key.howlingwerewolf.hunter.silver_snare", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);
    public static final KeyMapping SKILL_MOON_JUDGMENT = new KeyMapping(
            "key.howlingwerewolf.hunter.moon_judgment", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_HANDBOOK);
        event.register(SKILL_HAWKEYE);
        event.register(SKILL_SILVER_SNARE);
        event.register(SKILL_MOON_JUDGMENT);
    }

    @SubscribeEvent
    public static void onClientLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        HunterClientPacketHandlers.onLogout();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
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
                    mc.player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                } else if (data != null && data.isHunter() && !data.skillsEnabled()) {
                    mc.player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                } else if (data != null && data.isHunter()) {
                    ClientPacketDistributor.sendToServer(new UseHunterSkillPacket(HunterSkill.HAWKEYE));
                }
            }
            while (SKILL_SILVER_SNARE.consumeClick()) {
                ClientSnareTarget.toggle();
            }
            while (SKILL_MOON_JUDGMENT.consumeClick()) {
                HunterData data = HunterApi.get(mc.player).orElse(null);
                if (data != null && data.hasHunterOath() && !data.hunterPathEnabled()) {
                    mc.player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                } else if (data != null && data.isHunter() && !data.skillsEnabled()) {
                    mc.player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                } else if (data != null && data.isHunter()) {
                    ClientPacketDistributor.sendToServer(new UseHunterSkillPacket(HunterSkill.MOON_JUDGMENT));
                }
            }
        }

        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
        public static void onRenderHand(RenderHandEvent event) {
            if (event.isCanceled()) return;
            AbstractClientPlayer player = Minecraft.getInstance().player;
            if (player == null) return;
            HunterClientAnimator.applyFirstPersonPose(player, event.getHand(),
                    event.getItemStack(), event.getPoseStack(), event.getPartialTick());
        }

        private record WorldEffects(ClientSkillGeometry.Frame snare, ClientSkillGeometry.Frame skills,
                                    ClientSkillGeometry.Frame alpha) {}

        private static final ContextKey<WorldEffects> WORLD_EFFECTS =
                new ContextKey<>(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "hunter_world_effects"));

        @SubscribeEvent
        public static void extractWorldEffects(ExtractLevelRenderStateEvent event) {
            float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            var camera = event.getCamera();
            event.getRenderState().setRenderData(WORLD_EFFECTS, new WorldEffects(
                    ClientSnareTarget.extract(camera, partial), HunterSkillVisuals.extract(camera, partial),
                    ClientHunterAlphaVisuals.extract(camera, partial)));
        }

        @SubscribeEvent
        public static void submitWorldEffects(SubmitCustomGeometryEvent event) {
            var effects = event.getLevelRenderState().getRenderData(WORLD_EFFECTS);
            if (effects == null) return;
            var pose = event.getPoseStack();
            var collector = event.getSubmitNodeCollector();
            ClientSkillGeometry.submit(pose, collector, effects.snare());
            ClientSkillGeometry.submit(pose, collector, effects.skills());
            ClientSkillGeometry.submit(pose, collector, effects.alpha());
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
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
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

            GuiGraphicsExtractor graphics = event.getGuiGraphics();
            int x = 12;
            int y = mc.getWindow().getGuiScaledHeight() - 44;
            if (judge) {
                int secs = Math.max(1, (int) Math.ceil((data.getJudgmentExpireTime() - now) / 20.0D));
                Component label = Component.translatable("hud.howlingwerewolf.hunter.judgment", secs);
                int w = mc.font.width(label) + 18;
                SilverUi.round(graphics, x, y, w, 16, 8, 0xD8151A26);
                SilverUi.disc(graphics, x + 8, y + 8, 3.2F, SilverUi.GOLD_BRIGHT);
                graphics.text(mc.font, label, x + 14, y + 4, SilverUi.GOLD_BRIGHT, false);
                y -= 20;
            }
            if (hawk) {
                int secs = Math.max(1, (int) Math.ceil((data.getHawkeyeExpireTime() - now) / 20.0D));
                Component label = Component.translatable("hud.howlingwerewolf.hunter.hawkeye",
                        data.getHawkeyeCharges(), secs);
                int w = mc.font.width(label) + 18;
                SilverUi.round(graphics, x, y, w, 16, 8, 0xD8151A26);
                SilverUi.disc(graphics, x + 8, y + 8, 3.2F, SilverUi.SILVER_BRIGHT);
                graphics.text(mc.font, label, x + 14, y + 4, SilverUi.SILVER_BRIGHT, false);
            }
        }

    private HunterClientEvents() {}
}

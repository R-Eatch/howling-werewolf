/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.HWClientConfig;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;
import java.util.function.Supplier;

/**
 * Cinema-grade floating motion graphics kit for all Silver-Oath Hunter screens.
 * Uses fractional float coordinates through the PoseStack so angled hairlines, dashed orbital arcs,
 * counter-rotating astrolabe rings, radial tick gauges, contact shadow pools, and glowing pills
 * glide smoothly at any GUI scale across both Moonlight and Nightfall palettes.
 */
public final class SilverUi {
    public static final int BAND = 0xFF0B0E14;
    public static final int BAND_TEXT = 0xFFF4F7FC;
    public static final int BAND_SUB = 0xFFA4B0C4;
    public static final int BAND_FAINT = 0xFF606B7E;

    public static final int SILVER_ACCENT = 0xFF2874C8;
    public static final int SILVER_BRIGHT = 0xFF62B8FF;
    public static final int AMETHYST_ACCENT = 0xFFA65CE8;
    public static final int GOLD_ACCENT = 0xFFD69F38;
    public static final int GOLD_BRIGHT = 0xFFFFD978;
    public static final int SOVEREIGN_CRIMSON = 0xFFE64872;
    public static final int DANGER = 0xFFD9485C;
    public static final int OK_GREEN = 0xFF39B070;

    public record Theme(
            int top, int bottom, int bloom,
            int ink, int sub, int faint, int line,
            int accent, int gold, int node, int cardHover, int shadow, int mote
    ) {}

    public static final Theme MOONLIGHT = new Theme(
            0xFFF3F5F9, 0xFFD6DEE9, 0xE6FFFFFF,
            0xFF141822, 0xFF515C6E, 0xFF838FA2, 0xFFB8C2D2,
            0xFF2067B2, 0xFFB88420, 0xFFFAFBFD, 0xFFECF2FA, 0x48222C3D, 0x72596C88
    );

    public static final Theme NIGHTFALL = new Theme(
            0xFF101624, 0xFF070910, 0x424EA4FF,
            0xFFF1F5FC, 0xFFA8B6CC, 0xFF6E7D96, 0xFF2E3B54,
            0xFF62B8FF, 0xFFF2C45E, 0xFF171E2E, 0xFF1F2B42, 0x92000000, 0xB4E0ECFF
    );

    private static final ResourceLocation SOFT = moonTex("soft");
    private static final ResourceLocation DISC = moonTex("disc");
    private static final ResourceLocation RING = moonTex("ring");
    private static final ResourceLocation ASTROLABE_OUTER = hunterTex("astrolabe_outer");
    private static final ResourceLocation ASTROLABE_INNER = hunterTex("astrolabe_inner");
    private static final ResourceLocation ANVIL_RUNE = hunterTex("anvil_rune");

    private static ResourceLocation moonTex(String name) {
        return new ResourceLocation("howlingwerewolf", "textures/gui/moon/" + name + ".png");
    }

    private static ResourceLocation hunterTex(String name) {
        return new ResourceLocation("howlingwerewolf", "textures/gui/hunter/" + name + ".png");
    }

    public static Theme theme() {
        return HWClientConfig.nightfall() ? NIGHTFALL : MOONLIGHT;
    }

    public static int tint(int onMoonlight, int onNightfall) {
        return HWClientConfig.nightfall() ? onNightfall : onMoonlight;
    }

    public static float tint(float onMoonlight, float onNightfall) {
        return HWClientConfig.nightfall() ? onNightfall : onMoonlight;
    }

    public static int tierColor(int tier, Theme theme) {
        return switch (tier) {
            case 1 -> theme.accent();
            case 2 -> tint(0xFF7B3EC8, 0xFFC278FF);
            case 3 -> theme.gold();
            case 4 -> tint(0xFFC82852, 0xFFFF688C);
            default -> theme.sub();
        };
    }

    public static int alpha(int color, float amount) {
        return Math.round((color >>> 24) * Mth.clamp(amount, 0, 1)) << 24 | (color & 0xFFFFFF);
    }

    public static int mix(int from, int to, float amount) {
        float t = Mth.clamp(amount, 0, 1);
        int a = Math.round(Mth.lerp(t, from >>> 24, to >>> 24));
        int r = Math.round(Mth.lerp(t, (from >> 16) & 255, (to >> 16) & 255));
        int g = Math.round(Mth.lerp(t, (from >> 8) & 255, (to >> 8) & 255));
        int b = Math.round(Mth.lerp(t, from & 255, to & 255));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Overshoot easing matching WerewolfProgressionScreen so orbital nodes arrive with tangible weight. */
    public static float settle(float value) {
        float t = Mth.clamp(value, 0, 1) - 1;
        return 1 + t * t * (2.2F * t + 1.2F);
    }

    public static void blitTinted(GuiGraphics graphics, ResourceLocation texture, float x, float y,
                                  float width, float height, int u, int v, int rw, int rh, int tw, int th, int color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
                (color & 255) / 255F, (color >>> 24) / 255F);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(width / rw, height / rh, 1);
        graphics.blit(texture, 0, 0, rw, rh, u, v, rw, rh, tw, th);
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    public static void blitRotated(GuiGraphics graphics, ResourceLocation texture, float cx, float cy,
                                   float radius, float radians, int size, int color) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
                (color & 255) / 255F, (color >>> 24) / 255F);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(Axis.ZP.rotation(radians));
        float s = (radius * 2F) / size;
        pose.scale(s, s, 1);
        graphics.blit(texture, -size / 2, -size / 2, size, size, 0, 0, size, size, size, size);
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    public static void disc(GuiGraphics graphics, float x, float y, float radius, int color) {
        blitTinted(graphics, DISC, x - radius, y - radius, radius * 2, radius * 2, 0, 0, 64, 64, 64, 64, color);
    }

    public static void ring(GuiGraphics graphics, float x, float y, float radius, int color) {
        blitTinted(graphics, RING, x - radius, y - radius, radius * 2, radius * 2, 0, 0, 128, 128, 128, 128, color);
    }

    public static void glow(GuiGraphics graphics, float x, float y, float radius, int color) {
        blitTinted(graphics, SOFT, x - radius, y - radius, radius * 2, radius * 2, 0, 0, 128, 128, 128, 128, color);
    }

    /** Soft elliptical pool for contact shadows under 3D characters, floating cards, and nodes. */
    public static void pool(GuiGraphics graphics, float x, float y, float radiusX, float radiusY, int color) {
        blitTinted(graphics, SOFT, x - radiusX, y - radiusY, radiusX * 2, radiusY * 2, 0, 0, 128, 128, 128, 128, color);
    }

    /** Renders the live counter-rotating Silver-Oath Astrolabe emblem (outer & inner 256x256 layers). */
    public static void astrolabe(GuiGraphics graphics, float cx, float cy, float radius,
                                 float timeSec, int outerColor, int innerColor) {
        blitRotated(graphics, ASTROLABE_OUTER, cx, cy, radius, timeSec * 0.065F, 256, outerColor);
        blitRotated(graphics, ASTROLABE_INNER, cx, cy, radius * 0.94F, -timeSec * 0.105F, 256, innerColor);
    }

    /** Renders the slowly rotating geometric tempering circle behind the anvil gear pedestal. */
    public static void anvilRune(GuiGraphics graphics, float cx, float cy, float radius, float radians, int color) {
        blitRotated(graphics, ANVIL_RUNE, cx, cy, radius, radians, 256, color);
    }

    /** Sub-pixel straight stroke of any angle and weight, via the PoseStack. */
    public static void line(GuiGraphics graphics, float x0, float y0, float x1, float y1, float weight, int color) {
        float dx = x1 - x0, dy = y1 - y0;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 0.01F) return;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x0, y0, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        pose.scale(length, weight, 1);
        pose.translate(0, -0.5F, 0);
        graphics.fill(0, 0, 1, 1, color);
        pose.popPose();
    }

    /** Fine circular stroke for large radii without heavy ring scaling. */
    public static void circle(GuiGraphics graphics, float cx, float cy, float radius, float weight, int color) {
        int steps = Math.max(24, Math.round(radius * 0.85F));
        float lastX = cx + radius, lastY = cy;
        for (int i = 1; i <= steps; i++) {
            float angle = i * Mth.TWO_PI / steps;
            float nextX = cx + Mth.cos(angle) * radius;
            float nextY = cy + Mth.sin(angle) * radius;
            line(graphics, lastX, lastY, nextX, nextY, weight, color);
            lastX = nextX;
            lastY = nextY;
        }
    }

    /** Four-point celestial glint star for masterwork or ready markers. */
    public static void star(GuiGraphics graphics, float cx, float cy, float scale, int color, float pulse) {
        glow(graphics, cx, cy, (5.5F + 2.0F * pulse) * scale, alpha(color, 0.35F + 0.22F * pulse));
        line(graphics, cx - 4.2F * scale, cy, cx + 4.2F * scale, cy, Math.max(0.75F, scale), color);
        line(graphics, cx, cy - 4.8F * scale, cx, cy + 4.8F * scale, Math.max(0.75F, scale), color);
        disc(graphics, cx, cy, 1.8F * scale, color);
    }

    /** Anti-aliased rounded rectangle using disc quadrants. */
    public static void round(GuiGraphics graphics, int x, int y, int width, int height, int radius, int color) {
        int r = Math.min(radius, Math.min(width, height) / 2);
        if (r <= 0) {
            graphics.fill(x, y, x + width, y + height, color);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
                (color & 255) / 255F, (color >>> 24) / 255F);
        graphics.blit(DISC, x, y, r, r, 0, 0, 32, 32, 64, 64);
        graphics.blit(DISC, x + width - r, y, r, r, 32, 0, 32, 32, 64, 64);
        graphics.blit(DISC, x, y + height - r, r, r, 0, 32, 32, 32, 64, 64);
        graphics.blit(DISC, x + width - r, y + height - r, r, r, 32, 32, 32, 32, 64, 64);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        graphics.fill(x + r, y, x + width - r, y + height, color);
        graphics.fill(x, y + r, x + r, y + height - r, color);
        graphics.fill(x + width - r, y + r, x + width, y + height - r, color);
    }

    public static void card(GuiGraphics graphics, int x, int y, int width, int height, int radius, int fill, int border) {
        round(graphics, x, y, width, height, radius, border);
        round(graphics, x + 1, y + 1, width - 2, height - 2, Math.max(0, radius - 1), fill);
    }

    /** Pose-aware scissor clipping matching scaled UI coordinates cleanly. */
    public static void enableScissor(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        Matrix4f matrix = graphics.pose().last().pose();
        Vector3f a = matrix.transformPosition(x0, y0, 0, new Vector3f());
        Vector3f b = matrix.transformPosition(x1, y1, 0, new Vector3f());
        graphics.enableScissor((int) Math.floor(Math.min(a.x, b.x)), (int) Math.floor(Math.min(a.y, b.y)),
                (int) Math.ceil(Math.max(a.x, b.x)), (int) Math.ceil(Math.max(a.y, b.y)));
    }

    /** Fractional-position 3D living entity rendering matching WerewolfProgressionScreen's crisp stage figure. */
    public static void entity(GuiGraphics graphics, LivingEntity entity, float scale, float x, float feet,
                              Quaternionf poseRot, Quaternionf camera) {
        PoseStack stack = graphics.pose();
        stack.pushPose();
        stack.translate(x, feet, 50.0);
        stack.mulPoseMatrix(new Matrix4f().scaling(scale, scale, -scale));
        stack.mulPose(poseRot);
        Lighting.setupForEntityInInventory();
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        if (camera != null) {
            dispatcher.overrideCameraOrientation(new Quaternionf(camera).conjugate());
        }
        dispatcher.setRenderShadow(false);
        var options = Minecraft.getInstance().options;
        boolean hideGui = options.hideGui;
        options.hideGui = true;
        try {
            RenderSystem.runAsFancy(() -> dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 1.0F, stack, graphics.bufferSource(), 15728880));
            graphics.flush();
        } finally {
            options.hideGui = hideGui;
            dispatcher.setRenderShadow(true);
            stack.popPose();
            Lighting.setupFor3DItems();
        }
    }

    public static void centered(GuiGraphics graphics, Font font, Component text, int cx, int y, int color) {
        graphics.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    public static void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
    }

    public static void text(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
    }

    public static void large(GuiGraphics graphics, Font font, Component text, float x, float y, float scale, int color) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    public static String fit(Font font, String text, int maxWidth) {
        if (maxWidth <= 8 || font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int target = Math.max(4, maxWidth - font.width(ellipsis));
        return font.plainSubstrByWidth(text, target) + ellipsis;
    }

    /** Drifting silver-starlight atmospheric canvas with parallax bloom and smooth wash-in. */
    public static final class Backdrop {
        private static long lastDrawn;
        private final float[][] motes = new float[48][4];
        private final long opened = Util.getMillis() - lastDrawn < 250 ? 0 : Util.getMillis();

        public Backdrop() {
            Random random = new Random(2049);
            for (float[] m : motes) {
                m[0] = random.nextFloat();
                m[1] = random.nextFloat();
                m[2] = 0.35F + random.nextFloat() * 0.90F;
                m[3] = random.nextFloat() * Mth.TWO_PI;
            }
        }

        public void draw(GuiGraphics graphics, Theme theme, int wide, int tall,
                         float lightX, float lightY, float mouseX, float mouseY) {
            long now = Util.getMillis();
            lastDrawn = now;
            float wash = smooth((now - opened) / 250F);
            graphics.fillGradient(0, 0, wide, tall, alpha(theme.top(), wash), alpha(theme.bottom(), wash));
            glow(graphics, lightX, lightY, wide * 0.60F, alpha(theme.bloom(), wash));
            float time = now / 1000F;
            float shiftX = (mouseX - wide / 2F) / Math.max(1, wide);
            float shiftY = (mouseY - tall / 2F) / Math.max(1, tall);
            for (float[] m : motes) {
                float depth = m[2];
                float x = (m[0] * wide + Mth.sin(time * 0.11F * depth + m[3]) * 14 * depth - shiftX * 16 * depth + wide) % wide;
                float y = ((m[1] * tall - time * 2.1F * depth - shiftY * 12 * depth) % tall + tall) % tall;
                float twinkle = 0.45F + 0.55F * Mth.sin(time * 0.88F * depth + m[3]) * Mth.sin(time * 0.37F + m[3] * 2);
                disc(graphics, x, y, 0.45F + depth * 0.55F, alpha(theme.mote(), wash * Math.max(0.16F, twinkle)));
            }
        }
    }

    /** Crescent theme switcher shared with the global Moonlight / Nightfall preference. */
    public static final class ThemeToggle extends AbstractButton {
        private final Runnable after;

        public ThemeToggle(int x, int y, Runnable after) {
            super(x, y, 14, 14, Component.translatable("screen.howlingwerewolf.theme"));
            this.after = after;
        }

        @Override
        public void onPress() {
            HWClientConfig.setNightfall(!HWClientConfig.nightfall());
            after.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            float x = getX() + getWidth() / 2F, y = getY() + getHeight() / 2F;
            disc(graphics, x, y, 5.5F, isHovered() ? 0xFFFFFFFF : BAND_SUB);
            disc(graphics, x + 2.6F, y - 1.6F, 4.6F, BAND);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** Smooth animated silver/gold pill button with optional focus-band hint. */
    public static final class Pill extends AbstractButton {
        private final boolean solid;
        private boolean gold;
        private final Runnable action;
        private Supplier<Component> hint = () -> null;
        private boolean selected;
        private float hoverBlend;
        private long lastFrame = Util.getMillis();

        public Pill(int x, int y, int width, int height, Component message, boolean solid, boolean gold, Runnable action) {
            super(x, y, width, height, message);
            this.solid = solid;
            this.gold = gold;
            this.action = action;
        }

        public Pill hint(Supplier<Component> text) {
            this.hint = text;
            return this;
        }

        public void gold(boolean value) { this.gold = value; }
        public void selected(boolean value) { this.selected = value; }
        public Component hintText() { return hint.get(); }

        @Override
        public void onPress() {
            if (active) action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            float step = Math.min(now - lastFrame, 80) / 85F;
            lastFrame = now;
            hoverBlend = Mth.clamp(hoverBlend + (active && isHovered() ? step : -step), 0, 1);
            Font font = Minecraft.getInstance().font;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int ink;
            if (solid || selected) {
                int base = gold ? GOLD_ACCENT : SILVER_ACCENT;
                int bright = gold ? GOLD_BRIGHT : SILVER_BRIGHT;
                round(graphics, x, y, w, h, h / 2, active || selected ? mix(base, bright, hoverBlend) : 0xFF282F3D);
                ink = active || selected ? (gold ? 0xFF14120A : 0xFFFFFFFF) : BAND_FAINT;
            } else {
                round(graphics, x, y, w, h, h / 2, active ? mix(0xFF424E63, BAND_TEXT, hoverBlend) : 0xFF242A36);
                round(graphics, x + 1, y + 1, w - 2, height - 2, Math.max(0, h / 2 - 1),
                        active ? mix(BAND, 0xFF1E2635, hoverBlend) : BAND);
                ink = active ? BAND_TEXT : BAND_FAINT;
            }
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                graphics.renderOutline(x - 1, y - 1, w + 2, h + 2, BAND_TEXT);
            }
            String label = fit(font, getMessage().getString(), w - 8);
            graphics.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, ink, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private SilverUi() {}
}

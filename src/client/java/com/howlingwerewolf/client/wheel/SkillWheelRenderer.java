/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.wheel;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.hunter.client.SilverUi;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Cinema-grade motion graphics renderer for both faction Skill Wheels:
 * <ul>
 *   <li><b>Werewolf — Lunar Eclipse Compass (9 sectors)</b>: live Moon phase medallion, 64-tick lunar graduation ring,
 *       crimson/moonlight frosted gradient blades, sweeping cooldown arcs, orbiting crescent needle, and a dedicated
 *       clickable Night Vision lunar-eye pill.</li>
 *   <li><b>Silver-Oath Hunter — Silver Astrolabe Triad (3 x 120° sectors)</b>: counter-rotating Silver-Oath astrolabe
 *       layers, inscribed equilateral silver triangle, celestial 4-point star glints, Lv.1-3 skill pips, active buff
 *       duration arcs, and sweeping cooldown gauges.</li>
 * </ul>
 */
public final class SkillWheelRenderer {
    public static final float HUB_RADIUS = 49.0F;
    public static final float INNER_RADIUS = 57.0F;
    public static final float OUTER_RADIUS = 109.0F;
    public static final float NIGHT_VISION_PILL_Y = 123.0F;
    public static final float NIGHT_VISION_PILL_HALF_W = 68.0F;
    public static final float NIGHT_VISION_PILL_HALF_H = 10.5F;

    private static final ResourceLocation MOON_TEX = ResourceLocation.fromNamespaceAndPath("howlingwerewolf", "textures/gui/moon/moon.png");
    private static final ResourceLocation PHASE_TEX = ResourceLocation.fromNamespaceAndPath("howlingwerewolf", "textures/gui/moon/moon_phase.png");

    private static final float[][] MOTES = new float[16][3];

    static {
        java.util.Random rng = new java.util.Random(1810);
        for (int i = 0; i < MOTES.length; i++) {
            MOTES[i][0] = rng.nextFloat() * Mth.TWO_PI;        // base angle
            MOTES[i][1] = 112.0F + rng.nextFloat() * 34.0F;    // orbit radius
            MOTES[i][2] = 0.08F + rng.nextFloat() * 0.14F;     // angular speed
        }
    }

    public record RenderContext(
            ClientSkillWheel.Faction faction,
            List<SkillWheelEntry> entries,
            int hoveredIndex,
            float[] hoverSprings,
            float openAnim,
            float needleAngle,
            float needleExtend,
            float timeSec,
            float confirmAnim,
            int confirmIndex,
            Component centerBadge,
            Component footerHint,
            boolean showNightVisionPill,
            boolean nightVisionOn,
            boolean nightVisionHovered
    ) {}

    public static float wheelScale(int guiWidth, int guiHeight) {
        float usableH = Math.max(180.0F, guiHeight - 26.0F);
        return Mth.clamp(Math.min(guiWidth / 430.0F, usableH / 296.0F), 0.66F, 1.15F);
    }

    public static void render(GuiGraphics graphics, RenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int gw = graphics.guiWidth();
        int gh = graphics.guiHeight();
        float usableH = Math.max(180.0F, gh - 26.0F);
        float cx = gw * 0.5F;
        float cy = usableH * 0.485F;
        float baseScale = wheelScale(gw, gh);

        boolean rippleOnly = ctx.openAnim() <= 0.001F && ctx.confirmAnim() > 0.001F;
        float alpha = rippleOnly ? (1.0F - ctx.confirmAnim()) : Mth.clamp(ctx.openAnim(), 0.0F, 1.0F);
        if (alpha <= 0.01F || ctx.entries().isEmpty()) return;

        float zoom = rippleOnly
                ? (1.0F + ctx.confirmAnim() * 0.06F)
                : Mth.lerp(SkillWheelMath.settle(ctx.openAnim()), 0.80F, 1.0F);

        boolean hunter = ctx.faction() == ClientSkillWheel.Faction.HUNTER;
        boolean dark = HWClientConfig.nightfall();

        graphics.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0.0F);
        pose.scale(baseScale * zoom, baseScale * zoom, 1.0F);

        try {
            if (hunter) {
                renderHunterBackdrop(graphics, ctx, dark, alpha);
            } else {
                renderWerewolfBackdrop(graphics, ctx, dark, alpha);
            }

            // Render radial blades (true smooth GPU annular arcs).
            int count = ctx.entries().size();
            float slice = Mth.TWO_PI / count;
            float gap = hunter ? 0.056F : 0.040F;

            graphics.flush();
            for (int i = 0; i < count; i++) {
                SkillWheelEntry entry = ctx.entries().get(i);
                float stagger = rippleOnly ? 1.0F : Mth.clamp((ctx.openAnim() - i * 0.025F) / 0.72F, 0.0F, 1.0F);
                float ease = SkillWheelMath.settle(stagger);
                float hover = i < ctx.hoverSprings().length ? ctx.hoverSprings()[i] : 0.0F;
                boolean confirmed = rippleOnly && i == ctx.confirmIndex();
                float bladeAlpha = rippleOnly ? (confirmed ? (1.0F - ctx.confirmAnim()) : (1.0F - ctx.confirmAnim()) * 0.25F) : alpha * stagger;
                if (bladeAlpha <= 0.01F) continue;

                float centerAngle = SkillWheelMath.sectorCenterAngle(i, count);
                float startA = centerAngle - slice * 0.5F + gap * 0.5F;
                float endA = centerAngle + slice * 0.5F - gap * 0.5F;

                float lift = (hover * (hunter ? 9.0F : 7.5F)) + (confirmed ? ctx.confirmAnim() * 14.0F : 0.0F) - (1.0F - ease) * 14.0F;
                float ox = Mth.cos(centerAngle) * lift;
                float oy = Mth.sin(centerAngle) * lift;

                renderSectorWedge(graphics, entry, ox, oy, startA, endA, hover, confirmed, ctx.confirmAnim(),
                        hunter, dark, bladeAlpha, ctx.timeSec());
            }

            // Confirm shockwave ring on cast.
            if (rippleOnly && ctx.confirmAnim() > 0.0F && ctx.confirmIndex() >= 0 && ctx.confirmIndex() < count) {
                int accent = ctx.entries().get(ctx.confirmIndex()).accentColor();
                float waveR = OUTER_RADIUS + ctx.confirmAnim() * 34.0F;
                float waveA = (1.0F - ctx.confirmAnim()) * 0.65F;
                fillAnnularArc(pose, 0.0F, 0.0F, waveR - 2.6F, waveR, 0.0F, Mth.TWO_PI, 48,
                        SilverUi.alpha(accent, waveA), SilverUi.alpha(0xFFFFFFFF, waveA * 0.75F));
            }

            // Render crisp icons, skill-level pips, and cooldown/active readouts on top of the GPU wedges.
            for (int i = 0; i < count; i++) {
                SkillWheelEntry entry = ctx.entries().get(i);
                float stagger = rippleOnly ? 1.0F : Mth.clamp((ctx.openAnim() - i * 0.025F) / 0.72F, 0.0F, 1.0F);
                float ease = SkillWheelMath.settle(stagger);
                float hover = i < ctx.hoverSprings().length ? ctx.hoverSprings()[i] : 0.0F;
                boolean confirmed = rippleOnly && i == ctx.confirmIndex();
                float itemAlpha = rippleOnly ? (confirmed ? (1.0F - ctx.confirmAnim()) : 0.0F) : alpha * stagger;
                if (itemAlpha <= 0.05F) continue;

                float centerAngle = SkillWheelMath.sectorCenterAngle(i, count);
                float lift = (hover * (hunter ? 9.0F : 7.5F)) + (confirmed ? ctx.confirmAnim() * 14.0F : 0.0F) - (1.0F - ease) * 14.0F;
                float iconR = (INNER_RADIUS + OUTER_RADIUS) * (hunter ? 0.525F : 0.505F);
                float ix = Mth.cos(centerAngle) * (iconR + lift);
                float iy = Mth.sin(centerAngle) * (iconR + lift);

                renderSectorOverlay(graphics, font, entry, ix, iy, centerAngle, lift, hover, hunter, dark, itemAlpha, ctx.timeSec());
            }

            // Center medallion & dynamic readout.
            if (!rippleOnly) {
                renderCenterHub(graphics, font, ctx, hunter, dark, alpha);
                if (!hunter && ctx.showNightVisionPill()) {
                    renderNightVisionPill(graphics, font, ctx, dark, alpha);
                }
                renderFooterHint(graphics, font, ctx, hunter, dark, alpha);
            }
        } finally {
            graphics.flush();
            pose.popPose();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    private static void renderWerewolfBackdrop(GuiGraphics graphics, RenderContext ctx, boolean dark, float alpha) {
        int haloColor = dark ? 0x9C090711 : 0x8CEFEBE3;
        SilverUi.glow(graphics, 0.0F, 0.0F, 168.0F, SilverUi.alpha(haloColor, alpha));
        SilverUi.glow(graphics, 0.0F, 0.0F, 118.0F, SilverUi.alpha(dark ? 0x3CE4566C : 0x2CB3263A, alpha));

        // Rotating 64-tick lunar graduation ring echoing WerewolfProgressionScreen's XP ring.
        float rot = ctx.timeSec() * 0.045F;
        int tickMinor = SilverUi.alpha(dark ? 0x55B5B0C7 : 0x555D5963, alpha);
        int tickMajor = SilverUi.alpha(dark ? 0xAAE4566C : 0x99B3263A, alpha);
        for (int t = 0; t < 64; t++) {
            float a = rot + t * (Mth.TWO_PI / 64.0F);
            boolean major = (t % 8 == 0);
            float r0 = OUTER_RADIUS + (major ? 4.0F : 6.0F);
            float r1 = OUTER_RADIUS + (major ? 10.5F : 8.5F);
            float cos = Mth.cos(a), sin = Mth.sin(a);
            SilverUi.line(graphics, cos * r0, sin * r0, cos * r1, sin * r1, major ? 1.25F : 0.75F, major ? tickMajor : tickMinor);
        }

        // Drifting moonlit motes.
        for (float[] m : MOTES) {
            float a = m[0] + ctx.timeSec() * m[2];
            float r = m[1] + Mth.sin(ctx.timeSec() * 1.4F + m[0]) * 3.0F;
            float twinkle = 0.45F + 0.55F * Mth.sin(ctx.timeSec() * 2.4F + m[0] * 3.0F);
            int c = SilverUi.alpha(dark ? 0xCCF3F0FA : 0x998C2638, alpha * twinkle * 0.55F);
            SilverUi.disc(graphics, Mth.cos(a) * r, Mth.sin(a) * r, 1.35F, c);
        }
    }

    private static void renderHunterBackdrop(GuiGraphics graphics, RenderContext ctx, boolean dark, float alpha) {
        int haloColor = dark ? 0xA4070B14 : 0x92EDF2F8;
        SilverUi.glow(graphics, 0.0F, 0.0F, 174.0F, SilverUi.alpha(haloColor, alpha));
        SilverUi.glow(graphics, 0.0F, 0.0F, 118.0F, SilverUi.alpha(dark ? 0x3462B8FF : 0x262067B2, alpha));

        // Counter-rotating Silver-Oath astrolabe layers from SilverUi, accelerating smoothly on hover!
        float speedBoost = ctx.hoveredIndex() >= 0 ? 1.8F : 1.0F;
        int outerTint = SilverUi.alpha(dark ? 0x6262B8FF : 0x562067B2, alpha);
        int innerTint = SilverUi.alpha(dark ? 0x58F2C45E : 0x4CB88420, alpha);
        SilverUi.astrolabe(graphics, 0.0F, 0.0F, 128.0F, ctx.timeSec() * speedBoost, outerTint, innerTint);

        // Inscribed equilateral silver triangle linking the 3 Hunter skill vertices (-90°, +30°, +150°).
        float triRot = (1.0F - SkillWheelMath.settle(ctx.openAnim())) * 0.35F;
        float triR = OUTER_RADIUS + 8.0F;
        int triColor = SilverUi.alpha(dark ? 0x6880C8FF : 0x622067B2, alpha);
        for (int i = 0; i < 3; i++) {
            float a0 = SkillWheelMath.sectorCenterAngle(i, 3) + triRot;
            float a1 = SkillWheelMath.sectorCenterAngle((i + 1) % 3, 3) + triRot;
            SilverUi.line(graphics, Mth.cos(a0) * triR, Mth.sin(a0) * triR,
                    Mth.cos(a1) * triR, Mth.sin(a1) * triR, 0.95F, triColor);
            // Small celestial vertex bead.
            SilverUi.disc(graphics, Mth.cos(a0) * triR, Mth.sin(a0) * triR, 2.2F,
                    SilverUi.alpha(ctx.entries().get(i).accentColor(), alpha * 0.78F));
        }

        // Drifting starlight motes.
        for (float[] m : MOTES) {
            float a = m[0] - ctx.timeSec() * m[2] * 1.1F;
            float r = m[1] + Mth.cos(ctx.timeSec() * 1.6F + m[0]) * 3.5F;
            float twinkle = 0.45F + 0.55F * Mth.sin(ctx.timeSec() * 2.8F + m[0] * 2.5F);
            int c = SilverUi.alpha(dark ? 0xCCE0ECFF : 0x992067B2, alpha * twinkle * 0.60F);
            SilverUi.disc(graphics, Mth.cos(a) * r, Mth.sin(a) * r, 1.35F, c);
        }
    }

    private static void renderSectorWedge(GuiGraphics graphics, SkillWheelEntry entry,
                                          float ox, float oy, float startA, float endA,
                                          float hover, boolean confirmed, float confirmAnim,
                                          boolean hunter, boolean dark, float alpha, float timeSec) {
        PoseStack pose = graphics.pose();
        int segments = hunter ? 36 : 18;
        int accent = entry.accentColor();

        int baseInner, baseOuter;
        if (dark) {
            baseInner = hunter ? 0xC60D1424 : 0xC614101E;
            baseOuter = hunter ? 0xDC162138 : 0xDC221A30;
        } else {
            baseInner = hunter ? 0xD6F5F8FC : 0xD6F7F4ED;
            baseOuter = hunter ? 0xE8E2E9F4 : 0xE8E6E0D6;
        }

        if (!entry.unlocked()) {
            baseInner = dark ? 0x9C0A0C12 : 0xB8DDD9D2;
            baseOuter = dark ? 0xAD11141D : 0xC6CFCAC2;
        } else if (entry.onCooldown() || !entry.usable()) {
            baseInner = SilverUi.mix(baseInner, dark ? 0xCC090B10 : 0xCCD2CEC8, 0.35F);
            baseOuter = SilverUi.mix(baseOuter, dark ? 0xDC12141E : 0xDCC6C2BC, 0.35F);
        }

        float tintStrength = entry.unlocked() ? (0.10F + hover * 0.30F + (entry.active() ? 0.14F : 0.0F)) : (hover * 0.10F);
        if (confirmed) tintStrength = 0.72F;

        int fillInner = SilverUi.alpha(SilverUi.mix(baseInner, accent, tintStrength * 0.65F), alpha);
        int fillOuter = SilverUi.alpha(SilverUi.mix(baseOuter, confirmed ? 0xFFFFFFFF : accent, tintStrength), alpha);

        // Main radial-gradient annular blade.
        fillAnnularArc(pose, ox, oy, INNER_RADIUS, OUTER_RADIUS, startA, endA, segments, fillInner, fillOuter);

        // Crisp inner hairline bevel.
        float pulse = 0.5F + 0.5F * Mth.sin(timeSec * 4.2F);
        int innerBevel = entry.active()
                ? SilverUi.alpha(accent, alpha * (0.72F + 0.25F * pulse))
                : SilverUi.alpha(dark ? 0x55FFFFFF : 0x4417151C, alpha * (0.45F + 0.40F * hover));
        fillAnnularArc(pose, ox, oy, INNER_RADIUS, INNER_RADIUS + (entry.active() ? 2.4F : 1.15F),
                startA, endA, segments, innerBevel, innerBevel);

        // Luminous outer accent rim (thickens & glows brightly on hover or active).
        float rimThick = 2.2F + hover * 2.4F + (entry.active() ? 0.8F : 0.0F);
        int rimColor = !entry.unlocked()
                ? SilverUi.alpha(dark ? 0x556E7D96 : 0x66838FA2, alpha)
                : SilverUi.alpha(confirmed ? 0xFFFFFFFF : accent, alpha * (entry.usable() ? (0.48F + 0.50F * hover + (entry.active() ? 0.22F : 0.0F)) : 0.32F));
        fillAnnularArc(pose, ox, oy, OUTER_RADIUS - rimThick, OUTER_RADIUS + (hover * 1.4F),
                startA, endA, segments, SilverUi.alpha(rimColor, 0.55F), rimColor);

        // Active buff remaining duration arc along the inner edge (e.g. Hawkeye / Moonlight Judgment).
        if (entry.active() && entry.activeProgress() > 0.01F) {
            float durEnd = Mth.lerp(Mth.clamp(entry.activeProgress(), 0.0F, 1.0F), startA, endA);
            int durCol = SilverUi.alpha(hunter ? SilverUi.GOLD_BRIGHT : 0xFFFFB8C8, alpha * 0.95F);
            fillAnnularArc(pose, ox, oy, INNER_RADIUS - 2.6F, INNER_RADIUS + 0.8F,
                    startA, durEnd, Math.max(8, Math.round(segments * entry.activeProgress())), durCol, durCol);
        }

        // Clockwise sweeping cooldown overlay + progress rim when on cooldown.
        if (entry.onCooldown()) {
            float p = Mth.clamp(entry.cooldownProgress(), 0.0F, 1.0F);
            float cdEnd = Mth.lerp(p, startA, endA);
            int shade = SilverUi.alpha(dark ? 0x88040509 : 0x68242028, alpha);
            fillAnnularArc(pose, ox, oy, INNER_RADIUS, OUTER_RADIUS - rimThick,
                    startA, cdEnd, Math.max(6, Math.round(segments * p)), shade, shade);
            int cdRim = SilverUi.alpha(0xFFFFB84D, alpha * 0.92F);
            fillAnnularArc(pose, ox, oy, OUTER_RADIUS - 3.0F, OUTER_RADIUS,
                    startA, cdEnd, Math.max(6, Math.round(segments * p)), cdRim, cdRim);
        }
    }

    private static void renderSectorOverlay(GuiGraphics graphics, Font font, SkillWheelEntry entry,
                                            float ix, float iy, float centerAngle, float lift,
                                            float hover, boolean hunter, boolean dark, float alpha, float timeSec) {
        int accent = entry.accentColor();

        // Soft luminous aura behind hovered or active icon.
        if (entry.unlocked() && (hover > 0.05F || entry.active())) {
            float glowStrength = Math.max(hover * 0.45F, entry.active() ? 0.30F : 0.0F);
            SilverUi.glow(graphics, ix, iy, 17.0F + hover * 6.0F, SilverUi.alpha(accent, alpha * glowStrength));
        }

        // Celestial 4-point star glint on Hunter hovered vertex.
        if (hunter && entry.unlocked() && hover > 0.15F) {
            float sx = Mth.cos(centerAngle) * (OUTER_RADIUS + lift + 1.5F);
            float sy = Mth.sin(centerAngle) * (OUTER_RADIUS + lift + 1.5F);
            float pulse = 0.5F + 0.5F * Mth.sin(timeSec * 6.0F);
            SilverUi.star(graphics, sx, sy, 0.85F + hover * 0.45F, SilverUi.alpha(accent, alpha * hover), pulse);
        }

        // Item icon centered smoothly with spring hover scale.
        float iconScale = (hunter ? 1.24F : 1.02F) + hover * 0.18F;
        drawItemCentered(graphics, entry.icon(), ix, iy - (hunter ? 3.5F : 1.5F), iconScale,
                entry.unlocked() ? (entry.usable() ? 1.0F : 0.62F) : 0.35F);

        // Hunter Lv.1-3 skill pips beneath icon.
        if (hunter && entry.maxSkillLevel() > 0 && entry.unlocked()) {
            float pipY = iy + 11.0F;
            float spacing = 7.5F;
            float startX = ix - spacing;
            for (int lv = 1; lv <= entry.maxSkillLevel(); lv++) {
                boolean lit = lv <= entry.skillLevel();
                int pipColor = lit
                        ? SilverUi.alpha(accent, alpha * 0.96F)
                        : SilverUi.alpha(dark ? 0x554E5A70 : 0x558A94A6, alpha);
                SilverUi.disc(graphics, startX + (lv - 1) * spacing, pipY, lit ? 2.1F : 1.5F, pipColor);
            }
        }

        // Active status dot or cooldown countdown badge right beneath the icon.
        if (entry.onCooldown()) {
            String cd = entry.cooldownSeconds() + "s";
            int tw = font.width(cd);
            int bx = Math.round(ix - tw * 0.5F) - 3;
            int by = Math.round(iy + (hunter ? 15.0F : 9.0F));
            SilverUi.round(graphics, bx, by, tw + 6, 10, 4, SilverUi.alpha(0xD410131C, alpha));
            graphics.drawString(font, cd, bx + 3, by + 1, SilverUi.alpha(0xFFFFCC66, alpha), false);
        } else if (entry.active()) {
            float pulse = 0.55F + 0.45F * Mth.sin(timeSec * 5.0F);
            if (entry.activeSeconds() > 0) {
                String activeTxt = entry.activeSeconds() + "s";
                int tw = font.width(activeTxt);
                int bx = Math.round(ix - tw * 0.5F) - 3;
                int by = Math.round(iy + (hunter ? 15.0F : 9.0F));
                SilverUi.round(graphics, bx, by, tw + 6, 10, 4, SilverUi.alpha(0xD8121724, alpha));
                graphics.drawString(font, activeTxt, bx + 3, by + 1, SilverUi.alpha(accent, alpha), false);
            } else {
                SilverUi.disc(graphics, ix, iy + 12.5F, 2.3F + 0.5F * pulse, SilverUi.alpha(accent, alpha * 0.95F));
            }
        } else if (!entry.unlocked()) {
            // Subtle muted lock bar.
            int lw = 8;
            SilverUi.round(graphics, Math.round(ix - lw * 0.5F), Math.round(iy + 10.0F), lw, 3, 1,
                    SilverUi.alpha(dark ? 0x667C89A0 : 0x6678747E, alpha));
        }
    }

    private static void renderCenterHub(GuiGraphics graphics, Font font, RenderContext ctx,
                                        boolean hunter, boolean dark, float alpha) {
        int hubFill = dark ? (hunter ? 0xE60B101C : 0xE6100D18) : (hunter ? 0xEEF4F7FB : 0xEEF6F3EC);
        int hubRim = dark ? (hunter ? 0xAA62B8FF : 0xAAE4566C) : (hunter ? 0xAA2067B2 : 0xAAB3263A);
        int ink = dark ? 0xFFF3F5FC : 0xFF161822;
        int sub = dark ? 0xFFA4B0C4 : 0xFF565D6E;

        // Soft drop shadow + frosted circular hub.
        SilverUi.glow(graphics, 0.0F, 0.0F, HUB_RADIUS + 12.0F, SilverUi.alpha(0x70000000, alpha));
        SilverUi.disc(graphics, 0.0F, 0.0F, HUB_RADIUS, SilverUi.alpha(hubFill, alpha));

        // Live Moon phase emblem inside Werewolf center hub (faded softly when hovering a sector so text pops).
        if (!hunter) {
            float moonAlpha = ctx.hoveredIndex() >= 0 ? 0.20F : 0.42F;
            drawMoonPhase(graphics, 0.0F, 0.0F, HUB_RADIUS - 7.0F, alpha * moonAlpha, dark);
        } else {
            // Subtle inner astrolabe ring inside Hunter hub.
            SilverUi.circle(graphics, 0.0F, 0.0F, HUB_RADIUS - 5.0F, 0.7F,
                    SilverUi.alpha(dark ? 0x44F2C45E : 0x44B88420, alpha));
        }

        // Crisp hub outer ring.
        int activeAccent = ctx.hoveredIndex() >= 0 && ctx.hoveredIndex() < ctx.entries().size()
                ? ctx.entries().get(ctx.hoveredIndex()).accentColor()
                : hubRim;
        SilverUi.circle(graphics, 0.0F, 0.0F, HUB_RADIUS, 1.35F,
                SilverUi.alpha(ctx.hoveredIndex() >= 0 ? activeAccent : hubRim, alpha * 0.90F));

        // Smooth orbiting directional compass needle along hub rim.
        if (ctx.needleExtend() > 0.04F) {
            float ext = ctx.needleExtend();
            float a = ctx.needleAngle();
            float rBase = HUB_RADIUS - 2.0F;
            float rTip = HUB_RADIUS + 6.5F * ext;
            float spread = 0.13F;
            PoseStack pose = graphics.pose();
            graphics.flush();
            drawPointerChevron(pose, a, rBase, rTip, spread, SilverUi.alpha(activeAccent, alpha * ext));
        }

        // Dynamic center typography with smooth auto-fit scaling (zero ellipsis truncation for standard skill names).
        int maxW = Math.round(HUB_RADIUS * 1.82F);
        if (ctx.hoveredIndex() >= 0 && ctx.hoveredIndex() < ctx.entries().size()) {
            SkillWheelEntry e = ctx.entries().get(ctx.hoveredIndex());
            drawAutoFitCentered(graphics, font, e.title().getString(), 0.0F, -19.0F, maxW, 0.90F, 0.66F, SilverUi.alpha(ink, alpha));

            // Status pill.
            String badgeStr = e.statusBadge().getString();
            int badgeCol = !e.unlocked() ? (dark ? 0xFF8C97AB : 0xFF6B7280)
                    : e.onCooldown() ? 0xFFFFB84D
                    : !e.usable() ? 0xFFE65C73
                    : e.active() ? e.accentColor()
                    : 0xFF45C982;
            float badgeScale = fitScale(font, badgeStr, maxW - 8, 0.78F, 0.62F);
            String fittedBadge = SilverUi.fit(font, badgeStr, Math.round((maxW - 8) / badgeScale));
            int bw = Math.round(font.width(fittedBadge) * badgeScale) + 10;
            SilverUi.round(graphics, -bw / 2, -4, bw, 11, 5, SilverUi.alpha(SilverUi.mix(hubFill, badgeCol, 0.22F), alpha));
            drawScaledCentered(graphics, font, fittedBadge, 0.0F, -1.5F, badgeScale, SilverUi.alpha(badgeCol, alpha));

            // Concise subtitle.
            drawAutoFitCentered(graphics, font, e.subtitle().getString(), 0.0F, 12.0F, maxW + 4, 0.74F, 0.58F, SilverUi.alpha(sub, alpha));
        } else {
            drawAutoFitCentered(graphics, font, ctx.centerBadge().getString(), 0.0F, -11.0F, maxW, 0.88F, 0.66F, SilverUi.alpha(ink, alpha));
            drawAutoFitCentered(graphics, font, Component.translatable("wheel.howlingwerewolf.cancel").getString(),
                    0.0F, 6.0F, maxW, 0.78F, 0.62F, SilverUi.alpha(sub, alpha));
        }
    }

    private static void renderNightVisionPill(GuiGraphics graphics, Font font, RenderContext ctx, boolean dark, float alpha) {
        Component label = Component.translatable(ctx.nightVisionOn()
                ? "wheel.howlingwerewolf.night_vision_on"
                : "wheel.howlingwerewolf.night_vision_off");
        String txt = label.getString();
        float textScale = 0.78F;
        int w = Math.max(96, Math.round(font.width(txt) * textScale) + 28);
        int h = Math.round(NIGHT_VISION_PILL_HALF_H * 2.0F);
        int x = -w / 2;
        int y = Math.round(NIGHT_VISION_PILL_Y - NIGHT_VISION_PILL_HALF_H);
        int accent = ctx.nightVisionOn() ? 0xFF45D69A : (dark ? 0xFF9AA4BA : 0xFF636A7A);
        int fill = dark ? (ctx.nightVisionHovered() ? 0xEC222638 : 0xDC131522)
                : (ctx.nightVisionHovered() ? 0xF5FFFFFF : 0xE6ECE8E0);
        int border = ctx.nightVisionHovered() ? accent : SilverUi.alpha(accent, 0.60F);
        SilverUi.card(graphics, x, y, w, h, 9, SilverUi.alpha(fill, alpha), SilverUi.alpha(border, alpha));

        SilverUi.disc(graphics, x + 11.0F, y + h * 0.5F, 2.8F, SilverUi.alpha(accent, alpha));
        int textCol = dark ? 0xFFF3F0FA : 0xFF17151C;
        drawScaledLeft(graphics, font, txt, x + 18.0F, y + 7.2F, textScale, SilverUi.alpha(textCol, alpha));
    }

    private static void renderFooterHint(GuiGraphics graphics, Font font, RenderContext ctx,
                                         boolean hunter, boolean dark, float alpha) {
        float y = (!hunter && ctx.showNightVisionPill()) ? (NIGHT_VISION_PILL_Y + 15.0F) : (OUTER_RADIUS + 18.0F);
        String hint = ctx.footerHint().getString();
        int col = dark ? 0xCCA8B4CA : 0xCC4A5162;
        float sc = 0.72F;
        int w = Math.round(font.width(hint) * sc) + 12;
        SilverUi.round(graphics, -w / 2, Math.round(y - 2.0F), w, 10, 5,
                SilverUi.alpha(dark ? 0xB80A0D16 : 0xC4F2EFEA, alpha));
        drawScaledCentered(graphics, font, hint, 0.0F, y + 0.5F, sc, SilverUi.alpha(col, alpha));
    }

    private static void drawMoonPhase(GuiGraphics graphics, float cx, float cy, float radius, float alpha, boolean dark) {
        var level = Minecraft.getInstance().level;
        int phase = level == null ? 0 : level.getMoonPhase();
        int moonColor = SilverUi.alpha(dark ? 0xFFEFE6D2 : 0xFFD9D0BE, alpha);
        SilverUi.blitTinted(graphics, MOON_TEX, cx - radius, cy - radius, radius * 2.0F, radius * 2.0F,
                0, 0, 256, 256, 256, 256, moonColor);
        if (phase != 0) {
            int shadeColor = SilverUi.alpha(dark ? 0xE00F0D18 : 0x705A5462, alpha);
            SilverUi.blitTinted(graphics, PHASE_TEX, cx - radius, cy - radius, radius * 2.0F, radius * 2.0F,
                    (phase % 4) * 128, (phase / 4) * 128, 128, 128, 512, 256, shadeColor);
        }
    }

    private static void drawItemCentered(GuiGraphics graphics, ItemStack stack, float cx, float cy, float scale, float tint) {
        if (stack == null || stack.isEmpty()) return;
        graphics.flush();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 40.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-8.0F, -8.0F, 0.0F);
        RenderSystem.setShaderColor(tint, tint, tint, 1.0F);
        graphics.renderFakeItem(stack, 0, 0);
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
    }

    private static float fitScale(Font font, String text, int maxWidth, float maxScale, float minScale) {
        int rawW = font.width(text);
        if (rawW <= 0) return maxScale;
        float needed = maxWidth / (float) rawW;
        return Mth.clamp(needed, minScale, maxScale);
    }

    private static void drawAutoFitCentered(GuiGraphics graphics, Font font, String text, float cx, float y,
                                            int maxWidth, float maxScale, float minScale, int color) {
        float sc = fitScale(font, text, maxWidth, maxScale, minScale);
        String shown = SilverUi.fit(font, text, Math.round(maxWidth / sc));
        drawScaledCentered(graphics, font, shown, cx, y, sc, color);
    }

    private static void drawScaledCentered(GuiGraphics graphics, Font font, String text, float cx, float y, float scale, int color) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx - font.width(text) * scale * 0.5F, y, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    private static void drawScaledLeft(GuiGraphics graphics, Font font, String text, float x, float y, float scale, int color) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    /** GPU smooth radial-gradient annular arc wedge via TRIANGLE_STRIP. */
    private static void fillAnnularArc(PoseStack pose, float cx, float cy, float innerR, float outerR,
                                       float startAngle, float endAngle, int segments, int innerColor, int outerColor) {
        if (segments < 2 || outerR <= innerR || Math.abs(endAngle - startAngle) < 1.0E-4F) return;
        float ia = ((innerColor >>> 24) & 0xFF) / 255.0F;
        float ir = ((innerColor >>> 16) & 0xFF) / 255.0F;
        float ig = ((innerColor >>> 8) & 0xFF) / 255.0F;
        float ib = (innerColor & 0xFF) / 255.0F;
        float oa = ((outerColor >>> 24) & 0xFF) / 255.0F;
        float or = ((outerColor >>> 16) & 0xFF) / 255.0F;
        float og = ((outerColor >>> 8) & 0xFF) / 255.0F;
        float ob = (outerColor & 0xFF) / 255.0F;

        Matrix4f matrix = pose.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= segments; i++) {
                float t = i / (float) segments;
                float a = Mth.lerp(t, startAngle, endAngle);
                float cos = Mth.cos(a);
                float sin = Mth.sin(a);
                buf.addVertex(matrix, cx + cos * innerR, cy + sin * innerR, 0.0F).setColor(ir, ig, ib, ia);
                buf.addVertex(matrix, cx + cos * outerR, cy + sin * outerR, 0.0F).setColor(or, og, ob, oa);
            }
            MeshData mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.enableCull();
        }
    }

    /** GPU crisp directional pointer triangle orbiting the hub perimeter. */
    private static void drawPointerChevron(PoseStack pose, float angle, float rBase, float rTip, float halfSpread, int color) {
        float a = ((color >>> 24) & 0xFF) / 255.0F;
        float r = ((color >>> 16) & 0xFF) / 255.0F;
        float g = ((color >>> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        Matrix4f matrix = pose.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            buf.addVertex(matrix, Mth.cos(angle) * rTip, Mth.sin(angle) * rTip, 0.0F).setColor(r, g, b, a);
            buf.addVertex(matrix, Mth.cos(angle - halfSpread) * rBase, Mth.sin(angle - halfSpread) * rBase, 0.0F).setColor(r, g, b, a * 0.85F);
            buf.addVertex(matrix, Mth.cos(angle + halfSpread) * rBase, Mth.sin(angle + halfSpread) * rBase, 0.0F).setColor(r, g, b, a * 0.85F);
            MeshData mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.enableCull();
        }
    }

    private SkillWheelRenderer() {}
}

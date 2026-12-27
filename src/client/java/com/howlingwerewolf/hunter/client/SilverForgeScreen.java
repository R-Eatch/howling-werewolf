/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.SilverForgeMenu;
import com.howlingwerewolf.hunter.gear.HunterAffix;
import com.howlingwerewolf.hunter.gear.HunterDataComponents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearData;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import com.howlingwerewolf.hunter.network.HunterForgeActionPacket;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Cinema-grade Silver-Oath Tempering Anvil GUI (404x236, crisp & zero-clip at every GUI scale):
 * - Rotating 256x256 anvil rune halo, 5-segment radial progress arc, and live durability bar + Tier 1+ Repair Kit button
 * - Staggered 3D horizontal card-flip reveal whenever affixes roll or reroll via Lunar Quench Dust
 * - Per-affix catalyst icon + count directly on each card with live dynamic cost-strip & green stat-diff preview
 * - Flying curved energy orb from clicked card -> pedestal shockwave ring -> 36-spark burst -> rising stat toast
 * - Radiant dual-pedestal Ascension Ceremony preview showing live T(n) -> T(n+1) texture, Durability & Base Stat jumps
 */
public final class SilverForgeScreen extends AbstractContainerScreen<SilverForgeMenu> {
    private static final int PANEL_W = 404;
    private static final int PANEL_H = 236;
    private static final int LEFT_X = 10, LEFT_Y = 32, LEFT_W = 108, LEFT_H = 196;
    private static final int STAGE_X = 124, STAGE_Y = 32, STAGE_W = 270, STAGE_H = 112;
    private static final int INV_PANEL_X = 124, INV_PANEL_Y = 148, INV_PANEL_W = 270, INV_PANEL_H = 82;

    private static final int CARD_W = 82, CARD_H = 66, CARD_GAP = 6, CARD_Y_OFFSET = 22;

    private static final class Spark {
        float x, y, vx, vy, life, maxLife, radius;
        int color;
    }

    private static final class ShockRing {
        float x, y, r, maxR, life, maxLife;
        int color;
    }

    private static final class EnergyOrb {
        float sx, sy, cx, cy, tx, ty, t, duration;
        int color;
        @Nullable Component arrivalToast;
    }

    private static final class FloatingToast {
        float x, y, life, maxLife;
        Component text;
        int color;
    }

    private final List<Spark> sparks = new ArrayList<>();
    private final List<ShockRing> rings = new ArrayList<>();
    private final List<EnergyOrb> orbs = new ArrayList<>();
    private final List<FloatingToast> toasts = new ArrayList<>();
    private final Random sparkRng = new Random(7711);
    private int displayedRevision;

    private final float[] cardHover = new float[3];
    private final float[] cardFlip = {1.0F, 1.0F, 1.0F};
    private float ascendHover;
    private float rerollHover;
    private float repairHover;
    private float forgeFlash;
    private int forgeFlashColor = SilverUi.SILVER_BRIGHT;
    private float runeAngle;
    private float displayedDurRatio = 1.0F;

    private int lastSeenProgress = -1;
    private int lastSeenDamage = -1;
    private @Nullable net.minecraft.world.item.Item lastSlottedItem;
    private int lastSentRevision = -1;
    private String lastChoicesSig = "";
    private long lastFrame = Util.getMillis();
    private long openedAt = Util.getMillis();

    private @Nullable HunterAffix hoveredChoice;
    private boolean hoveringReroll;
    private boolean hoveringRepair;
    private ItemStack hoveredTooltipStack = ItemStack.EMPTY;

    public SilverForgeScreen(SilverForgeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, PANEL_W, PANEL_H);
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        openedAt = Util.getMillis();
        addRenderableWidget(new SilverUi.ThemeToggle(leftPos + PANEL_W - 22, topPos + 6, this::rebuildWidgets));
    }

    private static int effectiveMaxTier(@Nullable HunterData hunter, @Nullable HunterGearKind kind) {
        if (kind == null) return HunterTier.MAX_TIER;
        if (hunter == null) return kind.maxTier();
        int maxRank = hunter.maxHunterTier();
        if (kind.isWeapon() && hunter.tier4WeaponsEnabled() && maxRank >= HunterTier.MAX_TIER) {
            return HunterTier.MAX_WEAPON_TIER;
        }
        return Math.min(kind.maxTier(), maxRank);
    }

    private void triggerCardFlip() {
        for (int i = 0; i < 3; i++) {
            cardFlip[i] = -i * 0.16F;
        }
    }

    private void spawnShockRing(float cx, float cy, float maxR, float duration, int color) {
        ShockRing ring = new ShockRing();
        ring.x = cx;
        ring.y = cy;
        ring.r = 6.0F;
        ring.maxR = maxR;
        ring.maxLife = duration;
        ring.life = duration;
        ring.color = color;
        rings.add(ring);
    }

    private void spawnToast(float x, float y, Component text, int color) {
        FloatingToast toast = new FloatingToast();
        toast.x = x;
        toast.y = y;
        toast.maxLife = 1.15F;
        toast.life = toast.maxLife;
        toast.text = text;
        toast.color = color;
        toasts.add(toast);
    }

    private void spawnEnergyOrb(float sx, float sy, float tx, float ty, int color, @Nullable Component toast) {
        EnergyOrb orb = new EnergyOrb();
        orb.sx = sx;
        orb.sy = sy;
        orb.tx = tx;
        orb.ty = ty;
        orb.cx = (sx + tx) * 0.5F;
        orb.cy = Math.min(sy, ty) - 34.0F;
        orb.t = 0.0F;
        orb.duration = 0.30F;
        orb.color = color;
        orb.arrivalToast = toast;
        orbs.add(orb);
    }

    private void spawnForgeBurst(float originX, float originY, int count, int primary, int secondary) {
        for (int i = 0; i < count; i++) {
            Spark sp = new Spark();
            float ang = sparkRng.nextFloat() * Mth.TWO_PI;
            float speed = 28.0F + sparkRng.nextFloat() * 58.0F;
            sp.x = originX + (sparkRng.nextFloat() - 0.5F) * 6.0F;
            sp.y = originY + (sparkRng.nextFloat() - 0.5F) * 6.0F;
            sp.vx = Mth.cos(ang) * speed;
            sp.vy = Mth.sin(ang) * speed - 14.0F;
            sp.maxLife = 0.62F + sparkRng.nextFloat() * 0.42F;
            sp.life = sp.maxLife;
            sp.radius = 0.95F + sparkRng.nextFloat() * 1.45F;
            sp.color = sparkRng.nextBoolean() ? primary : secondary;
            sparks.add(sp);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        SilverUi.Theme theme = SilverUi.theme();
        long now = Util.getMillis();
        float dtSec = Math.min(now - lastFrame, 80) / 1000.0F;
        float dtUi = dtSec / 0.085F;
        lastFrame = now;

        float openEase = SilverUi.smooth((now - openedAt) / 200.0F);
        forgeFlash = Math.max(0.0F, forgeFlash - dtSec * 1.45F);
        runeAngle += dtSec * (0.30F + forgeFlash * 2.8F);
        for (int i = 0; i < 3; i++) {
            if (cardFlip[i] < 1.0F) {
                cardFlip[i] = Math.min(1.0F, cardFlip[i] + dtSec / 0.34F);
            }
        }
        hoveredChoice = null;
        hoveringReroll = false;
        hoveringRepair = false;
        hoveredTooltipStack = ItemStack.EMPTY;

        int x = leftPos, y = topPos;

        // Ambient shadow pool & sleek dual-theme tablet frame
        SilverUi.pool(graphics, x + PANEL_W / 2F, y + PANEL_H / 2F + 6, PANEL_W * 0.55F, PANEL_H * 0.56F,
                SilverUi.alpha(theme.shadow(), 0.72F * openEase));
        SilverUi.card(graphics, x, y, PANEL_W, PANEL_H, 10, theme.top(), SilverUi.alpha(theme.line(), 0.90F));
        graphics.fillGradient(x + 1, y + 26, x + PANEL_W - 1, y + PANEL_H - 1, theme.top(), theme.bottom());
        SilverUi.enableScissor(graphics, x + 2, y + 27, x + PANEL_W - 2, y + PANEL_H - 2);
        SilverUi.glow(graphics, x + 64, y + 72, 112, SilverUi.alpha(theme.bloom(), 0.50F));
        graphics.disableScissor();

        // Cinema dark header band
        SilverUi.round(graphics, x, y, PANEL_W, 26, 10, SilverUi.BAND);
        graphics.fill(x, y + 16, x + PANEL_W, y + 26, SilverUi.BAND);
        graphics.fill(x + 1, y + 26, x + PANEL_W - 1, y + 27, SilverUi.alpha(SilverUi.SILVER_BRIGHT, 0.25F));
        SilverUi.text(graphics, font, title, x + 12, y + 9, SilverUi.BAND_TEXT);

        HunterData hunter = minecraft != null && minecraft.player != null
                ? HunterApi.get(minecraft.player).orElse(null) : null;
        if (hunter != null && hunter.isHunter()) {
            int badgeCol = hunter.hasDefeatedHunterAlpha() ? SilverUi.SOVEREIGN_CRIMSON
                    : hunter.getTierLevel() >= 3 ? SilverUi.GOLD_BRIGHT : SilverUi.SILVER_BRIGHT;
            Component badge = Component.translatable("screen.howlingwerewolf.hunter_forge.hunter_badge",
                    hunter.getTierLevel(), Component.translatable(hunter.titleTranslationKey()));
            SilverUi.text(graphics, font, badge, x + PANEL_W - 30 - font.width(badge), y + 9, badgeCol);
        }

        // Left pedestal card, right upper forge stage & lower inventory tablet
        int cardFill = SilverUi.alpha(theme.node(), 0.92F);
        int cardEdge = SilverUi.alpha(theme.line(), 0.85F);
        SilverUi.card(graphics, x + LEFT_X, y + LEFT_Y, LEFT_W, LEFT_H, 8, cardFill, cardEdge);
        SilverUi.card(graphics, x + STAGE_X, y + STAGE_Y, STAGE_W, STAGE_H, 8, cardFill, cardEdge);
        SilverUi.card(graphics, x + INV_PANEL_X, y + INV_PANEL_Y, INV_PANEL_W, INV_PANEL_H, 8, cardFill, cardEdge);

        // Recessed inventory & hotbar slots
        int invSlotCol = SilverUi.tint(0x528E9DB5, 0x52344666);
        int hotbarSlotCol = SilverUi.tint(0x6E8091AC, 0x6E3D5378);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = x + SilverForgeMenu.INV_X + col * 18 - 1;
                int sy = y + SilverForgeMenu.INV_Y + row * 18 - 1;
                SilverUi.round(graphics, sx, sy, 18, 18, 3, invSlotCol);
            }
        }
        for (int col = 0; col < 9; col++) {
            int sx = x + SilverForgeMenu.INV_X + col * 18 - 1;
            int sy = y + SilverForgeMenu.HOTBAR_Y - 1;
            SilverUi.round(graphics, sx, sy, 18, 18, 3, hotbarSlotCol);
        }

        renderPedestalStageAndInspector(graphics, theme, hunter, x + LEFT_X, y + LEFT_Y,
                x + STAGE_X, y + STAGE_Y, mouseX, mouseY, dtUi, dtSec, now);
    }

    private void renderPedestalStageAndInspector(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData hunter,
                                                 int leftX, int leftY, int stageX, int stageY,
                                                 int mouseX, int mouseY, float dtUi, float dtSec, long now) {
        ItemStack stack = menu.gearStack();
        float slotCx = leftPos + SilverForgeMenu.GEAR_SLOT_X + 8.0F;
        float slotCy = topPos + SilverForgeMenu.GEAR_SLOT_Y + 8.0F;

        boolean hasGear = !stack.isEmpty() && HunterForgeRules.isForgeable(stack);
        HunterGearKind kind = hasGear ? HunterGearKind.of(stack) : null;
        HunterGearData data = hasGear ? HunterForgeRules.getData(stack) : HunterGearData.EMPTY;
        boolean canRepair = hasGear && HunterForgeRules.canRepair(stack) && hunter != null && hunter.isHunter()
                && hunter.canUseEquipmentTier(data.tier());

        if (hasGear) {
            net.minecraft.world.item.Item curItem = stack.getItem();
            if (lastSlottedItem != null && lastSlottedItem != curItem) {
                // Direct gear swap inside slot: reset state without firing false reroll/ascend/repair VFX.
                lastSeenProgress = -1;
                lastSeenDamage = -1;
                lastChoicesSig = "";
            }
            lastSlottedItem = curItem;
            int progressHash = data.tier() * 10 + data.level();
            int curDmg = stack.getDamageValue();
            String sig = data.tier() + ":" + data.level() + ":" + data.pendingChoices();
            if (!sig.equals(lastChoicesSig)) {
                if (!lastChoicesSig.isEmpty() && progressHash == lastSeenProgress) {
                    // Reroll detected!
                    forgeFlash = 0.85F;
                    forgeFlashColor = SilverUi.AMETHYST_ACCENT;
                    spawnShockRing(slotCx, slotCy, 36.0F, 0.45F, SilverUi.AMETHYST_ACCENT);
                    spawnForgeBurst(stageX + STAGE_W * 0.5F, stageY + 54.0F, 24, SilverUi.AMETHYST_ACCENT, 0xFFE8D8FF);
                    spawnToast(stageX + STAGE_W * 0.5F, stageY + 46.0F,
                            Component.translatable("screen.howlingwerewolf.hunter_forge.toast_reroll"), SilverUi.AMETHYST_ACCENT);
                }
                triggerCardFlip();
                lastChoicesSig = sig;
            }
            if (lastSeenProgress >= 0 && progressHash > lastSeenProgress) {
                boolean ascended = (progressHash / 10) > (lastSeenProgress / 10);
                forgeFlash = 1.0F;
                forgeFlashColor = ascended ? SilverUi.GOLD_BRIGHT : SilverUi.SILVER_BRIGHT;
                spawnShockRing(slotCx, slotCy, ascended ? 48.0F : 36.0F, ascended ? 0.58F : 0.42F, forgeFlashColor);
                if (ascended) {
                    spawnShockRing(slotCx, slotCy, 32.0F, 0.36F, 0xFFFFFFFF);
                    spawnToast(slotCx, slotCy - 18.0F,
                            Component.translatable("screen.howlingwerewolf.hunter_forge.toast_ascend", data.tier()),
                            SilverUi.GOLD_BRIGHT);
                }
                spawnForgeBurst(slotCx, slotCy, ascended ? 40 : 28, forgeFlashColor, 0xFFFFFFFF);
            } else if (lastSeenDamage > 0 && curDmg == 0 && lastSeenProgress == progressHash) {
                // Repair completed!
                forgeFlash = 0.95F;
                forgeFlashColor = SilverUi.OK_GREEN;
                spawnShockRing(slotCx, slotCy, 40.0F, 0.48F, SilverUi.OK_GREEN);
                spawnForgeBurst(slotCx, slotCy, 28, SilverUi.GOLD_BRIGHT, SilverUi.OK_GREEN);
                spawnToast(slotCx, slotCy - 16.0F,
                        Component.translatable("screen.howlingwerewolf.hunter_forge.toast_repair"), SilverUi.OK_GREEN);
            }
            lastSeenProgress = progressHash;
            lastSeenDamage = curDmg;

            float targetDur = stack.getMaxDamage() > 0
                    ? Mth.clamp(1.0F - (float) curDmg / stack.getMaxDamage(), 0.0F, 1.0F) : 1.0F;
            displayedDurRatio = Mth.lerp(Math.min(1.0F, dtSec * 8.0F), displayedDurRatio, targetDur);
        } else {
            lastSeenProgress = -1;
            lastSeenDamage = -1;
            lastSlottedItem = null;
            lastChoicesSig = "";
            displayedDurRatio = 1.0F;
        }

        // Check repair button hover EARLY so the right-hand cost strip can preview Repair Cost seamlessly!
        int repairBtnX = leftX + 7;
        int repairBtnY = leftY + LEFT_H - 22;
        int repairBtnW = LEFT_W - 14;
        int repairBtnH = 17;
        if (canRepair) {
            hoveringRepair = mouseX >= repairBtnX && mouseX <= repairBtnX + repairBtnW
                    && mouseY >= repairBtnY && mouseY <= repairBtnY + repairBtnH;
        }

        // 1. Gear Pedestal Halo: rotating 256x256 anvil rune + 5-segment radial progress arc
        int pedestalColor = hasGear ? SilverUi.tierColor(data.tier(), theme) : theme.accent();
        if (forgeFlash > 0.05F) {
            pedestalColor = SilverUi.mix(pedestalColor, forgeFlashColor, forgeFlash);
        }
        SilverUi.glow(graphics, slotCx, slotCy, 28.0F + forgeFlash * 22.0F,
                SilverUi.alpha(pedestalColor, (hasGear ? 0.25F : 0.14F) + forgeFlash * 0.58F));
        SilverUi.anvilRune(graphics, slotCx, slotCy, 25.0F + forgeFlash * 3.5F, runeAngle,
                SilverUi.alpha(pedestalColor, hasGear ? 0.60F + forgeFlash * 0.35F : 0.28F));

        int maxSegs = hasGear ? data.maxLevelInTier() : 5;
        int levelFilled = hasGear ? data.level() : 0;
        if (maxSegs > 0) {
            float gapRad = maxSegs >= 7 ? 0.08F : 0.12F;
            for (int seg = 0; seg < maxSegs; seg++) {
                float aStart = -Mth.HALF_PI + seg * (Mth.TWO_PI / maxSegs) + gapRad;
                float aEnd = -Mth.HALF_PI + (seg + 1) * (Mth.TWO_PI / maxSegs) - gapRad;
                boolean lit = seg < levelFilled;
                int segCol = lit ? (data.isMaxLevelInTier() ? SilverUi.GOLD_BRIGHT : pedestalColor) : SilverUi.alpha(theme.line(), 0.55F);
                int sub = 5;
                for (int k = 0; k < sub; k++) {
                    float t0 = Mth.lerp(k / (float) sub, aStart, aEnd);
                    float t1 = Mth.lerp((k + 1) / (float) sub, aStart, aEnd);
                    float r = 17.5F;
                    SilverUi.line(graphics, slotCx + Mth.cos(t0) * r, slotCy + Mth.sin(t0) * r,
                            slotCx + Mth.cos(t1) * r, slotCy + Mth.sin(t1) * r, lit ? 1.85F : 0.9F, segCol);
                }
            }
        } else {
            // Tier 3 / Tier 4: unbroken radiant masterwork halo around the pedestal
            SilverUi.circle(graphics, slotCx, slotCy, 17.5F, 1.85F,
                    data.tier() >= 4 ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT);
        }
        SilverUi.card(graphics, Math.round(slotCx) - 12, Math.round(slotCy) - 12, 24, 24, 6,
                theme.bottom(), hasGear ? pedestalColor : theme.line());

        // 2. Render Right Stage (sets hoveredChoice & hoveringReroll)
        int effMaxTier = (hasGear && hunter != null) ? effectiveMaxTier(hunter, kind) : (kind != null ? kind.maxTier() : HunterTier.MAX_TIER);
        if (!hasGear) {
            int cx = stageX + STAGE_W / 2;
            SilverUi.anvilRune(graphics, cx, stageY + 56, 36.0F, -runeAngle * 0.5F, SilverUi.alpha(theme.line(), 0.28F));
            int ty = drawWrappedCentered(graphics, Component.translatable("screen.howlingwerewolf.hunter_forge.place_hint"),
                    cx, stageY + 34, STAGE_W - 24, theme.ink());
            drawWrappedCentered(graphics, Component.translatable("screen.howlingwerewolf.hunter_forge.place_sub"),
                    cx, ty + 6, STAGE_W - 24, theme.sub());
        } else if (hunter == null || !hunter.isHunter()) {
            drawWrappedCentered(graphics, Component.translatable("screen.howlingwerewolf.hunter_forge.not_hunter"),
                    stageX + STAGE_W / 2, stageY + 46, STAGE_W - 24, SilverUi.DANGER);
        } else if (data.isMaxLevelInTier() && data.tier() >= effMaxTier) {
            int cx = stageX + STAGE_W / 2;
            float pulse = 0.5F + 0.5F * Mth.sin(now / 340.0F);
            boolean t4 = data.tier() >= HunterTier.MAX_WEAPON_TIER;
            int glowCol = t4 ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT;
            SilverUi.glow(graphics, cx, stageY + 44, 46, SilverUi.alpha(glowCol, 0.24F + 0.12F * pulse));
            SilverUi.star(graphics, cx, stageY + 20, 1.30F, glowCol, pulse);
            int ty = drawWrappedCentered(graphics, Component.translatable(t4
                            ? "screen.howlingwerewolf.hunter_forge.maxed_t4"
                            : "screen.howlingwerewolf.hunter_forge.maxed"),
                    cx, stageY + 36, STAGE_W - 24, t4 ? SilverUi.SOVEREIGN_CRIMSON : theme.gold());
            drawWrappedCentered(graphics, Component.translatable(t4
                            ? "screen.howlingwerewolf.hunter_forge.maxed_t4_sub"
                            : "screen.howlingwerewolf.hunter_forge.maxed_sub"),
                    cx, ty + 5, STAGE_W - 24, theme.sub());
            if (hoveringRepair && canRepair) {
                renderCostStrip(graphics, theme, HunterForgeRules.repairCost(stack), stageX + 8, stageY + STAGE_H - 18,
                        mouseX, mouseY, Component.translatable("screen.howlingwerewolf.hunter_forge.repair_cost_tag"));
            }
        } else if (data.canAscend(kind) && data.tier() < effMaxTier) {
            renderAscensionCeremony(graphics, theme, hunter, stack, kind, data, stageX, stageY, mouseX, mouseY, dtUi, now);
        } else {
            renderEnhanceCards(graphics, theme, hunter, stack, data, stageX, stageY, mouseX, mouseY, dtUi);
        }

        // 3. Left Inspector: Tier Title, Dynamic Pips, Durability Bar, Forged Affixes, and Tier 1+ Repair Button
        if (hasGear) {
            int tierCol = SilverUi.tierColor(data.tier(), theme);
            SilverUi.centered(graphics, font, Component.literal("Tier " + data.tier()), leftX + LEFT_W / 2, leftY + 46, tierCol);
            String titleFit = SilverUi.fit(font, Component.translatable(data.hunterTier().translationKey()).getString(), LEFT_W - 10);
            SilverUi.centered(graphics, font, Component.literal(titleFit), leftX + LEFT_W / 2, leftY + 56, theme.sub());

            int py = leftY + 67;
            if (maxSegs > 0) {
                int gap = maxSegs >= 7 ? 2 : 3;
                int pipW = Math.max(7, (LEFT_W - 16 - (maxSegs - 1) * gap) / maxSegs);
                int totalW = maxSegs * pipW + (maxSegs - 1) * gap;
                int px = leftX + (LEFT_W - totalW) / 2;
                for (int i = 0; i < maxSegs; i++) {
                    int col = i < data.level()
                            ? (data.isMaxLevelInTier() ? theme.gold() : tierCol)
                            : SilverUi.alpha(theme.line(), 0.65F);
                    SilverUi.round(graphics, px + i * (pipW + gap), py, pipW, 4, 2, col);
                }
            } else {
                // Tier 3 / 4: full solid golden or crimson mastery bar
                SilverUi.round(graphics, leftX + 8, py, LEFT_W - 16, 4, 2, tierCol);
            }

            // Sleek live durability bar
            int barX = leftX + 8, barY = leftY + 75, barW = LEFT_W - 16;
            int curDur = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
            int durCol = displayedDurRatio > 0.55F ? SilverUi.OK_GREEN
                    : displayedDurRatio > 0.25F ? SilverUi.GOLD_BRIGHT : SilverUi.DANGER;
            SilverUi.round(graphics, barX, barY, barW, 4, 2, SilverUi.alpha(theme.line(), 0.62F));
            int fillW = Math.max(curDur > 0 ? 3 : 0, Math.round(barW * displayedDurRatio));
            if (fillW > 0) SilverUi.round(graphics, barX, barY, fillW, 4, 2, durCol);
            String durTxt = curDur + "/" + stack.getMaxDamage();
            SilverUi.centered(graphics, font, Component.literal(durTxt), leftX + LEFT_W / 2, leftY + 81,
                    stack.isDamaged() ? durCol : theme.faint());

            graphics.fill(leftX + 8, leftY + 91, leftX + LEFT_W - 8, leftY + 92, SilverUi.alpha(theme.line(), 0.55F));

            int ay = leftY + 95;
            int maxAffixLines = canRepair ? 6 : 7;
            SilverUi.text(graphics, font, Component.translatable("screen.howlingwerewolf.hunter_forge.affixes"),
                    leftX + 7, ay, theme.sub());
            ay += 11;

            if (data.affixes().isEmpty() && hoveredChoice == null) {
                SilverUi.text(graphics, font, Component.translatable("screen.howlingwerewolf.hunter_forge.none"),
                        leftX + 7, ay, theme.faint());
            } else {
                int drawn = 0;
                boolean hoveredListed = false;
                for (var entry : data.affixes().entrySet()) {
                    if (drawn >= maxAffixLines) break;
                    HunterAffix affix = entry.getKey();
                    int cur = entry.getValue();
                    boolean preview = (affix == hoveredChoice);
                    if (preview) hoveredListed = true;
                    String val = preview
                            ? affix.formatValue(cur) + "->" + affix.formatValue(Math.min(affix.maxRanks(), cur + 1))
                            : affix.formatValue(cur);
                    String line = SilverUi.fit(font, affix.displayName().getString() + " " + val, LEFT_W - 12);
                    SilverUi.text(graphics, font, line, leftX + 7, ay, preview ? SilverUi.OK_GREEN : theme.ink());
                    ay += 11;
                    drawn++;
                }
                if (hoveredChoice != null && !hoveredListed && drawn < maxAffixLines) {
                    String line = SilverUi.fit(font, "+ " + hoveredChoice.displayName().getString() + " "
                            + hoveredChoice.formatValue(1), LEFT_W - 12);
                    SilverUi.text(graphics, font, line, leftX + 7, ay, SilverUi.OK_GREEN);
                }
            }

            // Tier 1+ Repair Kit Action Button
            if (canRepair) {
                HunterForgeRules.ForgeCost repairCost = HunterForgeRules.repairCost(stack);
                boolean repairAfford = minecraft != null && minecraft.player != null
                        && HunterForgeRules.canAfford(minecraft.player, repairCost);
                repairHover = Mth.clamp(repairHover + (hoveringRepair && repairAfford ? dtUi : -dtUi), 0, 1);
                int rBg = repairAfford
                        ? SilverUi.mix(SilverUi.alpha(SilverUi.OK_GREEN, 0.25F), SilverUi.OK_GREEN, repairHover)
                        : SilverUi.alpha(theme.line(), 0.35F);
                int rEdge = repairAfford
                        ? SilverUi.mix(SilverUi.OK_GREEN, 0xFF9BFFBF, repairHover)
                        : SilverUi.alpha(SilverUi.DANGER, 0.55F);
                SilverUi.card(graphics, repairBtnX, repairBtnY, repairBtnW, repairBtnH, 6, rBg, rEdge);

                // Mini Repair Kit icon
                var pose = graphics.pose();
                pose.pushMatrix();
                pose.translate(repairBtnX + 4, repairBtnY + 2.5F);
                pose.scale(0.75F, 0.75F);
                graphics.item(new ItemStack(HunterItems.SILVER_REPAIR_KIT.get()), 0, 0);
                pose.popMatrix();

                Component rLabel = Component.translatable("screen.howlingwerewolf.hunter_forge.repair_btn");
                int labelCol = repairAfford ? (repairHover > 0.5F ? 0xFF0A1A10 : theme.ink()) : SilverUi.DANGER;
                SilverUi.text(graphics, font, SilverUi.fit(font, rLabel.getString(), repairBtnW - 22),
                        repairBtnX + 19, repairBtnY + 5, labelCol);
            }
        }

        // 4. Update & render shockwave rings, flying energy orbs, sparks, and floating toasts!
        updateAndDrawEffects(graphics, slotCx, slotCy, dtSec);
    }

    private void renderEnhanceCards(GuiGraphicsExtractor graphics, SilverUi.Theme theme, HunterData hunter,
                                    ItemStack stack, HunterGearData data,
                                    int stageX, int stageY, int mouseX, int mouseY, float dtUi) {
        boolean tierAllowed = hunter.canUseEquipmentTier(data.tier());
        Component header = Component.translatable("screen.howlingwerewolf.hunter_forge.pick_affix",
                data.level() + 1, data.maxLevelInTier());

        // Reroll Button (upper-right header) with Lunar Quench Dust icon & tier count
        HunterForgeRules.ForgeCost rCost = HunterForgeRules.rerollCost(data.tier());
        int dustNeed = rCost.materials().get(0).count();
        int dustHave = minecraft != null && minecraft.player != null
                ? HunterForgeRules.countItem(minecraft.player.getInventory(), HunterItems.LUNAR_QUENCH_DUST.get()) : 0;
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
        HunterGearKind kind = HunterGearKind.of(stack);
        boolean canReroll = kind != null && HunterForgeRules.eligibleAffixes(kind, data).size() > 3;
        boolean rerollAfford = tierAllowed && canReroll && (creative || dustHave >= dustNeed);
        Component rerollLbl = Component.translatable("screen.howlingwerewolf.hunter_forge.reroll_btn", dustNeed);
        int rerollW = Math.max(66, 20 + font.width(rerollLbl) + 8);
        int rerollH = 15;
        int rerollX = stageX + STAGE_W - 8 - rerollW;
        int rerollY = stageY + 3;

        if (!tierAllowed) {
            Component lock = Component.translatable("screen.howlingwerewolf.hunter_forge.tier_locked", data.tier());
            int lockX = stageX + STAGE_W - 9 - font.width(lock);
            SilverUi.text(graphics, font, SilverUi.fit(font, header.getString(), Math.max(40, lockX - (stageX + 9) - 8)),
                    stageX + 9, stageY + 6, theme.ink());
            SilverUi.text(graphics, font, lock, lockX, stageY + 6, SilverUi.DANGER);
        } else if (!canReroll) {
            SilverUi.text(graphics, font, SilverUi.fit(font, header.getString(), STAGE_W - 18),
                    stageX + 9, stageY + 6, theme.ink());
            hoveringReroll = false;
            rerollHover = Mth.clamp(rerollHover - dtUi, 0, 1);
        } else {
            SilverUi.text(graphics, font, SilverUi.fit(font, header.getString(), Math.max(40, rerollX - (stageX + 9) - 8)),
                    stageX + 9, stageY + 6, theme.ink());
            hoveringReroll = mouseX >= rerollX && mouseX <= rerollX + rerollW
                    && mouseY >= rerollY && mouseY <= rerollY + rerollH;
            rerollHover = Mth.clamp(rerollHover + (hoveringReroll && rerollAfford ? dtUi : -dtUi), 0, 1);
            int rrBg = rerollAfford
                    ? SilverUi.mix(SilverUi.alpha(SilverUi.AMETHYST_ACCENT, 0.22F), SilverUi.AMETHYST_ACCENT, rerollHover)
                    : SilverUi.alpha(theme.line(), 0.30F);
            int rrEdge = rerollAfford
                    ? SilverUi.mix(SilverUi.AMETHYST_ACCENT, 0xFFE5B8FF, rerollHover)
                    : SilverUi.alpha(theme.line(), 0.65F);
            SilverUi.card(graphics, rerollX, rerollY, rerollW, rerollH, 7, rrBg, rrEdge);

            ItemStack dustStack = new ItemStack(HunterItems.LUNAR_QUENCH_DUST.get());
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(rerollX + 4, rerollY + 1.5F);
            pose.scale(0.75F, 0.75F);
            graphics.item(dustStack, 0, 0);
            pose.popMatrix();
            if (hoveringReroll) hoveredTooltipStack = dustStack;

            int rrTextCol = rerollAfford ? (rerollHover > 0.5F ? 0xFFFFFFFF : theme.ink()) : SilverUi.DANGER;
            SilverUi.text(graphics, font, rerollLbl, rerollX + 19, rerollY + 4, rrTextCol);
        }

        List<HunterAffix> choices = data.pendingChoices();
        int startX = stageX + (STAGE_W - (CARD_W * 3 + CARD_GAP * 2)) / 2;
        int cardY = stageY + CARD_Y_OFFSET;
        Inventory inv = minecraft != null && minecraft.player != null ? minecraft.player.getInventory() : null;

        for (int i = 0; i < Math.min(3, choices.size()); i++) {
            int cx = startX + i * (CARD_W + CARD_GAP);
            HunterAffix affix = choices.get(i);
            HunterForgeRules.ForgeCost affixCost = HunterForgeRules.enhancementCost(data.tier(), data.level(), affix);
            boolean affordable = tierAllowed && minecraft != null && minecraft.player != null
                    && HunterForgeRules.canAfford(minecraft.player, affixCost);
            boolean inside = mouseX >= cx && mouseX <= cx + CARD_W && mouseY >= cardY && mouseY <= cardY + CARD_H;
            if (inside) hoveredChoice = affix;
            boolean hovered = affordable && inside;
            cardHover[i] = Mth.clamp(cardHover[i] + (hovered ? dtUi : -dtUi), 0, 1);

            float flip = Mth.clamp(cardFlip[i], 0.0F, 1.0F);
            float scaleX = Math.max(0.06F, Math.abs(Mth.cos((1.0F - flip) * Mth.PI)));
            boolean showBack = flip < 0.5F;
            int cy = cardY - Math.round(cardHover[i] * 3.0F);

            // Soft elevation shadow
            SilverUi.pool(graphics, cx + CARD_W / 2F, cardY + CARD_H + 2,
                    CARD_W * 0.46F * scaleX, 3.8F + cardHover[i] * 2.0F,
                    SilverUi.alpha(theme.shadow(), 0.28F + 0.26F * cardHover[i]));

            int accent = SilverUi.tierColor(data.tier(), theme);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(cx + CARD_W * 0.5F, cy + CARD_H * 0.5F);
            pose.scale(scaleX, 1.0F);
            pose.translate(-(cx + CARD_W * 0.5F), -(cy + CARD_H * 0.5F));

            if (showBack) {
                // Ornate Silver-Oath Card Back during first half of 3D flip
                SilverUi.card(graphics, cx, cy, CARD_W, CARD_H, 6, SilverUi.BAND, SilverUi.AMETHYST_ACCENT);
                SilverUi.anvilRune(graphics, cx + CARD_W * 0.5F, cy + CARD_H * 0.5F, 20.0F,
                        runeAngle * 2.2F + i, SilverUi.alpha(SilverUi.SILVER_BRIGHT, 0.72F));
            } else {
                int fill = SilverUi.mix(theme.top(), theme.cardHover(), cardHover[i]);
                int border = affordable
                        ? SilverUi.mix(theme.line(), SilverUi.SILVER_BRIGHT, cardHover[i])
                        : SilverUi.alpha(theme.line(), 0.72F);
                SilverUi.card(graphics, cx, cy, CARD_W, CARD_H, 6, fill, border);

                // Top accent bar
                graphics.fill(cx + 8, cy + 1, cx + CARD_W - 8, cy + 3,
                        affordable ? SilverUi.mix(accent, SilverUi.SILVER_BRIGHT, cardHover[i]) : theme.line());

                int curRank = data.rank(affix);
                SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font, affix.displayName().getString(), CARD_W - 6)),
                        cx + CARD_W / 2, cy + 6, theme.ink());
                SilverUi.centered(graphics, font, Component.literal(affix.formatValue(1)),
                        cx + CARD_W / 2, cy + 16, affordable ? accent : theme.faint());

                // Visual rank pips
                int maxR = affix.maxRanks();
                int pw = maxR > 6 ? 5 : 7, pGap = 2;
                int pipsW = maxR * pw + (maxR - 1) * pGap;
                int px = cx + (CARD_W - pipsW) / 2;
                int py = cy + 27;
                for (int r = 0; r < maxR; r++) {
                    int pc = r < curRank ? accent
                            : (r == curRank && hovered) ? SilverUi.OK_GREEN
                            : SilverUi.alpha(theme.line(), 0.65F);
                    graphics.fill(px + r * (pw + pGap), py, px + r * (pw + pGap) + pw, py + 3, pc);
                }

                // Per-affix catalyst micro-chip (icon + count)
                HunterForgeRules.MaterialCost cat = HunterForgeRules.catalystFor(affix, data.tier());
                int haveCat = inv != null ? HunterForgeRules.countItem(inv, cat.asItem()) : 0;
                boolean catOk = creative || haveCat >= cat.count();
                String catStr = "×" + cat.count();
                int catChipW = 14 + font.width(catStr) + 6;
                int catChipX = cx + (CARD_W - catChipW) / 2;
                int catChipY = cy + 33;
                SilverUi.round(graphics, catChipX, catChipY, catChipW, 13, 4,
                        SilverUi.alpha(catOk ? SilverUi.OK_GREEN : SilverUi.DANGER, 0.16F));
                pose.pushMatrix();
                pose.translate(catChipX + 2, catChipY + 1);
                pose.scale(0.68F, 0.68F);
                graphics.item(new ItemStack(cat.asItem()), 0, 0);
                pose.popMatrix();
                SilverUi.text(graphics, font, catStr, catChipX + 15, catChipY + 3, catOk ? SilverUi.OK_GREEN : SilverUi.DANGER);

                // Bottom micro pill CTA
                int btnW = CARD_W - 18, btnH = 13;
                int bx = cx + 9, by = cy + CARD_H - 16;
                int pillBg = affordable
                        ? SilverUi.mix(SilverUi.alpha(accent, 0.22F), accent, cardHover[i])
                        : SilverUi.alpha(theme.line(), 0.25F);
                SilverUi.round(graphics, bx, by, btnW, btnH, 6, pillBg);
                int labelCol = affordable
                        ? (cardHover[i] > 0.5F ? 0xFFFFFFFF : accent)
                        : theme.faint();
                SilverUi.centered(graphics, font, Component.translatable("screen.howlingwerewolf.hunter_forge.select"),
                        cx + CARD_W / 2, by + 3, labelCol);
            }
            pose.popMatrix();
        }

        // Dynamic bottom cost strip: Repair preview -> Reroll preview -> Hovered Affix cost -> Default choice 0 cost
        if (hoveringRepair && HunterForgeRules.canRepair(stack)) {
            renderCostStrip(graphics, theme, HunterForgeRules.repairCost(stack), stageX + 8, stageY + STAGE_H - 18,
                    mouseX, mouseY, Component.translatable("screen.howlingwerewolf.hunter_forge.repair_cost_tag"));
        } else if (hoveringReroll) {
            renderCostStrip(graphics, theme, rCost, stageX + 8, stageY + STAGE_H - 18,
                    mouseX, mouseY, Component.translatable("screen.howlingwerewolf.hunter_forge.reroll_cost_tag"));
        } else {
            HunterAffix costAffix = hoveredChoice != null ? hoveredChoice : (choices.isEmpty() ? null : choices.get(0));
            HunterForgeRules.ForgeCost shownCost = HunterForgeRules.enhancementCost(data.tier(), data.level(), costAffix);
            renderCostStrip(graphics, theme, shownCost, stageX + 8, stageY + STAGE_H - 18, mouseX, mouseY, null);
        }
    }

    private void renderAscensionCeremony(GuiGraphicsExtractor graphics, SilverUi.Theme theme, HunterData hunter,
                                         ItemStack currentStack, HunterGearKind kind, HunterGearData data,
                                         int stageX, int stageY, int mouseX, int mouseY, float dtUi, long now) {
        int nextTier = data.tier() + 1;
        HunterTier cur = data.hunterTier();
        HunterTier next = HunterTier.byGearTier(nextTier);
        HunterForgeRules.ForgeCost cost = HunterForgeRules.ascensionCost(data.tier());
        boolean hunterReady = hunter.canAscendEquipmentTo(nextTier, kind);
        boolean affordable = hunterReady && minecraft != null && minecraft.player != null
                && HunterForgeRules.canAfford(minecraft.player, cost);
        boolean toTier4 = nextTier >= HunterTier.MAX_WEAPON_TIER;

        int midX = stageX + STAGE_W / 2;
        float pulse = 0.5F + 0.5F * Mth.sin(now / 320.0F);
        int headlineCol = toTier4 ? SilverUi.SOVEREIGN_CRIMSON : theme.gold();
        SilverUi.centered(graphics, font, Component.translatable(toTier4
                        ? "screen.howlingwerewolf.hunter_forge.ascend_ready_t4"
                        : "screen.howlingwerewolf.hunter_forge.ascend_ready",
                nextTier, Component.translatable(next.translationKey())), midX, stageY + 6, headlineCol);

        ItemStack nextPreview = currentStack.copyWithCount(1);
        nextPreview.set(HunterDataComponents.HUNTER_GEAR.get(), data.ascended(List.of()));
        HunterForgeRules.syncDurabilityForTier(nextPreview, nextTier, true);

        int pedY = stageY + 20;
        int leftPedX = midX - 48;
        int rightPedX = midX + 26;

        SilverUi.card(graphics, leftPedX, pedY, 22, 22, 5, theme.bottom(), SilverUi.tierColor(data.tier(), theme));
        graphics.item(currentStack, leftPedX + 3, pedY + 3);
        if (mouseX >= leftPedX && mouseX <= leftPedX + 22 && mouseY >= pedY && mouseY <= pedY + 22) {
            hoveredTooltipStack = currentStack;
        }

        int nextHalo = toTier4 ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT;
        float arrowY = pedY + 11.0F;
        SilverUi.line(graphics, leftPedX + 26, arrowY, rightPedX - 5, arrowY, 1.4F,
                SilverUi.mix(toTier4 ? SilverUi.GOLD_BRIGHT : SilverUi.GOLD_ACCENT, nextHalo, pulse));
        SilverUi.line(graphics, rightPedX - 9, arrowY - 3.5F, rightPedX - 5, arrowY, 1.4F, nextHalo);
        SilverUi.line(graphics, rightPedX - 9, arrowY + 3.5F, rightPedX - 5, arrowY, 1.4F, nextHalo);

        SilverUi.glow(graphics, rightPedX + 11, pedY + 11, 20.0F + pulse * 4.0F, SilverUi.alpha(nextHalo, 0.36F + 0.14F * pulse));
        SilverUi.anvilRune(graphics, rightPedX + 11, pedY + 11, 17.0F, -runeAngle * 1.1F, SilverUi.alpha(nextHalo, 0.58F));
        SilverUi.card(graphics, rightPedX, pedY, 22, 22, 5, theme.bottom(), nextHalo);
        graphics.item(nextPreview, rightPedX + 3, pedY + 3);
        if (mouseX >= rightPedX && mouseX <= rightPedX + 22 && mouseY >= pedY && mouseY <= pedY + 22) {
            hoveredTooltipStack = nextPreview;
        }

        int curDur = HunterForgeRules.maxDurabilityFor(currentStack, data.tier());
        int nextDur = HunterForgeRules.maxDurabilityFor(currentStack, nextTier);
        Component durLine = Component.translatable("screen.howlingwerewolf.hunter_forge.durability_jump", curDur, nextDur);
        SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font, durLine.getString(), STAGE_W - 14)),
                midX, pedY + 25, SilverUi.OK_GREEN);

        Component statDiff = baseStatDiffLine(currentStack, cur, next);
        if (statDiff != null) {
            SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font, statDiff.getString(), STAGE_W - 14)),
                    midX, pedY + 35, theme.sub());
        }

        int btnW = 176, btnH = 20;
        int bx = midX - btnW / 2;
        int by = stageY + 67;
        boolean hovered = affordable && mouseX >= bx && mouseX <= bx + btnW && mouseY >= by && mouseY <= by + btnH;
        ascendHover = Mth.clamp(ascendHover + (hovered ? dtUi : -dtUi), 0, 1);

        if (affordable) {
            SilverUi.glow(graphics, midX, by + btnH / 2F, 42, SilverUi.alpha(nextHalo, 0.18F + 0.16F * ascendHover));
        }
        int bg = affordable
                ? SilverUi.mix(toTier4 ? 0xFFC23058 : SilverUi.GOLD_ACCENT, nextHalo, ascendHover)
                : SilverUi.alpha(theme.line(), 0.8F);
        SilverUi.round(graphics, bx, by, btnW, btnH, 10, bg);
        Component btnText = hunterReady
                ? Component.translatable(toTier4
                        ? "screen.howlingwerewolf.hunter_forge.ascend_button_t4"
                        : "screen.howlingwerewolf.hunter_forge.ascend_button", nextTier)
                : Component.translatable(toTier4
                        ? "screen.howlingwerewolf.hunter_forge.need_hunter_alpha"
                        : "screen.howlingwerewolf.hunter_forge.need_hunter_tier", nextTier);
        SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font, btnText.getString(), btnW - 10)),
                midX, by + 6, affordable ? (toTier4 ? 0xFFFFFFFF : 0xFF141108) : SilverUi.DANGER);

        if (hoveringRepair && HunterForgeRules.canRepair(currentStack)) {
            renderCostStrip(graphics, theme, HunterForgeRules.repairCost(currentStack), stageX + 8, stageY + STAGE_H - 18,
                    mouseX, mouseY, Component.translatable("screen.howlingwerewolf.hunter_forge.repair_cost_tag"));
        } else {
            renderCostStrip(graphics, theme, cost, stageX + 8, stageY + STAGE_H - 18, mouseX, mouseY, null);
        }
    }

    private @Nullable Component baseStatDiffLine(ItemStack stack, HunterTier cur, HunterTier next) {
        HunterGearKind kind = HunterGearKind.of(stack);
        if (kind == null) return null;
        return switch (kind) {
            case SWORD -> Component.translatable("screen.howlingwerewolf.hunter_forge.stat_sword",
                    trimZero((float) cur.swordBaseDamage()), trimZero((float) next.swordBaseDamage()),
                    Math.round(cur.swordWerewolfMultiplier() * 100), Math.round(next.swordWerewolfMultiplier() * 100));
            case CROSSBOW -> Component.translatable("screen.howlingwerewolf.hunter_forge.stat_crossbow",
                    Math.round(cur.crossbowDamageMultiplier() * 100), Math.round(next.crossbowDamageMultiplier() * 100),
                    cur.crossbowChargeTicks(), next.crossbowChargeTicks());
            case ARMOR -> {
                ArmorType type = HunterGearKind.armorType(stack);
                if (type == null) yield null;
                yield Component.translatable("screen.howlingwerewolf.hunter_forge.stat_armor",
                        cur.armorDefenseForSlot(type), next.armorDefenseForSlot(type),
                        trimZero(cur.armorToughnessPerPiece()), trimZero(next.armorToughnessPerPiece()));
            }
        };
    }

    private static String trimZero(float value) {
        if (Math.abs(value - Math.rint(value)) < 0.01F) return Integer.toString(Math.round(value));
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private void renderCostStrip(GuiGraphicsExtractor graphics, SilverUi.Theme theme, HunterForgeRules.ForgeCost cost,
                                 int x, int y, int mouseX, int mouseY, @Nullable Component modeTag) {
        if (minecraft == null || minecraft.player == null) return;
        Inventory inv = minecraft.player.getInventory();
        boolean creative = minecraft.player.getAbilities().instabuild;
        int maxStripW = STAGE_W - 16;
        int tailW = 0;
        if (modeTag != null) {
            tailW = font.width(modeTag) + 12;
        } else if (cost.xpLevels() > 0) {
            Component xpLabel = Component.translatable("screen.howlingwerewolf.hunter_forge.xp_cost", cost.xpLevels());
            tailW = font.width(xpLabel) + 12;
        }
        int fullW = tailW;
        for (HunterForgeRules.MaterialCost mat : cost.materials()) {
            int have = HunterForgeRules.countItem(inv, mat.asItem());
            String fullLbl = (have > 99 ? "99+" : Integer.toString(have)) + "/" + mat.count();
            fullW += 19 + font.width(fullLbl) + 3 + 4;
        }
        int cursor = x;
        boolean compact = cost.materials().size() >= 5 || fullW > maxStripW;
        int chipGap = compact ? 2 : 4;

        for (HunterForgeRules.MaterialCost mat : cost.materials()) {
            ItemStack icon = new ItemStack(mat.asItem());
            int have = HunterForgeRules.countItem(inv, mat.asItem());
            boolean ok = creative || have >= mat.count();
            String label = compact
                    ? Integer.toString(mat.count())
                    : (have > 99 ? "99+" : Integer.toString(have)) + "/" + mat.count();
            int chipW = (compact ? 17 : 19) + font.width(label) + 3;
            SilverUi.round(graphics, cursor - 1, y - 4, chipW, 17, 4, SilverUi.alpha(theme.line(), 0.25F));
            graphics.item(icon, cursor, y - 4);
            if (mouseX >= cursor - 1 && mouseX <= cursor + chipW && mouseY >= y - 4 && mouseY <= y + 13) {
                hoveredTooltipStack = icon;
            }
            SilverUi.text(graphics, font, label, cursor + (compact ? 16 : 17), y, ok ? SilverUi.OK_GREEN : SilverUi.DANGER);
            cursor += chipW + chipGap;
        }

        if (modeTag != null) {
            int tagW = font.width(modeTag) + 8;
            int tagX = Math.max(cursor, leftPos + STAGE_X + STAGE_W - 8 - tagW);
            SilverUi.round(graphics, tagX, y - 3, tagW, 15, 7, SilverUi.alpha(theme.accent(), 0.20F));
            SilverUi.text(graphics, font, modeTag, tagX + 4, y, theme.accent());
        } else if (cost.xpLevels() > 0) {
            boolean xpOk = creative || minecraft.player.experienceLevel >= cost.xpLevels();
            Component xpLabel = Component.translatable("screen.howlingwerewolf.hunter_forge.xp_cost", cost.xpLevels());
            int xpW = font.width(xpLabel) + 8;
            int xpX = Math.max(cursor, leftPos + STAGE_X + STAGE_W - 8 - xpW);
            SilverUi.round(graphics, xpX, y - 3, xpW, 15, 7, SilverUi.alpha(xpOk ? SilverUi.OK_GREEN : SilverUi.DANGER, 0.16F));
            SilverUi.text(graphics, font, xpLabel, xpX + 4, y, xpOk ? SilverUi.OK_GREEN : SilverUi.DANGER);
        }
    }

    private void updateAndDrawEffects(GuiGraphicsExtractor graphics, float slotCx, float slotCy, float dtSec) {
        // Shockwave rings
        Iterator<ShockRing> rIt = rings.iterator();
        while (rIt.hasNext()) {
            ShockRing ring = rIt.next();
            ring.life -= dtSec;
            if (ring.life <= 0.0F) {
                rIt.remove();
                continue;
            }
            float p = 1.0F - (ring.life / ring.maxLife);
            float radius = Mth.lerp(SilverUi.smooth(p), 6.0F, ring.maxR);
            float alpha = (1.0F - p) * 0.85F;
            SilverUi.ring(graphics, ring.x, ring.y, radius, SilverUi.alpha(ring.color, alpha));
        }

        // Curved flying energy orbs
        Iterator<EnergyOrb> oIt = orbs.iterator();
        while (oIt.hasNext()) {
            EnergyOrb orb = oIt.next();
            orb.t += dtSec / orb.duration;
            float u = Mth.clamp(orb.t, 0.0F, 1.0F);
            float inv = 1.0F - u;
            float ox = inv * inv * orb.sx + 2 * inv * u * orb.cx + u * u * orb.tx;
            float oy = inv * inv * orb.sy + 2 * inv * u * orb.cy + u * u * orb.ty;
            SilverUi.glow(graphics, ox, oy, 11.0F, SilverUi.alpha(orb.color, 0.65F));
            SilverUi.disc(graphics, ox, oy, 3.2F, 0xFFFFFFFF);
            if (sparkRng.nextFloat() < 0.75F) {
                Spark trail = new Spark();
                trail.x = ox;
                trail.y = oy;
                trail.vx = (sparkRng.nextFloat() - 0.5F) * 18.0F;
                trail.vy = (sparkRng.nextFloat() - 0.5F) * 18.0F;
                trail.maxLife = 0.28F;
                trail.life = trail.maxLife;
                trail.radius = 1.1F;
                trail.color = orb.color;
                sparks.add(trail);
            }
            if (orb.t >= 1.0F) {
                oIt.remove();
                spawnShockRing(slotCx, slotCy, 34.0F, 0.36F, orb.color);
                spawnForgeBurst(slotCx, slotCy, 18, orb.color, 0xFFFFFFFF);
                if (orb.arrivalToast != null) {
                    spawnToast(slotCx, slotCy - 18.0F, orb.arrivalToast, orb.color);
                }
            }
        }

        // Ember sparks
        Iterator<Spark> it = sparks.iterator();
        while (it.hasNext()) {
            Spark sp = it.next();
            sp.life -= dtSec;
            if (sp.life <= 0.0F) {
                it.remove();
                continue;
            }
            sp.x += sp.vx * dtSec;
            sp.y += sp.vy * dtSec;
            sp.vx *= (1.0F - 2.2F * dtSec);
            sp.vy = sp.vy * (1.0F - 1.8F * dtSec) + 28.0F * dtSec;
            float alpha = Mth.clamp(sp.life / sp.maxLife, 0.0F, 1.0F);
            SilverUi.disc(graphics, sp.x, sp.y, sp.radius * (0.4F + 0.6F * alpha), SilverUi.alpha(sp.color, alpha));
        }

        // Rising floating stat toasts
        Iterator<FloatingToast> tIt = toasts.iterator();
        while (tIt.hasNext()) {
            FloatingToast t = tIt.next();
            t.life -= dtSec;
            if (t.life <= 0.0F) {
                tIt.remove();
                continue;
            }
            float p = 1.0F - (t.life / t.maxLife);
            float ty = t.y - p * 22.0F;
            float alpha = p < 0.2F ? p / 0.2F : Mth.clamp((1.0F - p) / 0.45F, 0.0F, 1.0F);
            int tw = font.width(t.text);
            int tx = Math.round(t.x - tw * 0.5F);
            SilverUi.round(graphics, tx - 4, Math.round(ty) - 2, tw + 8, 12, 5, SilverUi.alpha(SilverUi.BAND, 0.78F * alpha));
            SilverUi.text(graphics, font, t.text, tx, Math.round(ty), SilverUi.alpha(t.color, alpha));
        }
    }

    private int drawWrappedCentered(GuiGraphicsExtractor graphics, Component text, int cx, int y, int maxWidth, int color) {
        for (FormattedCharSequence line : font.split(text, Math.max(24, maxWidth))) {
            graphics.text(font, line, cx - font.width(line) / 2, y, color, false);
            y += 10;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_LEFT && minecraft != null && minecraft.player != null) {
            ItemStack stack = menu.gearStack();
            HunterData hunter = HunterApi.get(minecraft.player).orElse(null);
            if (displayedRevision > 0 && displayedRevision == menu.offerRevision() && displayedRevision != lastSentRevision
                    && !stack.isEmpty() && HunterForgeRules.isForgeable(stack) && hunter != null && hunter.isHunter()) {
                HunterGearData data = HunterForgeRules.getData(stack);
                int leftX = leftPos + LEFT_X, leftY = topPos + LEFT_Y;
                int stageX = leftPos + STAGE_X, stageY = topPos + STAGE_Y;
                float slotCx = leftPos + SilverForgeMenu.GEAR_SLOT_X + 8.0F;
                float slotCy = topPos + SilverForgeMenu.GEAR_SLOT_Y + 8.0F;

                // 1. Tier 1+ Repair button click
                if (HunterForgeRules.canRepair(stack) && hunter.canUseEquipmentTier(data.tier())) {
                    int rx = leftX + 7, ry = leftY + LEFT_H - 22, rw = LEFT_W - 14, rh = 17;
                    if (mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + rh) {
                        if (HunterForgeRules.canAfford(minecraft.player, HunterForgeRules.repairCost(stack))) {
                            sendAction(HunterForgeActionPacket.Action.REPAIR, 0);
                        }
                        return true;
                    }
                }

                HunterGearKind kind = HunterGearKind.of(stack);
                int effMax = effectiveMaxTier(hunter, kind);
                if (!(data.isMaxLevelInTier() && data.tier() >= effMax)) {
                    if (data.canAscend(kind) && data.tier() < effMax) {
                        int btnW = 176, btnH = 20;
                        int bx = stageX + (STAGE_W - btnW) / 2;
                        int by = stageY + 67;
                        if (mouseX >= bx && mouseX <= bx + btnW && mouseY >= by && mouseY <= by + btnH) {
                            if (hunter.canAscendEquipmentTo(data.tier() + 1, kind)
                                    && HunterForgeRules.canAfford(minecraft.player, HunterForgeRules.ascensionCost(data.tier()))) {
                                sendAction(HunterForgeActionPacket.Action.ASCEND, 0);
                            }
                            return true;
                        }
                    } else if (!data.isMaxLevelInTier()) {
                        // 2. Reroll button click
                        if (HunterForgeRules.eligibleAffixes(kind, data).size() > 3) {
                            int dustNeed = HunterForgeRules.rerollCost(data.tier()).materials().get(0).count();
                            Component rerollLbl = Component.translatable("screen.howlingwerewolf.hunter_forge.reroll_btn", dustNeed);
                            int rerollW = Math.max(66, 20 + font.width(rerollLbl) + 8);
                            int rerollX = stageX + STAGE_W - 8 - rerollW;
                            int rerollY = stageY + 3;
                            if (mouseX >= rerollX && mouseX <= rerollX + rerollW && mouseY >= rerollY && mouseY <= rerollY + 15) {
                                if (hunter.canUseEquipmentTier(data.tier())
                                        && HunterForgeRules.canAfford(minecraft.player, HunterForgeRules.rerollCost(data.tier()))) {
                                    sendAction(HunterForgeActionPacket.Action.REROLL, 0);
                                }
                                return true;
                            }
                        }

                        // 3. Affix Card click (launches curved flying energy orb to gear pedestal!)
                        int startX = stageX + (STAGE_W - (CARD_W * 3 + CARD_GAP * 2)) / 2;
                        int cardY = stageY + CARD_Y_OFFSET;
                        for (int i = 0; i < Math.min(3, data.pendingChoices().size()); i++) {
                            int cx = startX + i * (CARD_W + CARD_GAP);
                            if (mouseX >= cx && mouseX <= cx + CARD_W && mouseY >= cardY && mouseY <= cardY + CARD_H) {
                                HunterAffix chosen = data.pendingChoices().get(i);
                                HunterForgeRules.ForgeCost cost = HunterForgeRules.enhancementCost(data.tier(), data.level(), chosen);
                                if (hunter.canUseEquipmentTier(data.tier()) && HunterForgeRules.canAfford(minecraft.player, cost)) {
                                    Component toast = Component.literal("+ ")
                                            .append(chosen.displayName())
                                            .append(" " + chosen.formatValue(1));
                                    spawnEnergyOrb(cx + CARD_W * 0.5F, cardY + CARD_H * 0.5F, slotCx, slotCy,
                                            SilverUi.tierColor(data.tier(), SilverUi.theme()), toast);
                                    sendAction(HunterForgeActionPacket.Action.ENHANCE, i);
                                }
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void sendAction(HunterForgeActionPacket.Action action, int choice) {
        lastSentRevision = displayedRevision;
        ClientPlayNetworking.send(new HunterForgeActionPacket(menu.containerId, displayedRevision, action, choice));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        displayedRevision = menu.offerRevision();
        if (!hoveredTooltipStack.isEmpty()) {
            graphics.setTooltipForNextFrame(font, hoveredTooltipStack, mouseX, mouseY);
        } else {
            extractTooltip(graphics, mouseX, mouseY);
        }
    }
}

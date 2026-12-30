/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.hunter.common.HunterPayment;
import com.howlingwerewolf.hunter.HunterRank;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.gear.HunterAffix;
import com.howlingwerewolf.hunter.gear.HunterDataComponents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearData;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import com.howlingwerewolf.hunter.network.UpgradeHunterSkillPacket;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import net.minecraft.util.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cinema-grade Silver-Oath Hunter Handbook opened via dedicated keybind (default Y).
 * Matches and expands upon the WerewolfProgressionScreen visual language:
 * - Full-bleed atmospheric canvas framed by sleek top & bottom cinema letterbox bands
 * - Live counter-rotating 256x256 Silver-Oath Astrolabe with mouse parallax & 64 radial mastery ticks
 * - Live mouse-tracking & drag-rotatable 3D Hunter preview wearing the player's actual Silverhide armor & weapons
 * - Dashed elliptical orbital tracks hosting spring-reveal breathing nodes (6 Gear nodes on Arsenal;
 *   3 Promotion Trials + 3 Tactical Skills on Trials & Skills) with dynamic focus hairlines & direct Cast pill
 * - 6-Chapter shadowed translucent Codex with smooth edge-fade scroll, interactive 3-step Trial flowchart,
 *   interactive 4-tier visual/stat comparator, live Reputation discount gauge, and live 3x3 Recipe grids
 */
public final class HunterHandbookScreen extends Screen {
    private static final String KEY = "screen.howlingwerewolf.hunter_handbook.";
    private static final int MIN_WIDTH = 560, MIN_HEIGHT = 320, COMFORT_WIDTH = 640, COMFORT_HEIGHT = 360;
    private static final int TOP_BAND = 28, THIN_BAND = 18, MARGIN = 12, NODE_RADIUS = 13, HEADER = 30;
    private static final int RING_TICKS = 64;
    private static final int GUIDE_HEADER = 50, GUIDE_FOOTER = 28, RECIPE_WIDTH = 104, TRIAL_RIBBON = 22, BULLET_INDENT = 9;

    private enum Page { ARSENAL, OATH_PATH, CODEX }
    private enum Mark { NONE, DOT, STAR }
    private record ArticleLine(FormattedCharSequence text, int color, int gap, int indent, Mark mark) {}

    private static Page lastPage = Page.ARSENAL;
    private static int codexChapter = 0;
    private static int codexItem = 0;
    private static int codexTrial = 0;
    private static int codexForgeTier = 3;

    private Page page = lastPage;
    private int selectedArsenalIndex = 4; // Default focus: Silver Sword
    private int selectedOathIndex = 3;    // Default focus: Hawkeye skill

    private final SilverUi.Backdrop backdrop = new SilverUi.Backdrop();
    private final List<TabButton> tabButtons = new ArrayList<>();
    private final List<OrbitNode> nodes = new ArrayList<>();
    private final List<TrialStepButton> trialButtons = new ArrayList<>();
    private final List<TierChipButton> tierButtons = new ArrayList<>();
    private final List<ArticleLine> article = new ArrayList<>();

    private @Nullable SilverUi.Pill castPill;
    private @Nullable SilverUi.Pill upgradePill;
    private @Nullable HunterSkill quotedSkill;
    private int quotedLevel;
    private boolean waitingForUpgrade;

    void onHunterSync() {
        waitingForUpgrade = false;
    }
    private List<HunterCodexBook.ShownRecipe> activeRecipes = List.of();
    private int recipeIndex;
    private ItemStack hoveredStack = ItemStack.EMPTY;

    private float uiScale = 1.0F;
    private int wide, tall, band, stageBottom, stageY, stageRadius, orbitX, orbitY, rowGap;
    private int railX, railWidth, cardX, cardY, cardWidth, cardHeight, figureWidth;
    private int articleX, articleY, articleWidth, articleHeight, articleLength;
    private float frameBlend, stageX = -1, scroll, scrollGoal, underlineX = -1, underlineW = 0, rotation = -22.0F;
    private boolean draggingFigure, draggingScroll;
    private long pageOpened = Util.getMillis(), lastFrame = pageOpened;
    private boolean builtForHunter;
    private @Nullable RemotePlayer previewFigure;

    public HunterHandbookScreen() {
        super(Component.translatable(KEY + "title"));
    }

    // ------------------------------------------------------------------ lifecycle & layout

    @Override
    protected void init() {
        clearWidgets();
        tabButtons.clear();
        nodes.clear();
        trialButtons.clear();
        tierButtons.clear();
        castPill = null;
        upgradePill = null;

        float fit = Math.min((float) width / MIN_WIDTH, (float) height / MIN_HEIGHT);
        uiScale = fit < 1 ? fit : Math.max(1, (int) Math.min((float) width / COMFORT_WIDTH, (float) height / COMFORT_HEIGHT));
        wide = Math.round(width / uiScale);
        tall = Math.round(height / uiScale);

        HunterData data = getData();
        builtForHunter = data != null && data.isHunter();
        pageOpened = Util.getMillis();
        layout(data);
        buildTopBar();

        if (page == Page.ARSENAL) {
            if (builtForHunter) buildArsenalNodes();
        } else if (page == Page.OATH_PATH) {
            if (builtForHunter) buildOathPathNodes();
        } else {
            buildCodex(data);
        }
        refreshActions();
    }

    private void layout(@Nullable HunterData data) {
        boolean isStage = page != Page.CODEX;
        if (isStage) {
            if (data != null && data.isHunter()) {
                band = page == Page.OATH_PATH ? 72 : 64;
            } else {
                band = 58;
            }
        } else {
            band = THIN_BAND;
        }
        stageBottom = tall - band;
        int stageHeight = stageBottom - TOP_BAND;

        if (isStage) {
            int room = stageHeight - HEADER - 14;
            stageRadius = Math.max(36, Math.min(room / 2 - 14, Math.round(wide * 0.168F)));
            stageY = TOP_BAND + HEADER + room / 2;
            int rows = 3;
            int maxSpan = Math.min(stageY - TOP_BAND - NODE_RADIUS - 10, stageBottom - stageY - NODE_RADIUS - 10);
            rowGap = Math.min(54, Math.max(30, maxSpan * 2 / (rows - 1)));
            orbitX = Math.max(stageRadius + 40, Math.round(wide * 0.236F));
            orbitY = rowGap * (rows - 1) / 2 + 36;
        } else {
            String shown = HunterCodexBook.CHAPTERS.get(codexChapter).id();
            railX = MARGIN;
            railWidth = Math.min(148, Math.round(wide * 0.25F));
            cardX = railX + railWidth + 12;
            cardY = TOP_BAND + 10;
            cardWidth = wide - MARGIN - cardX;
            cardHeight = stageBottom - 10 - cardY;

            boolean isTrials = shown.equals("trials");
            boolean isForge = shown.equals("forge");
            boolean isRep = shown.equals("reputation");
            boolean isItems = shown.equals("items");

            figureWidth = isTrials ? RECIPE_WIDTH + 6
                    : isItems ? RECIPE_WIDTH + 6
                    : isForge ? Math.min(156, Math.round(cardWidth * 0.395F))
                    : isRep ? Math.min(136, Math.round(cardWidth * 0.35F))
                    : 0;
            int ribbon = isTrials ? TRIAL_RIBBON : 0;
            int chips = isItems ? ((HunterCodexBook.ITEMS.size() + itemsPerRow() - 1) / itemsPerRow()) * 25 + 6 : 0;
            articleX = cardX + 16;
            articleY = cardY + GUIDE_HEADER + ribbon + chips;
            articleWidth = cardWidth - 38 - (figureWidth > 0 ? figureWidth + 10 : 0);
            articleHeight = Math.max(40, cardY + cardHeight - GUIDE_FOOTER - articleY);
        }
    }

    private int stageCenter() {
        return wide / 2;
    }

    private int itemsPerRow() {
        return Math.max(1, (cardWidth - 32) / 25);
    }

    private void buildTopBar() {
        record Entry(Page target, Component label) {}
        List<Entry> entries = List.of(
                new Entry(Page.ARSENAL, Component.translatable(KEY + "tab.arsenal")),
                new Entry(Page.OATH_PATH, Component.translatable(KEY + "tab.oath_path")),
                new Entry(Page.CODEX, Component.translatable(KEY + "tab.codex"))
        );
        int total = 0;
        for (Entry e : entries) total += font.width(e.label()) + 18;
        int room = Math.max(140, wide - MARGIN * 2 - 42 - 140);
        float squeeze = Math.min(1.0F, (float) room / Math.max(1, total));
        int x = wide - MARGIN - 36 - Math.round(total * squeeze);
        for (Entry e : entries) {
            int w = Math.round((font.width(e.label()) + 18) * squeeze);
            tabButtons.add(addRenderableWidget(new TabButton(x, 4, w, 20, e.label(), e.target())));
            x += w;
        }
        addRenderableWidget(new SilverUi.ThemeToggle(wide - MARGIN - 32, 7, this::rebuildWidgets));
        addRenderableWidget(new CloseButton(wide - MARGIN - 13, 4, 14, 20));
    }

    private void buildArsenalNodes() {
        // 6 Orbital Gear Nodes: Left Arc (Helm, Chest, Legs), Right Arc (Boots, Silver Sword, Silver Crossbow)
        record SlotSpec(Item item, @Nullable EquipmentSlot equipSlot, HunterGearKind kind) {}
        List<SlotSpec> specs = List.of(
                new SlotSpec(ModItems.SILVERHIDE_HELMET.get(), EquipmentSlot.HEAD, HunterGearKind.ARMOR),
                new SlotSpec(ModItems.SILVERHIDE_CHESTPLATE.get(), EquipmentSlot.CHEST, HunterGearKind.ARMOR),
                new SlotSpec(ModItems.SILVERHIDE_LEGGINGS.get(), EquipmentSlot.LEGS, HunterGearKind.ARMOR),
                new SlotSpec(ModItems.SILVERHIDE_BOOTS.get(), EquipmentSlot.FEET, HunterGearKind.ARMOR),
                new SlotSpec(ModItems.SILVER_SWORD.get(), null, HunterGearKind.SWORD),
                new SlotSpec(ModItems.HUNTER_CROSSBOW.get(), null, HunterGearKind.CROSSBOW)
        );
        for (int i = 0; i < specs.size(); i++) {
            SlotSpec sp = specs.get(i);
            nodes.add(addRenderableWidget(new OrbitNode(i, specs.size(), sp.item(), sp.equipSlot(), sp.kind(), null, null)));
        }
    }

    private void buildOathPathNodes() {
        // Left Arc: 3 Promotion Trials; Right Arc: 3 Tactical Skills
        HunterTrialType[] trials = HunterTrialType.values();
        HunterSkill[] skills = HunterSkill.values();
        for (int i = 0; i < 3; i++) {
            nodes.add(addRenderableWidget(new OrbitNode(i, 6, contractItemFor(trials[i]), null, null, trials[i], null)));
        }
        for (int i = 0; i < 3; i++) {
            nodes.add(addRenderableWidget(new OrbitNode(3 + i, 6, skillIconFor(skills[i]), null, null, null, skills[i])));
        }
        int right = wide - MARGIN;
        int top = stageBottom + 10;
        castPill = addRenderableWidget(new SilverUi.Pill(right - 88, top, 88, 20,
                Component.translatable(KEY + "skill.cast"), true, false, () -> {
            OrbitNode sel = selectedNode();
            if (sel != null && sel.skill != null) {
                HunterSkill chosen = sel.skill;
                onClose();
                if (chosen == HunterSkill.SILVER_SNARE) {
                    ClientSnareTarget.toggle();
                } else {
                    ClientPlayNetworking.send(new UseHunterSkillPacket(chosen));
                }
            }
        }));
        upgradePill = addRenderableWidget(new SilverUi.Pill(right - 88, top + 26, 88, 22,
                Component.translatable(KEY + "skill.upgrade", 2), true, true, () -> {
            OrbitNode sel = selectedNode();
            if (sel != null && sel.skill != null && sel.skill == quotedSkill && !waitingForUpgrade) {
                waitingForUpgrade = true;
                upgradePill.active = false;
                ClientPlayNetworking.send(new UpgradeHunterSkillPacket(quotedSkill, quotedLevel));
            }
        }));
    }

    private void buildCodex(@Nullable HunterData data) {
        List<HunterCodexBook.Chapter> chapters = HunterCodexBook.CHAPTERS;
        int railTop = TOP_BAND + 36;
        int step = Math.min(24, Math.max(15, (stageBottom - railTop - 8) / chapters.size()));
        for (int i = 0; i < chapters.size(); i++) {
            addRenderableWidget(new ChapterButton(i, railX, railTop + i * step, railWidth, step - 3));
        }

        int footerY = cardY + cardHeight - 21;
        int right = cardX + cardWidth - 14;
        if (codexChapter > 0) {
            Component prev = Component.literal("\u2039 ").append(Component.translatable(chapters.get(codexChapter - 1).titleKey()));
            addRenderableWidget(new GhostNavButton(cardX + 12, footerY, font.width(prev) + 12, 16, prev,
                    () -> openChapter(codexChapter - 1)));
        }
        if (codexChapter < chapters.size() - 1) {
            Component next = Component.translatable(chapters.get(codexChapter + 1).titleKey()).copy().append(" \u203A");
            int w = font.width(next) + 12;
            addRenderableWidget(new GhostNavButton(right - w, footerY, w, 16, next,
                    () -> openChapter(codexChapter + 1)));
        }

        String id = chapters.get(codexChapter).id();
        activeRecipes = List.of();
        SilverUi.Theme theme = SilverUi.theme();
        article.clear();

        switch (id) {
            case "awakening" -> {
                write(Component.translatable(KEY + "codex.awakening.lead"), theme.ink(), 8);
                writeBullet(Component.translatable(KEY + "codex.awakening.step1"), theme.sub(), 6);
                writeBullet(Component.translatable(KEY + "codex.awakening.step2"), theme.sub(), 7);
                write(Component.translatable(KEY + "codex.awakening.passives_heading"), theme.accent(), 4);
                writeBullet(Component.translatable(KEY + "codex.awakening.passive_immune"), theme.sub(), 4);
                writeBullet(Component.translatable(KEY + "codex.awakening.passive_edge"), theme.sub(), 4);
                writeBullet(Component.translatable(KEY + "codex.awakening.passive_dr"), theme.sub(), 4);
                writeBullet(Component.translatable(KEY + "codex.awakening.passive_fullmoon"), theme.sub(), 7);
                writeMarked(Component.translatable(KEY + "codex.awakening.warn"), SilverUi.DANGER, 4, Mark.STAR, 14);
            }
            case "trials" -> {
                buildCodexTrialRibbon();
                HunterTrialType t = HunterTrialType.values()[Mth.clamp(codexTrial, 0, 2)];
                boolean cleared = data != null && data.hasClearedTrial(t);
                boolean unlocked = isTrialUnlocked(data, t);
                Component state = Component.translatable(cleared ? KEY + "trial.state.cleared"
                        : unlocked ? KEY + "trial.state.ready" : KEY + "trial.state.locked");
                write(state, cleared ? SilverUi.OK_GREEN : unlocked ? theme.accent() : SilverUi.DANGER, 6);
                write(Component.translatable(KEY + "trial.unlocks", t.targetTier(),
                        Component.translatable(HunterRank.byLevel(t.targetTier()).translationKey())), theme.ink(), 7);
                writeBullet(Component.translatable(KEY + "trial." + t.id() + ".prereq"), theme.sub(), 6);
                writeBullet(Component.translatable(KEY + "trial." + t.id() + ".boss"), theme.ink(), 6);
                writeBullet(Component.translatable(KEY + "trial." + t.id() + ".reward"), theme.accent(), 7);
                write(Component.translatable(KEY + "trial.alpha_anvil.heading"), theme.gold(), 4);
                writeMarked(Component.translatable(KEY + "trial.alpha_anvil.body"),
                        data != null && data.hasDefeatedHunterAlpha() ? SilverUi.OK_GREEN : theme.sub(), 4, Mark.STAR, 14);
                activeRecipes = HunterCodexBook.recipes(contractItemFor(t));
                recipeIndex = 0;
            }
            case "skills" -> {
                write(Component.translatable(KEY + "codex.skills.lead"), theme.ink(), 8);
                KeyMapping[] keys = {HunterClientEvents.SKILL_HAWKEYE, HunterClientEvents.SKILL_SILVER_SNARE, HunterClientEvents.SKILL_MOON_JUDGMENT};
                HunterSkill[] skills = HunterSkill.values();
                for (int i = 0; i < skills.length; i++) {
                    HunterSkill s = skills[i];
                    boolean owned = data != null && data.hasSkill(s);
                    int lvl = owned ? data.getSkillLevel(s) : 1;
                    Component title = Component.translatable(s.translationKey()).copy()
                            .append(Component.literal("  ·  "))
                            .append(Component.translatable(KEY + "skill.tier_key", s.requiredTier(), keys[i].getTranslatedKeyMessage()));
                    if (owned) {
                        title = title.copy().append(Component.literal("  ·  "))
                                .append(Component.translatable(KEY + "skill.level_badge", lvl, HunterSkillRules.MAX_LEVEL));
                    }
                    write(title, owned ? SilverUi.tierColor(s.requiredTier(), theme) : theme.ink(), 2);
                    write(Component.translatable(KEY + "skill.timing", s.durationTicks(lvl) / 20, s.cooldownTicks(lvl) / 20), theme.faint(), 2);
                    write(skillStatsLine(s, lvl), theme.accent(), 3);
                    writeBullet(Component.translatable(s.translationKey() + ".desc"), theme.sub(), 3);
                    writeBullet(Component.translatable(s.translationKey() + ".guide",
                            keys[i].getTranslatedKeyMessage()), theme.ink(), 8);
                }
            }
            case "forge" -> {
                buildCodexTierChips();
                write(Component.translatable(KEY + "forge.intro_body"), theme.ink(), 8);
                writeMarked(Component.translatable(KEY + "codex.forge.tier3_note"), theme.gold(), 8, Mark.STAR, 14);
                for (HunterGearKind kind : List.of(HunterGearKind.SWORD, HunterGearKind.CROSSBOW, HunterGearKind.ARMOR)) {
                    String titleKey = switch (kind) {
                        case ARMOR -> KEY + "forge.col.armor";
                        case SWORD -> KEY + "forge.col.sword";
                        case CROSSBOW -> KEY + "forge.col.crossbow";
                    };
                    write(Component.translatable(titleKey), theme.accent(), 3);
                    for (HunterAffix a : HunterAffix.poolFor(kind)) {
                        writeBullet(Component.literal(a.displayName().getString() + "  " + a.formatValue(1) + " (×" + a.maxRanks() + ")"),
                                theme.sub(), 2);
                    }
                    article.add(new ArticleLine(FormattedCharSequence.EMPTY, theme.sub(), 4, 0, Mark.NONE));
                }
            }
            case "reputation" -> {
                write(Component.translatable(KEY + "siege.guide_title"), theme.ink(), 6);
                writeBullet(Component.translatable(KEY + "siege.guide_trigger"), theme.ink(), 6);
                writeBullet(Component.translatable(KEY + "siege.guide_rules"), theme.sub(), 6);
                writeBullet(Component.translatable(KEY + "siege.guide_rewards"), theme.accent(), 7);
                writeBullet(Component.translatable(KEY + "rep.shelves"), theme.sub(), 4);
            }
            case "items" -> {
                int perRow = itemsPerRow();
                for (int i = 0; i < HunterCodexBook.ITEMS.size(); i++) {
                    addRenderableWidget(new ItemChip(i, cardX + 16 + (i % perRow) * 25, cardY + GUIDE_HEADER + (i / perRow) * 25));
                }
                HunterCodexBook.ItemEntry entry = HunterCodexBook.ITEMS.get(Mth.clamp(codexItem, 0, HunterCodexBook.ITEMS.size() - 1));
                write(Component.translatable(KEY + "codex.items.lead"), theme.faint(), 6);
                write(new ItemStack(entry.item().get()).getHoverName(), theme.ink(), 5);
                write(Component.translatable(entry.descKey()), theme.sub(), 6);
                activeRecipes = HunterCodexBook.recipes(entry.item().get());
                recipeIndex = 0;
                if (activeRecipes.isEmpty()) {
                    write(Component.translatable(KEY + "codex.items.recipe_none"), theme.faint(), 2);
                }
            }
        }
        finishArticle();
    }

    private void buildCodexTrialRibbon() {
        HunterTrialType[] trials = HunterTrialType.values();
        int gap = 12;
        int avail = Math.max(120, cardWidth - 32 - gap * 2);
        int each = Math.min(116, avail / 3);
        int totalW = each * 3 + gap * 2;
        int x = cardX + 16 + Math.max(0, (cardWidth - 32 - totalW) / 2);
        int y = cardY + GUIDE_HEADER - 2;
        for (int i = 0; i < trials.length; i++) {
            trialButtons.add(addRenderableWidget(new TrialStepButton(i, x, y, each, 16, trials[i].displayName())));
            x += each + gap;
        }
    }

    private void buildCodexTierChips() {
        int figX = cardX + cardWidth - 14 - figureWidth;
        int count = HunterTier.MAX_WEAPON_TIER + 1;
        int chipW = Math.max(22, (figureWidth - (count - 1) * 3) / count);
        int totalW = chipW * count + (count - 1) * 3;
        int startX = figX + (figureWidth - totalW) / 2;
        int y = cardY + GUIDE_HEADER + 2;
        for (int t = 0; t <= HunterTier.MAX_WEAPON_TIER; t++) {
            tierButtons.add(addRenderableWidget(new TierChipButton(t, startX + t * (chipW + 3), y, chipW, 15)));
        }
    }

    private void switchPage(Page next) {
        if (page == next) return;
        page = next;
        lastPage = next;
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void openChapter(int idx) {
        codexChapter = Mth.clamp(idx, 0, HunterCodexBook.CHAPTERS.size() - 1);
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void openCodexTrial(int idx) {
        codexTrial = Mth.clamp(idx, 0, 2);
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void openCodexItem(int idx) {
        codexItem = Mth.clamp(idx, 0, HunterCodexBook.ITEMS.size() - 1);
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void selectNode(OrbitNode node) {
        if (page == Page.ARSENAL) selectedArsenalIndex = node.order;
        else if (page == Page.OATH_PATH) selectedOathIndex = node.order;
        refreshActions();
    }

    private @Nullable OrbitNode selectedNode() {
        int idx = page == Page.ARSENAL ? selectedArsenalIndex : selectedOathIndex;
        for (OrbitNode n : nodes) if (n.order == idx) return n;
        return nodes.isEmpty() ? null : nodes.get(0);
    }

    @Override
    public void tick() {
        HunterData data = getData();
        if ((data != null && data.isHunter()) != builtForHunter) {
            rebuildWidgets();
            return;
        }
        refreshActions();
    }

    private void refreshActions() {
        if (castPill == null) return;
        HunterData data = getData();
        OrbitNode sel = selectedNode();
        boolean show = page == Page.OATH_PATH && sel != null && sel.skill != null
                && data != null && data.isHunter() && data.skillsEnabled();
        castPill.visible = show;
        if (upgradePill != null) upgradePill.visible = show;
        if (show) {
            long now = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
            boolean owned = data.hasSkill(sel.skill);
            boolean ready = owned && (data.isNoCooldown() || now >= data.cooldownEnd(sel.skill));
            castPill.active = ready;
            castPill.gold(sel.skill == HunterSkill.MOON_JUDGMENT);

            if (upgradePill != null) {
                if (!owned) {
                    upgradePill.visible = false;
                } else {
                    int curLvl = data.getSkillLevel(sel.skill);
                    if (curLvl >= HunterSkillRules.MAX_LEVEL) {
                        upgradePill.setMessage(Component.translatable(KEY + "skill.maxed"));
                        upgradePill.active = false;
                        upgradePill.gold(true);
                    } else {
                        HunterPayment.Cost cost = HunterPayment.skillUpgradeCost(sel.skill, curLvl);
                        boolean canAfford = minecraft != null && minecraft.player != null
                                && HunterPayment.canAfford(minecraft.player, cost);
                        upgradePill.setMessage(Component.translatable(KEY + "skill.upgrade", curLvl + 1));
                        quotedSkill = sel.skill;
                        quotedLevel = curLvl;
                        upgradePill.active = canAfford && !waitingForUpgrade;
                        upgradePill.gold(canAfford);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ main frame render

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float lx = mouseX / uiScale;
        float ly = mouseY / uiScale;
        long now = Util.getMillis();
        frameBlend = 1.0F - (float) Math.exp(-Math.min(now - lastFrame, 100) / 88.0F);
        lastFrame = now;
        stageX = stageX < 0 ? stageCenter() : Mth.lerp(frameBlend, stageX, stageCenter());
        scroll = Mth.lerp(frameBlend, scroll, scrollGoal);

        SilverUi.Theme theme = SilverUi.theme();
        HunterData data = getData();
        hoveredStack = ItemStack.EMPTY;

        boolean hoverThemeToggle = false;
        graphics.pose().pushMatrix();
        graphics.pose().scale(uiScale, uiScale);
        try {
            backdrop.draw(graphics, theme, wide, tall,
                    page == Page.CODEX ? cardX + cardWidth * 0.5F : stageX,
                    page == Page.CODEX ? cardY + cardHeight * 0.45F : stageY, lx, ly);

            if (page == Page.CODEX) {
                drawCodex(graphics, theme, data, lx, ly);
                drawArticle(graphics, theme);
            } else {
                drawTierStageBackdrop(graphics, theme, data, now);
                drawAstrolabeAndFigure(graphics, theme, data, lx, ly, now);
                drawOrbitalStage(graphics, theme, data, now);
            }

            drawCinemaBands(graphics, theme, data, lx, ly, now);
            super.extractRenderState(graphics, Math.round(lx), Math.round(ly), partialTick);

            for (var child : children()) {
                if (child instanceof SilverUi.ThemeToggle toggle && toggle.isHovered()) {
                    hoverThemeToggle = true;
                    break;
                }
            }
        } finally {
            graphics.pose().popMatrix();
        }
        // Render tooltips in unscaled screen coordinates so vanilla edge-clamping never clips off-screen.
        if (!hoveredStack.isEmpty()) {
            graphics.setTooltipForNextFrame(font, hoveredStack, mouseX, mouseY);
        } else if (hoverThemeToggle) {
            graphics.setTooltipForNextFrame(font.split(Component.translatable("screen.howlingwerewolf.theme"), 160),
                    mouseX, mouseY);
        }
    }

    // ------------------------------------------------------------------ Tier-Evolving Main Stage & Astrolabe

    /**
     * Renders distinct Tier 0 -> Tier 3 architectural framing, atmosphere, and sacred emblems
     * so each Hunter rank transforms the Arsenal & Oath stage into a progressively more prestigious vista.
     */
    private void drawTierStageBackdrop(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data, long now) {
        int tier = data != null && data.isHunter() ? data.getTierLevel() : 0;
        float time = now / 1000.0F;
        float intro = SilverUi.smooth((now - pageOpened) / 360.0F);
        int x0 = MARGIN + 2, x1 = wide - MARGIN - 2;
        int y0 = TOP_BAND + 8, y1 = stageBottom - 8;

        int tierAccent = SilverUi.tierColor(tier, theme);
        // Subtle tier-specific atmospheric vignette behind the stage
        if (tier == 1) {
            // Woodland moonlight teal-silver undertone
            SilverUi.glow(graphics, stageX, stageY, wide * 0.42F,
                    SilverUi.alpha(SilverUi.tint(0xFF2FA89B, 0xFF39C9B8), SilverUi.tint(0.11F, 0.16F) * intro));
        } else if (tier == 2) {
            // Royal astral amethyst-sapphire twin glow
            SilverUi.glow(graphics, stageX - stageRadius * 0.85F, stageY, wide * 0.34F,
                    SilverUi.alpha(SilverUi.AMETHYST_ACCENT, SilverUi.tint(0.12F, 0.18F) * intro));
            SilverUi.glow(graphics, stageX + stageRadius * 0.85F, stageY, wide * 0.34F,
                    SilverUi.alpha(SilverUi.SILVER_BRIGHT, SilverUi.tint(0.10F, 0.16F) * intro));
        } else if (tier >= 3) {
            boolean crowned = data != null && data.hasDefeatedHunterAlpha();
            // Sovereign Eclipse Gold & Crimson/Lunar Violet imperial aura
            SilverUi.glow(graphics, stageX, stageY, wide * 0.48F,
                    SilverUi.alpha(crowned ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT,
                            SilverUi.tint(0.15F, 0.22F) * intro));
            SilverUi.glow(graphics, stageX, stageY - stageRadius * 0.35F, stageRadius * 1.9F,
                    SilverUi.alpha(crowned ? SilverUi.GOLD_BRIGHT : SilverUi.AMETHYST_ACCENT,
                            SilverUi.tint(0.10F, 0.16F) * intro));
        }

        // Tier-evolving corner filigree brackets framing the main viewport
        int bracketCol = SilverUi.alpha(tierAccent, (0.34F + tier * 0.14F) * intro);
        int len = 14 + tier * 5;
        float weight = tier >= 2 ? 1.25F : 0.9F;
        int[][] corners = {{x0, y0, 1, 1}, {x1, y0, -1, 1}, {x0, y1, 1, -1}, {x1, y1, -1, -1}};
        for (int[] c : corners) {
            int cx = c[0], cy = c[1], sx = c[2], sy = c[3];
            SilverUi.line(graphics, cx, cy, cx + sx * len, cy, weight, bracketCol);
            SilverUi.line(graphics, cx, cy, cx, cy + sy * len, weight, bracketCol);
            if (tier >= 1) {
                // Tier 1+: riveted inner double-bracket & silver pin
                SilverUi.line(graphics, cx + sx * 4, cy + sy * 4, cx + sx * (len - 4), cy + sy * 4, 0.7F,
                        SilverUi.alpha(bracketCol, 0.65F));
                SilverUi.line(graphics, cx + sx * 4, cy + sy * 4, cx + sx * 4, cy + sy * (len - 4), 0.7F,
                        SilverUi.alpha(bracketCol, 0.65F));
                SilverUi.disc(graphics, cx + sx * 4.0F, cy + sy * 4.0F, 1.45F, bracketCol);
            }
            if (tier >= 2) {
                // Tier 2+: diagonal heraldic chamfer & twin corner gleam
                SilverUi.line(graphics, cx + sx * len, cy, cx + sx * (len + 6), cy + sy * 6, 0.85F,
                        SilverUi.alpha(tierAccent, 0.55F * intro));
                SilverUi.line(graphics, cx, cy + sy * len, cx + sx * 6, cy + sy * (len + 6), 0.85F,
                        SilverUi.alpha(tierAccent, 0.55F * intro));
            }
            if (tier >= 3) {
                // Tier 3: pulsing celestial stars anchoring all 4 imperial corners
                float pulse = 0.5F + 0.5F * Mth.sin(time * 2.2F + (sx + sy));
                SilverUi.star(graphics, cx + sx * 4.5F, cy + sy * 4.5F, 0.62F * intro, SilverUi.GOLD_BRIGHT, pulse);
            }
        }

        // Tier 3 ascendant golden embers rising gracefully behind the central astrolabe
        if (tier >= 3 && intro > 0.25F) {
            for (int i = 0; i < 14; i++) {
                float phase = ((time * (0.22F + (i % 4) * 0.05F) + i * 0.37F) % 1.0F);
                float ex = stageX + Mth.sin(i * 2.13F + time * 0.7F) * (stageRadius * 1.15F);
                float ey = (stageY + stageRadius * 0.95F) - phase * (stageRadius * 2.15F);
                float ea = Mth.sin(phase * Mth.PI) * 0.65F * intro;
                int ec = (i % 3 == 0) ? SilverUi.SILVER_BRIGHT : SilverUi.GOLD_BRIGHT;
                SilverUi.disc(graphics, ex, ey, 0.9F + (i % 2) * 0.55F, SilverUi.alpha(ec, ea));
            }
        }
    }

    private void drawAstrolabeAndFigure(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data,
                                        float mouseX, float mouseY, long now) {
        float time = now / 1000.0F;
        float elapsed = Math.max(0.0F, (float) (now - pageOpened));
        float radialBloom = SilverUi.settle(elapsed / 420.0F);
        float bloomScale = Mth.lerp(radialBloom, 0.16F, 1.0F);
        float bloomAlpha = SilverUi.smooth(elapsed / 260.0F);

        float shiftX = (mouseX - stageX) * -0.008F;
        float shiftY = (mouseY - stageY) * -0.008F;
        float cx = stageX + shiftX;
        float cy = stageY + shiftY;
        int tier = data != null && data.isHunter() ? data.getTierLevel() : 0;
        int primaryColor = SilverUi.tierColor(tier, theme);
        int secondaryColor = tier >= 3 ? SilverUi.SILVER_BRIGHT : (tier == 2 ? SilverUi.GOLD_BRIGHT : theme.gold());

        // Expanding central burst ring on screen open / tab switch
        if (elapsed < 560.0F) {
            float wave = elapsed / 560.0F;
            float waveR = Mth.lerp(SilverUi.smooth(wave), stageRadius * 0.35F, orbitX * 1.04F);
            SilverUi.circle(graphics, stageX, stageY, waveR, 1.1F,
                    SilverUi.alpha(primaryColor, (1.0F - wave) * 0.42F));
        }

        float rScaled = stageRadius * bloomScale;

        // Tier 3 rotating coronal eclipse rays behind the astrolabe
        if (tier >= 3) {
            int rays = 12;
            for (int i = 0; i < rays; i++) {
                float a = time * 0.14F + i * (Mth.TWO_PI / rays);
                float rIn = rScaled * 0.72F;
                float rOut = rScaled * (1.36F + 0.12F * Mth.sin(time * 1.8F + i * 1.3F));
                SilverUi.line(graphics,
                        cx + Mth.cos(a) * rIn, cy + Mth.sin(a) * rIn,
                        cx + Mth.cos(a) * rOut, cy + Mth.sin(a) * rOut,
                        (i % 2 == 0) ? 1.35F : 0.75F,
                        SilverUi.alpha(SilverUi.GOLD_BRIGHT, ((i % 2 == 0) ? 0.32F : 0.16F) * bloomAlpha));
            }
        }

        // Tier 2+ sacred 8-point astral octagram inscribed behind the Hunter
        if (tier >= 2) {
            float octR = rScaled * 0.96F;
            int octCol = SilverUi.alpha(tier >= 3 ? SilverUi.GOLD_BRIGHT : SilverUi.AMETHYST_ACCENT,
                    SilverUi.tint(0.28F, 0.42F) * bloomAlpha);
            for (int sq = 0; sq < 2; sq++) {
                float baseA = time * (sq == 0 ? 0.11F : -0.11F) + sq * (Mth.PI / 4.0F);
                for (int k = 0; k < 4; k++) {
                    float a0 = baseA + k * Mth.HALF_PI;
                    float a1 = baseA + (k + 1) * Mth.HALF_PI;
                    SilverUi.line(graphics,
                            cx + Mth.cos(a0) * octR, cy + Mth.sin(a0) * octR,
                            cx + Mth.cos(a1) * octR, cy + Mth.sin(a1) * octR,
                            0.85F, octCol);
                }
            }
        } else if (tier == 1) {
            // Tier 1: 6 crisp woodland silver compass spokes
            int spokeCol = SilverUi.alpha(theme.accent(), 0.24F * bloomAlpha);
            for (int k = 0; k < 6; k++) {
                float a = time * 0.05F + k * (Mth.TWO_PI / 6.0F);
                SilverUi.line(graphics,
                        cx + Mth.cos(a) * rScaled * 0.50F, cy + Mth.sin(a) * rScaled * 0.50F,
                        cx + Mth.cos(a) * rScaled * 1.02F, cy + Mth.sin(a) * rScaled * 1.02F,
                        0.75F, spokeCol);
            }
        }

        // Luminous atmospheric halo & tier-weighted counter-rotating Silver-Oath Astrolabe
        SilverUi.glow(graphics, cx, cy, rScaled * (1.38F + tier * 0.08F),
                SilverUi.alpha(primaryColor, SilverUi.tint(0.16F + tier * 0.02F, 0.24F + tier * 0.03F) * bloomAlpha));
        SilverUi.disc(graphics, cx, cy, rScaled * 0.88F,
                SilverUi.alpha(theme.node(), SilverUi.tint(0.50F, 0.34F) * bloomAlpha));
        if (tier == 0) {
            // Tier 0: single humble forged-silver ring
            SilverUi.astrolabe(graphics, cx, cy, rScaled * 1.02F, time * 0.7F,
                    SilverUi.alpha(primaryColor, SilverUi.tint(0.56F, 0.68F) * bloomAlpha),
                    SilverUi.alpha(theme.line(), SilverUi.tint(0.22F, 0.30F) * bloomAlpha));
        } else {
            SilverUi.astrolabe(graphics, cx, cy, rScaled * 1.06F, time * (1.0F + tier * 0.14F),
                    SilverUi.alpha(primaryColor, SilverUi.tint(0.76F, 0.90F) * bloomAlpha),
                    SilverUi.alpha(secondaryColor, SilverUi.tint(0.54F, 0.74F) * bloomAlpha));
            if (tier >= 3) {
                // Tier 3: outer crown halo ring & zenith eclipse star
                SilverUi.circle(graphics, cx, cy, rScaled * 1.15F, 1.1F,
                        SilverUi.alpha(SilverUi.GOLD_BRIGHT, 0.48F * bloomAlpha));
                float pulse = 0.5F + 0.5F * Mth.sin(time * 2.8F);
                SilverUi.star(graphics, cx, cy - rScaled * 1.15F, 0.85F * bloomAlpha, SilverUi.GOLD_BRIGHT, pulse);
            }
        }

        // 64 Precision Radial Mastery Ticks sweeping radially open from 12 o'clock
        float progress = 0.0F;
        if (data != null && data.isHunter()) {
            if (page == Page.ARSENAL) {
                progress = totalGearMasterySteps() / 122.0F;
            } else {
                int trialsCleared = Integer.bitCount(data.getClearedTrialsMask() & 0b111) + (data.hasDefeatedHunterAlpha() ? 1 : 0);
                progress = (trialsCleared + data.getReputationLevel()) / (4.0F + HunterData.MAX_REPUTATION);
            }
        }
        int lit = Math.round(Mth.clamp(progress, 0.0F, 1.0F) * RING_TICKS);
        float ringR = (stageRadius + 8.5F) * Mth.lerp(bloomScale, 0.45F, 1.0F);
        int visibleTicks = Math.min(RING_TICKS, Math.round(SilverUi.smooth(elapsed / 460.0F) * RING_TICKS));
        for (int i = 0; i < visibleTicks; i++) {
            float angle = i * Mth.TWO_PI / RING_TICKS - Mth.HALF_PI;
            float cos = Mth.cos(angle), sin = Mth.sin(angle);
            boolean on = i < lit;
            boolean cardinal = (i % 16 == 0);
            float inner = ringR;
            float outer = ringR + (on ? (cardinal ? 6.8F : 4.9F) : (cardinal ? 4.0F : 2.6F));
            int tickCol = on ? primaryColor : SilverUi.alpha(theme.line(), 0.85F);
            SilverUi.line(graphics, stageX + cos * inner, stageY + sin * inner,
                    stageX + cos * outer, stageY + sin * outer, on ? 1.45F : 0.8F, SilverUi.alpha(tickCol, bloomAlpha));
        }

        // Soft contact shadow pool & live mouse-tracking 3D Hunter
        float feet = stageY + stageRadius * 0.86F;
        SilverUi.pool(graphics, stageX, feet, stageRadius * 0.58F * bloomScale, stageRadius * 0.11F,
                SilverUi.alpha(theme.shadow(), bloomAlpha));
        drawPreviewHunter(graphics, stageX, feet, stageRadius * Mth.lerp(bloomAlpha, 0.82F, 1.0F), mouseX, mouseY);
    }

    private void drawPreviewHunter(GuiGraphicsExtractor graphics, float x, float feet, float radius, float mouseX, float mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            previewFigure = null;
            return;
        }
        if (previewFigure == null || previewFigure.level() != mc.level) {
            previewFigure = new RemotePlayer(mc.level, mc.player.getGameProfile()) {
                @Override public boolean isSpectator() { return false; }
                @Override public boolean isCreative() { return false; }
                @Override public PlayerSkin getSkin() {
                    return mc.player != null ? mc.player.getSkin() : super.getSkin();
                }
                @Override public boolean isModelPartShown(PlayerModelPart part) {
                    return mc.player != null && mc.player.isModelPartShown(part);
                }
            };
            // This GUI-only player never spawns. 26.3 requires a nonzero ID for equipment rendering.
            previewFigure.setId(-1);
        }
        RemotePlayer fig = previewFigure;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            fig.setItemSlot(slot, mc.player.getItemBySlot(slot));
        }
        fig.tickCount = mc.player.tickCount;

        float size = radius * 1.72F / 2.25F;
        float horizontal = (float) Math.atan((x - mouseX) / 92.0);
        float vertical = (float) Math.atan((feet - size - mouseY) / 120.0);
        fig.yBodyRot = fig.yBodyRotO = 180.0F + rotation + horizontal * 12.0F;
        fig.setYRot(180.0F + rotation + horizontal * 30.0F);
        fig.setXRot(-vertical * 14.0F);
        fig.yHeadRot = fig.yHeadRotO = fig.getYRot();
        fig.xRotO = fig.getXRot();

        Quaternionf camera = new Quaternionf().rotateX(4.0F * Mth.DEG_TO_RAD);
        Quaternionf poseRot = new Quaternionf().rotateZ(Mth.PI).mul(camera);
        int x0 = Math.round(x - radius - 54), x1 = Math.round(x + radius + 54);
        SilverUi.enableScissor(graphics, x0, TOP_BAND, x1, stageBottom);
        try {
            // Picture-in-picture bounds do not inherit the handbook's 2D pose scale.
            SilverUi.entity(graphics, fig, size * uiScale, x * uiScale, feet * uiScale, poseRot, camera);
        } finally {
            graphics.disableScissor();
        }
    }

    private void drawOrbitalStage(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data, long now) {
        if (data == null || !data.isHunter()) return;
        int center = wide / 2;
        int tier = data.getTierLevel();
        int tierCol = SilverUi.tierColor(tier, theme);
        float time = now / 1000.0F;
        float elapsed = Math.max(0.0F, (float) (now - pageOpened));
        float orbitExpand = SilverUi.settle((elapsed - 65.0F) / 380.0F);
        float orbitAlpha = SilverUi.smooth((elapsed - 40.0F) / 260.0F);

        // Top floating telemetry header (Tier + Crowned Title + labeled Reputation Stars)
        boolean crowned = data.hasDefeatedHunterAlpha();
        Component tierTitle = Component.literal((crowned ? "\u2726 " : "") + "Tier " + tier + " · ")
                .append(Component.translatable(data.titleTranslationKey()));
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < HunterData.MAX_REPUTATION; i++) {
            stars.append(i < data.getReputationLevel() ? "\u2605" : "\u2606");
        }
        Component dot = Component.literal("   ·   ");
        Component repLbl = Component.translatable(KEY + "stage.rep_label");
        Component repStars = Component.literal(stars.toString());
        int headW = font.width(tierTitle) + font.width(dot) + font.width(repLbl) + font.width(repStars);
        int hx = center - headW / 2;
        int hy = TOP_BAND + 9;
        SilverUi.text(graphics, font, tierTitle, hx, hy, crowned ? SilverUi.GOLD_BRIGHT : tierCol);
        hx += font.width(tierTitle);
        SilverUi.text(graphics, font, dot, hx, hy, theme.faint());
        hx += font.width(dot);
        SilverUi.text(graphics, font, repLbl, hx, hy, theme.sub());
        hx += font.width(repLbl);
        SilverUi.text(graphics, font, repStars, hx, hy, theme.gold());

        // Bottom readout below the astrolabe
        Component progressReadout = page == Page.ARSENAL
                ? Component.translatable(KEY + "stage.mastery", totalGearMasterySteps(), 122)
                : Component.translatable(KEY + "stage.oath_progress",
                        Integer.bitCount(data.getClearedTrialsMask() & 0b111), data.getReputationLevel());
        SilverUi.centered(graphics, font, progressReadout, center, stageY + stageRadius + 16, theme.sub());

        // Dashed curved elliptical orbital tracks expanding outward from center!
        float curOrbitX = orbitX * Mth.lerp(orbitExpand, 0.25F, 1.0F);
        float curOrbitY = orbitY * Mth.lerp(orbitExpand, 0.25F, 1.0F);
        float span = Math.min(0.95F, (rowGap + 14.0F) / Math.max(1.0F, orbitY));
        float limit = (float) Math.asin(span);
        int trackCol = SilverUi.alpha(tier >= 2 ? SilverUi.mix(theme.line(), tierCol, 0.35F) : theme.line(), 0.85F * orbitAlpha);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 40; i += 2) {
                float a0 = -limit + limit * 2 * i / 40.0F;
                float a1 = -limit + limit * 2 * (i + 1) / 40.0F;
                SilverUi.line(graphics,
                        center + side * curOrbitX * Mth.cos(a0), stageY + curOrbitY * Mth.sin(a0),
                        center + side * curOrbitX * Mth.cos(a1), stageY + curOrbitY * Mth.sin(a1),
                        tier >= 3 ? 0.95F : 0.75F, trackCol);
            }
            // Tier 2+: orbiting luminous satellite mote gliding along the curved orbital arc
            if (tier >= 2 && orbitAlpha > 0.4F) {
                float satAngle = Mth.sin(time * (0.75F + tier * 0.15F) + side * 1.4F) * limit;
                float sx = center + side * curOrbitX * Mth.cos(satAngle);
                float sy = stageY + curOrbitY * Mth.sin(satAngle);
                SilverUi.glow(graphics, sx, sy, 6.0F, SilverUi.alpha(tierCol, 0.42F * orbitAlpha));
                SilverUi.disc(graphics, sx, sy, 1.6F, SilverUi.alpha(0xFFFFFFFF, 0.85F * orbitAlpha));
            }
        }

        // Dynamic hairlines + Tier 2/3 energy flow pulses from central astrolabe to each expanding node
        float rimEdge = stageRadius + 16.0F;
        for (OrbitNode node : nodes) {
            float rev = node.reveal();
            if (rev <= 0.01F) continue;
            float nxPos = node.curX(rev);
            float nyPos = node.curY(rev);
            float dx = center - nxPos, dy = stageY - nyPos;
            float dist = Mth.sqrt(dx * dx + dy * dy);
            if (dist <= rimEdge + NODE_RADIUS) continue;
            float ux = dx / dist, uy = dy / dist;
            boolean lit = node.isSelected() || node.isHovered();
            int rayColor = lit ? node.accentColor(theme, data) : SilverUi.alpha(theme.line(), 0.65F);
            float xStart = center - ux * rimEdge, yStart = stageY - uy * rimEdge;
            float xEnd = nxPos + ux * (NODE_RADIUS + 2), yEnd = nyPos + uy * (NODE_RADIUS + 2);
            SilverUi.line(graphics, xStart, yStart, xEnd, yEnd, lit ? 1.35F : 0.68F, rayColor);

            if ((tier >= 2 || lit) && rev >= 0.85F) {
                float flow = (time * (lit ? 1.15F : 0.65F) + node.order * 0.29F) % 1.0F;
                float px = Mth.lerp(flow, xStart, xEnd);
                float py = Mth.lerp(flow, yStart, yEnd);
                int sparkCol = lit ? node.accentColor(theme, data) : tierCol;
                SilverUi.disc(graphics, px, py, lit ? 1.7F : 1.25F, SilverUi.alpha(sparkCol, 0.85F));
            }
        }
    }

    // ------------------------------------------------------------------ Cinema Letterbox Bands & Dynamic Focus

    private void drawCinemaBands(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data,
                                 float mouseX, float mouseY, long now) {
        graphics.fill(0, 0, wide, TOP_BAND, SilverUi.BAND);
        graphics.fill(0, stageBottom, wide, tall, SilverUi.BAND);
        // Subtle luminous silver hairline kissing the edge of the top & bottom bands
        graphics.fill(0, TOP_BAND, wide, TOP_BAND + 1, SilverUi.alpha(SilverUi.SILVER_BRIGHT, 0.20F));
        graphics.fill(0, stageBottom - 1, wide, stageBottom, SilverUi.alpha(SilverUi.SILVER_BRIGHT, 0.16F));

        int titleRoom = tabButtons.isEmpty() ? wide : tabButtons.get(0).getX() - MARGIN - 10;
        Component mainTitle = Component.translatable(KEY + "header");
        if (font.width(mainTitle) * 1.65F <= titleRoom) {
            SilverUi.large(graphics, font, mainTitle, MARGIN, 7.5F, 1.5F, SilverUi.BAND_TEXT);
        } else {
            SilverUi.text(graphics, font, SilverUi.fit(font, mainTitle.getString(), titleRoom), MARGIN, 10, SilverUi.BAND_TEXT);
        }

        // Exponential sliding tab underline
        for (TabButton btn : tabButtons) {
            if (btn.target == page) {
                float gx = btn.getX() + 6, gw = btn.getWidth() - 12;
                underlineX = underlineX < 0 ? gx : Mth.lerp(frameBlend, underlineX, gx);
                underlineW = underlineW <= 0 ? gw : Mth.lerp(frameBlend, underlineW, gw);
                int barCol = data != null && data.getTierLevel() >= 3 ? SilverUi.GOLD_BRIGHT : SilverUi.SILVER_BRIGHT;
                graphics.fill(Math.round(underlineX), 24, Math.round(underlineX + underlineW), 26, barCol);
                break;
            }
        }

        if (page == Page.CODEX) {
            int fy = stageBottom + 5;
            if (data != null && !data.hunterPathEnabled()) {
                SilverUi.text(graphics, font, Component.translatable(KEY + "footer.disabled"), MARGIN, fy, SilverUi.DANGER);
            } else if (data != null && data.isHunter()) {
                Component left = Component.translatable(KEY + "footer.active",
                        data.getTierLevel(), Component.translatable(data.titleTranslationKey()), data.getReputationLevel());
                SilverUi.text(graphics, font, left, MARGIN, fy, SilverUi.BAND_SUB);
            } else {
                SilverUi.text(graphics, font, Component.translatable(KEY + "footer.inactive"), MARGIN, fy, SilverUi.BAND_SUB);
            }
            Component right = Component.translatable(KEY + "footer.keybind",
                    HunterClientEvents.OPEN_HANDBOOK.getTranslatedKeyMessage());
            SilverUi.text(graphics, font, right, wide - MARGIN - font.width(right), fy, SilverUi.BAND_FAINT);
            return;
        }

        // Stage pages: server-disabled strip, non-hunter poetic awakening strip, or live focus inspector
        if (data != null && !data.hunterPathEnabled()) {
            int y = stageBottom + 7;
            SilverUi.centered(graphics, font, Component.translatable(KEY + "disabled.title"), wide / 2, y, SilverUi.DANGER);
            int room = Math.max(180, wide - MARGIN * 2);
            y += 12;
            for (FormattedCharSequence line : font.split(Component.translatable(KEY + "disabled.body"), room)) {
                if (y > tall - 18) break;
                graphics.text(font, line, wide / 2 - font.width(line) / 2, y, SilverUi.BAND_SUB, false);
                y += 10;
            }
            SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font,
                    Component.translatable(KEY + "disabled.note").getString(), room)), wide / 2, tall - 12, SilverUi.BAND_FAINT);
            return;
        }
        if (data == null || !data.isHunter()) {
            int y = stageBottom + 7;
            SilverUi.centered(graphics, font, Component.translatable(KEY + "not_hunter.title"), wide / 2, y, SilverUi.BAND_TEXT);
            int room = Math.max(180, wide - MARGIN * 2);
            y += 12;
            for (FormattedCharSequence line : font.split(Component.translatable(KEY + "not_hunter.body"), room)) {
                if (y > tall - 18) break;
                graphics.text(font, line, wide / 2 - font.width(line) / 2, y, SilverUi.BAND_SUB, false);
                y += 10;
            }
            SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font,
                    Component.translatable(KEY + "not_hunter.warning").getString(), room)), wide / 2, tall - 12, SilverUi.DANGER);
            return;
        }

        drawFocusBand(graphics, theme, data, mouseX, mouseY);
    }

    private void drawFocusBand(GuiGraphicsExtractor graphics, SilverUi.Theme theme, HunterData data, float mouseX, float mouseY) {
        int top = stageBottom + 7;

        OrbitNode hovered = null;
        for (OrbitNode n : nodes) if (n.isMouseOver(mouseX, mouseY)) hovered = n;
        OrbitNode shown = hovered != null ? hovered : selectedNode();
        boolean hoveringProgress = Mth.abs(mouseX - wide / 2F) < 88
                && mouseY > stageY + stageRadius + 12 && mouseY < stageY + stageRadius + 28;

        boolean previewingOther = hovered != null && !hovered.isSelected();
        boolean showPills = page == Page.OATH_PATH && !previewingOther && shown != null && shown.skill != null
                && data.skillsEnabled();
        if (castPill != null) {
            castPill.visible = showPills;
            if (upgradePill != null) {
                upgradePill.visible = showPills && data.hasSkill(shown.skill);
            }
        }
        int room = wide - MARGIN * 2 - (showPills ? 100 : 6);

        if (hoveringProgress) {
            Component head = page == Page.ARSENAL
                    ? Component.translatable(KEY + "stage.mastery", totalGearMasterySteps(), 122)
                    : Component.translatable(KEY + "stage.oath_progress",
                            Integer.bitCount(data.getClearedTrialsMask() & 0b111), data.getReputationLevel());
            Component body = Component.translatable(page == Page.ARSENAL ? KEY + "stage.mastery_hint" : KEY + "stage.oath_hint");
            SilverUi.text(graphics, font, head, MARGIN, top, SilverUi.BAND_TEXT);
            drawBandLines(graphics, body, MARGIN, top + 14, room, SilverUi.BAND_SUB, 3);
            return;
        }

        if (shown == null) return;

        if (shown.gearKind != null) {
            // Live Gear Inspector in bottom band!
            ItemStack live = findPlayerGear(shown.baseItem, shown.equipSlot);
            Component heading = live.isEmpty() ? new ItemStack(shown.baseItem).getHoverName() : live.getHoverName();
            SilverUi.text(graphics, font, heading, MARGIN, top, SilverUi.BAND_TEXT);

            if (live.isEmpty()) {
                drawBandLines(graphics, Component.translatable(KEY + "stage.not_equipped"), MARGIN, top + 14, room, SilverUi.BAND_SUB, 3);
                return;
            }
            HunterGearData gd = HunterForgeRules.getData(live);
            int x = MARGIN + font.width(heading) + 10;
            int maxInTier = gd.maxLevelInTier();
            if (maxInTier > 0) {
                int pw = maxInTier >= 7 ? 6 : 8;
                for (int pip = 0; pip < maxInTier; pip++) {
                    int col = pip < gd.level() ? SilverUi.tierColor(gd.tier(), theme) : 0xFF343B48;
                    graphics.fill(x, top + 2, x + pw, top + 6, col);
                    x += pw + 2;
                }
            }
            int curDur = Math.max(0, live.getMaxDamage() - live.getDamageValue());
            Component meta = maxInTier > 0
                    ? Component.translatable(KEY + "stage.gear_summary",
                            gd.tier(), gd.level() + "/" + maxInTier, curDur, live.getMaxDamage())
                    : Component.translatable(KEY + "stage.gear_summary_max",
                            gd.tier(), curDur, live.getMaxDamage());
            SilverUi.text(graphics, font, meta, x + 4, top,
                    gd.tier() >= 4 ? SilverUi.SOVEREIGN_CRIMSON : gd.tier() >= 3 ? SilverUi.GOLD_BRIGHT : SilverUi.SILVER_BRIGHT);

            // Line 2: All forged affixes compactly joined
            StringBuilder affixLine = new StringBuilder();
            for (var e : gd.affixes().entrySet()) {
                if (!affixLine.isEmpty()) affixLine.append("  ·  ");
                affixLine.append(e.getKey().displayName().getString()).append(" ").append(e.getKey().formatValue(e.getValue()));
            }
            Component line2 = affixLine.isEmpty()
                    ? Component.translatable(KEY + "stage.no_affixes")
                    : Component.literal(affixLine.toString());
            int after = drawBandLines(graphics, line2, MARGIN, top + 14, room, SilverUi.BAND_SUB, 2);

            // Status footer line (Ascend ready / T4 ready / Maxed / Server-capped)
            int effMaxTier = effectiveMaxTier(data, shown.gearKind);
            if (gd.isMaxLevelInTier() && gd.tier() >= effMaxTier) {
                boolean t4 = gd.tier() >= HunterTier.MAX_WEAPON_TIER;
                SilverUi.text(graphics, font, Component.translatable(t4 ? KEY + "stage.maxed_gear_t4" : KEY + "stage.maxed_gear"),
                        MARGIN, Math.min(tall - 12, after + 1), t4 ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT);
            } else if (gd.canAscend(shown.gearKind) && gd.tier() < effMaxTier) {
                int nextTier = gd.tier() + 1;
                SilverUi.text(graphics, font, Component.translatable(nextTier >= 4 ? KEY + "stage.ready_ascend_t4" : KEY + "stage.ready_ascend", nextTier),
                        MARGIN, Math.min(tall - 12, after + 1), nextTier >= 4 ? SilverUi.SOVEREIGN_CRIMSON : SilverUi.GOLD_BRIGHT);
            }
        } else if (shown.trial != null) {
            HunterTrialType t = shown.trial;
            boolean cleared = data.hasClearedTrial(t);
            boolean unlocked = isTrialUnlocked(data, t);
            int limitX = MARGIN + room;
            SilverUi.text(graphics, font, t.displayName(), MARGIN, top, SilverUi.BAND_TEXT);
            int x = MARGIN + font.width(t.displayName()) + 8;
            Component badge = Component.translatable(cleared ? KEY + "trial.state.cleared"
                    : unlocked ? KEY + "trial.state.ready" : KEY + "trial.state.locked");
            int badgeCol = cleared ? SilverUi.OK_GREEN : unlocked ? SilverUi.SILVER_BRIGHT : SilverUi.DANGER;
            SilverUi.text(graphics, font, badge, x, top, badgeCol);
            x += font.width(badge) + 8;
            int unlockRoom = limitX - x;
            if (unlockRoom > 24) {
                Component unlocks = Component.translatable(KEY + "trial.unlocks",
                        t.targetTier(), Component.translatable(HunterRank.byLevel(t.targetTier()).translationKey()));
                SilverUi.text(graphics, font, SilverUi.fit(font, unlocks.getString(), unlockRoom),
                        x, top, t == HunterTrialType.MOON_RECKONING ? SilverUi.GOLD_BRIGHT : SilverUi.BAND_SUB);
            }

            Component body = Component.translatable(KEY + "trial." + t.id() + ".prereq").copy()
                    .append("  ").append(Component.translatable(KEY + "trial." + t.id() + ".boss"))
                    .append("  ").append(Component.translatable(KEY + "trial." + t.id() + ".reward"));
            drawBandLines(graphics, body, MARGIN, top + 14, room, SilverUi.BAND_SUB, 3);
        } else if (shown.skill != null) {
            HunterSkill s = shown.skill;
            boolean owned = data.hasSkill(s);
            int curLvl = owned ? data.getSkillLevel(s) : 1;
            long gameTime = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
            int limitX = MARGIN + room;

            Component state;
            int stCol;
            if (!owned) {
                state = Component.translatable(KEY + "skill.locked");
                stCol = SilverUi.DANGER;
            } else if (!data.isNoCooldown() && gameTime < data.cooldownEnd(s)) {
                state = Component.translatable(KEY + "skill.cooling", (int) Math.ceil((data.cooldownEnd(s) - gameTime) / 20.0D));
                stCol = SilverUi.DANGER;
            } else {
                state = Component.translatable(KEY + "skill.ready");
                stCol = SilverUi.OK_GREEN;
            }
            int stateW = font.width(state);
            Component keyMeta = Component.translatable(KEY + "skill.tier_key",
                    s.requiredTier(), skillKeyFor(s).getTranslatedKeyMessage());
            int keyW = font.width(keyMeta);
            int lvlCol = s == HunterSkill.MOON_JUDGMENT ? SilverUi.GOLD_BRIGHT : SilverUi.SILVER_BRIGHT;
            Component lvBadge = owned ? Component.translatable(KEY + "skill.level_badge", curLvl, HunterSkillRules.MAX_LEVEL) : null;
            int metaW = 27 + (lvBadge != null ? 2 + font.width(lvBadge) + 6 : 4) + keyW + 6 + stateW;
            int maxNameW = Math.max(48, room - metaW - 6);
            String fittedName = SilverUi.fit(font, Component.translatable(s.translationKey()).getString(), maxNameW);
            SilverUi.text(graphics, font, fittedName, MARGIN, top, SilverUi.BAND_TEXT);
            int x = MARGIN + font.width(fittedName) + 6;

            // Lv.1-3 pips + rank tag
            for (int pip = 0; pip < HunterSkillRules.MAX_LEVEL; pip++) {
                int pc = (owned && pip < curLvl) ? lvlCol : 0xFF343B48;
                graphics.fill(x, top + 2, x + 7, top + 6, pc);
                x += 9;
            }
            if (lvBadge != null) {
                SilverUi.text(graphics, font, lvBadge, x + 2, top, lvlCol);
                x += font.width(lvBadge) + 8;
            } else {
                x += 4;
            }

            if (x + keyW + 6 + stateW <= limitX) {
                SilverUi.text(graphics, font, keyMeta, x, top, SilverUi.GOLD_BRIGHT);
                x += keyW + 6;
                SilverUi.text(graphics, font, state, x, top, stCol);
            } else {
                int availKey = Math.max(0, limitX - stateW - 6 - x);
                if (availKey > 20) {
                    SilverUi.text(graphics, font, SilverUi.fit(font, keyMeta.getString(), availKey), x, top, SilverUi.GOLD_BRIGHT);
                }
                SilverUi.text(graphics, font, state, limitX - stateW, top, stCol);
            }

            // Row 2: Compact single-line live level-specific combat stats (auto-fitted so it never crowds Row 3)
            Component statLine = skillStatsLine(s, curLvl);
            int statCol = owned ? SilverUi.SILVER_BRIGHT : SilverUi.BAND_SUB;
            int statW = font.width(statLine);
            if (statW <= room) {
                SilverUi.text(graphics, font, statLine, MARGIN, top + 12, statCol);
            } else {
                float sc = Math.max(0.74F, (float) room / statW);
                var pose = graphics.pose();
                pose.pushMatrix();
                pose.translate(MARGIN, top + 12 + (1.0F - sc) * 4.0F);
                pose.scale(sc, sc);
                SilverUi.text(graphics, font, statLine, 0, 0, statCol);
                pose.popMatrix();
            }
            int afterStats = top + 24;

            // Row 3: Upgrade material & XP chips (for Lv.1/Lv.2), mastered ribbon (Lv.3), or locked desc
            if (!owned) {
                drawBandLines(graphics, Component.translatable(s.translationKey() + ".desc"),
                        MARGIN, afterStats + 1, room, SilverUi.BAND_SUB, 2);
            } else if (curLvl < HunterSkillRules.MAX_LEVEL) {
                drawSkillUpgradeCostStrip(graphics, s, curLvl, MARGIN, Math.max(stageBottom + 36, afterStats + 1), room, mouseX, mouseY);
            } else {
                SilverUi.text(graphics, font, SilverUi.fit(font, Component.translatable(KEY + "skill.mastered_line").getString(), room),
                        MARGIN, Math.max(stageBottom + 38, afterStats + 3), SilverUi.GOLD_BRIGHT);
            }
        }
    }

    private Component skillStatsLine(HunterSkill skill, int level) {
        return switch (skill) {
            case HAWKEYE -> {
                var st = HunterSkillRules.hawkeye(level);
                yield Component.translatable(KEY + "skill.stats.hawkeye",
                        Math.round(st.damageBonus() * 100),
                        Math.round(st.vanillaPierce() * 100),
                        Math.round(st.naturalDrStripCap() * 100),
                        st.charges());
            }
            case SILVER_SNARE -> {
                var st = HunterSkillRules.snare(level);
                yield Component.translatable(KEY + "skill.stats.silver_snare",
                        formatCleanNumber(st.radius()),
                        st.durationTicks() / 20,
                        Math.round(st.healReduction() * 100),
                        Math.round(st.damageVulnerability() * 100));
            }
            case MOON_JUDGMENT -> {
                var st = HunterSkillRules.judgment(level);
                yield Component.translatable(KEY + "skill.stats.moon_judgment",
                        st.durationTicks() / 20,
                        Math.round(st.werewolfDr() * 100),
                        Math.round(st.beastVoidDr() * 100),
                        Math.round(st.wolfMinBurst()),
                        Math.round(st.wolfMaxBurst()),
                        formatCleanNumber(st.detonateHeal()));
            }
        };
    }

    private void drawSkillUpgradeCostStrip(GuiGraphicsExtractor graphics, HunterSkill skill, int curLvl,
                                           int x, int y, int maxW, float mouseX, float mouseY) {
        HunterPayment.Cost cost = HunterPayment.skillUpgradeCost(skill, curLvl);
        Component lbl = Component.translatable(KEY + "skill.upgrade_label", curLvl + 1);
        SilverUi.text(graphics, font, lbl, x, y + 5, SilverUi.GOLD_BRIGHT);
        int cx = x + font.width(lbl) + 6;
        int limitX = x + maxW;
        var player = minecraft != null ? minecraft.player : null;
        boolean creative = player != null && player.getAbilities().instabuild;
        Component xpTxt = cost.xpLevels() > 0 ? Component.translatable(KEY + "skill.xp_short", cost.xpLevels()) : null;
        int xpW = xpTxt != null ? font.width(xpTxt) + 10 : 0;
        int neededFull = xpW;
        for (HunterPayment.MaterialCost mat : cost.materials()) {
            int have = player != null ? HunterPayment.countItem(player.getInventory(), mat.asItem()) : 0;
            String qty = (have > 99 ? "99+" : Integer.toString(have)) + "/" + mat.count();
            neededFull += 18 + font.width(qty) + 6 + 4;
        }
        boolean compact = cx + neededFull > limitX;
        int gap = compact ? 2 : 4;

        for (HunterPayment.MaterialCost mat : cost.materials()) {
            ItemStack icon = new ItemStack(mat.asItem());
            int have = player != null ? HunterPayment.countItem(player.getInventory(), mat.asItem()) : 0;
            boolean ok = creative || have >= mat.count();
            String qty = compact
                    ? Integer.toString(mat.count())
                    : (have > 99 ? "99+" : Integer.toString(have)) + "/" + mat.count();
            int chipW = (compact ? 17 : 18) + font.width(qty) + (compact ? 4 : 6);
            if (cx + chipW > limitX - (xpW > 0 ? xpW + gap : 0)) break;
            SilverUi.round(graphics, cx, y, chipW, 18, 4, ok ? 0x661F3B30 : 0x663A1F24);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(cx + 2, y + 2);
            pose.scale(0.875F, 0.875F);
            graphics.item(icon, 0, 0);
            pose.popMatrix();
            SilverUi.text(graphics, font, qty, cx + (compact ? 17 : 18), y + 5, ok ? SilverUi.OK_GREEN : SilverUi.DANGER);
            if (mouseX >= cx && mouseX < cx + chipW && mouseY >= y && mouseY < y + 18) {
                hoveredStack = icon;
            }
            cx += chipW + gap;
        }
        if (xpTxt != null) {
            boolean xpOk = creative || (player != null && player.experienceLevel >= cost.xpLevels());
            if (cx + xpW <= limitX) {
                SilverUi.round(graphics, cx, y, xpW, 18, 4, xpOk ? 0x661F3B30 : 0x663A1F24);
                SilverUi.text(graphics, font, xpTxt, cx + 5, y + 5, xpOk ? SilverUi.OK_GREEN : SilverUi.DANGER);
            }
        }
    }

    private static String formatCleanNumber(double val) {
        if (Math.abs(val - Math.rint(val)) < 0.01D) {
            return Long.toString(Math.round(val));
        }
        return String.format(java.util.Locale.ROOT, "%.1f", val);
    }

    private int drawBandLines(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxW, int color, int maxLines) {
        int drawn = 0;
        for (FormattedCharSequence line : font.split(text, Math.max(40, maxW))) {
            if (drawn >= maxLines) break;
            graphics.text(font, line, x, y, color, false);
            y += 10;
            drawn++;
        }
        return y;
    }

    // ------------------------------------------------------------------ Codex (Shadowed Guide Card + Live Diagrams)

    private void drawCodex(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data, float mouseX, float mouseY) {
        // Left status chip
        Component status = data != null && data.isHunter()
                ? Component.literal("T" + data.getTierLevel() + " · ").append(Component.translatable(data.titleTranslationKey()))
                : Component.translatable(KEY + "footer.inactive");
        int chipCol = data != null && data.isHunter() ? SilverUi.tierColor(data.getTierLevel(), theme) : theme.sub();
        int chipW = Math.min(railWidth, font.width(status) + 20);
        SilverUi.round(graphics, railX, TOP_BAND + 12, chipW, 16, 8, SilverUi.alpha(chipCol, 0.14F));
        SilverUi.disc(graphics, railX + 8.5F, TOP_BAND + 20, 2.3F, chipCol);
        SilverUi.text(graphics, font, SilverUi.fit(font, status.getString(), chipW - 20), railX + 15, TOP_BAND + 16, chipCol);

        // Floating shadowed translucent codex sheet (identical depth language to WerewolfProgressionScreen)
        SilverUi.pool(graphics, cardX + cardWidth / 2F, cardY + cardHeight / 2F + 6,
                cardWidth * 0.56F, cardHeight * 0.56F, SilverUi.alpha(theme.shadow(), 0.45F));
        SilverUi.round(graphics, cardX, cardY, cardWidth, cardHeight, 8, SilverUi.alpha(theme.node(), 0.94F));

        HunterCodexBook.Chapter shown = HunterCodexBook.CHAPTERS.get(codexChapter);
        float reveal = SilverUi.smooth((Util.getMillis() - pageOpened) / 220F);
        SilverUi.text(graphics, font, Component.translatable(KEY + "codex.chapter", codexChapter + 1, HunterCodexBook.CHAPTERS.size()),
                cardX + 40, cardY + 9, SilverUi.alpha(theme.faint(), reveal));
        graphics.item(new ItemStack(shown.icon().get()), cardX + 16, cardY + 21);

        Component title = Component.translatable(shown.titleKey());
        int titleRoom = cardWidth - 58;
        if (font.width(title) * 2 <= titleRoom) {
            SilverUi.large(graphics, font, title, cardX + 40, cardY + 20, 2.0F, SilverUi.alpha(theme.ink(), reveal));
        } else {
            SilverUi.text(graphics, font, SilverUi.fit(font, title.getString(), titleRoom), cardX + 40, cardY + 25, SilverUi.alpha(theme.ink(), reveal));
        }

        graphics.fill(cardX + 16, cardY + GUIDE_HEADER - 7, cardX + cardWidth - 16, cardY + GUIDE_HEADER - 6, SilverUi.alpha(theme.line(), 0.72F));
        graphics.fill(cardX + 16, cardY + cardHeight - GUIDE_FOOTER + 2, cardX + cardWidth - 16, cardY + cardHeight - GUIDE_FOOTER + 3, SilverUi.alpha(theme.line(), 0.50F));

        // Chapter-specific right-hand interactive visual showcase
        int figX = cardX + cardWidth - 14 - figureWidth;
        switch (shown.id()) {
            case "trials" -> {
                drawTrialFlowchartArrows(graphics, theme, data);
                drawRecipeDiagram(graphics, theme, figX + 3, articleY + 4, mouseX, mouseY);
            }
            case "forge" -> drawFourTierShowcase(graphics, theme, figX, cardY + GUIDE_HEADER + 22, mouseX, mouseY);
            case "reputation" -> drawReputationGauge(graphics, theme, data, figX, articleY);
            case "items" -> drawRecipeDiagram(graphics, theme, figX + 3, articleY, mouseX, mouseY);
            default -> {}
        }
    }

    private void drawTrialFlowchartArrows(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data) {
        HunterTrialType[] trials = HunterTrialType.values();
        for (int i = 0; i + 1 < trialButtons.size(); i++) {
            TrialStepButton left = trialButtons.get(i);
            TrialStepButton right = trialButtons.get(i + 1);
            boolean cleared = data != null && data.hasClearedTrial(trials[i]);
            int col = cleared ? SilverUi.OK_GREEN : SilverUi.alpha(theme.faint(), 0.65F);
            float mid = left.getY() + left.getHeight() / 2F;
            float s = left.getX() + left.getWidth() + 2;
            float e = right.getX() - 2;
            SilverUi.line(graphics, s, mid, e, mid, 1.1F, col);
            SilverUi.line(graphics, e - 3, mid - 2.5F, e, mid, 1.1F, col);
            SilverUi.line(graphics, e - 3, mid + 2.5F, e, mid, 1.1F, col);
        }
    }

    /** Live interactive 5-Tier Gear Showcase inside the Tempering Codex chapter (T0-T3 Armor + T0-T4 Weapons)! */
    private void drawFourTierShowcase(GuiGraphicsExtractor graphics, SilverUi.Theme theme, int x, int y, float mouseX, float mouseY) {
        HunterTier ht = HunterTier.byGearTier(codexForgeTier);
        int tCol = SilverUi.tierColor(codexForgeTier, theme);
        int cx = x + figureWidth / 2;
        boolean weaponsOnly = codexForgeTier >= HunterTier.MAX_WEAPON_TIER;

        // Subtle pedestal card + astrolabe ring glow
        int boxH = Math.max(114, cardY + cardHeight - GUIDE_FOOTER - y - 4);
        SilverUi.round(graphics, x, y, figureWidth, boxH, 7, SilverUi.alpha(theme.line(), 0.22F));
        SilverUi.glow(graphics, cx, y + 40, 42, SilverUi.alpha(tCol, 0.24F));

        // Tier name
        SilverUi.centered(graphics, font, Component.translatable(ht.translationKey()), cx, y + 6, tCol);

        // Live preview items at chosen tier (T4 shows Sovereign Weapons only; T0-T3 shows all 6 pieces)
        ItemLike[] previewItems = weaponsOnly
                ? new ItemLike[]{ModItems.SILVER_SWORD.get(), ModItems.HUNTER_CROSSBOW.get()}
                : new ItemLike[]{
                        ModItems.SILVER_SWORD.get(), ModItems.HUNTER_CROSSBOW.get(), ModItems.SILVERHIDE_HELMET.get(),
                        ModItems.SILVERHIDE_CHESTPLATE.get(), ModItems.SILVERHIDE_LEGGINGS.get(), ModItems.SILVERHIDE_BOOTS.get()
                };
        int cell = 24;
        int cols = weaponsOnly ? 2 : 3;
        int gx0 = cx - (cell * cols) / 2;
        int gy0 = y + (weaponsOnly ? 28 : 20);
        for (int i = 0; i < previewItems.length; i++) {
            int ix = gx0 + (i % cols) * cell;
            int iy = gy0 + (i / cols) * cell;
            ItemStack st = previewStack(previewItems[i], codexForgeTier);
            boolean hov = mouseX >= ix && mouseX < ix + 20 && mouseY >= iy && mouseY < iy + 20;
            SilverUi.round(graphics, ix, iy, 20, 20, 4, hov ? SilverUi.alpha(tCol, 0.35F) : SilverUi.alpha(theme.node(), 0.78F));
            graphics.item(st, ix + 2, iy + 2);
            if (hov) hoveredStack = st;
        }

        // Exact base stat readout for selected tier
        int sy = y + 72;
        String swordDmgStr = formatCleanNumber(ht.swordBaseDamage());
        Component stats = weaponsOnly
                ? Component.translatable(KEY + "codex.forge.tier4_stats",
                        swordDmgStr, Math.round(ht.crossbowDamageMultiplier() * 100), ht.crossbowChargeTicks())
                : Component.translatable(KEY + "codex.forge.tier_stats",
                        swordDmgStr, ht.armorTotalDefense(), ht.crossbowChargeTicks());
        for (FormattedCharSequence line : font.split(stats, Math.max(40, figureWidth - 10))) {
            graphics.text(font, line, cx - font.width(line) / 2, sy, theme.ink(), false);
            sy += 10;
        }
        Component dur = Component.translatable("screen.howlingwerewolf.hunter_handbook.codex.forge.tier_dur",
                ht.swordDurability(), ht.crossbowDurability());
        int dy = sy + 3;
        for (FormattedCharSequence line : font.split(dur, Math.max(40, figureWidth - 10))) {
            graphics.text(font, line, cx - font.width(line) / 2, dy, theme.sub(), false);
            dy += 10;
        }
    }

    /** Visual 3-Star Reputation & Trade Discount Gauge inside the Siege & Reputation chapter! */
    private void drawReputationGauge(GuiGraphicsExtractor graphics, SilverUi.Theme theme, @Nullable HunterData data, int x, int y) {
        int rep = data != null ? data.getReputationLevel() : 0;
        int wins = data != null ? data.getVillageSiegeWins() : 0;
        int cx = x + figureWidth / 2;
        int boxH = Math.max(118, cardY + cardHeight - GUIDE_FOOTER - y - 4);
        SilverUi.round(graphics, x, y, figureWidth, boxH, 7, SilverUi.alpha(theme.line(), 0.22F));

        SilverUi.centered(graphics, font, Component.translatable(KEY + "rep.title"), cx, y + 8, theme.ink());
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < HunterData.MAX_REPUTATION; i++) stars.append(i < rep ? "\u2605 " : "\u2606 ");
        SilverUi.centered(graphics, font, Component.literal(stars.toString().trim()), cx, y + 22, theme.gold());

        SilverUi.centered(graphics, font, Component.translatable(KEY + "rep.wins", wins), cx, y + 36, theme.sub());
        int need = data != null ? data.nextReputationWinsRequired() : 1;
        Component next = rep >= HunterData.MAX_REPUTATION
                ? Component.translatable(KEY + "rep.max")
                : Component.translatable(KEY + "rep.next", need);
        int ny = y + 48;
        for (FormattedCharSequence line : font.split(next, Math.max(40, figureWidth - 12))) {
            graphics.text(font, line, cx - font.width(line) / 2, ny, theme.accent(), false);
            ny += 10;
        }

        Component permanent = Component.translatable(KEY + "rep.permanent");
        SilverUi.centered(graphics, font, Component.literal(SilverUi.fit(font, permanent.getString(), figureWidth - 10)),
                cx, Math.max(ny + 2, y + 60), rep > 0 ? SilverUi.OK_GREEN : theme.faint());

        // Scale each bar against the same rank table that prices trades.
        int barW = figureWidth - 18;
        int bx = x + 9;
        float vRate = data != null ? data.villagerDiscountRate() : 0F;
        float wRate = data != null ? data.wardenDiscountRate() : 0F;
        boolean discountLive = rep > 0;
        int by1 = Math.max(ny + 14, y + 74);
        SilverUi.text(graphics, font, SilverUi.fit(font, Component.translatable(KEY + "rep.villager_discount", Math.round(vRate * 100)).getString(), barW),
                bx, by1, discountLive ? SilverUi.OK_GREEN : theme.faint());
        SilverUi.round(graphics, bx, by1 + 10, barW, 5, 2, SilverUi.alpha(theme.line(), 0.65F));
        if (vRate > 0) SilverUi.round(graphics, bx, by1 + 10, Math.max(4, Math.round(barW * (vRate / com.howlingwerewolf.hunter.common.HunterProgression.villagerDiscountRate(HunterData.MAX_REPUTATION)))), 5, 2,
                discountLive ? SilverUi.OK_GREEN : theme.faint());

        int by2 = by1 + 20;
        SilverUi.text(graphics, font, SilverUi.fit(font, Component.translatable(KEY + "rep.warden_discount", Math.round(wRate * 100)).getString(), barW),
                bx, by2, discountLive ? theme.gold() : theme.faint());
        SilverUi.round(graphics, bx, by2 + 10, barW, 5, 2, SilverUi.alpha(theme.line(), 0.65F));
        if (wRate > 0) SilverUi.round(graphics, bx, by2 + 10, Math.max(4, Math.round(barW * (wRate / com.howlingwerewolf.hunter.common.HunterProgression.wardenDiscountRate(HunterData.MAX_REPUTATION)))), 5, 2,
                discountLive ? theme.gold() : theme.faint());
    }

    /** Live 3x3 Crafting / Brewing Recipe Grid with hover tooltips! */
    private void drawRecipeDiagram(GuiGraphicsExtractor graphics, SilverUi.Theme theme, int x, int y, float mouseX, float mouseY) {
        if (activeRecipes.isEmpty()) return;
        HunterCodexBook.ShownRecipe recipe = activeRecipes.get(Mth.clamp(recipeIndex, 0, activeRecipes.size() - 1));
        ItemLike station = recipe.method() == HunterCodexBook.Method.BREW ? Items.BREWING_STAND : Items.CRAFTING_TABLE;
        String methodKey = recipe.method() == HunterCodexBook.Method.BREW
                ? "screen.howlingwerewolf.guide.method.brew"
                : "screen.howlingwerewolf.guide.method.craft";
        graphics.item(new ItemStack(station), x, y - 4);
        SilverUi.text(graphics, font, SilverUi.fit(font, Component.translatable(methodKey).getString(), RECIPE_WIDTH - 20),
                x + 20, y, theme.sub());

        int top = y + 18;
        List<List<ItemStack>> slots = recipe.slots();
        if (recipe.method() == HunterCodexBook.Method.CRAFT) {
            for (int i = 0; i < 9; i++) {
                drawRecipeSlot(graphics, theme, x + (i % 3) * 19, top + (i / 3) * 19, slots.get(i), mouseX, mouseY);
            }
        } else {
            drawRecipeSlot(graphics, theme, x + 19, top + 4, slots.get(0), mouseX, mouseY);
            drawRecipeSlot(graphics, theme, x + 19, top + 34, slots.get(1), mouseX, mouseY);
        }
        float arrowY = top + 28;
        SilverUi.line(graphics, x + 61, arrowY, x + 73, arrowY, 1.2F, theme.sub());
        SilverUi.line(graphics, x + 69, arrowY - 3.5F, x + 73, arrowY, 1.2F, theme.sub());
        SilverUi.line(graphics, x + 69, arrowY + 3.5F, x + 73, arrowY, 1.2F, theme.sub());
        drawRecipeSlot(graphics, theme, x + 78, top + 19, List.of(recipe.result()), mouseX, mouseY);
    }

    private void drawRecipeSlot(GuiGraphicsExtractor graphics, SilverUi.Theme theme, int x, int y,
                                List<ItemStack> choices, float mouseX, float mouseY) {
        SilverUi.round(graphics, x, y, 18, 18, 4, SilverUi.alpha(theme.line(), 0.40F));
        ItemStack stack = HunterCodexBook.cycle(choices);
        if (stack.isEmpty()) return;
        graphics.item(stack, x + 1, y + 1);
        if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) hoveredStack = stack;
    }

    /** Smooth scissor-clipped article renderer with top & bottom edge alpha dissolve + thin accent scrollbar! */
    private void drawArticle(GuiGraphicsExtractor graphics, SilverUi.Theme theme) {
        float reveal = SilverUi.smooth((Util.getMillis() - pageOpened) / 220F);
        SilverUi.enableScissor(graphics, articleX, articleY, articleX + articleWidth + 8, articleY + articleHeight);
        int y = articleY - Math.round(scroll);
        float pulse = 0.5F + 0.5F * Mth.sin(Util.getMillis() / 360.0F);
        for (ArticleLine line : article) {
            if (y + 10 > articleY && y < articleY + articleHeight) {
                float fade = 1.0F;
                if (articleLength > articleHeight) {
                    if (scroll > 1) fade = Math.min(fade, (y - articleY + 2) / 12.0F);
                    if (scroll < articleLength - articleHeight - 1) fade = Math.min(fade, (articleY + articleHeight - y - 8) / 12.0F);
                }
                int ink = SilverUi.alpha(line.color(), reveal * Mth.clamp(fade, 0.0F, 1.0F));
                if (line.mark() == Mark.DOT) SilverUi.disc(graphics, articleX + 2.5F, y + 3.5F, 1.6F, ink);
                else if (line.mark() == Mark.STAR) SilverUi.star(graphics, articleX + 5.0F, y + 4.0F, 0.9F, ink, pulse);
                graphics.text(font, line.text(), articleX + line.indent(), y, ink, false);
            }
            y += 10 + line.gap();
        }
        graphics.disableScissor();

        int travel = articleLength - articleHeight;
        if (travel > 0) {
            int trackX = articleX + articleWidth + 6;
            graphics.fill(trackX, articleY, trackX + 1, articleY + articleHeight, SilverUi.alpha(theme.line(), 0.78F));
            int thumb = Math.max(18, articleHeight * articleHeight / articleLength);
            int thumbY = articleY + Math.round((articleHeight - thumb) * scroll / travel);
            SilverUi.round(graphics, trackX - 1, thumbY, 3, thumb, 1, theme.accent());
        }
    }

    private void write(Component text, int color, int gapAfter) {
        writeMarked(text, color, gapAfter, Mark.NONE, 0);
    }

    private void writeBullet(Component text, int color, int gapAfter) {
        writeMarked(text, color, gapAfter, Mark.DOT, BULLET_INDENT);
    }

    private void writeMarked(Component text, int color, int gapAfter, Mark mark, int indent) {
        List<FormattedCharSequence> lines = font.split(text, Math.max(40, articleWidth - indent));
        for (int i = 0; i < lines.size(); i++) {
            article.add(new ArticleLine(lines.get(i), color, i == lines.size() - 1 ? gapAfter : 0, indent, i == 0 ? mark : Mark.NONE));
        }
    }

    private void finishArticle() {
        int total = 0;
        for (ArticleLine l : article) total += 10 + l.gap();
        articleLength = total;
        scrollGoal = Mth.clamp(scrollGoal, 0, Math.max(0, articleLength - articleHeight));
    }

    // ------------------------------------------------------------------ Input Handling

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (HunterClientEvents.OPEN_HANDBOOK.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX / uiScale, mouseY / uiScale);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double lx = event.x() / uiScale, ly = event.y() / uiScale;
        int button = event.button();
        if (super.mouseClicked(logicalEvent(event), doubleClick)) return true;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (page != Page.CODEX) {
            float dx = (float) lx - stageX, dy = (float) ly - stageY;
            if (dx * dx + dy * dy <= (stageRadius + 14) * (stageRadius + 14)) {
                draggingFigure = true;
                return true;
            }
        } else if (articleLength > articleHeight
                && Math.abs(lx - (articleX + articleWidth + 6)) <= 5
                && ly >= articleY && ly <= articleY + articleHeight) {
            draggingScroll = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingFigure) {
            rotation = Mth.wrapDegrees(rotation + (float) (dragX / uiScale) * 1.45F);
            return true;
        }
        if (draggingScroll) {
            float travel = articleLength - articleHeight;
            scrollGoal = Mth.clamp(scrollGoal + (float) (dragY / uiScale) * articleLength / Math.max(1, articleHeight), 0, travel);
            return true;
        }
        return super.mouseDragged(logicalEvent(event), dragX / uiScale, dragY / uiScale);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingFigure = draggingScroll = false;
        return super.mouseReleased(logicalEvent(event));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Page.CODEX) {
            scrollGoal = Mth.clamp(scrollGoal - (float) scrollY * 24.0F, 0, Math.max(0, articleLength - articleHeight));
            return true;
        }
        return super.mouseScrolled(mouseX / uiScale, mouseY / uiScale, scrollX, scrollY);
    }

    private MouseButtonEvent logicalEvent(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / uiScale, event.y() / uiScale, event.buttonInfo());
    }

    // ------------------------------------------------------------------ Helpers

    private @Nullable HunterData getData() {
        return minecraft != null && minecraft.player != null
                ? HunterApi.get(minecraft.player).orElse(null) : null;
    }

    private ItemStack findPlayerGear(Item targetItem, @Nullable EquipmentSlot equipSlot) {
        if (minecraft == null || minecraft.player == null) return ItemStack.EMPTY;
        if (equipSlot != null) {
            ItemStack worn = minecraft.player.getItemBySlot(equipSlot);
            if (!worn.isEmpty() && worn.is(targetItem)) return worn;
        }
        ItemStack best = ItemStack.EMPTY;
        int bestScore = -1;
        var inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(targetItem)) {
                HunterGearData gd = HunterForgeRules.getData(s);
                int score = gd.tier() * 10 + gd.level();
                if (score > bestScore) {
                    bestScore = score;
                    best = s;
                }
            }
        }
        return best;
    }

    private int totalGearMasterySteps() {
        int total = 0;
        List<ItemStack> stacks = List.of(
                findPlayerGear(ModItems.SILVERHIDE_HELMET.get(), EquipmentSlot.HEAD),
                findPlayerGear(ModItems.SILVERHIDE_CHESTPLATE.get(), EquipmentSlot.CHEST),
                findPlayerGear(ModItems.SILVERHIDE_LEGGINGS.get(), EquipmentSlot.LEGS),
                findPlayerGear(ModItems.SILVERHIDE_BOOTS.get(), EquipmentSlot.FEET),
                findPlayerGear(ModItems.SILVER_SWORD.get(), null),
                findPlayerGear(ModItems.HUNTER_CROSSBOW.get(), null)
        );
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            HunterGearKind kind = HunterGearKind.of(s);
            HunterGearData gd = HunterForgeRules.getData(s);
            total += gd.masterySteps(kind);
        }
        return Math.min(122, total);
    }

    private static int effectiveMaxTier(@Nullable HunterData data, @Nullable HunterGearKind kind) {
        if (kind == null) return HunterTier.MAX_TIER;
        if (data == null) return kind.maxTier();
        int maxRank = data.maxHunterTier();
        if (kind.isWeapon() && data.tier4WeaponsEnabled() && maxRank >= HunterTier.MAX_TIER) {
            return HunterTier.MAX_WEAPON_TIER;
        }
        return Math.min(kind.maxTier(), maxRank);
    }

    private static boolean isTrialUnlocked(@Nullable HunterData data, HunterTrialType t) {
        return data != null && data.canChallenge(t);
    }

    private static Item contractItemFor(HunterTrialType t) {
        return switch (t) {
            case FOREST_PURGE -> HunterItems.CONTRACT_FOREST_PURGE.get();
            case TRIBE_CRACKDOWN -> HunterItems.CONTRACT_TRIBE_CRACKDOWN.get();
            case MOON_RECKONING -> HunterItems.CONTRACT_MOON_RECKONING.get();
        };
    }

    private static Item skillIconFor(HunterSkill s) {
        return switch (s) {
            case HAWKEYE -> Items.SPYGLASS;
            case SILVER_SNARE -> ModBlocks.WOLFSBANE.get().asItem();
            case MOON_JUDGMENT -> HunterItems.ECLIPSE_SILVER_CORE.get();
        };
    }

    private static KeyMapping skillKeyFor(HunterSkill s) {
        return switch (s) {
            case HAWKEYE -> HunterClientEvents.SKILL_HAWKEYE;
            case SILVER_SNARE -> HunterClientEvents.SKILL_SILVER_SNARE;
            case MOON_JUDGMENT -> HunterClientEvents.SKILL_MOON_JUDGMENT;
        };
    }

    private static ItemStack previewStack(ItemLike item, int tier) {
        ItemStack s = new ItemStack(item);
        if (tier > 0) {
            s.set(HunterDataComponents.HUNTER_GEAR.get(), new HunterGearData(tier, 0, Map.of(), List.of()));
        }
        return s;
    }

    // ------------------------------------------------------------------ Interactive Orbital & Codex Widgets

    /** Floating circular orbital node with spring settle reveal, idle sine float, pulse rings & outward label. */
    private final class OrbitNode extends AbstractButton {
        final int order;
        final Item baseItem;
        final @Nullable EquipmentSlot equipSlot;
        final @Nullable HunterGearKind gearKind;
        final @Nullable HunterTrialType trial;
        final @Nullable HunterSkill skill;
        private final boolean left;
        private final float targetX, targetY;
        private final int labelWidth;
        private float hoverGlow;
        private long last = Util.getMillis();

        OrbitNode(int index, int count, Item baseItem, @Nullable EquipmentSlot equipSlot,
                  @Nullable HunterGearKind gearKind, @Nullable HunterTrialType trial, @Nullable HunterSkill skill) {
            super(0, 0, 0, 0, resolveLabel(baseItem, trial, skill));
            this.order = index;
            this.baseItem = baseItem;
            this.equipSlot = equipSlot;
            this.gearKind = gearKind;
            this.trial = trial;
            this.skill = skill;

            int rows = (count + 1) / 2;
            this.left = index < rows;
            int row = left ? index : index - rows;
            int inCol = left ? rows : count - rows;
            float dy = (row - (inCol - 1) / 2.0F) * rowGap;
            float ratio = dy / orbitY;
            float reach = orbitX * Mth.sqrt(Math.max(0.0F, 1.0F - ratio * ratio));
            this.targetX = wide / 2.0F + (left ? -reach : reach);
            this.targetY = stageY + dy;

            int room = Math.max(40, Math.round(left ? targetX - NODE_RADIUS - 14 : wide - (targetX + NODE_RADIUS + 14)));
            this.labelWidth = Math.min(room, Math.max(58, font.width(getMessage()) + 36));
            int nLeft = Math.round(targetX) - NODE_RADIUS - 2;
            int nRight = Math.round(targetX) + NODE_RADIUS + 2;
            int boxLeft = left ? nLeft - 6 - labelWidth : nLeft;
            int boxRight = left ? nRight : nRight + 6 + labelWidth;
            setRectangle(boxRight - boxLeft, NODE_RADIUS * 2 + 4, boxLeft, Math.round(targetY) - NODE_RADIUS - 2);
        }

        private static Component resolveLabel(Item item, @Nullable HunterTrialType t, @Nullable HunterSkill s) {
            if (t != null) return t.displayName();
            if (s != null) return Component.translatable(s.translationKey());
            return new ItemStack(item).getHoverName();
        }

        boolean isSelected() {
            return page == Page.ARSENAL ? selectedArsenalIndex == order : selectedOathIndex == order;
        }

        float reveal() {
            return (Util.getMillis() - pageOpened - 80.0F - order * 42.0F) / 360.0F;
        }

        float curX(float rev) {
            return Mth.lerp(SilverUi.settle(rev), wide / 2.0F, targetX);
        }

        float curY(float rev) {
            return Mth.lerp(SilverUi.settle(rev), (float) stageY, targetY);
        }

        int accentColor(SilverUi.Theme theme, @Nullable HunterData data) {
            if (gearKind != null) {
                ItemStack live = findPlayerGear(baseItem, equipSlot);
                if (live.isEmpty()) return theme.faint();
                return SilverUi.tierColor(HunterForgeRules.getTier(live), theme);
            }
            if (trial != null) {
                if (data != null && data.hasClearedTrial(trial)) return SilverUi.OK_GREEN;
                if (isTrialUnlocked(data, trial)) return trial == HunterTrialType.MOON_RECKONING ? theme.gold() : theme.accent();
                return theme.faint();
            }
            if (skill != null) {
                return skill == HunterSkill.MOON_JUDGMENT ? theme.gold() : theme.accent();
            }
            return theme.accent();
        }

        @Override
        public void onPress(InputWithModifiers input) {
            selectNode(this);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            float rev = reveal();
            if (rev <= 0.0F) return;
            long now = Util.getMillis();
            hoverGlow = Mth.clamp(hoverGlow + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 88.0F, 0, 1);
            last = now;

            SilverUi.Theme theme = SilverUi.theme();
            HunterData data = getData();
            float time = now / 1000.0F;
            float x = curX(rev);
            float y = curY(rev) + Mth.sin(time * 1.15F + order * 1.7F) * 1.15F;
            float settled = Mth.clamp(rev, 0.0F, 1.0F);
            float radius = NODE_RADIUS * (1.0F + 0.10F * hoverGlow + (isSelected() ? 0.07F : 0.0F)) * Math.min(1.0F, settled * 1.6F);

            ItemStack iconStack = new ItemStack(baseItem);
            boolean activeState = false;
            boolean pulseRing = false;
            boolean masterStar = false;
            int pipsFilled = 0;
            int pipsTotal = 0;
            String tagSuffix = "";

            if (gearKind != null) {
                ItemStack live = findPlayerGear(baseItem, equipSlot);
                if (!live.isEmpty()) {
                    iconStack = live;
                    HunterGearData gd = HunterForgeRules.getData(live);
                    activeState = true;
                    pipsFilled = gd.level();
                    pipsTotal = gd.maxLevelInTier();
                    tagSuffix = " T" + gd.tier();
                    int effMax = effectiveMaxTier(data, gearKind);
                    pulseRing = gd.canAscend(gearKind) && gd.tier() < effMax;
                    masterStar = gd.isMaxLevelInTier() && gd.tier() >= effMax;
                }
            } else if (trial != null) {
                boolean cleared = data != null && data.hasClearedTrial(trial);
                boolean ready = isTrialUnlocked(data, trial);
                activeState = cleared || ready;
                pulseRing = !cleared && ready;
                masterStar = cleared;
            } else if (skill != null) {
                boolean owned = data != null && data.hasSkill(skill);
                int lvl = owned ? data.getSkillLevel(skill) : 0;
                long gt = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
                boolean ready = owned && (data.isNoCooldown() || gt >= data.cooldownEnd(skill));
                activeState = owned;
                pulseRing = ready;
                pipsTotal = HunterSkillRules.MAX_LEVEL;
                pipsFilled = lvl;
                tagSuffix = owned ? " Lv." + lvl : "";
                masterStar = owned && lvl >= HunterSkillRules.MAX_LEVEL;
            }

            int col = accentColor(theme, data);
            // Crisp radial arrival ripple when each node snaps into its orbital slot
            if (rev > 0.72F && rev < 1.38F) {
                float rp = (rev - 0.72F) / 0.66F;
                SilverUi.ring(graphics, x, y, radius + rp * 11.0F, SilverUi.alpha(col, (1.0F - rp) * 0.58F));
            }
            SilverUi.pool(graphics, x, y + 3.0F, radius * 1.48F, radius * 1.48F, SilverUi.alpha(theme.shadow(), settled));
            SilverUi.disc(graphics, x, y, radius, theme.node());
            if (pulseRing) {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 3.1F + order);
                SilverUi.ring(graphics, x, y, radius + 2.0F + pulse * 2.4F, SilverUi.alpha(col, 0.80F - pulse * 0.55F));
            }
            int edge = isSelected() ? col : activeState ? SilverUi.mix(col, theme.ink(), 0.25F * hoverGlow) : theme.line();
            SilverUi.ring(graphics, x, y, radius, edge);
            if (isSelected()) SilverUi.ring(graphics, x, y, radius - 0.9F, edge);

            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            float iScale = radius / NODE_RADIUS;
            pose.scale(iScale, iScale);
            graphics.item(iconStack, -8, -8);
            pose.popMatrix();

            if (!activeState) {
                SilverUi.disc(graphics, x, y, radius - 1.0F, SilverUi.alpha(theme.node(), 0.58F));
            }
            if (masterStar) {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 2.5F + order);
                SilverUi.star(graphics, x + (left ? -radius * 0.72F : radius * 0.72F), y - radius * 0.72F,
                        0.68F, col, pulse);
            }

            float textAlpha = SilverUi.smooth(settled * 1.3F - 0.3F);
            if (textAlpha <= 0.02F) return;

            String fullLabel = SilverUi.fit(font, getMessage().getString() + tagSuffix, labelWidth);
            int tw = font.width(fullLabel);
            int tx = left ? Math.round(targetX) - NODE_RADIUS - 7 - tw : Math.round(targetX) + NODE_RADIUS + 8;
            int ty = Math.round(targetY) - 8;
            int nameCol = isSelected() ? col : activeState ? theme.ink() : theme.sub();
            SilverUi.text(graphics, font, fullLabel, tx, ty, SilverUi.alpha(nameCol, textAlpha));

            // Crisp status pips / bar underneath outward label (fits 5, 7, or 8 pips cleanly)
            if (pipsTotal > 0) {
                int pw = pipsTotal >= 7 ? 4 : 6;
                int gap = pipsTotal >= 7 ? 1 : 2;
                int totalW = pipsTotal * pw + (pipsTotal - 1) * gap;
                int px = left ? Math.round(targetX) - NODE_RADIUS - 7 - totalW : tx;
                for (int p = 0; p < pipsTotal; p++) {
                    int pc = p < pipsFilled ? col : theme.line();
                    graphics.fill(px, ty + 11, px + pw, ty + 14, SilverUi.alpha(pc, textAlpha));
                    px += pw + gap;
                }
            } else {
                int bw = 18;
                int bx = left ? Math.round(targetX) - NODE_RADIUS - 7 - bw : tx;
                int bc = activeState ? col : theme.line();
                graphics.fill(bx, ty + 11, bx + bw, ty + 14, SilverUi.alpha(bc, textAlpha));
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private final class TabButton extends AbstractButton {
        final Page target;
        private float hover;
        private long last = Util.getMillis();

        TabButton(int x, int y, int w, int h, Component label, Page target) {
            super(x, y, w, h, label);
            this.target = target;
        }

        @Override
        public void onPress(InputWithModifiers input) { switchPage(target); }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            hover = Mth.clamp(hover + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 85.0F, 0, 1);
            last = now;
            int col = page == target ? SilverUi.BAND_TEXT : SilverUi.mix(SilverUi.BAND_SUB, SilverUi.BAND_TEXT, hover);
            String label = SilverUi.fit(font, getMessage().getString(), getWidth() - 6);
            graphics.text(font, label, getX() + (getWidth() - font.width(label)) / 2, getY() + 6, col, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class CloseButton extends AbstractButton {
        CloseButton(int x, int y, int w, int h) { super(x, y, w, h, Component.literal("×")); }
        @Override public void onPress(InputWithModifiers input) { onClose(); }
        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            graphics.text(font, "×", getX() + 4, getY() + 6, isHovered() ? SilverUi.BAND_TEXT : SilverUi.BAND_SUB, false);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class ChapterButton extends AbstractButton {
        private final int index;
        private final ItemStack icon;
        private float glow;
        private long last = Util.getMillis();

        ChapterButton(int index, int x, int y, int w, int h) {
            super(x, y, w, h, Component.translatable(HunterCodexBook.CHAPTERS.get(index).titleKey()));
            this.index = index;
            this.icon = new ItemStack(HunterCodexBook.CHAPTERS.get(index).icon().get());
        }

        @Override public void onPress(InputWithModifiers input) { openChapter(index); }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 88.0F, 0, 1);
            last = now;
            SilverUi.Theme theme = SilverUi.theme();
            boolean open = index == codexChapter;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            if (open || glow > 0.01F) {
                SilverUi.round(graphics, x, y, w, h, 6, SilverUi.alpha(theme.node(), open ? 0.94F : 0.56F * glow));
            }
            if (open) graphics.fill(x, y + 4, x + 2, y + h - 4, theme.accent());
            SilverUi.text(graphics, font, String.format("%02d", index + 1), x + 7, y + (h - 8) / 2, open ? theme.accent() : theme.faint());
            graphics.item(icon, x + 22, y + (h - 16) / 2);
            SilverUi.text(graphics, font, SilverUi.fit(font, getMessage().getString(), w - 45), x + 41, y + (h - 8) / 2,
                    open ? theme.ink() : SilverUi.mix(theme.sub(), theme.ink(), glow));
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class TrialStepButton extends AbstractButton {
        private final int index;
        private float glow;
        private long last = Util.getMillis();

        TrialStepButton(int index, int x, int y, int w, int h, Component label) {
            super(x, y, w, h, label);
            this.index = index;
        }

        @Override public void onPress(InputWithModifiers input) { openCodexTrial(index); }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 88.0F, 0, 1);
            last = now;
            SilverUi.Theme theme = SilverUi.theme();
            HunterData data = getData();
            boolean sel = index == codexTrial;
            boolean cleared = data != null && data.hasClearedTrial(HunterTrialType.values()[index]);
            int col = cleared ? SilverUi.OK_GREEN : theme.accent();
            int edge = sel ? col : cleared ? SilverUi.alpha(col, 0.55F + 0.30F * glow) : SilverUi.mix(theme.line(), theme.sub(), glow);
            int fill = sel ? SilverUi.alpha(col, 0.22F) : cleared ? SilverUi.alpha(col, 0.12F + 0.06F * glow) : SilverUi.alpha(theme.line(), 0.20F + 0.12F * glow);
            SilverUi.round(graphics, getX(), getY(), getWidth(), getHeight(), 5, edge);
            SilverUi.round(graphics, getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2, 4, theme.node());
            SilverUi.round(graphics, getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2, 4, fill);
            String txt = SilverUi.fit(font, getMessage().getString(), getWidth() - 6);
            SilverUi.centered(graphics, font, Component.literal(txt), getX() + getWidth() / 2, getY() + 4,
                    sel ? (cleared ? SilverUi.OK_GREEN : theme.ink()) : cleared ? theme.ink() : SilverUi.mix(theme.sub(), theme.ink(), glow));
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class TierChipButton extends AbstractButton {
        private final int tier;
        TierChipButton(int tier, int x, int y, int w, int h) {
            super(x, y, w, h, Component.literal("T" + tier));
            this.tier = tier;
        }
        @Override public void onPress(InputWithModifiers input) { codexForgeTier = tier; }
        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            SilverUi.Theme theme = SilverUi.theme();
            boolean sel = codexForgeTier == tier;
            int tCol = SilverUi.tierColor(tier, theme);
            SilverUi.round(graphics, getX(), getY(), getWidth(), getHeight(), 4, sel ? tCol : theme.line());
            SilverUi.round(graphics, getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2, 3,
                    sel ? SilverUi.alpha(tCol, 0.25F) : theme.node());
            SilverUi.centered(graphics, font, getMessage(), getX() + getWidth() / 2, getY() + 3, sel ? theme.ink() : theme.sub());
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class ItemChip extends AbstractButton {
        private final int index;
        private final ItemStack stack;
        private float glow;
        private long last = Util.getMillis();

        ItemChip(int index, int x, int y) {
            super(x, y, 22, 22, new ItemStack(HunterCodexBook.ITEMS.get(index).item().get()).getHoverName());
            this.index = index;
            this.stack = new ItemStack(HunterCodexBook.ITEMS.get(index).item().get());
        }

        @Override public void onPress(InputWithModifiers input) { openCodexItem(index); }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 88.0F, 0, 1);
            last = now;
            SilverUi.Theme theme = SilverUi.theme();
            boolean open = index == codexItem;
            SilverUi.round(graphics, getX(), getY(), 22, 22, 5, open ? theme.accent() : SilverUi.mix(theme.line(), theme.sub(), glow));
            SilverUi.round(graphics, getX() + 1, getY() + 1, 20, 20, 4, theme.node());
            graphics.item(stack, getX() + 3, getY() + 3);
            if (isHovered()) hoveredStack = stack;
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class GhostNavButton extends AbstractButton {
        private final Runnable action;
        private float glow;
        private long last = Util.getMillis();

        GhostNavButton(int x, int y, int w, int h, Component label, Runnable action) {
            super(x, y, w, h, label);
            this.action = action;
        }

        @Override public void onPress(InputWithModifiers input) { action.run(); }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - last, 80) / 88.0F, 0, 1);
            last = now;
            SilverUi.Theme theme = SilverUi.theme();
            if (glow > 0.01F) SilverUi.round(graphics, getX(), getY(), getWidth(), getHeight(), 5, SilverUi.alpha(theme.line(), 0.35F * glow));
            SilverUi.centered(graphics, font, getMessage(), getX() + getWidth() / 2, getY() + 4,
                    SilverUi.mix(theme.sub(), theme.ink(), glow));
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}

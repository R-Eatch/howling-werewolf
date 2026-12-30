package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfSkinIds;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.network.CompanionActionPacket;
import com.howlingwerewolf.network.SetClawSlotPacket;
import com.howlingwerewolf.network.ToggleAbilityPacket;
import com.howlingwerewolf.network.ToggleBeastModePacket;
import com.howlingwerewolf.network.ToggleNightVisionPacket;
import com.howlingwerewolf.network.ToggleQuadrupedModePacket;
import com.howlingwerewolf.network.UnlockAbilityPacket;
import com.howlingwerewolf.network.UpgradeTreeSkillPacket;
import com.howlingwerewolf.network.UseAbilityPacket;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The world falls away to moonlight and the player's skills float around them. A letterbox holds
 * the navigation above and whatever is in focus below; between the bands stands tonight's moon,
 * ringed by experience, with the player's own form in front of it.
 */
public final class WerewolfProgressionScreen extends Screen {
    private static final String KEY = "screen.howlingwerewolf.";
    private static final int MIN_WIDTH = 560, MIN_HEIGHT = 320, COMFORT_WIDTH = 640, COMFORT_HEIGHT = 360;
    private static final int TOP_BAND = 28, THIN_BAND = 16, MARGIN = 12, NODE_RADIUS = 12, HEADER = 30;
    private static final int XP_TICKS = 64;
    private static final int TREE_ACTIONS = 104, ABILITY_ACTIONS = 142, BULLET_INDENT = 9;
    private static final int GUIDE_HEADER = 50, GUIDE_FOOTER = 30, RECIPE_WIDTH = 104;
    private static final int TRIAL_RIBBON = 22;
    private record TrialEntry(String id, MoonOathRitual ritual, int requiredLevel) {}
    private static final List<TrialEntry> TRIAL_ENTRIES = List.of(
            new TrialEntry("overworld", MoonOathRitual.OVERWORLD_TRIAL, StageTrialType.OVERWORLD.requiredLevel()),
            new TrialEntry("nether", MoonOathRitual.NETHER_TRIAL, StageTrialType.NETHER.requiredLevel()),
            new TrialEntry("end", MoonOathRitual.END_TRIAL, StageTrialType.END.requiredLevel()),
            new TrialEntry("alpha", MoonOathRitual.ALPHA_TRIAL, AlphaTrialManager.MIN_LEVEL));
    /** The open chapter, item and trial are kept for the rest of the game session; a new session starts at the default. */
    private static int chapter, itemEntry, trialEntry = -1;

    private Page page = Page.TREE;
    private WerewolfTreeSkill selectedSkill = WerewolfTreeSkill.DAMAGE;
    private WerewolfAbility selectedAbility = WerewolfAbility.NIGHT_VISION;
    private final List<Node> nodes = new ArrayList<>();
    private final List<TabButton> tabs = new ArrayList<>();
    private final List<TrialStepButton> trialButtons = new ArrayList<>();
    private final List<Line> article = new ArrayList<>();
    private final MoonUi.Backdrop backdrop = new MoonUi.Backdrop();

    private MoonUi.Pill upgrade, reset, unlock, summon, toggleForm, toggleVision, clawLeft, clawRight, bite, surge, howl, beast, clawSwitch, scentMode, scentUse;
    private float uiScale = 1;
    private int wide, tall, band, stageBottom, moonY, moonRadius, orbitX, orbitY, rowGap;
    private int articleX, articleY, articleWidth, articleHeight, articleLength;
    private int railX, railWidth, cardX, cardY, cardWidth, cardHeight, figureWidth;
    private List<WerewolfGuideBook.Shown> recipes = List.of();
    private int recipeIndex;
    private ItemStack hoveredStack = ItemStack.EMPTY;
    private float frameBlend, moonX = -1, scroll, scrollGoal, underlineX = -1, underlineWidth, rotation = -24;
    private boolean dragging, draggingScroll;
    private long pageOpened = Util.getMillis(), lastFrame = pageOpened;
    private boolean builtForWerewolf, builtWithMoonfallHint;
    private @Nullable RemotePlayer figure;

    public WerewolfProgressionScreen() {
        super(Component.translatable("screen.howlingwerewolf.progression"));
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        clearWidgets();
        nodes.clear();
        tabs.clear();
        trialButtons.clear();
        upgrade = reset = unlock = summon = toggleForm = toggleVision = clawLeft = clawRight = bite = surge = howl = beast = clawSwitch = scentMode = scentUse = null;
        float fit = Math.min((float) width / MIN_WIDTH, (float) height / MIN_HEIGHT);
        uiScale = fit < 1 ? fit : Math.max(1, (int) Math.min((float) width / COMFORT_WIDTH, (float) height / COMFORT_HEIGHT));
        wide = Math.round(width / uiScale);
        tall = Math.round(height / uiScale);
        WerewolfData data = getData();
        builtForWerewolf = data != null && data.isWerewolf();
        builtWithMoonfallHint = showMoonfallHint(data);
        layout(data);
        buildTabs();
        if (data != null && data.isWerewolf()) {
            if (page == Page.TREE) buildTree();
            else if (page == Page.ABILITIES) buildAbilities();
        }
        if (page == Page.GUIDE) buildGuide(data);
        refresh();
    }

    private void layout(@Nullable WerewolfData data) {
        boolean stage = page == Page.TREE || page == Page.ABILITIES;
        if (stage && data != null && data.isWerewolf()) band = Math.max(60, 26 + longestDescription() * 10 + 6);
        else band = stage ? 30 + 11 * notWerewolfLines(data).size() : THIN_BAND;
        stageBottom = tall - band;
        int height = stageBottom - TOP_BAND;
        if (stage) {
            int room = height - HEADER - 12;
            moonRadius = Math.min(room / 2 - 14, Math.round(wide * 0.165F));
            moonY = TOP_BAND + HEADER + room / 2;
            int rows = page == Page.TREE ? WerewolfTreeSkill.values().length / 2 : (WerewolfAbility.values().length + 1) / 2;
            int maxSpan = Math.min(moonY - TOP_BAND - NODE_RADIUS - 6, stageBottom - moonY - NODE_RADIUS - 6);
            rowGap = Math.min(56, Math.max(20, maxSpan * 2 / Math.max(rows - 1, 1)));
            orbitX = Math.max(moonRadius + 40, Math.round(wide * 0.25F));
            orbitY = rowGap * (rows - 1) / 2 + 34;
        } else {
            String shown = WerewolfGuideBook.CHAPTERS.get(chapter).id();
            railX = MARGIN;
            railWidth = Math.min(150, Math.round(wide * 0.26F));
            cardX = railX + railWidth + 12;
            cardY = TOP_BAND + 10;
            cardWidth = wide - MARGIN - cardX;
            cardHeight = stageBottom - 10 - cardY;
            boolean trial = shown.equals("trial");
            figureWidth = trial ? Math.round(cardWidth * 0.38F) : shown.equals("items") ? RECIPE_WIDTH : 0;
            int chips = shown.equals("items") ? (WerewolfGuideBook.ITEMS.size() + itemsPerRow() - 1) / itemsPerRow() * 26 + 6 : 0;
            int ribbon = trial ? TRIAL_RIBBON : 0;
            articleX = cardX + 16;
            articleY = cardY + GUIDE_HEADER + ribbon + chips;
            articleWidth = cardWidth - 40 - figureWidth;
            articleHeight = cardY + cardHeight - GUIDE_FOOTER - articleY;
            int room = cardHeight - GUIDE_HEADER - GUIDE_FOOTER - ribbon;
            int altarTop = trial ? 14 : 0;
            int altarRoom = Math.max(40, room - altarTop);
            moonRadius = Math.max(16, Math.min(figureWidth / 2 - 14, altarRoom / 2 - 8));
            moonY = cardY + GUIDE_HEADER + ribbon + altarTop + altarRoom / 2;
        }
    }

    private int stageCenter() {
        if (page == Page.GUIDE) return figureWidth > 0 ? cardX + cardWidth - 16 - figureWidth / 2 : cardX + cardWidth / 2;
        return wide / 2;
    }

    private int longestDescription() {
        int most = 0, room = wide - MARGIN * 2 - (page == Page.TREE ? TREE_ACTIONS : ABILITY_ACTIONS);
        if (page == Page.TREE) for (WerewolfTreeSkill skill : WerewolfTreeSkill.values())
            most = Math.max(most, font.split(Component.translatable(skill.translationKey() + ".desc"), room).size());
        else for (WerewolfAbility ability : WerewolfAbility.values())
            most = Math.max(most, font.split(Component.translatable(ability.translationKey() + ".desc"), room).size());
        return most;
    }

    private void buildTabs() {
        record Entry(Component label, Runnable action, @Nullable Page page) {}
        List<Entry> entries = List.of(
                new Entry(Component.translatable(KEY + "tab.tree"), () -> switchPage(Page.TREE), Page.TREE),
                new Entry(Component.translatable(KEY + "tab.abilities"), () -> switchPage(Page.ABILITIES), Page.ABILITIES),
                new Entry(Component.translatable(KEY + "tab.guide"), () -> switchPage(Page.GUIDE), Page.GUIDE),
                new Entry(Component.translatable(KEY + "tab.skins"), () -> minecraft.setScreen(new WerewolfSkinScreen(this)), null),
                new Entry(Component.translatable(KEY + "companion.shortcut"), () -> ClientPacketDistributor.sendToServer(
                        new CompanionActionPacket(CompanionActionPacket.Action.OPEN, CompanionActionPacket.NO_TARGET)), null));
        int total = 0;
        for (Entry entry : entries) total += font.width(entry.label()) + 14;
        // A long translation shortens the words rather than pushing the row off the screen.
        int room = wide - MARGIN * 2 - 36 - 60;
        float squeeze = Math.min(1, (float) room / total);
        int x = wide - MARGIN - 36 - Math.round(total * squeeze);
        for (Entry entry : entries) {
            int tabWidth = Math.round((font.width(entry.label()) + 14) * squeeze);
            java.util.function.BooleanSupplier badge = entry.page() == Page.GUIDE
                    ? () -> com.howlingwerewolf.moonfall.client.MoonfallClientHints.hasUnreadBadge(getData())
                    : () -> false;
            tabs.add(addRenderableWidget(new TabButton(x, 4, tabWidth, 20, entry.label(), entry.page(), entry.action(), badge)));
            x += tabWidth;
        }
        addRenderableWidget(new MoonUi.ThemeToggle(wide - MARGIN - 32, 7, this::rebuildWidgets));
        addRenderableWidget(new TabButton(wide - MARGIN - 12, 4, 14, 20, Component.literal("×"), null, this::onClose, () -> false));
    }

    private void buildTree() {
        WerewolfTreeSkill[] skills = WerewolfTreeSkill.values();
        for (int i = 0; i < skills.length; i++) nodes.add(addRenderableWidget(new Node(skills[i], null, i, skills.length, treeIcon(skills[i]))));
        int top = stageBottom + 8, right = wide - MARGIN;
        upgrade = addRenderableWidget(new MoonUi.Pill(right - 40, top, 40, 20, Component.literal("+"), true, () -> {
            ClientPacketDistributor.sendToServer(new UpgradeTreeSkillPacket(selectedSkill));
            upgrade.active = false;
        }));
        reset = addRenderableWidget(new MoonUi.Pill(right - 72, top + 25, 72, 16, Component.translatable(KEY + "reset"), false,
                () -> minecraft.setScreen(new WerewolfResetConfirmScreen(this)))
                .hint(() -> Component.translatable(KEY + "reset.summary")));
    }

    private void buildAbilities() {
        WerewolfAbility[] abilities = WerewolfAbility.values();
        for (int i = 0; i < abilities.length; i++) nodes.add(addRenderableWidget(new Node(null, abilities[i], i, abilities.length, abilityIcon(abilities[i]))));
        int top = stageBottom + 8, right = wide - MARGIN, row = top + 25;
        unlock = addRenderableWidget(new MoonUi.Pill(right - 80, top, 80, 20, Component.translatable(KEY + "unlock"), true, () -> {
            ClientPacketDistributor.sendToServer(new UnlockAbilityPacket(selectedAbility));
            unlock.active = false;
        }));
        summon = addRenderableWidget(new MoonUi.Pill(right - 80, row, 80, 16, Component.translatable(KEY + "use"), false,
                () -> ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.SUMMON_WOLF_SPIRIT))));
        toggleForm = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("G"), false,
                () -> ClientPacketDistributor.sendToServer(new ToggleQuadrupedModePacket())));
        toggleVision = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("V"), false,
                () -> ClientPacketDistributor.sendToServer(new ToggleNightVisionPacket())));
        clawLeft = addRenderableWidget(new MoonUi.Pill(right - 62, row, 30, 16, Component.literal("<"), false, () -> changeClawSlot(-1)));
        clawRight = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal(">"), false, () -> changeClawSlot(1)));
        bite = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("B"), false, ClientForgeEvents::useBloodyBite));
        howl = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("Y"), false,
                () -> ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.SEISMIC_HOWL))));
        surge = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("R"), false,
                () -> ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.MOONBLOOD_SURGE))));
        // Long, Tool and Fire Claws can be switched off once learned, and on again at no cost.
        clawSwitch = addRenderableWidget(new MoonUi.Pill(right - 80, row, 80, 16, Component.translatable(KEY + "ability_disable"), false,
                () -> ClientPacketDistributor.sendToServer(new ToggleAbilityPacket(selectedAbility))));
        scentMode = addRenderableWidget(new MoonUi.Pill(right - 104, row, 72, 16, Component.translatable(KEY + "scent_mode"), false,
                ClientScentTracking::cycleModeFromUi));
        scentUse = addRenderableWidget(new MoonUi.Pill(right - 30, row, 30, 16, Component.literal("X"), false,
                ClientScentTracking::triggerFromUi));
    }

    /** The tutorial: the chapter rail, the open chapter's text and its own controls. */
    private void buildGuide(@Nullable WerewolfData data) {
        List<WerewolfGuideBook.Chapter> chapters = WerewolfGuideBook.CHAPTERS;
        int railTop = TOP_BAND + 36;
        int chapterStep = Math.min(22, Math.max(11, (stageBottom - railTop - 6) / chapters.size()));
        for (int i = 0; i < chapters.size(); i++)
            addRenderableWidget(new ChapterButton(i, railX, railTop + i * chapterStep, railWidth, chapterStep - 2));
        WerewolfGuideBook.Chapter shown = chapters.get(chapter);
        int footer = cardY + cardHeight - 22, right = cardX + cardWidth - 14;
        if (chapter > 0) {
            Component label = Component.literal("\u2039 ").append(Component.translatable(KEY + chapters.get(chapter - 1).title()));
            addRenderableWidget(new CompanionUi.UiButton(cardX + 8, footer, font.width(label) + 14, 16, label, CompanionUi.Look.GHOST, () -> openChapter(chapter - 1)));
        }
        if (chapter < chapters.size() - 1) {
            Component label = Component.translatable(KEY + chapters.get(chapter + 1).title()).copy().append(" \u203A");
            int width = font.width(label) + 14;
            addRenderableWidget(new CompanionUi.UiButton(right + 6 - width, footer, width, 16, label, CompanionUi.Look.GHOST, () -> openChapter(chapter + 1)));
        }
        recipes = List.of();
        switch (shown.id()) {
            case "trial" -> buildTrialButtons(data);
            case "beast" -> beast = addRenderableWidget(headerPill(KEY + "guide.beast.toggle", () -> ClientPacketDistributor.sendToServer(new ToggleBeastModePacket())));
            case "companions" -> addRenderableWidget(headerPill(KEY + "guide.companions.open", () -> ClientPacketDistributor.sendToServer(
                    new CompanionActionPacket(CompanionActionPacket.Action.OPEN, CompanionActionPacket.NO_TARGET))));
            case "items" -> {
                int perRow = itemsPerRow();
                for (int i = 0; i < WerewolfGuideBook.ITEMS.size(); i++) {
                    addRenderableWidget(new ItemChip(i, cardX + 16 + i % perRow * 26, cardY + GUIDE_HEADER + i / perRow * 26));
                }
                recipes = WerewolfGuideBook.recipes(WerewolfGuideBook.ITEMS.get(itemEntry).item().get());
                recipeIndex = Mth.clamp(recipeIndex, 0, Math.max(0, recipes.size() - 1));
                if (recipes.size() > 1) {
                    int x = cardX + cardWidth - 16 - figureWidth;
                    int y = articleY + 80;
                    addRenderableWidget(recipeButton(x, y, "‹", "previous", -1));
                    addRenderableWidget(recipeButton(x + RECIPE_WIDTH - 18, y, "›", "next", 1));
                }
            }
            default -> {}
        }
        MoonUi.Theme theme = MoonUi.theme();
        article.clear();
        if (shown.id().equals("trial")) {
            int selected = activeTrial(data);
            TrialEntry entry = TRIAL_ENTRIES.get(selected);
            boolean cleared = trialCleared(data, selected);
            if (selected == TRIAL_ENTRIES.size() - 1) {
                write(Component.translatable(cleared ? KEY + "trial.unlocked" : KEY + "trial.locked"),
                        cleared ? theme.accent() : theme.faint(), 7);
            } else {
                write(Component.translatable(KEY + (cleared ? "guide.trial.status.cleared" : "guide.trial.status.pending")),
                        cleared ? theme.accent() : theme.faint(), 7);
            }
            String prefix = KEY + "guide.trial." + entry.id() + ".";
            write(Component.translatable(prefix + "intro"), theme.ink(), 7);
            writeBullet(Component.translatable(prefix + "materials"), theme.sub(), 6);
            writeBullet(Component.translatable(prefix + "requirements"), theme.sub(), 6);
            writeBullet(Component.translatable(prefix + "rewards"), theme.sub(), 6);
            writeBullet(Component.translatable(prefix + "warning"), theme.accent(), 4);
        } else if (shown.id().equals("items")) {
            WerewolfGuideBook.Entry entry = WerewolfGuideBook.ITEMS.get(itemEntry);
            write(Component.translatable(KEY + shown.lines().get(0)), theme.faint(), 7);
            write(new ItemStack(entry.item().get()).getHoverName(), theme.ink(), 5);
            write(Component.translatable(KEY + "guide.item." + entry.id()), theme.sub(), 0);
        } else {
            boolean lead = true;
            for (String line : shown.lines()) {
                if (line.startsWith("\u2022")) writeBullet(Component.translatable(KEY + line.substring(1)), theme.sub(), 6);
                else if (line.startsWith("!")) writeBullet(Component.translatable(KEY + line.substring(1)), theme.accent(), 6);
                else write(Component.translatable(KEY + line), lead ? theme.ink() : theme.sub(), 8);
                lead = false;
            }
        }
        if (builtWithMoonfallHint) {
            com.howlingwerewolf.moonfall.client.MoonfallClientHints.markRead(data);
            var clue = Component.translatable(com.howlingwerewolf.moonfall.client.MoonfallClientHints.GUIDE_CLUE_KEY)
                    .withStyle(net.minecraft.ChatFormatting.BOLD);
            writeMarked(clue, MoonUi.tint(
                    com.howlingwerewolf.moonfall.client.MoonfallClientHints.COLOR_ON_LIGHT,
                    com.howlingwerewolf.moonfall.client.MoonfallClientHints.COLOR_ON_DARK), 2, Mark.STAR, 15);
        }
        finishArticle();
    }

    private boolean showMoonfallHint(@Nullable WerewolfData data) {
        return page == Page.GUIDE && WerewolfGuideBook.CHAPTERS.get(chapter).id().equals("beast")
                && com.howlingwerewolf.moonfall.client.MoonfallClientHints.isHintAvailable(data);
    }

    private void buildTrialButtons(@Nullable WerewolfData data) {
        int count = TRIAL_ENTRIES.size();
        int gap = 10, pillHeight = 16;
        int avail = Math.max(80, cardWidth - 32 - gap * (count - 1));
        int[] widths = new int[count];
        int sum = 0;
        for (int i = 0; i < count; i++) {
            Component label = Component.translatable(KEY + "guide.trial.step." + TRIAL_ENTRIES.get(i).id());
            widths[i] = Math.max(36, font.width(label) + 10);
            sum += widths[i];
        }
        if (sum > avail) {
            float scale = (float) avail / sum;
            sum = 0;
            for (int i = 0; i < count; i++) {
                widths[i] = Math.max(24, Math.floorDiv((int) (widths[i] * scale), 1));
                sum += widths[i];
            }
        } else if (avail - sum > 0) {
            int extra = Math.min((avail - sum) / count, 8);
            sum = 0;
            for (int i = 0; i < count; i++) {
                widths[i] += extra;
                sum += widths[i];
            }
        }
        int totalWidth = sum + gap * (count - 1);
        int x = cardX + 16 + Math.max(0, (cardWidth - 32 - totalWidth) / 2);
        int y = cardY + GUIDE_HEADER - 1;
        for (int i = 0; i < count; i++) {
            Component label = Component.translatable(KEY + "guide.trial.step." + TRIAL_ENTRIES.get(i).id());
            trialButtons.add(addRenderableWidget(new TrialStepButton(i, x, y, widths[i], pillHeight, label)));
            x += widths[i] + gap;
        }
    }

    private int activeTrial(@Nullable WerewolfData data) {
        if (trialEntry < 0 || trialEntry >= TRIAL_ENTRIES.size()) {
            int stage = data == null ? 0 : data.getTrialStage();
            trialEntry = Mth.clamp(stage, 0, TRIAL_ENTRIES.size() - 1);
        }
        return trialEntry;
    }

    private static boolean trialCleared(@Nullable WerewolfData data, int index) {
        if (data == null) return false;
        return index == TRIAL_ENTRIES.size() - 1 ? data.hasDefeatedAlpha() : data.getTrialStage() >= index + 1;
    }

    private MoonUi.Pill headerPill(String key, Runnable action) {
        Component label = Component.translatable(key);
        int width = font.width(label) + 22;
        return new MoonUi.Pill(cardX + cardWidth - 14 - width, cardY + 18, width, 18, label, true, action);
    }

    private int itemsPerRow() { return Math.max(1, (cardWidth - 32) / 26); }

    private CompanionUi.UiButton recipeButton(int x, int y, String arrow, String direction, int step) {
        CompanionUi.UiButton button = new CompanionUi.UiButton(x, y, 18, 16, Component.literal(arrow), CompanionUi.Look.SOFT,
                () -> recipeIndex = Math.floorMod(recipeIndex + step, recipes.size()));
        button.setTooltip(Tooltip.create(Component.translatable(KEY + "guide.recipe." + direction)));
        return button;
    }

    private static String statusKey(@Nullable WerewolfData data) {
        if (data != null && data.isBeastMode()) return "beast";
        if (data != null && data.isQuadrupedMode()) return "quadruped";
        if (data != null && data.isWerewolf()) return "werewolf";
        return data != null && data.isInfected() ? "infected" : "uninfected";
    }

    private void openChapter(int index) {
        chapter = Mth.clamp(index, 0, WerewolfGuideBook.CHAPTERS.size() - 1);
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void openItem(int index) {
        itemEntry = index;
        recipeIndex = 0;
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void openTrial(int index) {
        trialEntry = Mth.clamp(index, 0, TRIAL_ENTRIES.size() - 1);
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void write(Component text, int color, int gapAfter) {
        writeMarked(text, color, gapAfter, Mark.NONE, 0);
    }

    /** A list entry: the mark hangs in the margin so wrapped lines align under the text. */
    private void writeBullet(Component text, int color, int gapAfter) {
        writeMarked(text, color, gapAfter, Mark.DOT, BULLET_INDENT);
    }

    private void writeMarked(Component text, int color, int gapAfter, Mark mark, int indent) {
        List<FormattedCharSequence> lines = font.split(text, articleWidth - indent);
        for (int i = 0; i < lines.size(); i++) {
            article.add(new Line(lines.get(i), color, i == lines.size() - 1 ? gapAfter : 0, indent, i == 0 ? mark : Mark.NONE));
        }
    }

    private void finishArticle() {
        int length = 0;
        for (Line line : article) length += 10 + line.gap();
        articleLength = length;
        scrollGoal = Mth.clamp(scrollGoal, 0, Math.max(0, articleLength - articleHeight));
    }

    private void changeClawSlot(int delta) {
        WerewolfData data = getData();
        if (data == null || !data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) return;
        int slot = Math.floorMod(data.getClawHotbarSlot() + delta, 9);
        data.setClawHotbarSlot(slot);
        ClientPacketDistributor.sendToServer(new SetClawSlotPacket(slot));
    }

    private void switchPage(Page target) {
        if (page == target) return;
        page = target;
        pageOpened = Util.getMillis();
        scroll = scrollGoal = 0;
        rebuildWidgets();
    }

    private void select(Node node) {
        if (node.skill != null) selectedSkill = node.skill;
        else selectedAbility = node.ability;
        refresh();
    }

    private @Nullable Node selectedNode() {
        for (Node node : nodes) if (node.selected()) return node;
        return null;
    }

    @Override
    public void tick() {
        WerewolfData data = getData();
        if ((data != null && data.isWerewolf()) != builtForWerewolf || builtWithMoonfallHint != showMoonfallHint(data)) {
            rebuildWidgets();
            return;
        }
        refresh();
    }

    private void refresh() {
        WerewolfData data = getData();
        if (upgrade != null) upgrade.active = canUpgrade(data, selectedSkill);
        if (reset != null) reset.active = canReset(data);
        if (unlock != null) {
            boolean owned = data != null && data.hasAbility(selectedAbility);
            unlock.active = canUnlock(data, selectedAbility);
            unlock.setMessage(Component.translatable(owned ? KEY + "unlocked" : KEY + "unlock"));
            control(summon, data, WerewolfAbility.SUMMON_WOLF_SPIRIT);
            control(toggleForm, data, WerewolfAbility.QUADRUPED_FORM);
            control(toggleVision, data, WerewolfAbility.NIGHT_VISION);
            control(clawLeft, data, WerewolfAbility.EMPTY_CLAW_SLOT);
            control(clawRight, data, WerewolfAbility.EMPTY_CLAW_SLOT);
            control(bite, data, WerewolfAbility.BLOODY_BITE);
            control(howl, data, WerewolfAbility.SEISMIC_HOWL);
            control(surge, data, WerewolfAbility.MOONBLOOD_SURGE);
            control(scentMode, data, WerewolfAbility.SCENT_TRACKING);
            control(scentUse, data, WerewolfAbility.SCENT_TRACKING);
            clawSwitch.visible = selectedAbility.switchable();
            clawSwitch.active = data != null && data.hasAbility(selectedAbility);
            clawSwitch.setMessage(Component.translatable(data != null && data.isAbilityDisabled(selectedAbility)
                    ? KEY + "ability_enable" : KEY + "ability_disable"));
        }
        if (beast != null) beast.active = data != null && data.isTransformed() && data.hasDefeatedAlpha();
    }

    private void control(MoonUi.Pill pill, @Nullable WerewolfData data, WerewolfAbility owner) {
        pill.visible = selectedAbility == owner;
        pill.active = data != null && data.hasAbility(owner);
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float logicalX = mouseX / uiScale, logicalY = mouseY / uiScale;
        long now = Util.getMillis();
        frameBlend = 1 - (float) Math.exp(-Math.min(now - lastFrame, 100) / 90F);
        lastFrame = now;
        moonX = moonX < 0 ? stageCenter() : Mth.lerp(frameBlend, moonX, stageCenter());
        scroll = Mth.lerp(frameBlend, scroll, scrollGoal);
        MoonUi.Theme theme = MoonUi.theme();
        WerewolfData data = getData();
        boolean hoverThemeToggle = false;
        graphics.pose().pushMatrix();
        try {
            graphics.pose().scale(uiScale, uiScale);
            backdrop.draw(graphics, theme, wide, tall, moonX, moonY, logicalX, logicalY);
            boolean stage = page == Page.TREE || page == Page.ABILITIES;
            if (page == Page.GUIDE) drawGuide(graphics, theme, data, logicalX, logicalY);
            else drawMoonAndFigure(graphics, theme, data, stage, logicalX, logicalY);
            if (stage) drawStage(graphics, theme, data);
            else drawArticle(graphics, theme);
            drawBands(graphics, data, logicalX, logicalY);
            super.extractRenderState(graphics, Math.round(logicalX), Math.round(logicalY), partialTick);
            for (var child : children()) {
                if (child instanceof MoonUi.ThemeToggle button && button.isHovered()) {
                    hoverThemeToggle = true;
                    break;
                }
            }
        } finally {
            graphics.pose().popMatrix();
        }
        if (!hoveredStack.isEmpty()) {
            graphics.setTooltipForNextFrame(font, List.of(hoveredStack.getHoverName().getVisualOrderText()), mouseX, mouseY);
        } else if (hoverThemeToggle) {
            graphics.setTooltipForNextFrame(font, font.split(Component.translatable(KEY + "theme"), 160), mouseX, mouseY);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // The canvas below is the background; the world only shows while it washes in.
    }

    private void drawMoonAndFigure(GuiGraphicsExtractor graphics, MoonUi.Theme theme, @Nullable WerewolfData data, boolean stage, float mouseX, float mouseY) {
        float shiftX = (mouseX - moonX) * -0.006F, shiftY = (mouseY - moonY) * -0.006F;
        MoonUi.moon(graphics, moonX + shiftX, moonY + shiftY, moonRadius, MoonUi.moonPhase(), theme);
        float ringRadius = moonRadius + 8;
        float progress = 0;
        if (data != null && data.isWerewolf()) {
            int needed = data.getExperienceForNextLevel();
            progress = needed == 0 ? 1 : Math.min(1, (float) data.getExperience() / needed);
        }
        int lit = Math.round(progress * XP_TICKS);
        for (int i = 0; i < XP_TICKS; i++) {
            float angle = i * Mth.TWO_PI / XP_TICKS - Mth.HALF_PI;
            float cos = Mth.cos(angle), sin = Mth.sin(angle);
            boolean on = i < lit;
            float inner = ringRadius, outer = ringRadius + (on ? 5 : 3);
            MoonUi.line(graphics, moonX + cos * inner, moonY + sin * inner, moonX + cos * outer, moonY + sin * outer, on ? 1.4F : 0.8F, on ? theme.accent() : theme.line());
        }
        float feet = moonY + moonRadius * 0.88F;
        MoonUi.pool(graphics, moonX, feet, moonRadius * 0.62F, moonRadius * 0.11F, theme.shadow());
        drawFigure(graphics, data, moonX, feet, moonRadius, mouseX, mouseY, stage);
    }

    private void drawFigure(GuiGraphicsExtractor graphics, @Nullable WerewolfData data, float x, float feet, float radius, float mouseX, float mouseY, boolean stage) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { figure = null; return; }
        if (figure == null || figure.level() != mc.level) figure = WerewolfSkinScreen.createPreviewPlayer(mc.level, mc.player);
        RemotePlayer player = figure;
        boolean werewolf = data != null && data.isWerewolf();
        WerewolfForm form = !werewolf ? WerewolfForm.HUMAN : data.isTransformed() ? data.getForm() : WerewolfForm.WEREWOLF;
        WerewolfModelSet modelSet = data == null ? WerewolfModelSet.CLASSIC : data.getModelSet();
        String skin = data == null ? WerewolfSkinIds.DEFAULT_ID : data.getSkinId();
        float blocks = switch (form) { case BEAST -> 3.05F; case QUADRUPED -> 1.5F; case HUMAN -> 2.35F; default -> 2.5F; };
        float size = radius * 1.72F / blocks;
        int x0 = Math.round(x - radius - 60), x1 = Math.round(x + radius + 60), y0 = TOP_BAND, y1 = stageBottom;
        player.tickCount = mc.player.tickCount;
        float horizontal = (float) Math.atan((x - mouseX) / 90.0), vertical = (float) Math.atan((feet - size - mouseY) / 120.0);
        player.yBodyRot = player.yBodyRotO = 180 + rotation + horizontal * 12;
        player.setYRot(180 + rotation + horizontal * 30);
        player.setXRot(-vertical * 14);
        player.yHeadRot = player.yHeadRotO = player.getYRot();
        player.xRotO = player.getXRot();
        Quaternionf camera = new Quaternionf().rotateX(4 * Mth.DEG_TO_RAD);
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI).mul(camera);
        graphics.enableScissor(x0, y0, x1, y1);
        try {
            WerewolfSkinRenderContext.withPreview(player, form, modelSet, skin, data != null && data.prefersModernPlayerModel(),
                    data == null || data.glowsEyes(), () -> {
                var state = mc.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1);
                state.shadowPieces.clear(); state.outlineColor = 0; state.nameTag = null; state.scoreText = null;
                graphics.entity(state, size * uiScale, new Vector3f(0, (feet - (y0 + y1) / 2F) / size, 0), pose, camera,
                        Math.round(x0 * uiScale), Math.round(y0 * uiScale), Math.round(x1 * uiScale), Math.round(y1 * uiScale));
            });
        } finally {
            graphics.disableScissor();
        }
    }

    /** Dashed arcs through the rows of nodes, and a hairline from each node to the moon. */
    private void drawStage(GuiGraphicsExtractor graphics, MoonUi.Theme theme, @Nullable WerewolfData data) {
        if (data == null || !data.isWerewolf()) return;
        int center = wide / 2;
        Component level = Component.translatable(KEY + "level", data.getLevel(), data.getEffectiveMaxLevel());
        int points = page == Page.TREE ? data.getAvailableTreePoints() : data.getAvailableSkillPoints();
        Component available = Component.translatable(page == Page.TREE ? KEY + "tree_points" : KEY + "skill_points", points);
        Component dot = Component.literal("   ·   ");
        int pointsX = center - (font.width(level) + font.width(dot) + font.width(available)) / 2 + font.width(level);
        graphics.text(font, level, pointsX - font.width(level), TOP_BAND + 6, theme.ink(), false);
        graphics.text(font, dot, pointsX, TOP_BAND + 6, theme.faint(), false);
        graphics.text(font, available, pointsX + font.width(dot), TOP_BAND + 6, points > 0 ? theme.accent() : theme.faint(), false);
        WerewolfTitle rank = data.getTitle();
        MoonUi.centered(graphics, font, Component.translatable(KEY + "title_display", rank.displayName()),
                center, TOP_BAND + 18, rank == WerewolfTitle.ALPHA ? theme.accent() : theme.sub());
        int needed = data.getExperienceForNextLevel();
        Component xp = needed == 0 ? Component.translatable(KEY + "max_level") : Component.translatable(KEY + "xp", data.getExperience(), needed);
        MoonUi.centered(graphics, font, xp, center, moonY + moonRadius + 15, theme.sub());
        float span = Math.min(0.98F, (rowGap * ((nodes.size() + 1) / 2 - 1) / 2F + 8) / orbitY);
        float limit = (float) Math.asin(span);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 44; i += 2) {
                float a0 = -limit + limit * 2 * i / 44, a1 = -limit + limit * 2 * (i + 1) / 44;
                MoonUi.line(graphics, center + side * orbitX * Mth.cos(a0), moonY + orbitY * Mth.sin(a0),
                        center + side * orbitX * Mth.cos(a1), moonY + orbitY * Mth.sin(a1), 0.7F, theme.line());
            }
        }
        float ringEdge = moonRadius + 15;
        for (Node node : nodes) {
            float amount = node.reveal();
            if (amount <= 0.01F) continue;
            float x = node.x(amount), y = node.y(amount);
            float dx = center - x, dy = moonY - y, length = Mth.sqrt(dx * dx + dy * dy);
            if (length <= ringEdge + NODE_RADIUS) continue;
            float nx = dx / length, ny = dy / length;
            boolean lit = node.selected() || node.isHovered();
            MoonUi.line(graphics, x + nx * (NODE_RADIUS + 1), y + ny * (NODE_RADIUS + 1), center - nx * ringEdge, moonY - ny * ringEdge,
                    lit ? 1.1F : 0.6F, lit ? theme.accent() : MoonUi.alpha(theme.line(), 0.7F));
        }
    }

    /** The card around the open chapter, its heading, and the figure that belongs to it. */
    private void drawGuide(GuiGraphicsExtractor graphics, MoonUi.Theme theme, @Nullable WerewolfData data, float mouseX, float mouseY) {
        hoveredStack = ItemStack.EMPTY;
        Component status = Component.translatable(KEY + "info.status", Component.translatable(KEY + "info.status." + statusKey(data)));
        int chipWidth = Math.min(railWidth, font.width(status) + 20);
        MoonUi.round(graphics, railX, TOP_BAND + 12, chipWidth, 16, 8, MoonUi.alpha(theme.accent(), 0.13F));
        MoonUi.disc(graphics, railX + 8.5F, TOP_BAND + 20, 2.2F, theme.accent());
        graphics.text(font, CompanionUi.fit(font, status.getString(), chipWidth - 20), railX + 15, TOP_BAND + 16, theme.accent(), false);
        MoonUi.pool(graphics, cardX + cardWidth / 2F, cardY + cardHeight / 2F + 6, cardWidth * 0.56F, cardHeight * 0.56F, MoonUi.alpha(theme.shadow(), 0.45F));
        MoonUi.round(graphics, cardX, cardY, cardWidth, cardHeight, 8, MoonUi.alpha(theme.node(), 0.94F));
        WerewolfGuideBook.Chapter shown = WerewolfGuideBook.CHAPTERS.get(chapter);
        float reveal = MoonUi.smooth((Util.getMillis() - pageOpened) / 220F);
        graphics.text(font, Component.translatable(KEY + "guide.chapter", chapter + 1, WerewolfGuideBook.CHAPTERS.size()),
                cardX + 40, cardY + 9, MoonUi.alpha(theme.faint(), reveal), false);
        graphics.item(new ItemStack(shown.icon().get()), cardX + 16, cardY + 21);
        Component title = Component.translatable(KEY + shown.title());
        int titleRoom = cardWidth - 56 - (shown.id().equals("beast") || shown.id().equals("companions") ? 130 : 0);
        if (font.width(title) * 2 <= titleRoom) MoonUi.large(graphics, font, title, cardX + 40, cardY + 21, 2, MoonUi.alpha(theme.ink(), reveal));
        else graphics.text(font, CompanionUi.fit(font, title.getString(), titleRoom), cardX + 40, cardY + 25, MoonUi.alpha(theme.ink(), reveal), false);
        graphics.fill(cardX + 16, cardY + GUIDE_HEADER - 7, cardX + cardWidth - 16, cardY + GUIDE_HEADER - 6, MoonUi.alpha(theme.line(), 0.7F));
        graphics.fill(cardX + 16, cardY + cardHeight - GUIDE_FOOTER + 2, cardX + cardWidth - 16, cardY + cardHeight - GUIDE_FOOTER + 3, MoonUi.alpha(theme.line(), 0.5F));
        if (shown.id().equals("trial")) {
            drawTrialRibbon(graphics, theme, data);
            drawAltar(graphics, theme, data, mouseX, mouseY);
        }
        if (shown.id().equals("items")) drawRecipe(graphics, theme, cardX + cardWidth - 16 - figureWidth, articleY, mouseX, mouseY);
    }

    private void drawTrialRibbon(GuiGraphicsExtractor graphics, MoonUi.Theme theme, @Nullable WerewolfData data) {
        for (int i = 0; i + 1 < trialButtons.size(); i++) {
            TrialStepButton left = trialButtons.get(i);
            TrialStepButton right = trialButtons.get(i + 1);
            boolean cleared = trialCleared(data, i);
            int color = cleared ? theme.accent() : MoonUi.alpha(theme.faint(), 0.65F);
            float middle = left.getY() + left.getHeight() / 2F;
            float start = left.getX() + left.getWidth() + 2;
            float end = right.getX() - 2;
            MoonUi.line(graphics, start, middle, end, middle, 1, color);
            MoonUi.line(graphics, end - 3, middle - 2.5F, end, middle, 1, color);
            MoonUi.line(graphics, end - 3, middle + 2.5F, end, middle, 1, color);
        }
    }

    /** The selected recipe and its required crafting station. */
    private void drawRecipe(GuiGraphicsExtractor graphics, MoonUi.Theme theme, int x, int y, float mouseX, float mouseY) {
        WerewolfGuideBook.Shown recipe = recipes.isEmpty() ? null : recipes.get(recipeIndex);
        String method = recipe == null ? "none" : recipe.method().name().toLowerCase(java.util.Locale.ROOT);
        ItemLike station = recipe == null ? Items.COMPASS : switch (recipe.method()) {
            case CRAFT -> Items.CRAFTING_TABLE;
            case SMELT -> Items.FURNACE;
            case BLAST -> Items.BLAST_FURNACE;
            case BREW -> Items.BREWING_STAND;
        };
        graphics.item(new ItemStack(station), x, y - 4);
        graphics.text(font, CompanionUi.fit(font, Component.translatable(KEY + "guide.method." + method).getString(), RECIPE_WIDTH - 20), x + 20, y, theme.sub(), false);
        if (recipe == null) return;
        int top = y + 18;
        List<List<ItemStack>> slots = recipe.slots();
        switch (recipe.method()) {
            case CRAFT -> { for (int i = 0; i < 9; i++) slot(graphics, theme, x + i % 3 * 19, top + i / 3 * 19, slots.get(i), mouseX, mouseY); }
            case SMELT, BLAST -> slot(graphics, theme, x + 19, top + 19, slots.get(0), mouseX, mouseY);
            case BREW -> {
                slot(graphics, theme, x + 19, top + 4, slots.get(0), mouseX, mouseY);
                slot(graphics, theme, x + 19, top + 34, slots.get(1), mouseX, mouseY);
            }
        }
        float arrowY = top + 28;
        MoonUi.line(graphics, x + 61, arrowY, x + 73, arrowY, 1.2F, theme.sub());
        MoonUi.line(graphics, x + 69, arrowY - 3.5F, x + 73, arrowY, 1.2F, theme.sub());
        MoonUi.line(graphics, x + 69, arrowY + 3.5F, x + 73, arrowY, 1.2F, theme.sub());
        slot(graphics, theme, x + 78, top + 19, List.of(recipe.result()), mouseX, mouseY);
        if (recipe.result().getCount() > 1) graphics.text(font, "\u00D7" + recipe.result().getCount(), x + 80, top + 39, theme.faint(), false);
        if (recipes.size() > 1) {
            String page = (recipeIndex + 1) + " / " + recipes.size();
            graphics.text(font, page, x + (RECIPE_WIDTH - font.width(page)) / 2, y + 84, theme.sub(), false);
        }
    }

    private void slot(GuiGraphicsExtractor graphics, MoonUi.Theme theme, int x, int y, List<ItemStack> choices, float mouseX, float mouseY) {
        MoonUi.round(graphics, x, y, 18, 18, 4, MoonUi.alpha(theme.line(), 0.38F));
        ItemStack stack = WerewolfGuideBook.cycle(choices);
        if (stack.isEmpty()) return;
        graphics.item(stack, x + 1, y + 1);
        if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) hoveredStack = stack;
    }

    private void drawArticle(GuiGraphicsExtractor graphics, MoonUi.Theme theme) {
        float reveal = MoonUi.smooth((Util.getMillis() - pageOpened) / 220F);
        graphics.enableScissor(articleX, articleY, articleX + articleWidth + 8, articleY + articleHeight);
        int y = articleY - Math.round(scroll);
        for (Line line : article) {
            if (y + 10 > articleY && y < articleY + articleHeight) {
                // Lines dissolve at whichever edge has more text beyond it.
                float fade = 1;
                if (articleLength > articleHeight) {
                    if (scroll > 1) fade = Math.min(fade, (y - articleY + 2) / 12F);
                    if (scroll < articleLength - articleHeight - 1) fade = Math.min(fade, (articleY + articleHeight - y - 8) / 12F);
                }
                int ink = MoonUi.alpha(line.color(), reveal * Mth.clamp(fade, 0, 1));
                if (line.mark() == Mark.STAR) {
                    drawStar(graphics, articleX + 5, y + 4, 1.0F, ink, Util.getMillis() - pageOpened);
                }
                if (line.mark() == Mark.DOT) MoonUi.disc(graphics, articleX + 2.5F, y + 3.5F, 1.6F, ink);
                graphics.text(font, line.text(), articleX + line.indent(), y, ink, false);
            }
            y += 10 + line.gap();
        }
        graphics.disableScissor();
        int travel = articleLength - articleHeight;
        if (travel > 0) {
            int trackX = articleX + articleWidth + 6;
            graphics.fill(trackX, articleY, trackX + 1, articleY + articleHeight, MoonUi.alpha(theme.line(), 0.8F));
            int thumb = Math.max(18, articleHeight * articleHeight / articleLength);
            int thumbY = articleY + Math.round((articleHeight - thumb) * scroll / travel);
            MoonUi.round(graphics, trackX - 1, thumbY, 3, thumb, 1, theme.accent());
        }
    }

    /** The selected rite seen from above, showing its five offerings and minimum level above altar 2. */
    private void drawAltar(GuiGraphicsExtractor graphics, MoonUi.Theme theme, @Nullable WerewolfData data, float mouseX, float mouseY) {
        TrialEntry entry = TRIAL_ENTRIES.get(activeTrial(data));
        MoonOathRitual ritual = entry.ritual();
        boolean meetsLevel = data != null && data.isWerewolf() && data.getLevel() >= entry.requiredLevel();
        int levelY = Math.round(moonY - moonRadius - 17);
        MoonUi.centered(graphics, font, Component.literal("\u2265 Lv." + entry.requiredLevel()),
                Math.round(moonX), levelY, meetsLevel ? theme.accent() : theme.sub());
        MoonUi.moon(graphics, moonX, moonY, moonRadius, MoonUi.moonPhase(), theme);
        float ring = moonRadius + 6;
        for (int i = 0; i < XP_TICKS; i += 2) {
            float a0 = i * Mth.TWO_PI / XP_TICKS, a1 = (i + 1) * Mth.TWO_PI / XP_TICKS;
            MoonUi.line(graphics, moonX + Mth.cos(a0) * ring, moonY + Mth.sin(a0) * ring, moonX + Mth.cos(a1) * ring, moonY + Mth.sin(a1) * ring, 0.7F, theme.line());
        }
        float reach = moonRadius * 0.72F;
        float iconScale = moonRadius < 48 ? 0.85F : 1.0F;
        float outerRadius = Math.max(9.5F, moonRadius * 0.18F);
        float centerRadius = Math.max(10.5F, moonRadius * 0.20F);
        for (int side = 0; side < 4; side++) {
            float dirX = side == 1 ? 1 : side == 3 ? -1 : 0, dirY = side == 0 ? -1 : side == 2 ? 1 : 0;
            for (float step : new float[]{0.38F, 0.54F}) {
                float px = moonX + dirX * reach * step, py = moonY + dirY * reach * step;
                graphics.fill(Math.round(px) - 2, Math.round(py) - 2, Math.round(px) + 2, Math.round(py) + 2, 0xFF6F6A74);
            }
            float px = moonX + dirX * reach, py = moonY + dirY * reach;
            altarOffering(graphics, theme, px, py, outerRadius, iconScale,
                    new ItemStack(ritual.outerOffering(side)), false, mouseX, mouseY);
        }
        altarOffering(graphics, theme, moonX, moonY, centerRadius, iconScale,
                new ItemStack(ritual.centerOffering()), true, mouseX, mouseY);
    }

    private void altarOffering(GuiGraphicsExtractor graphics, MoonUi.Theme theme, float x, float y, float radius,
                               float iconScale, ItemStack stack, boolean central, float mouseX, float mouseY) {
        boolean hovered = (mouseX - x) * (mouseX - x) + (mouseY - y) * (mouseY - y) <= (radius + 1) * (radius + 1);
        int fill = central ? MoonUi.alpha(MoonUi.BLOOD, hovered ? 0.42F : 0.30F) : MoonUi.alpha(0xFF17151C, hovered ? 0.86F : 0.72F);
        int edge = central || hovered ? theme.accent() : MoonUi.alpha(theme.line(), 0.9F);
        MoonUi.disc(graphics, x, y, radius, fill);
        MoonUi.ring(graphics, x, y, radius, edge);
        if (stack.isEmpty()) return;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(iconScale, iconScale);
        graphics.item(stack, -8, -8);
        pose.popMatrix();
        if (hovered) hoveredStack = stack;
    }

    private void drawBands(GuiGraphicsExtractor graphics, @Nullable WerewolfData data, float mouseX, float mouseY) {
        graphics.fill(0, 0, wide, TOP_BAND, MoonUi.BAND);
        graphics.fill(0, stageBottom, wide, tall, MoonUi.BAND);
        int titleRoom = tabs.isEmpty() ? wide : tabs.getFirst().getX() - MARGIN - 8;
        if (font.width(title) * 2 <= titleRoom) MoonUi.large(graphics, font, title, MARGIN, 6, 2, MoonUi.BAND_TEXT);
        else graphics.text(font, CompanionUi.fit(font, title.getString(), titleRoom), MARGIN, 10, MoonUi.BAND_TEXT, false);
        TabButton current = null;
        for (TabButton tab : tabs) if (tab.page == page) current = tab;
        if (current != null) {
            float goalX = current.getX() + 7, goalWidth = current.getWidth() - 14;
            underlineX = underlineX < 0 ? goalX : Mth.lerp(frameBlend, underlineX, goalX);
            underlineWidth = underlineWidth <= 0 ? goalWidth : Mth.lerp(frameBlend, underlineWidth, goalWidth);
            graphics.fill(Math.round(underlineX), 23, Math.round(underlineX + underlineWidth), 25, MoonUi.BLOOD);
        }
        if (page != Page.TREE && page != Page.ABILITIES) return;
        if (data == null || !data.isWerewolf()) {
            int y = stageBottom + 10;
            MoonUi.centered(graphics, font, Component.translatable(KEY + "not_werewolf"), wide / 2, y, MoonUi.BAND_TEXT);
            for (FormattedCharSequence line : notWerewolfLines(data)) {
                y += 11;
                graphics.text(font, line, wide / 2 - font.width(line) / 2, y, MoonUi.BAND_SUB, false);
            }
            return;
        }
        drawFocus(graphics, data, mouseX, mouseY);
    }

    /** The ways into the bloodline, or the wait for the first night once bitten. */
    private List<FormattedCharSequence> notWerewolfLines(@Nullable WerewolfData data) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        int room = Math.max(120, wide - MARGIN * 2);
        lines.addAll(font.split(Component.translatable(KEY + (data != null && data.isInfected() ? "not_werewolf.infected" : "not_werewolf.bite")), room));
        lines.addAll(font.split(Component.translatable(KEY + "not_werewolf.potion"), room));
        return lines;
    }

    /** The lower band reads out whatever the pointer rests on, falling back to the selected node. */
    private void drawFocus(GuiGraphicsExtractor graphics, WerewolfData data, float mouseX, float mouseY) {
        int top = stageBottom + 8, room = wide - MARGIN * 2 - (page == Page.TREE ? TREE_ACTIONS : ABILITY_ACTIONS);
        Node hovered = null;
        for (Node node : nodes) if (node.isMouseOver(mouseX, mouseY)) hovered = node;
        Node shown = hovered != null ? hovered : selectedNode();
        boolean previewing = hovered != null && !hovered.selected();
        setActionsVisible(!previewing);
        Component heading = null, body = null;
        if (reset != null && reset.visible && reset.isMouseOver(mouseX, mouseY)) {
            heading = reset.getMessage(); body = reset.hintText();
        } else if (Mth.abs(mouseX - wide / 2F) < 70 && mouseY > moonY + moonRadius + 12 && mouseY < moonY + moonRadius + 26) {
            int needed = data.getExperienceForNextLevel();
            heading = needed == 0 ? Component.translatable(KEY + "max_level") : Component.translatable(KEY + "xp", data.getExperience(), needed);
            body = Component.translatable(KEY + "kill_xp_rule");
        } else if (shown != null) {
            heading = shown.name();
            body = shown.description();
        }
        if (heading == null) return;
        graphics.text(font, heading, MARGIN, top, MoonUi.BAND_TEXT, false);
        int x = MARGIN + font.width(heading) + 8;
        if (shown != null && heading == shown.name) {
            if (shown.skill != null) {
                int rank = data.getTreeSkillRank(shown.skill);
                for (int pip = 0; pip < shown.skill.maxRank(); pip++) {
                    graphics.fill(x, top + 2, x + 8, top + 6, pip < rank ? MoonUi.BLOOD : 0xFF3A3840);
                    x += 11;
                }
                String count = rank + " / " + shown.skill.maxRank();
                graphics.text(font, count, x + 2, top, MoonUi.BAND_SUB, false);
            } else {
                Component cost = Component.translatable(KEY + "cost", shown.ability.cost());
                graphics.text(font, cost, x, top, 0xFFE3B667, false);
                x += font.width(cost) + 8;
                Component state = null;
                if (data.hasAbility(shown.ability)) {
                    if (shown.ability == WerewolfAbility.QUADRUPED_FORM) state = Component.translatable(data.isQuadrupedMode() ? KEY + "active" : KEY + "inactive");
                    else if (shown.ability == WerewolfAbility.EMPTY_CLAW_SLOT) state = Component.translatable(KEY + "claw_slot", data.getClawHotbarSlot() + 1);
                    else if (shown.ability == WerewolfAbility.SCENT_TRACKING) {
                        Component modeName = Component.translatable(data.getScentMode().translationKey());
                        if (data.getScentMode() == com.howlingwerewolf.ability.ScentTracking.Mode.TARGET) {
                            Component tracked = com.howlingwerewolf.ability.ScentTracking.trackedEntityName(data.getScentTrackedEntityId());
                            state = tracked != null ? Component.translatable(KEY + "scent_target", modeName, tracked) : modeName;
                        } else {
                            state = modeName;
                        }
                    }
                    else if (shown.ability.switchable()) state = Component.translatable(data.isAbilityDisabled(shown.ability) ? KEY + "inactive" : KEY + "active");
                }
                if (state != null) graphics.text(font, state, x, top, 0xFFEE7A8C, false);
            }
        }
        int y = top + 13;
        for (FormattedCharSequence line : font.split(body, room)) {
            graphics.text(font, line, MARGIN, y, MoonUi.BAND_SUB, false);
            y += 10;
        }
    }

    private void setActionsVisible(boolean visible) {
        if (upgrade != null) upgrade.visible = visible;
        if (unlock != null) {
            unlock.visible = visible;
            refresh();
            if (!visible) for (MoonUi.Pill pill : List.of(summon, toggleForm, toggleVision, clawLeft, clawRight, bite, surge, howl, clawSwitch, scentMode, scentUse)) pill.visible = false;
        }
    }

    // ------------------------------------------------------------------ rules

    private static boolean canUpgrade(@Nullable WerewolfData data, WerewolfTreeSkill skill) {
        return data != null && data.isWerewolf() && data.getAvailableTreePoints() > 0 && data.getTreeSkillRank(skill) < skill.maxRank();
    }

    private static boolean canUnlock(@Nullable WerewolfData data, WerewolfAbility ability) {
        return data != null && data.isWerewolf() && !data.hasAbility(ability) && data.getAvailableSkillPoints() >= ability.cost();
    }

    private static boolean canReset(@Nullable WerewolfData data) {
        return data != null && data.canResetProgression();
    }

    private static @Nullable WerewolfData getData() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? null : WerewolfApi.get(minecraft.player).orElse(null);
    }

    private static ItemLike treeIcon(WerewolfTreeSkill skill) {
        return switch (skill) {
            case DAMAGE -> Items.IRON_SWORD;
            case MOON_REND -> ModItems.MOONBANE_PEARL.get();
            case DEFENSE -> Items.SHIELD;
            case SPEED -> Items.SUGAR;
            case RESISTANCE -> Items.MILK_BUCKET;
            case REGENERATION -> Items.GHAST_TEAR;
            case JUMP -> Items.RABBIT_FOOT;
            case KNOCKBACK_RESISTANCE -> Items.ANVIL;
            case FALL_RESISTANCE -> Items.FEATHER;
            case LIFESTEAL -> Items.REDSTONE;
            case SATIETY -> Items.COOKED_BEEF;
            case CLAW_EFFICIENCY -> Items.IRON_PICKAXE;
            case HUNTING_MASTERY -> Items.BOW;
            case PACK_OATH -> Items.BONE;
        };
    }

    private static ItemLike abilityIcon(WerewolfAbility ability) {
        return switch (ability) {
            case NIGHT_VISION -> Items.ENDER_EYE;
            case SUMMON_WOLF_SPIRIT -> Items.SOUL_LANTERN;
            case QUADRUPED_FORM -> Items.LEATHER_BOOTS;
            case MOONBLOOD_SURGE -> Items.NETHER_WART;
            case ARMORED_INSTINCT -> Items.IRON_CHESTPLATE;
            case HARD_LIFE -> Items.BREAD;
            case EMPTY_CLAW_SLOT -> Items.ITEM_FRAME;
            case LONG_CLAWS -> Items.SHEARS;
            case TOOL_CLAWS -> Items.IRON_AXE;
            case FIRE_CLAWS -> Items.BLAZE_POWDER;
            case BLOODY_BITE -> Items.BEEF;
            case POUNCE -> com.howlingwerewolf.content.ModItems.WEREWOLF_PELT.get();
            case SCENT_TRACKING -> Items.COMPASS;
            case SEISMIC_HOWL -> Items.GOAT_HORN;
        };
    }

    // ------------------------------------------------------------------ input

    @Override public void mouseMoved(double mouseX, double mouseY) { super.mouseMoved(mouseX / uiScale, mouseY / uiScale); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        MouseButtonEvent logical = logicalEvent(event);
        if (super.mouseClicked(logical, doubleClick)) return true;
        if (event.button() != 0) return false;
        float dx = (float) logical.x() - moonX, dy = (float) logical.y() - moonY;
        if (page != Page.GUIDE && dx * dx + dy * dy <= (moonRadius + 8) * (moonRadius + 8)) { dragging = true; return true; }
        if (articleLength > articleHeight && page != Page.TREE && page != Page.ABILITIES
                && Math.abs(logical.x() - (articleX + articleWidth + 6)) <= 4 && logical.y() >= articleY && logical.y() <= articleY + articleHeight) {
            draggingScroll = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = draggingScroll = false;
        return super.mouseReleased(logicalEvent(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging) { rotation = Mth.wrapDegrees(rotation + (float) dragX / uiScale * 1.5F); return true; }
        if (draggingScroll) {
            float travel = articleLength - articleHeight;
            scrollGoal = Mth.clamp(scrollGoal + (float) (dragY / uiScale) * articleLength / Math.max(1, articleHeight), 0, travel);
            return true;
        }
        return super.mouseDragged(logicalEvent(event), dragX / uiScale, dragY / uiScale);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Page.GUIDE) {
            scrollGoal = Mth.clamp(scrollGoal - (float) scrollY * 24, 0, Math.max(0, articleLength - articleHeight));
            return true;
        }
        return super.mouseScrolled(mouseX / uiScale, mouseY / uiScale, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClientModEvents.OPEN_PROGRESSION.matches(event)) { onClose(); return true; }
        return super.keyPressed(event);
    }

    private MouseButtonEvent logicalEvent(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / uiScale, event.y() / uiScale, event.buttonInfo());
    }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ parts

    private enum Mark { NONE, DOT, STAR }
    private record Line(FormattedCharSequence text, int color, int gap, int indent, Mark mark) {}
    private enum Page { TREE, ABILITIES, GUIDE }

    private static void drawStar(GuiGraphicsExtractor graphics, float cx, float cy, float scale, int ink, long elapsedMs) {
        float pulse = com.howlingwerewolf.moonfall.client.MoonfallClientHints.starPulse(elapsedMs);
        MoonUi.glow(graphics, cx, cy, (6 + 2 * pulse) * scale, MoonUi.alpha(ink, .35F + .2F * pulse));
        MoonUi.line(graphics, cx - 4 * scale, cy, cx + 4 * scale, cy, Math.max(0.75F, scale), ink);
        MoonUi.line(graphics, cx, cy - 5 * scale, cx, cy + 5 * scale, Math.max(0.75F, scale), ink);
        MoonUi.disc(graphics, cx, cy, 2 * scale, ink);
    }

    /** One word in the upper band; the screen draws the sliding underline. */
    private static final class TabButton extends AbstractButton {
        final @Nullable Page page;
        private final Runnable action;
        private final java.util.function.BooleanSupplier badge;
        private float glow;
        private long lastFrame = Util.getMillis();

        TabButton(int x, int y, int width, int height, Component label, @Nullable Page page, Runnable action,
                  java.util.function.BooleanSupplier badge) {
            super(x, y, width, height, label);
            this.page = page;
            this.action = action;
            this.badge = badge;
        }
        @Override public void onPress(InputWithModifiers input) { action.run(); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - lastFrame, 80) / 90F, 0, 1);
            lastFrame = now;
            Font font = Minecraft.getInstance().font;
            int ink = MoonUi.mix(MoonUi.BAND_SUB, MoonUi.BAND_TEXT, glow);
            graphics.text(font, CompanionUi.fit(font, getMessage().getString(), Math.max(8, getWidth() - 10)), getX() + (getWidth() < 20 ? 4 : 7), getY() + 6, ink, false);
            if (badge.getAsBoolean()) {
                drawStar(graphics, getX() + getWidth() - 4.5F, getY() + 6.5F, 0.58F,
                        com.howlingwerewolf.moonfall.client.MoonfallClientHints.COLOR_ON_DARK, now);
            }
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) graphics.outline(getX(), getY(), getWidth(), getHeight(), MoonUi.BAND_TEXT);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    /** A chapter in the rail: number, icon and name. */
    private final class ChapterButton extends AbstractButton {
        private final int index;
        private final ItemStack icon;
        private float glow;
        private long lastFrame = Util.getMillis();

        ChapterButton(int index, int x, int y, int width, int height) {
            super(x, y, width, height, Component.translatable(KEY + WerewolfGuideBook.CHAPTERS.get(index).title()));
            this.index = index;
            this.icon = new ItemStack(WerewolfGuideBook.CHAPTERS.get(index).icon().get());
        }
        @Override public void onPress(InputWithModifiers input) { openChapter(index); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - lastFrame, 80) / 90F, 0, 1);
            lastFrame = now;
            MoonUi.Theme theme = MoonUi.theme();
            boolean open = index == chapter;
            boolean starBadge = WerewolfGuideBook.CHAPTERS.get(index).id().equals("beast")
                    && com.howlingwerewolf.moonfall.client.MoonfallClientHints.hasUnreadBadge(getData());
            int x = getX(), y = getY(), width = getWidth(), height = getHeight();
            if (open || glow > 0.01F) MoonUi.round(graphics, x, y, width, height, 6, MoonUi.alpha(theme.node(), open ? 0.94F : 0.55F * glow));
            if (open) graphics.fill(x, y + 4, x + 2, y + height - 4, theme.accent());
            graphics.text(font, String.format("%02d", index + 1), x + 7, y + 6, open ? theme.accent() : theme.faint(), false);
            graphics.item(icon, x + 22, y + 2);
            graphics.text(font, CompanionUi.fit(font, getMessage().getString(), width - (starBadge ? 56 : 46)), x + 42, y + 6,
                    open ? theme.ink() : MoonUi.mix(theme.sub(), theme.ink(), glow), false);
            if (starBadge) {
                int starInk = MoonUi.tint(
                        com.howlingwerewolf.moonfall.client.MoonfallClientHints.COLOR_ON_LIGHT,
                        com.howlingwerewolf.moonfall.client.MoonfallClientHints.COLOR_ON_DARK);
                drawStar(graphics, x + width - 9.0F, y + height * 0.5F, 0.68F, starInk, now);
            }
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) graphics.outline(x, y, width, height, theme.accent());
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    /** One clickable step in the Trial chapter flowchart. */
    private final class TrialStepButton extends AbstractButton {
        private final int index;
        private float glow;
        private long lastFrame = Util.getMillis();

        TrialStepButton(int index, int x, int y, int width, int height, Component label) {
            super(x, y, width, height, label);
            this.index = index;
        }
        @Override public void onPress(InputWithModifiers input) { openTrial(index); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - lastFrame, 80) / 90F, 0, 1);
            lastFrame = now;
            MoonUi.Theme theme = MoonUi.theme();
            WerewolfData data = getData();
            boolean selected = index == activeTrial(data);
            boolean cleared = trialCleared(data, index);
            int x = getX(), y = getY(), width = getWidth(), height = getHeight();
            int edge = selected ? theme.accent()
                    : cleared ? MoonUi.alpha(theme.accent(), 0.55F + 0.30F * glow)
                    : MoonUi.mix(theme.line(), theme.sub(), glow);
            int fill = selected ? MoonUi.alpha(theme.accent(), cleared ? 0.24F : 0.14F)
                    : cleared ? MoonUi.alpha(theme.accent(), 0.12F + 0.06F * glow)
                    : MoonUi.alpha(theme.line(), 0.20F + 0.12F * glow);
            MoonUi.round(graphics, x, y, width, height, 5, edge);
            MoonUi.round(graphics, x + 1, y + 1, width - 2, height - 2, 4, theme.node());
            MoonUi.round(graphics, x + 1, y + 1, width - 2, height - 2, 4, fill);
            String text = CompanionUi.fit(font, getMessage().getString(), Math.max(8, width - 6));
            int ink = selected ? (cleared ? theme.accent() : theme.ink())
                    : cleared ? theme.ink()
                    : MoonUi.mix(theme.sub(), theme.ink(), glow);
            MoonUi.centered(graphics, font, Component.literal(text), x + width / 2, y + 4, ink);
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                graphics.outline(x - 1, y - 1, width + 2, height + 2, theme.accent());
            }
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    /** One item of the item chapter; the selected one is ringed in the accent. */
    private final class ItemChip extends AbstractButton {
        private final int index;
        private final ItemStack stack;
        private float glow;
        private long lastFrame = Util.getMillis();

        ItemChip(int index, int x, int y) {
            super(x, y, 22, 22, new ItemStack(WerewolfGuideBook.ITEMS.get(index).item().get()).getHoverName());
            this.index = index;
            this.stack = new ItemStack(WerewolfGuideBook.ITEMS.get(index).item().get());
        }
        @Override public void onPress(InputWithModifiers input) { openItem(index); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - lastFrame, 80) / 90F, 0, 1);
            lastFrame = now;
            MoonUi.Theme theme = MoonUi.theme();
            boolean open = index == itemEntry;
            int x = getX(), y = getY();
            MoonUi.round(graphics, x, y, 22, 22, 5, open ? theme.accent() : MoonUi.mix(theme.line(), theme.sub(), glow));
            MoonUi.round(graphics, x + 1, y + 1, 20, 20, 4, theme.node());
            graphics.item(stack, x + 3, y + 3);
            if (isHovered()) hoveredStack = stack;
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) graphics.outline(x - 1, y - 1, 24, 24, theme.accent());
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    /** A skill or ability floating at its place on the orbit, with its name running outward. */
    private final class Node extends AbstractButton {
        final @Nullable WerewolfTreeSkill skill;
        final @Nullable WerewolfAbility ability;
        final Component name;
        private final ItemStack icon;
        private final int order;
        private final boolean left;
        private final float targetX, targetY;
        private final int labelWidth;
        private float glow;
        private long lastFrame = Util.getMillis();

        Node(@Nullable WerewolfTreeSkill skill, @Nullable WerewolfAbility ability, int index, int count, ItemLike item) {
            super(0, 0, 0, 0, Component.translatable(skill != null ? skill.translationKey() : ability.translationKey()));
            this.skill = skill;
            this.ability = ability;
            this.name = getMessage();
            this.icon = new ItemStack(item);
            this.order = index;
            int rows = (count + 1) / 2;
            this.left = index < rows;
            int row = left ? index : index - rows;
            int inColumn = left ? rows : count - rows;
            float dy = (row - (inColumn - 1) / 2F) * rowGap;
            float ratio = dy / orbitY;
            float reach = orbitX * Mth.sqrt(Math.max(0, 1 - ratio * ratio));
            this.targetX = wide / 2F + (left ? -reach : reach);
            this.targetY = moonY + dy;
            int room = Math.round(left ? targetX - NODE_RADIUS - 6 - 6 : wide - (targetX + NODE_RADIUS + 6) - 6);
            this.labelWidth = Math.min(room, font.width(name));
            int nodeLeft = Math.round(targetX) - NODE_RADIUS - 1, nodeRight = Math.round(targetX) + NODE_RADIUS + 1;
            int boxLeft = left ? nodeLeft - 6 - labelWidth : nodeLeft;
            int boxRight = left ? nodeRight : nodeRight + 6 + labelWidth;
            setRectangle(boxRight - boxLeft, NODE_RADIUS * 2 + 2, boxLeft, Math.round(targetY) - NODE_RADIUS - 1);
        }
        boolean selected() { return skill != null ? selectedSkill == skill : selectedAbility == ability; }
        Component name() { return name; }
        Component description() { return Component.translatable((skill != null ? skill.translationKey() : ability.translationKey()) + ".desc"); }
        float reveal() { return (Util.getMillis() - pageOpened - order * 22F) / 300F; }
        float x(float amount) { return Mth.lerp(MoonUi.settle(amount), wide / 2F, targetX); }
        float y(float amount) { return Mth.lerp(MoonUi.settle(amount), (float) moonY, targetY); }

        @Override public void onPress(InputWithModifiers input) { select(this); }

        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            float amount = reveal();
            if (amount <= 0) return;
            long now = Util.getMillis();
            glow = Mth.clamp(glow + (isHovered() ? 1 : -1) * Math.min(now - lastFrame, 80) / 90F, 0, 1);
            lastFrame = now;
            MoonUi.Theme theme = MoonUi.theme();
            WerewolfData data = getData();
            int rank = data == null ? 0 : skill != null ? data.getTreeSkillRank(skill) : data.hasAbility(ability) ? 1 : 0;
            int top = skill != null ? skill.maxRank() : 1;
            boolean ready = skill != null ? canUpgrade(data, skill) : canUnlock(data, ability);
            boolean owned = rank > 0, full = rank >= top;
            float time = now / 1000F;
            float x = x(amount), y = y(amount) + Mth.sin(time * 1.1F + order * 1.9F) * 1.1F;
            float settled = Mth.clamp(amount, 0, 1);
            float radius = NODE_RADIUS * (1 + 0.1F * glow + (selected() ? 0.06F : 0)) * Math.min(1, settled * 1.6F);
            MoonUi.pool(graphics, x, y + 3, radius * 1.5F, radius * 1.5F, MoonUi.alpha(theme.shadow(), settled));
            MoonUi.disc(graphics, x, y, radius, theme.node());
            if (ready) {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 3.2F + order);
                MoonUi.ring(graphics, x, y, radius + 2 + pulse * 2, MoonUi.alpha(theme.accent(), 0.8F - pulse * 0.55F));
            }
            int edge = selected() ? theme.accent() : full ? theme.ink() : owned ? theme.sub() : theme.line();
            MoonUi.ring(graphics, x, y, radius, edge);
            if (selected()) MoonUi.ring(graphics, x, y, radius - 0.8F, edge);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            float iconScale = radius / NODE_RADIUS;
            pose.scale(iconScale, iconScale);
            graphics.item(icon, -8, -8);
            pose.popMatrix();
            if (!owned && !ready) MoonUi.disc(graphics, x, y, radius - 1, MoonUi.alpha(theme.node(), 0.62F));
            float textAlpha = MoonUi.smooth(settled * 1.3F - 0.3F);
            if (textAlpha <= 0.02F) return;
            int nameColor = selected() ? theme.accent() : owned || ready ? theme.ink() : theme.sub();
            String label = CompanionUi.fit(font, name.getString(), labelWidth);
            int textWidth = font.width(label);
            int textX = left ? Math.round(targetX) - NODE_RADIUS - 6 - textWidth : Math.round(targetX) + NODE_RADIUS + 7;
            int textY = Math.round(targetY) - 8;
            graphics.text(font, label, textX, textY, MoonUi.alpha(nameColor, textAlpha), false);
            int pipWidth = top > 4 ? 5 : 7, gap = 2;
            int pipsWidth = skill != null ? top * pipWidth + (top - 1) * gap : 0;
            int pipX = left ? Math.round(targetX) - NODE_RADIUS - 6 - pipsWidth : textX;
            if (skill != null) {
                for (int pip = 0; pip < top; pip++) {
                    int color = pip < rank ? theme.accent() : theme.line();
                    graphics.fill(pipX, textY + 11, pipX + pipWidth, textY + 14, MoonUi.alpha(color, textAlpha));
                    pipX += pipWidth + gap;
                }
            } else {
                int color = owned ? data.isAbilityDisabled(ability) ? theme.sub() : theme.accent() : theme.line();
                int barX = left ? Math.round(targetX) - NODE_RADIUS - 6 - 12 : textX;
                graphics.fill(barX, textY + 11, barX + 12, textY + 14, MoonUi.alpha(color, textAlpha));
            }
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) graphics.outline(getX(), getY(), getWidth(), getHeight(), theme.accent());
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig.Presentation;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.CombatAnimationStyle;
import com.howlingwerewolf.client.animation.DynamicAnimationResources;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FormTransitionTiming;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Local presentation preferences and an isolated, scrubbable model preview. */
final class TransformationScreen extends Screen {
    private static final String KEY = "screen.howlingwerewolf.skins.motion.";
    private static final FormTransitionRoute[] ROUTES = {
            FormTransitionRoute.HUMAN_TO_WEREWOLF, FormTransitionRoute.WEREWOLF_TO_BEAST,
            FormTransitionRoute.BEAST_TO_WEREWOLF, FormTransitionRoute.WEREWOLF_TO_HUMAN,
            FormTransitionRoute.WEREWOLF_TO_QUADRUPED, FormTransitionRoute.QUADRUPED_TO_WEREWOLF,
            FormTransitionRoute.HUMAN_TO_QUADRUPED, FormTransitionRoute.QUADRUPED_TO_HUMAN,
            FormTransitionRoute.BEAST_TO_QUADRUPED, FormTransitionRoute.QUADRUPED_TO_BEAST,
            FormTransitionRoute.HUMAN_TO_BEAST, FormTransitionRoute.BEAST_TO_HUMAN
    };
    private static final int PANEL = 258;
    private final MoonUi.Backdrop backdrop = new MoonUi.Backdrop();
    private final WerewolfSkinScreen parent;
    private final WerewolfModelSet model;
    private final String skin;
    private final boolean overlay, eyes;
    private final List<Runnable> highlights = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private RemotePlayer preview;
    private MoonUi.Pill play, save, speed;
    private TransformAnimationStyle animation;
    private boolean camera, screen, classicSound;
    private ClientEffectStyle effects;
    private CombatAnimationStyle combat;
    private int wide, tall, center, middle, radius, left, right, rowTop, bar, route;
    private float scale, rotation, zoom = 1, time;
    private long lastFrame;
    private boolean paused, dragging, seeking, failed, slow;
    private ClientFormPresentation.TransitionPlan plan;
    private FormTransitionTiming.Handoff handoff;

    TransformationScreen(WerewolfSkinScreen parent, WerewolfModelSet model, String skin, boolean overlay, boolean eyes) {
        super(text("title"));
        this.parent = parent;
        this.model = model;
        this.skin = skin;
        this.overlay = overlay;
        this.eyes = eyes;
        var prefs = Presentation.current();
        animation = prefs.animation();
        camera = prefs.camera();
        effects = prefs.effects();
        screen = prefs.screen();
        combat = prefs.combat();
        classicSound = prefs.classicSound();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private Presentation draft() {
        return new Presentation(animation, camera, effects, screen, combat, classicSound);
    }

    @Override protected void init() {
        highlights.clear();
        labels.clear();
        dragging = seeking = false;
        float fit = Math.min(width / 600F, height / 340F);
        scale = fit < 1 ? fit : Math.max(1, (int) Math.min(width / 680F, height / 380F));
        wide = Math.round(width / scale);
        tall = Math.round(height / scale);
        left = PANEL + 34;
        right = wide - 26;
        center = (left + right) / 2;
        bar = tall - 76;
        middle = (65 + bar - 12) / 2;
        radius = Math.min((bar - 82) / 2, (right - left - 12) / 2);
        rowTop = (tall - 6 * 41) / 2;
        row("animation");
        option(0, 3, "cinematic", () -> animation == TransformAnimationStyle.CINEMATIC,
                () -> select(TransformAnimationStyle.CINEMATIC));
        option(1, 3, "dynamic", () -> animation == TransformAnimationStyle.DYNAMIC,
                () -> select(TransformAnimationStyle.DYNAMIC));
        option(2, 3, "classic", () -> animation == TransformAnimationStyle.CLASSIC,
                () -> select(TransformAnimationStyle.CLASSIC));
        row("camera");
        option(0, 2, "automatic", () -> camera, () -> camera = true);
        option(1, 2, "keep", () -> !camera, () -> camera = false);
        row("effects");
        option(0, 2, "enhanced", () -> effects == ClientEffectStyle.ENHANCED, () -> effects = ClientEffectStyle.ENHANCED);
        option(1, 2, "classic", () -> effects == ClientEffectStyle.CLASSIC, () -> effects = ClientEffectStyle.CLASSIC);
        row("screen");
        option(0, 2, "on", () -> screen, () -> screen = true);
        option(1, 2, "off", () -> !screen, () -> screen = false);
        row("combat");
        option(0, 2, "enhanced", () -> combat == CombatAnimationStyle.ENHANCED, () -> combat = CombatAnimationStyle.ENHANCED);
        option(1, 2, "classic", () -> combat == CombatAnimationStyle.CLASSIC, () -> combat = CombatAnimationStyle.CLASSIC);
        row("sound");
        option(0, 2, "moonlit", () -> !classicSound, () -> classicSound = false);
        option(1, 2, "classic", () -> classicSound, () -> classicSound = true);

        button(left, 38, 30, Component.literal("<"), () -> changeRoute(-1));
        button(right - 30, 38, 30, Component.literal(">"), () -> changeRoute(1));
        button(center - 137, bar + 13, 62, text("replay"), this::replay);
        play = button(center - 71, bar + 13, 62, text("pause"), () -> {
            if (time >= plan.duration()) replay();
            else paused = !paused;
            lastFrame = Util.getMillis();
        });
        speed = button(center - 5, bar + 13, 51, Component.literal(slow ? "0.5×" : "1×"), () -> {
            slow = !slow;
            speed.setMessage(Component.literal(slow ? "0.5×" : "1×"));
        });
        button(center + 50, bar + 13, 87, Component.translatable("screen.howlingwerewolf.skins.reset_view"),
                () -> { rotation = 0; zoom = 1; });
        button(12, tall - 26, 64, Component.translatable("gui.back"), this::onClose);
        save = addRenderableWidget(new MoonUi.Pill(wide - 112, tall - 26, 100, 18, text("save"), true, () -> {
            failed = !draft().save();
            if (!failed) onClose();
        }));
        if (minecraft.level != null && minecraft.player != null)
            preview = WerewolfSkinScreen.createPreviewPlayer(minecraft.level, minecraft.player);
        refreshPlan();
        lastFrame = Util.getMillis();
        refresh();
    }

    private MoonUi.Pill button(int x, int y, int width, Component label, Runnable action) {
        return addRenderableWidget(new MoonUi.Pill(x, y, width, 18, label, false, action));
    }

    private void row(String key) { labels.add(key); }

    private void option(int index, int count, String key, BooleanSupplier selected, Runnable action) {
        int width = (PANEL - 24 - (count - 1) * 4) / count;
        var pill = button(24 + (width + 4) * index, rowTop + (labels.size() - 1) * 41 + 12, width,
                text(key), () -> { action.run(); refresh(); });
        highlights.add(() -> pill.selected(selected.getAsBoolean()));
    }

    private void refresh() {
        highlights.forEach(Runnable::run);
        save.active = !draft().equals(Presentation.current());
    }

    private void select(TransformAnimationStyle value) {
        animation = value;
        refreshPlan();
        replay();
    }

    private void changeRoute(int delta) {
        route = Math.floorMod(route + delta, ROUTES.length);
        refreshPlan();
        replay();
    }

    private void replay() {
        time = 0;
        paused = false;
        lastFrame = Util.getMillis();
    }

    private void refreshPlan() {
        plan = ClientFormPresentation.plan(ROUTES[route], model, overlay, animation, DynamicAnimationResources::forForm);
        handoff = plan.createHandoff();
    }

    private static Component form(WerewolfForm form) {
        return Component.translatable("screen.howlingwerewolf.skins.form." + form.id());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        int x = (int) (mouseX / scale), y = (int) (mouseY / scale);
        long now = Util.getMillis();
        if (!paused) time = Math.min(plan.duration(), time + (now - lastFrame) / (slow ? 100F : 50F));
        lastFrame = now;
        if (time >= plan.duration()) paused = true;
        play.setMessage(text(paused ? "play" : "pause"));
        var theme = MoonUi.theme();
        g.pose().pushMatrix();
        try {
            g.pose().scale(scale, scale);
            backdrop.draw(g, theme, wide, tall, center, middle, x, y);
            MoonUi.moon(g, center, middle, radius, MoonUi.moonPhase(), theme);
            MoonUi.pool(g, center, middle + radius * 0.83F, radius * 0.72F, radius * 0.12F, theme.shadow());
            drawActor(g);
            g.fill(0, 0, wide, 28, MoonUi.BAND);
            g.fill(0, tall - 34, wide, tall, MoonUi.BAND);
            MoonUi.large(g, font, title, 12, 6, 2, MoonUi.BAND_TEXT);
            CompanionUi.label(g, font, text("local"), 86, tall - 21, wide - 208, failed ? 0xFFFF7888 : MoonUi.BAND_SUB);

            MoonUi.round(g, 12, rowTop - 11, PANEL, 6 * 41 + 11, 9, theme.line());
            MoonUi.round(g, 13, rowTop - 10, PANEL - 2, 6 * 41 + 9, 8, theme.node());
            for (int i = 0; i < labels.size(); i++)
                g.text(font, text(labels.get(i)), 25, rowTop + i * 41, theme.sub(), false);
            MoonUi.centered(g, font, text("route", form(plan.route().from()), form(plan.route().to())), center, 43, theme.ink());
            g.fill(left, bar - 1, right, bar + 1, theme.line());
            int head = left + Math.round((right - left) * time / plan.duration());
            g.fill(left, bar - 1, head, bar + 1, theme.accent());
            var movie = plan.cinematic();
            if (movie != null) {
                mark(g, movie.impact, theme);
                mark(g, movie.handoff, theme);
                mark(g, movie.release, theme);
            }
            MoonUi.disc(g, head, bar, 4, theme.accent());
            String counter = String.format(Locale.ROOT, "%.1f / %.1f s", time / 20, plan.duration() / 20);
            g.text(font, counter, right - font.width(counter), bar - 15, theme.sub(), false);
            g.text(font, model.displayName(), left, bar - 15, theme.sub(), false);
            Component hint = text(failed ? "failed" :
                    animation == TransformAnimationStyle.DYNAMIC && plan.clip() == null ? "fallback" : "hint");
            int room = wide - 36 - font.width(title) * 2;
            String fitted = CompanionUi.fit(font, hint.getString(), room);
            g.text(font, fitted, wide - 12 - font.width(fitted), 10, failed ? 0xFFFF7888 : MoonUi.BAND_SUB, false);
            super.extractRenderState(g, x, y, partial);
        } finally {
            g.pose().popMatrix();
        }
    }

    private void mark(GuiGraphicsExtractor g, int tick, MoonUi.Theme theme) {
        int x = left + Math.round((right - left) * tick / plan.duration());
        g.fill(x - 1, bar - 3, x + 1, bar + 3, time >= tick ? theme.accent() : theme.sub());
    }

    private void drawActor(GuiGraphicsExtractor g) {
        if (preview == null || minecraft.player == null || preview.level() != minecraft.level) return;
        preview.tickCount = (int) time;
        preview.yBodyRot = preview.yBodyRotO = 180 + rotation;
        preview.yHeadRot = preview.yHeadRotO = 180 + rotation;
        preview.setYRot(180 + rotation);
        var frame = time >= plan.duration() ? null :
                new ClientFormPresentation.Frame(plan, model == WerewolfModelSet.MODERN, time, handoff);
        float height = plan.route().from() == WerewolfForm.BEAST || plan.route().to() == WerewolfForm.BEAST ? 3.56F : 2.58F;
        float actorScale = (plan.cinematic() == null ? 1.71F : 1.60F) * radius * zoom / height;
        float baseline = middle + radius * 0.83F;
        int x0 = left - 6, x1 = right + 6, y0 = 59, y1 = bar - 4;
        g.enableScissor(x0, y0, x1, y1);
        try {
            WerewolfSkinRenderContext.withPreview(preview, plan.route().to(), model, skin, overlay, eyes, frame, () -> {
                var dispatcher = minecraft.getEntityRenderDispatcher();
                var state = dispatcher.getRenderer(preview).createRenderState(preview, 1.0F);
                state.shadowPieces.clear();
                state.outlineColor = 0;
                state.nameTag = null;
                state.scoreText = null;
                g.entity(state, actorScale * scale,
                        new Vector3f(0.0F, (baseline - (y0 + y1) / 2.0F) / actorScale, 0.0F),
                        new Quaternionf().rotateZ(Mth.PI), new Quaternionf(),
                        Math.round(x0 * scale), Math.round(y0 * scale),
                        Math.round(x1 * scale), Math.round(y1 * scale));
            });
        } finally {
            g.disableScissor();
        }
    }

    private MouseButtonEvent logical(MouseButtonEvent e) {
        return new MouseButtonEvent(e.x() / scale, e.y() / scale, e.buttonInfo());
    }

    @Override public void mouseMoved(double x, double y) { super.mouseMoved(x / scale, y / scale); }

    private void seek(double x) {
        paused = true;
        time = Mth.clamp((float) ((x - left) / (right - left)), 0, 1) * plan.duration();
    }

    private boolean stage(double x, double y) { return x >= left && x <= right && y >= 60 && y < bar - 6; }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        var p = logical(e);
        if (e.button() == 0 && p.x() >= left - 3 && p.x() <= right + 3 && Math.abs(p.y() - bar) <= 6) {
            seeking = true;
            seek(p.x());
            return true;
        }
        if (e.button() == 0 && stage(p.x(), p.y())) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(p, twice);
    }

    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (seeking) seek(e.x() / scale);
        else if (dragging) rotation = Mth.wrapDegrees(rotation + (float) (dx / scale) * 1.5F);
        else return super.mouseDragged(logical(e), dx / scale, dy / scale);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (seeking || dragging) {
            seeking = dragging = false;
            return true;
        }
        return super.mouseReleased(logical(e));
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!stage(x / scale, y / scale)) return super.mouseScrolled(x / scale, y / scale, dx, dy);
        zoom = Mth.clamp(zoom + (float) dy * 0.1F, 0.65F, 1.55F);
        return true;
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}

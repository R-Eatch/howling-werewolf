/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.wheel;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.ability.SeismicHowlAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.ClientForgeEvents;
import com.howlingwerewolf.client.ClientModEvents;
import com.howlingwerewolf.client.ClientPounceTarget;
import com.howlingwerewolf.client.ClientScentTracking;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.client.ClientSnareTarget;
import com.howlingwerewolf.hunter.client.SilverUi;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.network.UseHunterSkillPacket;
import com.howlingwerewolf.network.ToggleBeastModePacket;
import com.howlingwerewolf.network.ToggleNightVisionPacket;
import com.howlingwerewolf.network.ToggleQuadrupedModePacket;
import com.howlingwerewolf.network.TransformRequestPacket;
import com.howlingwerewolf.network.UseAbilityPacket;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.howlingwerewolf.network.ModNetwork;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Live HUD Skill Wheel controller for both Werewolves (9-sector Lunar Eclipse Compass + clickable Night Vision pill)
 * and Silver-Oath Hunters (3-sector Silver Astrolabe Triad).
 *
 * <p>Runs directly as a non-pausing HUD overlay so players retain full WASD movement in combat while raw mouse
 * deltas select radial sectors smoothly. Supports both Hold-to-Cast (default) and Toggle modes.
 */
public final class ClientSkillWheel {
    public enum Faction { NONE, WEREWOLF, HUNTER }

    private static final float DEADZONE_RADIUS = 25.0F;
    private static final float MAX_CURSOR_RADIUS = 138.0F;
    private static final float OPEN_DURATION_SEC = 0.145F;
    private static final float CONFIRM_DURATION_SEC = 0.165F;
    private static final long POST_CLICK_SUPPRESS_MS = 160L;

    // Reference cooldown durations (ticks) for radial sweep progress gauges.
    private static final int WOLF_SPIRIT_CD_TICKS = 20 * 45;
    private static final int BLOODY_BITE_CD_TICKS = 20 * 12;
    private static final int POUNCE_CD_TICKS = 20 * 8;
    private static final int SCENT_CD_TICKS = 20 * 20;
    private static final int SURGE_CD_TICKS = 20 * 45;

    private static boolean open;
    private static Faction activeFaction = Faction.NONE;
    private static boolean wasKeyDown;
    private static float virtualX;
    private static float virtualY;
    private static int hoveredIndex = -1;
    private static boolean nightVisionHovered;

    private static float openAnim;
    private static float needleAngle = SkillWheelMath.TOP_ANGLE;
    private static float needleExtend;
    private static final int WOLF_SECTORS = 9;
    private static final float[] HOVER_SPRINGS = new float[WOLF_SECTORS];

    private static Faction confirmFaction = Faction.NONE;
    private static int confirmIndex = -1;
    private static float confirmAnim;
    private static List<SkillWheelEntry> confirmSnapshot = List.of();

    private static long lastFrameMs = Util.getMillis();
    private static long suppressClicksUntilMs;

    public static boolean isOpen() {
        return open;
    }

    public static int hoveredIndex() {
        return hoveredIndex;
    }

    public static Faction activeFaction() {
        return activeFaction;
    }

    public static boolean suppressesClicks() {
        return open || Util.getMillis() < suppressClicksUntilMs;
    }

    public static void onLogout() {
        closeImmediate();
        confirmAnim = 0.0F;
        confirmIndex = -1;
        confirmSnapshot = List.of();
        wasKeyDown = false;
    }

    public static void closeImmediate() {
        open = false;
        activeFaction = Faction.NONE;
        hoveredIndex = -1;
        nightVisionHovered = false;
        virtualX = 0.0F;
        virtualY = 0.0F;
        openAnim = 0.0F;
        needleExtend = 0.0F;
        Arrays.fill(HOVER_SPRINGS, 0.0F);
    }

    public static void cancel() {
        if (!open) return;
        playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.14F, 0.78F);
        closeImmediate();
        suppressClicksUntilMs = Util.getMillis() + POST_CLICK_SUPPRESS_MS;
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || !mc.isWindowActive()) {
            if (open) closeImmediate();
            wasKeyDown = false;
            return;
        }
        pollKeybind(mc);
        if (open) {
            Faction current = detectFaction(mc.player);
            if (current != activeFaction || current == Faction.NONE) {
                closeImmediate();
            }
        }
    }

    /** Polls the Skill Wheel keybind at render rate as well as tick rate for instant zero-lag feel. */
    private static void pollKeybind(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || !mc.isWindowActive()) return;
        while (ClientModEvents.OPEN_SKILL_WHEEL.consumeClick()) {
            // Drain discrete click counter; edge-trigger uses live isDown() for Hold & Toggle parity.
        }
        boolean down = ClientModEvents.OPEN_SKILL_WHEEL.isDown();
        boolean toggleMode = HWClientConfig.skillWheelToggleMode();
        if (down && !wasKeyDown) {
            if (toggleMode && open) {
                confirmOrCancel(mc);
            } else if (!open) {
                openForPlayer(mc);
            }
        } else if (!down && wasKeyDown) {
            if (!toggleMode && open) {
                confirmOrCancel(mc);
            }
        }
        wasKeyDown = down;
    }

    private static void openForPlayer(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        Faction faction = detectFaction(mc.player);
        if (faction == Faction.NONE) return;
        open = true;
        activeFaction = faction;
        virtualX = 0.0F;
        virtualY = 0.0F;
        hoveredIndex = -1;
        nightVisionHovered = false;
        openAnim = 0.0F;
        needleExtend = 0.0F;
        confirmAnim = 0.0F;
        confirmIndex = -1;
        Arrays.fill(HOVER_SPRINGS, 0.0F);
        lastFrameMs = Util.getMillis();
        playSound(faction == Faction.HUNTER ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.UI_BUTTON_CLICK.value(),
                0.18F, faction == Faction.HUNTER ? 1.45F : 1.05F);
    }

    public static void onMouseDelta(double dx, double dy) {
        if (!open) return;
        Minecraft mc = Minecraft.getInstance();
        double sens = mc.options.sensitivity().get() * 0.6D + 0.2D;
        double scale = Math.max(0.18D, sens * 0.42D);
        virtualX += (float) (dx * scale);
        virtualY += (float) (dy * scale);
        float lenSq = virtualX * virtualX + virtualY * virtualY;
        if (lenSq > MAX_CURSOR_RADIUS * MAX_CURSOR_RADIUS) {
            float len = Mth.sqrt(lenSq);
            virtualX = virtualX / len * MAX_CURSOR_RADIUS;
            virtualY = virtualY / len * MAX_CURSOR_RADIUS;
        }
        updateHoverSelection(mc);
    }

    public static boolean onMouseScroll(double deltaY) {
        if (!open || Math.abs(deltaY) < 1.0E-4D) return false;
        int count = sectorCount(activeFaction);
        if (count <= 0) return true;
        int step = deltaY > 0 ? -1 : 1;
        int next = hoveredIndex < 0 ? 0 : Math.floorMod(hoveredIndex + step, count);
        float a = SkillWheelMath.sectorCenterAngle(next, count);
        float r = (SkillWheelRenderer.INNER_RADIUS + SkillWheelRenderer.OUTER_RADIUS) * 0.5F;
        virtualX = Mth.cos(a) * r;
        virtualY = Mth.sin(a) * r;
        updateHoverSelection(Minecraft.getInstance());
        return true;
    }

    /** Handles Left-Click while open: toggles Night Vision pill directly, or confirms hovered sector. */
    public static boolean onLeftClick() {
        if (!open) return false;
        Minecraft mc = Minecraft.getInstance();
        if (activeFaction == Faction.WEREWOLF && nightVisionHovered && hasNightVision(mc.player)) {
            ModNetwork.CHANNEL.sendToServer(new ToggleNightVisionPacket());
            playSound(SoundEvents.AMETHYST_BLOCK_STEP, 0.24F, 1.35F);
            suppressClicksUntilMs = Util.getMillis() + POST_CLICK_SUPPRESS_MS;
            return true;
        }
        confirmOrCancel(mc);
        suppressClicksUntilMs = Util.getMillis() + POST_CLICK_SUPPRESS_MS;
        return true;
    }

    /** Handles Right-Click while open: cancels cleanly without consuming offhand items or shield guard. */
    public static boolean onRightClick() {
        if (!open) return false;
        cancel();
        return true;
    }

    public static void modifyMovement(Input input) {
        if (!open || HWClientConfig.skillWheelKeepMoving()) return;
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    public static void render(GuiGraphics graphics, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        pollKeybind(mc);

        long nowMs = Util.getMillis();
        float dt = Mth.clamp((nowMs - lastFrameMs) / 1000.0F, 0.001F, 0.06F);
        lastFrameMs = nowMs;

        if (!open && confirmAnim <= 0.0F) return;

        if (open) {
            openAnim = Math.min(1.0F, openAnim + dt / OPEN_DURATION_SEC);
            int count = sectorCount(activeFaction);
            for (int i = 0; i < HOVER_SPRINGS.length; i++) {
                float target = (i < count && i == hoveredIndex && !nightVisionHovered) ? 1.0F : 0.0F;
                HOVER_SPRINGS[i] = SkillWheelMath.damp(HOVER_SPRINGS[i], target, 18.0F, dt);
            }
            float dist = Mth.sqrt(virtualX * virtualX + virtualY * virtualY);
            if (dist >= DEADZONE_RADIUS * 0.65F && !nightVisionHovered) {
                float targetAngle = hoveredIndex >= 0
                        ? SkillWheelMath.sectorCenterAngle(hoveredIndex, count)
                        : (float) Math.atan2(virtualY, virtualX);
                needleAngle = SkillWheelMath.lerpAngle(needleAngle, targetAngle, 1.0F - (float) Math.exp(-26.0F * dt));
                needleExtend = SkillWheelMath.damp(needleExtend, 1.0F, 20.0F, dt);
            } else {
                needleExtend = SkillWheelMath.damp(needleExtend, 0.0F, 18.0F, dt);
            }

            List<SkillWheelEntry> entries = buildEntries(mc, activeFaction);
            SkillWheelRenderer.RenderContext ctx = new SkillWheelRenderer.RenderContext(
                    activeFaction,
                    entries,
                    nightVisionHovered ? -1 : hoveredIndex,
                    HOVER_SPRINGS,
                    openAnim,
                    needleAngle,
                    needleExtend,
                    nowMs / 1000.0F,
                    0.0F,
                    -1,
                    buildCenterBadge(mc, activeFaction),
                    buildFooterHint(activeFaction),
                    activeFaction == Faction.WEREWOLF && hasNightVision(mc.player),
                    isNightVisionOn(mc.player),
                    nightVisionHovered
            );
            SkillWheelRenderer.render(graphics, ctx);
        } else if (confirmAnim > 0.0F && !confirmSnapshot.isEmpty()) {
            confirmAnim += dt / CONFIRM_DURATION_SEC;
            if (confirmAnim >= 1.0F) {
                confirmAnim = 0.0F;
                confirmIndex = -1;
                confirmSnapshot = List.of();
                return;
            }
            SkillWheelRenderer.RenderContext ctx = new SkillWheelRenderer.RenderContext(
                    confirmFaction,
                    confirmSnapshot,
                    -1,
                    HOVER_SPRINGS,
                    0.0F,
                    needleAngle,
                    0.0F,
                    nowMs / 1000.0F,
                    confirmAnim,
                    confirmIndex,
                    Component.empty(),
                    Component.empty(),
                    false,
                    false,
                    false
            );
            SkillWheelRenderer.render(graphics, ctx);
        }
    }

    private static void updateHoverSelection(Minecraft mc) {
        int count = sectorCount(activeFaction);
        boolean nvHit = false;
        if (activeFaction == Faction.WEREWOLF && hasNightVision(mc.player)) {
            nvHit = Math.abs(virtualX) <= SkillWheelRenderer.NIGHT_VISION_PILL_HALF_W
                    && Math.abs(virtualY - SkillWheelRenderer.NIGHT_VISION_PILL_Y) <= SkillWheelRenderer.NIGHT_VISION_PILL_HALF_H;
        }
        int next = nvHit ? -1 : SkillWheelMath.pickSector(virtualX, virtualY, DEADZONE_RADIUS, count);
        if (next != hoveredIndex || nvHit != nightVisionHovered) {
            if (next >= 0 || nvHit) {
                playSound(activeFaction == Faction.HUNTER ? SoundEvents.AMETHYST_BLOCK_STEP : SoundEvents.UI_BUTTON_CLICK.value(),
                        0.15F, activeFaction == Faction.HUNTER ? 1.60F : 1.25F);
            }
            hoveredIndex = next;
            nightVisionHovered = nvHit;
        }
    }

    private static void confirmOrCancel(Minecraft mc) {
        if (!open) return;
        Faction faction = activeFaction;
        int chosen = nightVisionHovered ? -1 : hoveredIndex;
        List<SkillWheelEntry> snapshot = buildEntries(mc, faction);
        closeImmediate();

        if (chosen < 0 || chosen >= snapshot.size()) {
            playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.14F, 0.78F);
            return;
        }
        SkillWheelEntry entry = snapshot.get(chosen);
        if (!entry.unlocked() || !entry.usable() || entry.onCooldown()) {
            playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.18F, 0.62F);
            return;
        }

        // Launch non-blocking confirm ripple and execute the chosen action immediately.
        confirmFaction = faction;
        confirmIndex = chosen;
        confirmSnapshot = snapshot;
        confirmAnim = 0.01F;
        Arrays.fill(HOVER_SPRINGS, 0.0F);
        if (chosen < HOVER_SPRINGS.length) HOVER_SPRINGS[chosen] = 1.0F;
        playSound(faction == Faction.HUNTER ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.UI_BUTTON_CLICK.value(),
                0.22F, faction == Faction.HUNTER ? 1.75F : 1.42F);
        entry.action().run();
    }

    private static Faction detectFaction(LocalPlayer player) {
        WerewolfData wolf = WerewolfApi.get(player).orElse(null);
        if (wolf != null && wolf.isWerewolf()) return Faction.WEREWOLF;
        HunterData hunter = HunterApi.get(player).orElse(null);
        if (hunter != null && hunter.isHunter() && hunter.skillsEnabled()) return Faction.HUNTER;
        return Faction.NONE;
    }

    private static int sectorCount(Faction faction) {
        return switch (faction) {
            case WEREWOLF -> WOLF_SECTORS;
            case HUNTER -> 3;
            case NONE -> 0;
        };
    }

    private static boolean hasNightVision(LocalPlayer player) {
        if (player == null) return false;
        return WerewolfApi.get(player).map(d -> d.hasAbility(WerewolfAbility.NIGHT_VISION)).orElse(false);
    }

    private static boolean isNightVisionOn(LocalPlayer player) {
        if (player == null) return false;
        return WerewolfApi.get(player).map(WerewolfData::isNightVisionEnabled).orElse(false);
    }

    private static Component buildCenterBadge(Minecraft mc, Faction faction) {
        if (faction == Faction.WEREWOLF) {
            WerewolfData d = WerewolfApi.get(mc.player).orElse(null);
            if (d == null) return Component.translatable("wheel.howlingwerewolf.werewolf_title");
            return switch (d.getForm()) {
                case BEAST -> Component.translatable("wheel.howlingwerewolf.form.beast");
                case QUADRUPED -> Component.translatable("wheel.howlingwerewolf.form.quadruped");
                case WEREWOLF -> Component.translatable("wheel.howlingwerewolf.form.werewolf");
                default -> Component.translatable("wheel.howlingwerewolf.form.human");
            };
        }
        HunterData h = HunterApi.get(mc.player).orElse(null);
        if (h == null) return Component.translatable("wheel.howlingwerewolf.hunter_title");
        int tier = h.getTierLevel();
        String stars = tier <= 0 ? "T0" : "★".repeat(tier) + (h.hasDefeatedHunterAlpha() ? "✦" : "");
        return Component.translatable("wheel.howlingwerewolf.hunter_tier_crest", tier, stars);
    }

    private static Component buildFooterHint(Faction faction) {
        Component keyName = ClientModEvents.OPEN_SKILL_WHEEL.getTranslatedKeyMessage();
        String key = HWClientConfig.skillWheelToggleMode()
                ? (faction == Faction.HUNTER ? "wheel.howlingwerewolf.hint.hunter_toggle" : "wheel.howlingwerewolf.hint.werewolf_toggle")
                : (faction == Faction.HUNTER ? "wheel.howlingwerewolf.hint.hunter_hold" : "wheel.howlingwerewolf.hint.werewolf_hold");
        return Component.translatable(key, keyName);
    }

    private static List<SkillWheelEntry> buildEntries(Minecraft mc, Faction faction) {
        return switch (faction) {
            case WEREWOLF -> buildWerewolfEntries(mc);
            case HUNTER -> buildHunterEntries(mc);
            case NONE -> List.of();
        };
    }

    private static List<SkillWheelEntry> buildWerewolfEntries(Minecraft mc) {
        LocalPlayer player = mc.player;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || mc.level == null) return List.of();
        long now = mc.level.getGameTime();
        boolean transformed = data.isTransformed();
        boolean noCd = data.isNoCooldown();

        List<SkillWheelEntry> list = new ArrayList<>(WOLF_SECTORS);

        // 0 — 12:00: Transform / Revert
        list.add(new SkillWheelEntry(
                "transform",
                Component.translatable(transformed ? "wheel.howlingwerewolf.revert_human" : "wheel.howlingwerewolf.transform_wolf"),
                Component.translatable("wheel.howlingwerewolf.sub.transform"),
                Component.translatable(transformed ? "wheel.howlingwerewolf.status.active" : "wheel.howlingwerewolf.status.ready"),
                new ItemStack(ModItems.WEREWOLF_POTION.get()),
                0xFFE4566C,
                true, true, transformed,
                0, 0.0F, 0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new TransformRequestPacket())
        ));

        // 1 — 1:30: Beast Mode
        boolean beastAllowed = !com.howlingwerewolf.HWConfig.SPEC.isLoaded() || com.howlingwerewolf.HWConfig.ENABLE_BEAST_FORM.get();
        boolean beastUnlocked = data.hasDefeatedAlpha() && beastAllowed;
        boolean beastOn = data.isBeastMode();
        list.add(new SkillWheelEntry(
                "beast_mode",
                Component.translatable("key.howlingwerewolf.beast_mode"),
                Component.translatable(beastUnlocked ? "wheel.howlingwerewolf.sub.beast" : "wheel.howlingwerewolf.sub.beast_locked"),
                Component.translatable(!beastUnlocked ? "wheel.howlingwerewolf.status.locked"
                        : beastOn ? "wheel.howlingwerewolf.status.active" : "wheel.howlingwerewolf.status.ready"),
                new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get()),
                0xFFF2B84B,
                beastUnlocked, beastUnlocked, beastOn,
                0, 0.0F, 0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new ToggleBeastModePacket())
        ));

        // 2 — 3:00: Feral Pounce (3D aim)
        boolean pounceUnlocked = data.hasAbility(WerewolfAbility.POUNCE);
        long pounceRem = noCd ? 0L : Math.max(0L, data.getPounceCooldownEnd() - now);
        int pounceSec = pounceRem > 0L ? Math.max(1, (int) Math.ceil(pounceRem / 20.0D)) : 0;
        boolean pounceAiming = ClientPounceTarget.active();
        list.add(new SkillWheelEntry(
                "pounce",
                Component.translatable(WerewolfAbility.POUNCE.translationKey()),
                Component.translatable(pounceAiming ? "wheel.howlingwerewolf.sub.cancel_aim" : "wheel.howlingwerewolf.sub.pounce"),
                statusForWolfAbility(pounceUnlocked, transformed, pounceSec, pounceAiming),
                new ItemStack(ModItems.WEREWOLF_PELT.get()),
                0xFF62B8FF,
                pounceUnlocked, pounceUnlocked && transformed, pounceAiming,
                pounceSec, Mth.clamp((float) pounceRem / POUNCE_CD_TICKS, 0.0F, 1.0F),
                0, 0.0F, 0, 0,
                ClientPounceTarget::toggle
        ));

        // 3 — 4:30: Bloody Bite
        boolean biteUnlocked = data.hasAbility(WerewolfAbility.BLOODY_BITE);
        long biteRem = noCd ? 0L : Math.max(0L, data.getBloodyBiteCooldownEnd() - now);
        int biteSec = biteRem > 0L ? Math.max(1, (int) Math.ceil(biteRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "bloody_bite",
                Component.translatable(WerewolfAbility.BLOODY_BITE.translationKey()),
                Component.translatable("wheel.howlingwerewolf.sub.bloody_bite"),
                statusForWolfAbility(biteUnlocked, transformed, biteSec, false),
                new ItemStack(Items.BEEF),
                0xFFE03A54,
                biteUnlocked, biteUnlocked && transformed, false,
                biteSec, Mth.clamp((float) biteRem / BLOODY_BITE_CD_TICKS, 0.0F, 1.0F),
                0, 0.0F, 0, 0,
                ClientForgeEvents::useBloodyBite
        ));

        // 4 — 6:00: Moonblood Surge
        boolean surgeUnlocked = data.hasAbility(WerewolfAbility.MOONBLOOD_SURGE);
        long surgeRem = noCd ? 0L : Math.max(0L, data.getMoonbloodSurgeCooldownEnd() - now);
        int surgeSec = surgeRem > 0L ? Math.max(1, (int) Math.ceil(surgeRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "moonblood_surge",
                Component.translatable(WerewolfAbility.MOONBLOOD_SURGE.translationKey()),
                Component.translatable("wheel.howlingwerewolf.sub.moonblood_surge"),
                statusForWolfAbility(surgeUnlocked, transformed, surgeSec, false),
                new ItemStack(Items.NETHER_WART),
                0xFFFF4D6D,
                surgeUnlocked, surgeUnlocked && transformed, false,
                surgeSec, Mth.clamp((float) surgeRem / SURGE_CD_TICKS, 0.0F, 1.0F),
                0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.MOONBLOOD_SURGE))
        ));

        // 5 — 7:30: Summon Wolf Spirit
        boolean spiritUnlocked = data.hasAbility(WerewolfAbility.SUMMON_WOLF_SPIRIT);
        long spiritRem = noCd ? 0L : Math.max(0L, data.getWolfSpiritCooldownEnd() - now);
        int spiritSec = spiritRem > 0L ? Math.max(1, (int) Math.ceil(spiritRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "summon_wolf_spirit",
                Component.translatable(WerewolfAbility.SUMMON_WOLF_SPIRIT.translationKey()),
                Component.translatable("wheel.howlingwerewolf.sub.wolf_spirit"),
                statusForWolfAbility(spiritUnlocked, transformed, spiritSec, false),
                new ItemStack(Items.SOUL_LANTERN),
                0xFF5CE1E6,
                spiritUnlocked, spiritUnlocked && transformed, false,
                spiritSec, Mth.clamp((float) spiritRem / WOLF_SPIRIT_CD_TICKS, 0.0F, 1.0F),
                0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.SUMMON_WOLF_SPIRIT))
        ));

        // 6 — 9:00: Scent Tracking
        boolean scentUnlocked = data.hasAbility(WerewolfAbility.SCENT_TRACKING);
        long scentRem = noCd ? 0L : Math.max(0L, data.getScentTrackingCooldownEnd() - now);
        int scentSec = scentRem > 0L ? Math.max(1, (int) Math.ceil(scentRem / 20.0D)) : 0;
        boolean scentActive = ScentTracking.isActive(player, data);
        long scentActRem = scentActive ? Math.max(0L, data.getScentTrackingExpireTime() - now) : 0L;
        int scentActSec = scentActRem > 0L ? Math.max(1, (int) Math.ceil(scentActRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "scent_tracking",
                Component.translatable(WerewolfAbility.SCENT_TRACKING.translationKey()),
                Component.translatable(data.getScentMode() == ScentTracking.Mode.TARGET
                        ? "wheel.howlingwerewolf.sub.scent_target"
                        : "wheel.howlingwerewolf.sub.scent_all"),
                statusForWolfAbility(scentUnlocked, transformed, scentSec, scentActive),
                new ItemStack(Items.COMPASS),
                0xFF8CE6FF,
                scentUnlocked, scentUnlocked && transformed, scentActive,
                scentSec, Mth.clamp((float) scentRem / SCENT_CD_TICKS, 0.0F, 1.0F),
                scentActSec, Mth.clamp((float) scentActRem / ScentTracking.DURATION_TICKS, 0.0F, 1.0F),
                0, 0,
                ClientScentTracking::onKeyPressed
        ));

        // 7 — 10:30: Quadruped Mode
        boolean quadUnlocked = data.hasAbility(WerewolfAbility.QUADRUPED_FORM);
        boolean quadOn = data.isQuadrupedMode();
        list.add(new SkillWheelEntry(
                "quadruped_mode",
                Component.translatable(WerewolfAbility.QUADRUPED_FORM.translationKey()),
                Component.translatable("wheel.howlingwerewolf.sub.quadruped"),
                Component.translatable(!quadUnlocked ? "wheel.howlingwerewolf.status.locked"
                        : quadOn ? "wheel.howlingwerewolf.status.active" : "wheel.howlingwerewolf.status.ready"),
                new ItemStack(Items.LEATHER_BOOTS),
                0xFFE5B869,
                quadUnlocked, quadUnlocked, quadOn,
                0, 0.0F, 0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new ToggleQuadrupedModePacket())
        ));

        boolean howlUnlocked = data.hasAbility(WerewolfAbility.SEISMIC_HOWL);
        long howlRem = noCd ? 0L : Math.max(0L, data.getSeismicHowlCooldownEnd() - now);
        int howlSec = (int) ((howlRem + 19L) / 20L);
        list.add(new SkillWheelEntry(
                "seismic_howl",
                Component.translatable(WerewolfAbility.SEISMIC_HOWL.translationKey()),
                Component.translatable("wheel.howlingwerewolf.sub.seismic_howl"),
                statusForWolfAbility(howlUnlocked, transformed, howlSec, false),
                new ItemStack(Items.GOAT_HORN),
                0xFFB9D9FF,
                howlUnlocked, howlUnlocked && transformed, false,
                howlSec, Mth.clamp((float) howlRem / SeismicHowlAbility.COOLDOWN, 0.0F, 1.0F),
                0, 0.0F, 0, 0,
                () -> ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.SEISMIC_HOWL))
        ));
        return list;
    }

    private static List<SkillWheelEntry> buildHunterEntries(Minecraft mc) {
        LocalPlayer player = mc.player;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || mc.level == null) return List.of();
        long now = mc.level.getGameTime();
        boolean noCd = data.isNoCooldown();

        List<SkillWheelEntry> list = new ArrayList<>(3);

        // 0 — 12:00 (Top): Moonlight Judgment (Tier 3, Consecrated Gold)
        HunterSkill judge = HunterSkill.MOON_JUDGMENT;
        boolean judgeUnlocked = data.hasSkill(judge);
        int judgeLvl = judgeUnlocked ? data.getSkillLevel(judge) : 0;
        var judgeStats = HunterSkillRules.judgment(Math.max(1, judgeLvl));
        long judgeCdRem = noCd ? 0L : Math.max(0L, data.cooldownEnd(judge) - now);
        int judgeCdSec = judgeCdRem > 0L ? Math.max(1, (int) Math.ceil(judgeCdRem / 20.0D)) : 0;
        boolean judgeActive = data.isJudgmentActive(now);
        long judgeActRem = judgeActive ? Math.max(0L, data.getJudgmentExpireTime() - now) : 0L;
        int judgeActSec = judgeActRem > 0L ? Math.max(1, (int) Math.ceil(judgeActRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "moon_judgment",
                Component.translatable(judge.translationKey()),
                judgeUnlocked
                        ? Component.translatable("wheel.howlingwerewolf.sub.hunter_lv", judgeLvl, HunterSkillRules.MAX_LEVEL)
                        : Component.translatable("wheel.howlingwerewolf.sub.unlock_tier", judge.requiredTier()),
                statusForHunterSkill(judgeUnlocked, judgeCdSec, judgeActive, judgeActSec, 0),
                new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get()),
                SilverUi.GOLD_BRIGHT,
                judgeUnlocked, judgeUnlocked, judgeActive,
                judgeCdSec, Mth.clamp((float) judgeCdRem / Math.max(1, judgeStats.cooldownTicks()), 0.0F, 1.0F),
                judgeActSec, Mth.clamp((float) judgeActRem / Math.max(1, judgeStats.durationTicks()), 0.0F, 1.0F),
                judgeLvl, HunterSkillRules.MAX_LEVEL,
                () -> ModNetwork.CHANNEL.sendToServer(new UseHunterSkillPacket(HunterSkill.MOON_JUDGMENT))
        ));

        // 1 — 4:00 (Bottom-Right): Wolfsbane Silver Snare (Tier 2, Moon-Amethyst, 3D aim)
        HunterSkill snare = HunterSkill.SILVER_SNARE;
        boolean snareUnlocked = data.hasSkill(snare);
        int snareLvl = snareUnlocked ? data.getSkillLevel(snare) : 0;
        var snareStats = HunterSkillRules.snare(Math.max(1, snareLvl));
        long snareCdRem = noCd ? 0L : Math.max(0L, data.cooldownEnd(snare) - now);
        int snareCdSec = snareCdRem > 0L ? Math.max(1, (int) Math.ceil(snareCdRem / 20.0D)) : 0;
        boolean snareAiming = ClientSnareTarget.active();
        list.add(new SkillWheelEntry(
                "silver_snare",
                Component.translatable(snare.translationKey()),
                snareAiming
                        ? Component.translatable("wheel.howlingwerewolf.sub.cancel_aim")
                        : (snareUnlocked
                                ? Component.translatable("wheel.howlingwerewolf.sub.hunter_lv", snareLvl, HunterSkillRules.MAX_LEVEL)
                                : Component.translatable("wheel.howlingwerewolf.sub.unlock_tier", snare.requiredTier())),
                statusForHunterSkill(snareUnlocked, snareCdSec, snareAiming, 0, 0),
                new ItemStack(com.howlingwerewolf.content.ModBlocks.WOLFSBANE.get().asItem()),
                0xFFC278FF,
                snareUnlocked, snareUnlocked, snareAiming,
                snareCdSec, Mth.clamp((float) snareCdRem / Math.max(1, snareStats.cooldownTicks()), 0.0F, 1.0F),
                0, 0.0F,
                snareLvl, HunterSkillRules.MAX_LEVEL,
                ClientSnareTarget::toggle
        ));

        // 2 — 8:00 (Bottom-Left): Hunter's Hawkeye (Tier 1, Silver-Cyan)
        HunterSkill hawk = HunterSkill.HAWKEYE;
        boolean hawkUnlocked = data.hasSkill(hawk);
        int hawkLvl = hawkUnlocked ? data.getSkillLevel(hawk) : 0;
        var hawkStats = HunterSkillRules.hawkeye(Math.max(1, hawkLvl));
        long hawkCdRem = noCd ? 0L : Math.max(0L, data.cooldownEnd(hawk) - now);
        int hawkCdSec = hawkCdRem > 0L ? Math.max(1, (int) Math.ceil(hawkCdRem / 20.0D)) : 0;
        boolean hawkActive = data.isHawkeyeActive(now);
        long hawkActRem = hawkActive ? Math.max(0L, data.getHawkeyeExpireTime() - now) : 0L;
        int hawkActSec = hawkActRem > 0L ? Math.max(1, (int) Math.ceil(hawkActRem / 20.0D)) : 0;
        list.add(new SkillWheelEntry(
                "hawkeye",
                Component.translatable(hawk.translationKey()),
                hawkUnlocked
                        ? Component.translatable("wheel.howlingwerewolf.sub.hunter_lv", hawkLvl, HunterSkillRules.MAX_LEVEL)
                        : Component.translatable("wheel.howlingwerewolf.sub.unlock_tier", hawk.requiredTier()),
                statusForHunterSkill(hawkUnlocked, hawkCdSec, hawkActive, hawkActSec, hawkActive ? data.getHawkeyeCharges() : 0),
                new ItemStack(Items.SPYGLASS),
                SilverUi.SILVER_BRIGHT,
                hawkUnlocked, hawkUnlocked, hawkActive,
                hawkCdSec, Mth.clamp((float) hawkCdRem / Math.max(1, hawkStats.cooldownTicks()), 0.0F, 1.0F),
                hawkActSec, Mth.clamp((float) hawkActRem / Math.max(1, hawkStats.durationTicks()), 0.0F, 1.0F),
                hawkLvl, HunterSkillRules.MAX_LEVEL,
                () -> ModNetwork.CHANNEL.sendToServer(new UseHunterSkillPacket(HunterSkill.HAWKEYE))
        ));

        return list;
    }

    private static Component statusForWolfAbility(boolean unlocked, boolean transformed, int cdSec, boolean active) {
        if (!unlocked) return Component.translatable("wheel.howlingwerewolf.status.locked");
        if (active) return Component.translatable("wheel.howlingwerewolf.status.active");
        if (!transformed) return Component.translatable("wheel.howlingwerewolf.status.need_transform");
        if (cdSec > 0) return Component.translatable("wheel.howlingwerewolf.status.cooldown", cdSec);
        return Component.translatable("wheel.howlingwerewolf.status.ready");
    }

    private static Component statusForHunterSkill(boolean unlocked, int cdSec, boolean active, int activeSec, int charges) {
        if (!unlocked) return Component.translatable("wheel.howlingwerewolf.status.locked");
        if (active) {
            if (charges > 0 && activeSec > 0) {
                return Component.translatable("wheel.howlingwerewolf.status.active_charges", charges, activeSec);
            }
            if (activeSec > 0) {
                return Component.translatable("wheel.howlingwerewolf.status.active_sec", activeSec);
            }
            return Component.translatable("wheel.howlingwerewolf.status.active");
        }
        if (cdSec > 0) return Component.translatable("wheel.howlingwerewolf.status.cooldown", cdSec);
        return Component.translatable("wheel.howlingwerewolf.status.ready");
    }

    private static void playSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        if (!HWClientConfig.skillWheelSound()) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    // --------------------------------------------------------- QA / test helpers

    /** Opens the Skill Wheel programmatically for isolated screenshot/live QA verification. */
    public static boolean openForQa() {
        Minecraft mc = Minecraft.getInstance();
        openForPlayer(mc);
        if (open) {
            openAnim = 1.0F;
        }
        return open;
    }

    /** Moves the virtual pointer to aim directly at {@code index} (or center when {@code index < 0}) for QA. */
    public static void aimSectorForQa(int index) {
        if (!open) return;
        int count = sectorCount(activeFaction);
        if (index < 0 || index >= count) {
            virtualX = 0.0F;
            virtualY = 0.0F;
            hoveredIndex = -1;
            nightVisionHovered = false;
            needleExtend = 0.0F;
            Arrays.fill(HOVER_SPRINGS, 0.0F);
            return;
        }
        float a = SkillWheelMath.sectorCenterAngle(index, count);
        float r = (SkillWheelRenderer.INNER_RADIUS + SkillWheelRenderer.OUTER_RADIUS) * 0.5F;
        virtualX = Mth.cos(a) * r;
        virtualY = Mth.sin(a) * r;
        hoveredIndex = index;
        nightVisionHovered = false;
        needleAngle = a;
        needleExtend = 1.0F;
        Arrays.fill(HOVER_SPRINGS, 0.0F);
        HOVER_SPRINGS[index] = 1.0F;
    }

    /** Triggers confirm/cast from the currently aimed QA sector. */
    public static void confirmForQa() {
        confirmOrCancel(Minecraft.getInstance());
    }

    private ClientSkillWheel() {}
}

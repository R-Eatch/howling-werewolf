/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.ability.MoonbloodSurgeAbility;
import com.howlingwerewolf.client.ClientSkillGeometry.Mesh;
import com.howlingwerewolf.client.vfx.MoonbloodScreenEffect;
import com.howlingwerewolf.client.vfx.VfxTuning;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

import java.util.List;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.*;

/** Local presentation in the outside edge of the viewport and the camera's render-only offsets. */
public final class ClientSkillScreenEffects {
    private static final RenderPipeline HUD_LAYER = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "pipeline/skill_hud"))
            // Curves and mirrored embers generate both windings in GUI coordinates.
            .withCull(false)
            .build();
    private static final int HEARTBEAT_INTERVAL = 36;
    private static double viewFov = 70.0;
    private static Flash transform;
    private static Flash spirit;
    private static Flash howlImpulse;
    private static Flash landing;
    private static Flash trial;

    private record Flash(long start, int color, double intensity, double tremor, int duration) {
        double age(double now) { return Math.max(0, now - start); }
        double fadeAt(double now) { return fade(age(now), duration); }
    }

    static void reset() { transform = spirit = howlImpulse = landing = trial = null; }

    static void accept(Effect effect, long now, boolean local, Player viewer) {
        if (local && effect instanceof Transform change) {
            boolean fullMoon = change.cause() == TransformCause.FULL_MOON;
            boolean heavy = fullMoon || change.to() == WerewolfForm.BEAST;
            transform = new Flash(now, fullMoon ? 0xC7CFFF : formLight(change.to()),
                    heavy ? 0.56 : 0.44, heavy ? 1.52 : 0.79, 17);
        } else if (local && effect instanceof WolfSpiritSummon) {
            spirit = new Flash(now, 0x9BD9FF, 0.34, 0.20, 10);
        } else if (local && effect instanceof SeismicHowl howl) {
            boolean beast = howl.form() == WerewolfForm.BEAST;
            howlImpulse = new Flash(now, formLight(howl.form()), 0, beast ? 0.34 : 0.19, 7);
        } else if (local && effect instanceof PounceImpact impact) {
            boolean beast = impact.form() == WerewolfForm.BEAST;
            landing = new Flash(now, formLight(impact.form()), beast ? 0.45 : 0.27, beast ? 1.65 : 0.67, 10);
        } else if (effect instanceof TrialCue cue) {
            Vec3 delta = viewer.position().subtract(cue.center());
            if (Math.hypot(delta.x, delta.z) > AlphaTrialManager.BARRIER_RADIUS + 0.6 || Math.abs(delta.y) > 12) return;
            trial = switch (cue.moment()) {
                case HUNTERS_ARRIVE -> new Flash(now, 0xE8F8FF, 0.38, 0.66, 13);
                case ALPHA_ARRIVES -> new Flash(now, 0xDC8DFF, 0.54, 2.00, 16);
                case ALPHA_REVIVES -> new Flash(now, 0xF2F7FF, 0.52, 1.83, 15);
                case VICTORY -> new Flash(now, 0xFFE9BD, 0.32, 0.29, 17);
                case BROTHER_COMPLETE -> new Flash(now, 0xC3FFE7, 0.27, 0.22, 12);
                default -> trial;
            };
        }
    }

    static void tick(Minecraft mc) {
        if (!active(mc) || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        long end = ClientSkillVisuals.moonbloodEnd(mc.player);
        long age = now - end + MoonbloodSurgeAbility.MOONBLOOD_SURGE_TICKS;
        if (now >= end || age < HEARTBEAT_INTERVAL || age % HEARTBEAT_INTERVAL != 0) return;
        float volume = age < MoonbloodSurgeAbility.MOONBLOOD_RESISTANCE_III_TICKS ? 0.20F : 0.10F;
        mc.level.playLocalSound(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, volume, 0.72F, false);
    }

    static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        Minecraft mc = Minecraft.getInstance();
        if (active(mc) && event.getCamera().entity() == mc.player && !mc.player.isScoping()) {
            double now = mc.level.getGameTime() + event.getPartialTick();
            var shot = ClientFormPresentation.cameraShot(mc.player, (float) event.getPartialTick());
            double scale = shot == null ? 0 : shot.lens();
            if (mc.options.getCameraType().isFirstPerson()) {
                double burst = ClientSkillVisuals.burstAge(now);
                double bite = ClientSkillVisuals.biteAge(now);
                double crash = ClientSkillVisuals.crashAge(now);
                if (burst < 18) scale += 0.089 * fade(burst, 18) * Math.cos(burst * 0.28);
                double burstClimax = burst - com.howlingwerewolf.client.vfx.VfxTuning.MOONBLOOD_SHATTER_TICK;
                if (burstClimax >= 0 && burstClimax < 14) scale += 0.062 * fade(burstClimax, 14) * Math.cos(burstClimax * 0.34);
                if (bite < 6) scale -= 0.095 * fade(bite, 6) * Math.cos(bite * 0.81);
                if (crash < 13) scale -= 0.043 * fade(crash, 13);
                if (ClientPouncePose.inFlight(mc.player)) scale += 0.040 * fadeAtLanding(now);
                if (spirit != null) scale += 0.039 * spirit.fadeAt(now);
                if (howlImpulse != null) scale -= 0.012 * howlImpulse.fadeAt(now);
                if (landing != null) scale -= 0.038 * landing.fadeAt(now);
            }
            if (transform != null) {
                double age = transform.age(now);
                if (age < 3) scale -= 0.051 * Math.sin(age / 3 * Math.PI / 2);
                else if (age < 15) {
                    double release = age - 3;
                    scale += transform.intensity * 0.18 * fade(release, 12) * Math.cos(release * 0.39);
                }
            }
            if (trial != null) scale += trial.intensity * 0.065 * trial.fadeAt(now);
            event.setFOV((float) (event.getFOV() * (1.0 + Mth.clamp(scale, -0.14, 0.16))));
        }
        viewFov = event.getFOV();
    }

    private static double fadeAtLanding(double now) {
        return landing == null ? 1 : 1 - landing.fadeAt(now);
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || event.getCamera().entity() != mc.player) return;
        double now = mc.level.getGameTime() + event.getPartialTick();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        double shake = response(transform, now) + response(landing, now) + response(howlImpulse, now)
                + response(trial, now);
        double lift = transform == null ? 0 : -0.72 * transform.fadeAt(now);
        if (firstPerson) {
            double bite = ClientSkillVisuals.biteAge(now), burst = ClientSkillVisuals.burstAge(now);
            if (bite < 5) shake += 1.57 * fade(bite, 5) * Math.cos(bite * 2.25);
            if (burst < 10) shake += 1.26 * fade(burst, 10) * Math.sin((burst + 0.30) * 1.65);
            double burstClimax = burst - com.howlingwerewolf.client.vfx.VfxTuning.MOONBLOOD_SHATTER_TICK;
            if (burstClimax >= 0 && burstClimax < 8) shake += 0.75 * fade(burstClimax, 8) * Math.sin((burstClimax + 0.20) * 1.75);
        }
        event.setPitch(event.getPitch() + (float) (lift + Mth.clamp(shake, -2.5, 2.5)));
        event.setRoll(event.getRoll() + (float) (Mth.clamp(shake, -2.5, 2.5) * 0.31));
    }

    private static double response(Flash flash, double now) {
        if (flash == null) return 0;
        double decay = flash.fadeAt(now);
        return flash.tremor * decay * decay * Math.sin((flash.age(now) + 0.28) * 1.83);
    }

    public static @Nullable MoonbloodScreenEffect.Frame moonbloodFrame(Minecraft mc, float partialTick) {
        if (!active(mc) || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return null;
        double now = mc.level.getGameTime() + partialTick;
        long surgeEnd = ClientSkillVisuals.moonbloodEnd(mc.player);
        long crashEnd = WerewolfApi.get(mc.player).map(data -> data.getMoonbloodCrashVisualEnd()).orElse(0L);
        double burst = ClientSkillVisuals.burstAge(now);
        double shatter = burst - VfxTuning.MOONBLOOD_SHATTER_TICK;
        double crash = ClientSkillVisuals.crashAge(now);
        double surgeAge = now - surgeEnd + MoonbloodSurgeAbility.MOONBLOOD_SURGE_TICKS;
        float surge = now < surgeEnd ? (surgeAge < MoonbloodSurgeAbility.MOONBLOOD_RESISTANCE_III_TICKS ? 0.96F : 0.64F) : 0;
        float frost = now < crashEnd || crash < 16 ? (float) (0.45 + 0.55 * fade(crash, 16)) : 0;
        double flash = Math.max(0.85 * fade(burst, 18), shatter >= 0 ? 0.58 * fade(shatter, 14) : 0);
        if (surge == 0 && frost == 0 && flash == 0) return null;
        return new MoonbloodScreenEffect.Frame((float) (now / 20), surge, (float) heartbeat(surgeAge), frost, (float) flash);
    }

    private static double heartbeat(double surgeAge) {
        double phase = Math.max(0.0, surgeAge) % HEARTBEAT_INTERVAL;
        double wrap = Math.min(Math.abs(phase - 2), HEARTBEAT_INTERVAL - Math.abs(phase - 2));
        return Math.exp(-Math.pow(wrap / 2.8, 2)) + 0.67 * Math.exp(-Math.pow((phase - 8) / 3.05, 2));
    }

    static void draw(GuiGraphicsExtractor gui, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || mc.options.hideGui) return;
        double now = mc.level.getGameTime() + partialTick;
        long surgeEnd = ClientSkillVisuals.moonbloodEnd(mc.player);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        boolean moonbloodFallback = firstPerson && MoonbloodScreenEffect.usesHudFallback();
        boolean surge = moonbloodFallback && now < surgeEnd;
        long crashEnd = WerewolfApi.get(mc.player)
                .map(data -> data.getMoonbloodCrashVisualEnd()).orElse(0L);
        double crash = ClientSkillVisuals.crashAge(now);
        double burst = ClientSkillVisuals.burstAge(now);
        double burstClimax = burst - VfxTuning.MOONBLOOD_SHATTER_TICK;
        boolean frost = moonbloodFallback && (now < crashEnd || crash < 16);
        boolean burstFlash = moonbloodFallback && burst < 18;
        boolean shatterFlash = moonbloodFallback && burstClimax >= 0 && burstClimax < 14;
        double bite = ClientSkillVisuals.biteAge(now);
        boolean biteFlash = firstPerson && bite < 6;
        boolean wind = firstPerson && ClientPouncePose.inFlight(mc.player);
        ScentTracking.Mode scent = ClientScentTracking.activeMode();
        if (!surge && !frost && !burstFlash && !shatterFlash && !biteFlash && !wind
                && scent == null && !visible(transform, now) && !visible(spirit, now)
                && !visible(landing, now) && !visible(trial, now)) return;

        Mesh mesh = new Mesh(Vec3.ZERO, false);
        double width = gui.guiWidth(), height = gui.guiHeight();
        if (scent != null) {
            boolean marked = scent == ScentTracking.Mode.TARGET;
            double breath = 0.5 + 0.5 * Math.sin(now * 0.13);
            edge(mesh, width, height, 0.085, marked ? CYAN : SILVER, 0.08 + 0.06 * breath);
            LivingEntity quarry = ClientScentTracking.nearestQuarry();
            if (marked && quarry != null) drawDirection(mesh, mc, quarry, width, height, partialTick, breath);
        }
        if (surge) {
            double age = now - surgeEnd + MoonbloodSurgeAbility.MOONBLOOD_SURGE_TICKS;
            double beat = heartbeat(age);
            boolean peak = age < MoonbloodSurgeAbility.MOONBLOOD_RESISTANCE_III_TICKS;
            double opacity = peak ? 0.36 + 0.22 * beat : 0.22 + 0.16 * beat;
            edge(mesh, width, height, 0.21 + 0.032 * beat, CRIMSON, opacity);
            edge(mesh, width, height, 0.095 + 0.018 * beat, SCARLET, opacity * 0.62);
            veins(mesh, width, height, age, beat, Math.min(0.85, opacity + 0.14));
            embers(mesh, width, height, now, Math.min(0.95, opacity + 0.22));
        }
        if (frost) {
            edge(mesh, width, height, 0.23, FROST, 0.18 + 0.28 * fade(crash, 16));
        }
        if (shatterFlash) {
            edge(mesh, width, height, 0.22, SCARLET, 0.30 * fade(burstClimax, 14));
        }
        if (burstFlash) {
            edge(mesh, width, height, 0.26, SCARLET, 0.42 * fade(burst, 18));
        }
        if (biteFlash) {
            edge(mesh, width, height, 0.22, SCARLET, 0.48 * fade(bite, 6));
        }
        if (wind) windLines(mesh, width, height, now, formLight(ClientFormPresentation.form(mc.player)));
        drawFlash(mesh, width, height, transform, now);
        drawFlash(mesh, width, height, spirit, now);
        drawFlash(mesh, width, height, landing, now);
        drawFlash(mesh, width, height, trial, now);
        var bounds = new ScreenRectangle(0, 0, gui.guiWidth(), gui.guiHeight());
        gui.submitGuiElementRenderState(new Overlay(mesh.snapshot(), new Matrix3x2f(gui.pose()), bounds));
    }

    private record Overlay(List<Vertex> vertices, Matrix3x2fc pose, ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override public RenderPipeline pipeline() { return HUD_LAYER; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
        @Override public ScreenRectangle scissorArea() { return null; }

        @Override
        public void buildVertices(VertexConsumer out) {
            for (Vertex vertex : vertices) {
                out.addVertexWith2DPose(pose, vertex.x(), vertex.y()).setColor(vertex.color());
            }
        }
    }

    private static boolean visible(Flash flash, double time) {
        return flash != null && flash.fadeAt(time) > 0;
    }

    private static void drawFlash(Mesh mesh, double width, double height, Flash flash, double time) {
        if (!visible(flash, time)) return;
        double fade = flash.fadeAt(time);
        edge(mesh, width, height, 0.225 + 0.048 * fade, flash.color, flash.intensity * fade * fade);
    }

    private static void veins(Mesh mesh, double width, double height, double age, double beat, double opacity) {
        for (int corner = 0; corner < 4; corner++) {
            double signX = corner % 2 == 0 ? 1 : -1, signY = corner < 2 ? 1 : -1;
            Vec3 start = new Vec3(signX > 0 ? 0 : width, signY > 0 ? 0 : height, 0);
            for (int ray = 0; ray < 6; ray++) {
                double angle = 0.10 + 1.37 * ray / 5.0;
                double length = (0.14 + 0.045 * beat) * (0.87 + 0.13 * Math.sin(age * 0.10 + ray * 4.12));
                Vec3 reach = new Vec3(signX * width * Math.cos(angle) * length,
                        signY * height * Math.sin(angle) * length, 0);
                Vec3 a = start;
                for (int i = 1; i <= 5; i++) {
                    double fraction = i / 5.0;
                    Vec3 b = start.add(reach.scale(fraction)).add(signX * Math.sin(i * 3.78 + ray) * width * 0.006,
                            signY * Math.cos(i * 2.43 + ray) * height * 0.012, 0);
                    double out = opacity * (1 - fraction) * (0.62 + 0.31 * beat);
                    lineOnScreen(mesh, a, b, 1.9 - fraction, SCARLET, out + 0.045, out);
                    if ((i == 2 || i == 3) && ray % 2 == 0) {
                        lineOnScreen(mesh, b, b.add(reach.scale(0.22)).add(signX * 3, signY * -5, 0),
                                0.84, SCARLET, out * 0.75, 0);
                    }
                    a = b;
                }
            }
        }
    }

    private static void embers(Mesh mesh, double width, double height, double time, double opacity) {
        for (int i = 0; i < 12; i++) {
            double travel = (time * (0.014 + (i % 3) * 0.004) + i * 0.618) % 1.0;
            boolean side = i % 3 != 0;
            double x = side ? width * (0.021 + (i % 5) * 0.015) : width * (0.18 + i * 0.057);
            if ((i & 1) != 0 && side) x = width - x;
            x += Math.sin(travel * 6 + i) * width * 0.009;
            double y = height * (0.995 - travel * (side ? 0.39 : 0.103));
            double size = 1.6 + (i % 4) * 0.75;
            Vec3 center = new Vec3(x, y, 0);
            int color = tint(i % 4 == 0 ? BLOOD_WHITE : SCARLET, Math.sin(Math.PI * travel) * opacity);
            int clear = tint(SCARLET, 0);
            mesh.triangle(center, center.add(0, -size * 2.2, 0), center.add(-size, 0, 0), color, clear, clear);
            mesh.triangle(center, center.add(size, 0, 0), center.add(0, -size * 2.2, 0), color, clear, clear);
            mesh.triangle(center, center.add(0, size, 0), center.add(size, 0, 0), color, clear, clear);
            mesh.triangle(center, center.add(-size, 0, 0), center.add(0, size, 0), color, clear, clear);
        }
    }

    private static void windLines(Mesh mesh, double width, double height, double time, int color) {
        Vec3 center = new Vec3(width * 0.5, height * 0.5, 0);
        for (int i = 0; i < 16; i++) {
            double travel = (time * 0.071 + i * 0.38197) % 1;
            Vec3 edge = edgeAt(center, i * 2.39996);
            double start = 0.79 + 0.13 * travel;
            lineOnScreen(mesh, center.lerp(edge, start), center.lerp(edge, Math.min(1, start + 0.10)),
                    0.70 + i % 3 * 0.29, color, 0, 0.22 * Math.sin(travel * Math.PI));
        }
    }

    private static void lineOnScreen(Mesh mesh, Vec3 a, Vec3 b, double width, int color, double start, double end) {
        Vec3 side = new Vec3(a.y - b.y, b.x - a.x, 0).normalize().scale(width * 0.5);
        mesh.quad(a.subtract(side), a.add(side), b.add(side), b.subtract(side),
                tint(color, start), tint(color, start), tint(color, end), tint(color, end));
    }

    private static boolean active(Minecraft mc) {
        return ClientEffectStyle.current().usesScreenEffects() && mc.screen == null && mc.level != null && mc.player != null
                && mc.player.isAlive() && mc.getCameraEntity() == mc.player;
    }

    static void instinct(GuiGraphicsExtractor gui, double pulse, boolean feral) {
        if (feral) gui.fill(0, 0, gui.guiWidth(), gui.guiHeight(), 0x24C00000);
        Mesh mesh = new Mesh(Vec3.ZERO, false);
        if (feral) {
            edge(mesh, gui.guiWidth(), gui.guiHeight(), 0.68 + 0.05 * pulse, 0xE20C14, 0.82 + 0.12 * pulse);
            edge(mesh, gui.guiWidth(), gui.guiHeight(), 0.20, 0x95000B, 0.48 + 0.12 * pulse);
        } else {
            edge(mesh, gui.guiWidth(), gui.guiHeight(), 0.19 + 0.025 * pulse, CRIMSON, 0.32 + 0.16 * pulse);
        }
        var bounds = new ScreenRectangle(0, 0, gui.guiWidth(), gui.guiHeight());
        gui.submitGuiElementRenderState(new Overlay(mesh.snapshot(), new Matrix3x2f(gui.pose()), bounds));
    }

    private static void edge(Mesh mesh, double width, double height, double inset, int color, double opacity) {
        Vec3[] corners = { new Vec3(0, 0, 0), new Vec3(width, 0, 0), new Vec3(width, height, 0), new Vec3(0, height, 0) };
        Vec3 center = new Vec3(width / 2, height / 2, 0);
        int rim = tint(color, opacity), mid = tint(color, opacity * 0.34), clear = tint(color, 0.0);
        for (int i = 0; i < 4; i++) {
            Vec3 a = corners[i], b = corners[(i + 1) % 4];
            Vec3 innerA = a.lerp(center, inset * 0.45), innerB = b.lerp(center, inset * 0.45);
            mesh.quad(a, innerA, innerB, b, rim, mid, mid, rim);
            mesh.quad(innerA, a.lerp(center, inset), b.lerp(center, inset), innerB, mid, clear, clear, mid);
        }
    }

    private static void drawDirection(Mesh mesh, Minecraft mc, LivingEntity quarry, double width, double height,
                                      float partialTick, double breath) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 relative = quarry.getPosition(partialTick).add(0, quarry.getBbHeight() * 0.55, 0)
                .subtract(camera.position());
        var forward = camera.forwardVector();
        var left = camera.leftVector();
        var up = camera.upVector();
        double depth = relative.x * forward.x() + relative.y * forward.y() + relative.z * forward.z();
        double x = -(relative.x * left.x() + relative.y * left.y() + relative.z * left.z());
        double y = -(relative.x * up.x() + relative.y * up.y() + relative.z * up.z());
        double vertical = Math.tan(Math.toRadians(viewFov) * 0.5);
        double aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        if (depth > 0.0 && Math.abs(x) < depth * vertical * aspect && Math.abs(y) < depth * vertical) return;
        if (depth <= 0.0 && Math.abs(x) + Math.abs(y) < relative.length() * 0.06) y = 1.0;
        double direction = Math.atan2(y, x);
        Vec3 center = new Vec3(width / 2, height / 2, 0);
        double opacity = 0.22 + 0.20 * breath;
        double span = 0.31;
        Vec3 last = edgeAt(center, direction - span);
        int lastColor = tint(CYAN, 0.0), clear = lastColor;
        for (int i = 1; i <= 20; i++) {
            double t = i / 20.0;
            Vec3 point = edgeAt(center, direction + (t * 2.0 - 1.0) * span);
            int color = tint(CYAN, opacity * Mth.sin((float) (Math.PI * t)));
            mesh.quad(last, last.lerp(center, 0.094), point.lerp(center, 0.094), point,
                    lastColor, clear, clear, color);
            last = point;
            lastColor = color;
        }
    }

    private static Vec3 edgeAt(Vec3 center, double angle) {
        double x = Math.cos(angle), y = Math.sin(angle);
        double scale = Math.min(center.x / Math.abs(x), center.y / Math.abs(y));
        return center.add(x * scale, y * scale, 0);
    }

    private ClientSkillScreenEffects() {}
}

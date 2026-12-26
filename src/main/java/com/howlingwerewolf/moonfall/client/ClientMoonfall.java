/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.moonfall.MoonfallClock;
import com.howlingwerewolf.moonfall.MoonfallPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import static com.howlingwerewolf.moonfall.client.MoonfallScene.smooth;

/** The subscription lives here, not in the shared trial, skill, or player tick loops. */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class ClientMoonfall {
    private static ClientMoonfall active;

    private final ClientLevel world;
    private final MoonfallClock clock;
    private final UUID caster;
    private final Vec3 origin;
    private final MoonfallAudio audio = new MoonfallAudio();
    private long lastSync;
    private long beforeFrame;
    private boolean interpolating;
    private MoonfallScene frame;

    private ClientMoonfall(ClientLevel level, MoonfallPacket packet) {
        world = level;
        clock = packet.clock();
        caster = packet.caster();
        origin = Vec3.atBottomCenterOf(packet.center());
    }

    public static void accept(MoonfallPacket packet) {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Level.OVERWORLD) return;
        if (packet.ended()) {
            if (active != null && packet.clock().equals(active.clock)) clear();
            return;
        }
        if (active == null || active.world != level || !packet.clock().equals(active.clock)) {
            clear();
            active = new ClientMoonfall(level, packet);
        }
        active.lastSync = level.getGameTime();
    }

    private static void clear() {
        if (active == null) return;
        active.restoreFrame();
        active.audio.silence();
        MoonfallRenderer.release();
        active = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (active != null) active.advance(Minecraft.getInstance());
    }

    private void advance(Minecraft mc) {
        long age = world.getGameTime() - clock.startedAt();
        if (mc.level != world || mc.player == null || world.getGameTime() - lastSync > 40
                || age >= clock.duration() + MoonfallClock.ECHO) {
            clear();
            return;
        }
        if (mc.isPaused() || age < 0) return;
        if (age <= clock.duration()) {
            // ClientLevel.setDayTime would also overwrite the synchronized daylight gamerule.
            world.getLevelData().setDayTime(clock.dayAt(age));
        }
        double distance = mc.player.position().distanceTo(origin);
        audio.update(clock, age, distance, origin);
        if (distance < 64 && (!ClientEffectStyle.current().usesWorldGeometry() || !MoonfallRenderer.ready())) {
            double seconds = clock.seconds(age);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + seconds * (.15 + seconds * .033);
                double radius = 3 * (1 - smooth(23, 30, seconds)) + 7 * smooth(30, 33, seconds);
                world.addParticle(seconds < 30 ? ParticleTypes.ENCHANT : ParticleTypes.END_ROD,
                        origin.x + radius * Math.cos(a), origin.y + 1.1 + age % 40 * .06,
                        origin.z + radius * Math.sin(a), -.16 * Math.cos(a), .15, -.16 * Math.sin(a));
            }
        }
    }

    @SubscribeEvent
    public static void beginFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (active != null && active.world == Minecraft.getInstance().level) {
            active.sample(event.renderTickTime);
        }
    }

    private void sample(float partial) {
        long age = world.getGameTime() - clock.startedAt();
        if (age < 0) return;
        // Vanilla ignores partialTick in getTimeOfDay. Interpolate only while drawing.
        if (age < clock.duration()) {
            beforeFrame = world.getDayTime();
            long day = clock.dayAt(age);
            world.getLevelData().setDayTime(day + (long) ((clock.dayAt(age + 1) - day) * partial));
            interpolating = true;
        }
        frame = MoonfallScene.sample(clock, age + (double) partial, world.getTimeOfDay(partial));
    }

    @SubscribeEvent
    public static void endFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (active != null) active.restoreFrame();
    }

    private void restoreFrame() {
        frame = null;
        MoonfallRenderer.endFrame();
        if (!interpolating) return;
        world.getLevelData().setDayTime(beforeFrame);
        interpolating = false;
    }

    @Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void shaders(RegisterShadersEvent event) {
            MoonfallRenderer.register(event);
        }
    }

    // Forge folds the event pose into RenderSystem's model-view stack after AFTER_PARTICLES.
    static boolean rendersStage(RenderLevelStageEvent.Stage stage) {
        return stage == RenderLevelStageEvent.Stage.AFTER_SKY
                || stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || stage == RenderLevelStageEvent.Stage.AFTER_LEVEL;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (active == null || active.frame == null) return;
        var stage = event.getStage();
        if (!rendersStage(stage)) return;
        if (active.world != Minecraft.getInstance().level || !ClientEffectStyle.current().usesWorldGeometry()) return;
        double distance = event.getCamera().getPosition().distanceTo(active.origin);
        boolean sky = stage == RenderLevelStageEvent.Stage.AFTER_SKY;
        double fade = active.frame.brightness() * (1 - (sky ? smooth(96, 224, distance) : smooth(64, 112, distance)));
        if (fade > 0) MoonfallRenderer.draw(event, active.origin, active.frame, fade);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event) {
        if (active == null || active.frame == null || !event.usedConfiguredFov()
                || !ClientEffectStyle.current().usesScreenEffects()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != active.world || mc.player == null || mc.player.isScoping() || event.getCamera().getEntity() != mc.player) return;
        event.setFOV(event.getFOV() * active.frame.focalLength(mc.player.position().distanceTo(active.origin)));
    }

    /** Altar ticks occur outside the render frame. Scope the ritual to its client world. */
    static boolean isRunning(ClientLevel level) {
        return active != null && active.world == level;
    }

    /** Post-processing only blends with Moonfall while the current frame is sampled. */
    public static boolean isActive() {
        return active != null && active.frame != null;
    }

    public static @Nullable MoonfallPose pose(Entity actor) {
        if (active == null || active.frame == null || actor.level() != active.world
                || !active.caster.equals(actor.getUUID()) || !ClientEffectStyle.current().usesWorldGeometry()) return null;
        return MoonfallPose.at(active.frame.time(), actor.position().distanceTo(active.origin));
    }
}

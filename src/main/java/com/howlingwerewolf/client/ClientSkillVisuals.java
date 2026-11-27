/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.event.WerewolfGameplayEvents;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.network.SkillVisualPacket.BloodyBite;
import com.howlingwerewolf.network.SkillVisualPacket.MoonbloodBurst;
import com.howlingwerewolf.network.SkillVisualPacket.MoonbloodCrash;
import com.howlingwerewolf.network.SkillVisualPacket.MoonbloodResonance;
import com.howlingwerewolf.network.SkillVisualPacket.ScentWave;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;

/** Receives public cues and owns the transient client scene. */
public final class ClientSkillVisuals {
    private static final int MAX_CUES = 160;
    private static final int MAX_WAVES = 24;
    private static final int MAX_SONAR = 48;
    private static final double TAU = Math.PI * 2.0;
    private static final ArrayDeque<Cue> CUES = new ArrayDeque<>();
    private static final LinkedHashMap<Integer, Wavefront> WAVES = new LinkedHashMap<>();
    private static final ArrayDeque<Sonar> SONAR = new ArrayDeque<>();
    private static final DustColorTransitionOptions VAPOR = dust(BLOOD, 0x3C343B, 0.62F);
    private static final DustColorTransitionOptions BITE_MIST = dust(0xD91E2A, DARK_BLOOD, 0.79F);
    private static final DustColorTransitionOptions COLD_MIST = dust(CRASH_GRAY, 0x424852, 0.76F);
    private static final DustColorTransitionOptions WILD_WIND = dust(SILVER, AMBER, 0.91F);
    private static final DustColorTransitionOptions MARKED_WIND = dust(CYAN, ICE, 0.93F);

    private static ClientLevel scene;
    private static Player localPlayer;
    private static long burstTick = Long.MIN_VALUE;
    private static long biteTick = Long.MIN_VALUE;
    private static long crashTick = Long.MIN_VALUE;

    private record Cue(SkillVisualPacket packet, long start, int duration) {}
    private record Sonar(LivingEntity target, int rgb, long start) {}

    public static void receive(SkillVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (updateScene(mc) == null) return;
        long now = scene.getGameTime();
        boolean local = packet.casterId() == localPlayer.getId();
        boolean enhanced = HWClientConfig.skillVisualEffects();
        switch (packet.effect()) {
            case MoonbloodBurst burst -> {
                if (local) burstTick = now;
                moonbloodParticles(burst.feet(), enhanced ? 16 : 8);
                addCue(packet, now, 16);
            }
            case MoonbloodResonance link -> {
                moonbloodParticles(link.feet(), enhanced ? 9 : 4);
                addCue(packet, now, 10);
            }
            case MoonbloodCrash crash -> {
                if (local) crashTick = now;
                crashParticles(crash, enhanced);
            }
            case BloodyBite bite -> {
                if (local) biteTick = now;
                biteParticles(bite, enhanced);
                addCue(packet, now, 8);
            }
            case ScentWave wave -> {
                if (local) ClientScentTracking.acceptWave(scene, packet.gameTick(), wave);
                WAVES.remove(packet.casterId());
                if (WAVES.size() >= MAX_WAVES) WAVES.pollFirstEntry();
                WAVES.put(packet.casterId(), new Wavefront(wave, Math.min(now, packet.gameTick())));
            }
        }
    }

    private static void addCue(SkillVisualPacket packet, long now, int duration) {
        if (CUES.size() >= MAX_CUES) CUES.removeFirst();
        CUES.addLast(new Cue(packet, now, duration));
    }

    static void sonar(LivingEntity target, int rgb) {
        if (scene != target.level() || !HWClientConfig.skillVisualEffects()) return;
        if (SONAR.size() >= MAX_SONAR) SONAR.removeFirst();
        SONAR.addLast(new Sonar(target, rgb, scene.getGameTime()));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (updateScene(mc) == null || mc.isPaused()) return;
        long now = scene.getGameTime();
        boolean enhanced = HWClientConfig.skillVisualEffects();
        CUES.removeIf(cue -> now - cue.start >= cue.duration);
        SONAR.removeIf(sonar -> now - sonar.start >= 10 || !sonar.target.isAlive());

        Iterator<Map.Entry<Integer, Wavefront>> waves = WAVES.entrySet().iterator();
        while (waves.hasNext()) {
            var entry = waves.next();
            int casterId = entry.getKey();
            Wavefront wave = entry.getValue();
            boolean local = casterId == localPlayer.getId();
            if (!wave.tick(scene, casterId, now, enhanced, !local)) waves.remove();
        }

        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        for (Entity observerTarget : scene.entitiesForRendering()) {
            if (!(observerTarget instanceof Player || observerTarget instanceof WerewolfCompanionEntity)
                    || observerTarget.isInvisible() || observerTarget.distanceToSqr(localPlayer) > 48.0 * 48.0
                    || (observerTarget == mc.getCameraEntity() && firstPerson)) continue;
            LivingEntity entity = (LivingEntity) observerTarget;
            long end = moonbloodEnd(entity);
            if (!entity.isAlive()) continue;
            if (now < end && Math.floorMod(now + entity.getId(), enhanced ? 4 : 12) == 0) {
                vapor(entity, enhanced);
            }
            if (now < moonbloodCrashEnd(entity) && Math.floorMod(now + entity.getId(), 17) == 0) {
                scene.addParticle(ParticleTypes.ASH, entity.getX(), entity.getY() + 0.13, entity.getZ(), 0, -0.02, 0);
            }
        }
    }

    static void draw(PoseStack pose, Camera camera, float partialTick) {
        if (scene == null || scene != Minecraft.getInstance().level || !HWClientConfig.skillVisualEffects()) return;
        LivingEntity quarry = ClientScentTracking.nearestQuarry();
        if (CUES.isEmpty() && SONAR.isEmpty() && WAVES.isEmpty() && quarry == null) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Mesh mesh = new Mesh(buffers.getBuffer(LAYER), pose.last().pose(), camera.getPosition());
        double now = scene.getGameTime() + partialTick;
        for (Cue cue : CUES) {
            double age = Math.max(0, now - cue.start);
            boolean firstPersonCaster = !camera.isDetached() && camera.getEntity() != null
                    && camera.getEntity().getId() == cue.packet.casterId();
            switch (cue.packet.effect()) {
                case MoonbloodBurst burst -> moonblood(mesh, scene, burst.feet(), age, false, firstPersonCaster);
                case MoonbloodResonance link -> {
                    moonblood(mesh, scene, link.feet(), age, true, false);
                    resonance(mesh, link.from(), link.to(), age, firstPersonCaster);
                }
                case BloodyBite bite -> {
                    Vec3 feet = bite.feet();
                    if (scene.getEntity(bite.targetId()) instanceof LivingEntity target) {
                        feet = target.getPosition(partialTick);
                    }
                    Vec3 center = feet.add(0, bite.height() * 0.53, 0);
                    jaw(mesh, center, bite.strike(), Mth.clamp(bite.width(), 0.72, 2.25),
                            Mth.clamp(bite.height(), 0.69, 2.15), age);
                }
                case MoonbloodCrash ignored -> {}
                case ScentWave ignored -> {}
            }
        }
        for (Wavefront wave : WAVES.values()) wave.draw(mesh, now, partialTick);
        for (Sonar sonar : SONAR) {
            double progress = Mth.clamp((now - sonar.start) / 10.0, 0.0, 1.0);
            double radius = Math.max(0.30, sonar.target.getBbWidth() * 0.48) + 1.28 * progress;
            terrainRing(mesh, scene, sonar.target.getPosition(partialTick), radius, 0.24, sonar.rgb,
                    0.48 * (1.0 - progress), 28);
        }
        if (quarry != null) {
            quarryThread(mesh, scene, localPlayer.getPosition(partialTick), quarry.getPosition(partialTick), now);
        }
        buffers.endBatch(LAYER);
    }

    static boolean hasMoonbloodEyes(LivingEntity entity) {
        return HWClientConfig.skillVisualEffects() && entity.isAlive() && entity.level() == scene
                && moonbloodEnd(entity) > entity.level().getGameTime();
    }

    static long moonbloodEnd(LivingEntity entity) {
        if (entity instanceof WerewolfCompanionEntity companion) return companion.moonbloodEnd();
        if (!(entity instanceof Player player)) return 0L;
        return WerewolfApi.get(player).map(WerewolfData::getMoonbloodCrashTime).orElse(0L);
    }

    private static long moonbloodCrashEnd(LivingEntity entity) {
        if (entity instanceof WerewolfCompanionEntity companion) {
            long end = companion.moonbloodEnd();
            return end > 0L && entity.level().getGameTime() >= end
                    ? end + WerewolfGameplayEvents.MOONBLOOD_CRASH_TICKS : 0L;
        }
        return entity instanceof Player player
                ? WerewolfApi.get(player).map(WerewolfData::getMoonbloodCrashVisualEnd).orElse(0L) : 0L;
    }

    static double burstAge(double now) { return ageSince(now, burstTick); }
    static double biteAge(double now) { return ageSince(now, biteTick); }
    static double crashAge(double now) { return ageSince(now, crashTick); }

    private static double ageSince(double now, long tick) {
        return tick == Long.MIN_VALUE ? Double.POSITIVE_INFINITY : Math.max(0.0, now - tick);
    }

    private static ClientLevel updateScene(Minecraft mc) {
        if (scene != mc.level || localPlayer != mc.player) {
            CUES.clear();
            SONAR.clear();
            WAVES.clear();
            burstTick = biteTick = crashTick = Long.MIN_VALUE;
            scene = mc.level;
            localPlayer = mc.player;
        }
        return localPlayer == null ? null : scene;
    }

    private static void moonbloodParticles(Vec3 feet, int count) {
        for (int i = 0; i < count; i++) {
            double a = i * TAU / count;
            double vx = Math.cos(a), vz = Math.sin(a);
            scene.addParticle(ParticleTypes.CRIMSON_SPORE, feet.x + vx * 0.55, feet.y + 0.28, feet.z + vz * 0.55,
                    vx * 0.08, 0.04, vz * 0.08);
        }
    }

    private static void vapor(LivingEntity entity, boolean enhanced) {
        RandomSource random = scene.random;
        int count = enhanced && random.nextInt(3) == 0 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            double theta = random.nextDouble() * TAU;
            double x = Math.cos(theta), z = Math.sin(theta);
            double width = entity.getBbWidth() * 0.54;
            scene.addParticle(enhanced ? VAPOR : ParticleTypes.CRIMSON_SPORE,
                    entity.getX() + x * width, entity.getY() + entity.getBbHeight() * (0.34 + random.nextDouble() * 0.42),
                    entity.getZ() + z * width, x * 0.027, 0.058, z * 0.027);
        }
    }

    private static void crashParticles(MoonbloodCrash crash, boolean enhanced) {
        Vec3 feet = crash.feet();
        int count = enhanced ? 24 : 9;
        for (int i = 0; i < count; i++) {
            double angle = TAU * i / count;
            double x = Math.cos(angle), z = Math.sin(angle);
            double radius = 0.44 + scene.random.nextDouble() * 0.56;
            double y = feet.y + crash.height() * (0.14 + scene.random.nextDouble() * 0.13);
            scene.addParticle(enhanced && (i & 1) == 0 ? COLD_MIST : ParticleTypes.ASH,
                    feet.x + x * radius, y, feet.z + z * radius, x * 0.06, -0.047, z * 0.06);
        }
    }

    private static void biteParticles(BloodyBite bite, boolean enhanced) {
        Vec3 strike = bite.strike();
        Vec3 side = new Vec3(-strike.z, 0, strike.x);
        double width = Mth.clamp(bite.width(), 0.5, 2.4);
        Vec3 center = bite.feet().add(0, bite.height() * 0.57, 0).subtract(strike.scale(width * 0.30));
        int count = enhanced ? 16 : 5;
        RandomSource random = scene.random;
        for (int i = 0; i < count; i++) {
            double bend = (random.nextDouble() - 0.5) * 1.8;
            Vec3 direction = strike.add(side.scale(bend)).normalize();
            Vec3 point = center.add(side.scale(bend * width * 0.26)).add(0, (random.nextDouble() - 0.5) * 0.26, 0);
            double speed = 0.16 + random.nextDouble() * 0.26;
            scene.addParticle(enhanced ? BITE_MIST : ParticleTypes.DAMAGE_INDICATOR, point.x, point.y, point.z,
                    direction.x * speed, 0.026 + random.nextDouble() * 0.085, direction.z * speed);
            if (enhanced && i % 4 == 0) {
                scene.addParticle(BloodyBiteWound.BLOOD_DROP, point.x, point.y, point.z,
                        direction.x * speed * 0.85, 0.11, direction.z * speed * 0.85);
            }
        }
    }

    private static DustColorTransitionOptions dust(int from, int to, float scale) {
        return new DustColorTransitionOptions(color(from), color(to), scale);
    }

    private static Vector3f color(int rgb) {
        return new Vector3f((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
    }

    private static final class Wavefront {
        private final ScentWave wave;
        private final long start;
        private final double[] ground = new double[144];
        private final double[] previousGround = new double[ground.length];
        private final double[] interpolatedGround = new double[ground.length];
        private double range;
        private boolean moon;
        private boolean rain;
        private boolean sampled;

        Wavefront(ScentWave wave, long start) {
            this.wave = wave;
            this.start = start;
            this.range = wave.range();
            this.moon = wave.fullMoon();
            this.rain = wave.rain();
        }

        boolean tick(ClientLevel level, int casterId, long now, boolean enhanced, boolean remote) {
            if (level.getEntity(casterId) instanceof Player caster) {
                WerewolfData data = WerewolfApi.get(caster).orElse(null);
                if (ScentTracking.isActive(caster, data) && data.getScentMode() == wave.mode()) {
                    range = ScentTracking.effectiveRange(caster, data);
                    moon = ScentTracking.isEnhancedByFullMoon(caster);
                    rain = ScentTracking.isDampenedByRain(caster);
                } else if (now - start > 2) {
                    return false;
                }
            }
            double radius = ScentTracking.waveRadius(range, now - start);
            if (now - start > ScentTracking.waveDurationTicks(range)) return false;

            if (enhanced) {
                System.arraycopy(ground, 0, previousGround, 0, ground.length);
                double nextRadius = ScentTracking.waveRadius(range, now + 1 - start);
                for (int i = 0; i < ground.length; i++) {
                    double a = TAU * i / ground.length;
                    double x = wave.origin().x + nextRadius * Math.cos(a), z = wave.origin().z + nextRadius * Math.sin(a);
                    ground[i] = ClientScentTracking.surfaceY(level, x, wave.origin().y, z);
                }
                if (!sampled) System.arraycopy(ground, 0, previousGround, 0, ground.length);
                sampled = true;
            } else {
                sampled = false;
            }
            if (radius > 0.8 && (remote || rain && enhanced)) {
                trail(level, radius, now - start, remote, enhanced);
            }
            return true;
        }

        private void trail(ClientLevel level, double radius, long age, boolean remote, boolean enhanced) {
            int count = remote ? (enhanced ? 12 : 8) : 4;
            boolean marked = wave.mode() == ScentTracking.Mode.TARGET;
            double phase = age * 0.26;
            for (int i = 0; i < count; i++) {
                double a = phase + TAU * i / count;
                double x = wave.origin().x + radius * Math.cos(a), z = wave.origin().z + radius * Math.sin(a);
                double y = ClientScentTracking.surfaceY(level, x, wave.origin().y, z);
                var particle = rain && (!remote || i % 3 == 0) ? ParticleTypes.CLOUD : marked ? MARKED_WIND : WILD_WIND;
                level.addParticle(particle, x, y + 0.19, z, Math.cos(a) * 0.035, 0.028, Math.sin(a) * 0.035);
            }
        }

        void draw(Mesh mesh, double now, float partialTick) {
            double age = Math.max(0.0, now - start);
            double duration = ScentTracking.waveDurationTicks(range);
            if (!sampled || age >= duration + 1.0) return;
            double radius = ScentTracking.waveRadius(range, age);
            if (radius < 0.35) return;
            for (int i = 0; i < ground.length; i++) {
                interpolatedGround[i] = Mth.lerp(partialTick, previousGround[i], ground[i]);
            }
            scentWave(mesh, wave.origin(), radius, range, age, wave.mode() == ScentTracking.Mode.TARGET, moon, rain,
                    interpolatedGround);
        }
    }

    private ClientSkillVisuals() {}
}

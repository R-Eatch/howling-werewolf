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
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.*;

/** Receives public cues and owns the transient client scene. */
public final class ClientSkillVisuals {
    private static final int MAX_CUES = 160;
    private static final int MAX_WAVES = 24;
    private static final int MAX_SONAR = 48;
    private static final double TAU = Math.PI * 2.0;
    private static final ArrayDeque<Cue> CUES = new ArrayDeque<>();
    private static final LinkedHashMap<Integer, Wavefront> WAVES = new LinkedHashMap<>();
    private static final ArrayDeque<Sonar> SONAR = new ArrayDeque<>();
    private static final Map<Integer, Mark> WOUNDS = new HashMap<>();
    private static final Map<Integer, Mark> SPIRITS = new HashMap<>();
    private static final Map<Integer, FlightTrail> FLIGHT_TRAILS = new HashMap<>();
    private static final ArrayList<LivingEntity> SURGING = new ArrayList<>();
    private static final DustColorTransitionOptions EMBER = dust(0xFF5668, 0x680927, 0.59F);
    private static final DustColorTransitionOptions POISON_WISP = dust(0x3C771D, 0x203B19, 0.46F);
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

    private record Cue(SkillVisualPacket packet, long start, int duration) {
        double age(double now) { return Math.max(0, now - start); }
    }
    private record Mark(LivingEntity entity, long received, long end, boolean poisoned) {}
    private record FlightPoint(Vec3 position, long tick) {}
    private record FlightTrail(WerewolfForm form, ArrayDeque<FlightPoint> points) {}
    private record Sonar(LivingEntity target, int rgb, long start) {}

    public static void receive(SkillVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (updateScene(mc) == null) return;
        long now = scene.getGameTime();
        boolean local = packet.casterId() == localPlayer.getId();
        boolean enhanced = HWClientConfig.skillVisualEffects();
        ClientSkillScreenEffects.accept(packet.effect(), now, local, localPlayer);
        switch (packet.effect()) {
            case MoonbloodBurst burst -> {
                if (local) burstTick = now;
                moonbloodParticles(burst.feet(), enhanced ? 32 : 8);
                addCue(packet, now, 28);
            }
            case MoonbloodResonance link -> {
                moonbloodParticles(link.feet(), enhanced ? 14 : 4);
                addCue(packet, now, 22);
            }
            case MoonbloodCrash crash -> {
                if (local) crashTick = now;
                crashParticles(crash, enhanced);
                addCue(packet, now, 19);
            }
            case BloodyBite bite -> {
                if (local) biteTick = now;
                if (!enhanced) biteParticles(bite, false);
                addCue(packet, now, 10);
            }
            case ScentWave wave -> {
                if (local) ClientScentTracking.acceptWave(scene, packet.gameTick(), wave);
                WAVES.remove(packet.casterId());
                if (WAVES.size() >= MAX_WAVES) WAVES.pollFirstEntry();
                WAVES.put(packet.casterId(), new Wavefront(wave, Math.min(now, packet.gameTick())));
            }
            case Transform transform -> {
                if (scene.getEntity(packet.casterId()) instanceof Player player) {
                    ClientFormPresentation.start(player, transform, now);
                }
                int light = transform.cause() == TransformCause.FULL_MOON ? SOUL_WHITE : formLight(transform.to());
                spray(transform.feet().add(0, 0.62, 0), enhanced ? 20 : 8, 0.5,
                        enhanced ? dust(light, SILVER, 0.65F) : ParticleTypes.CLOUD, 0.09);
                addCue(packet, now, 24);
            }
            case WolfSpiritSummon summon -> {
                for (Vec3 feet : summon.arrivals()) {
                    spray(feet.add(0, 0.37, 0), enhanced ? 7 : 4, 0.3, ParticleTypes.SOUL, 0.09);
                }
                addCue(packet, now, 30);
            }
            case PounceLaunch launch -> {
                spray(launch.feet().add(0, 0.2, 0), enhanced ? 17 : 7, 0.66, ParticleTypes.CLOUD, 0.12);
                FlightTrail trail = new FlightTrail(launch.form(), new ArrayDeque<>());
                trail.points.add(new FlightPoint(launch.feet().add(0, 0.58, 0), now));
                FLIGHT_TRAILS.put(packet.casterId(), trail);
                addCue(packet, now, 17);
            }
            case PounceImpact impact -> {
                if (enhanced || impact.form() == WerewolfForm.QUADRUPED) {
                    spray(impact.feet().add(0, 0.17, 0), enhanced ? 18 : 7,
                            impact.radius() * 0.50, ParticleTypes.CLOUD, 0.15);
                }
                addCue(packet, now, 24);
            }
            case TrialCue trial -> {
                ClientRitualVisuals.cueParticles(scene, trial, enhanced);
                addCue(packet, now, ClientRitualVisuals.duration(trial.moment()));
            }
            case WoundMark wound -> {
                if (wound.remainingTicks() <= 0) WOUNDS.remove(packet.casterId());
                else WOUNDS.put(packet.casterId(), mark(packet.casterId(), now, now + wound.remainingTicks(), wound.poisoned()));
            }
            case SpiritTrail ignored -> SPIRITS.put(packet.casterId(), mark(packet.casterId(), now, Long.MAX_VALUE, false));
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

        for (Cue cue : CUES) {
            if (enhanced && cue.packet.effect() instanceof BloodyBite bite && now - cue.start == 3) {
                Vec3 feet = scene.getEntity(bite.targetId()) instanceof LivingEntity target ? target.position() : bite.feet();
                biteParticles(new BloodyBite(bite.targetId(), feet, bite.strike(), bite.width(), bite.height()), true);
            }
            if (enhanced && cue.packet.effect() instanceof MoonbloodBurst burst && now - cue.start == 12) {
                spray(burst.feet().add(0, 3.5, 0), 30, 0.78, EMBER, 0.20);
            }
        }
        tickMarks(WOUNDS, now, true, enhanced);
        tickMarks(SPIRITS, now, false, enhanced);
        tickTrails(now);
        ClientRitualVisuals.tick(scene, localPlayer, enhanced);
        SURGING.clear();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        for (Entity observerTarget : scene.entitiesForRendering()) {
            if (!(observerTarget instanceof Player || observerTarget instanceof WerewolfCompanionEntity)
                    || observerTarget.isInvisible() || observerTarget.distanceToSqr(localPlayer) > 48.0 * 48.0
                    || (observerTarget == mc.getCameraEntity() && firstPerson)) continue;
            LivingEntity entity = (LivingEntity) observerTarget;
            long end = moonbloodEnd(entity);
            if (!entity.isAlive()) continue;
            if (now < end) {
                SURGING.add(entity);
                if (Math.floorMod(now + entity.getId(), enhanced ? 4 : 12) == 0) vapor(entity, enhanced);
                if (enhanced && Math.floorMod(now + entity.getId(), 11L) == 0) {
                    Vec3 point = entity.position().add(0, entity.getBbHeight() * 0.63, 0);
                    spray(point, 2, entity.getBbWidth() * 0.56, EMBER, 0.086);
                }
            }
            if (now < moonbloodCrashEnd(entity) && Math.floorMod(now + entity.getId(), 17) == 0) {
                scene.addParticle(ParticleTypes.ASH, entity.getX(), entity.getY() + 0.13, entity.getZ(), 0, -0.02, 0);
            }
        }
    }

    static void draw(PoseStack pose, Camera camera, float partialTick) {
        if (scene == null || scene != Minecraft.getInstance().level || !HWClientConfig.skillVisualEffects()) return;
        Minecraft mc = Minecraft.getInstance();
        double now = scene.getGameTime() + partialTick;
        drawScent(pose, camera, partialTick, now);
        if (CUES.isEmpty() && SURGING.isEmpty() && WOUNDS.isEmpty() && FLIGHT_TRAILS.isEmpty()
                && !ClientRitualVisuals.hasActiveAltars()) return;
        drawLayers(pose, camera, layers -> {
            for (Cue cue : CUES) {
                boolean firstPersonCaster = !camera.isDetached() && camera.getEntity() != null
                        && camera.getEntity().getId() == cue.packet.casterId();
                double age = cue.age(now);
                if (age >= cue.duration) continue;
                switch (cue.packet.effect()) {
                    case MoonbloodBurst burst -> moonblood(layers, burst.feet(), age, firstPersonCaster);
                    case MoonbloodResonance link -> resonance(layers, link, age, firstPersonCaster);
                    case MoonbloodCrash crash -> moonbloodCrash(layers, crash, age);
                    case BloodyBite bite -> {
                        Vec3 feet = bite.feet();
                        if (scene.getEntity(bite.targetId()) instanceof LivingEntity target) {
                            feet = target.getPosition(partialTick);
                        }
                        ClientSkillScenes.bite(layers, feet.add(0, bite.height() * 0.53, 0), bite.strike(),
                                Mth.clamp(bite.width(), 0.72, 2.25), Mth.clamp(bite.height(), 0.69, 2.15), age);
                    }
                    case Transform transform -> {
                        Entity caster = scene.getEntity(cue.packet.casterId());
                        Vec3 feet = caster == null ? transform.feet() : caster.getPosition(partialTick);
                        ClientSkillScenes.transform(layers, feet, transform, age, firstPersonCaster);
                    }
                    case WolfSpiritSummon summon -> summon(layers, summon, age);
                    case PounceLaunch launch -> launch(layers, launch, age);
                    case PounceImpact impact -> impact(layers, impact, age);
                    case TrialCue trial -> ClientRitualVisuals.drawCue(layers, trial, age);
                    case ScentWave ignored -> {}
                    case WoundMark ignored -> {}
                    case SpiritTrail ignored -> {}
                }
            }
            for (LivingEntity entity : SURGING) {
                if (entity.isAlive() && now < moonbloodEnd(entity) && (camera.isDetached() || camera.getEntity() != entity)) {
                    moonbloodOrbits(layers, entity.getPosition(partialTick), entity.getBbWidth(), entity.getBbHeight(),
                            now + entity.getId());
                }
            }
            for (Mark mark : WOUNDS.values()) {
                LivingEntity entity = mark.entity;
                if (entity != null && entity.isAlive() && !entity.isInvisible() && now < mark.end
                        && entity.distanceToSqr(localPlayer) < 48 * 48) {
                    wound(layers, entity.getPosition(partialTick), entity.getBbWidth(), now + entity.getId());
                }
            }
            drawTrails(layers, camera, now, partialTick);
            ClientRitualVisuals.draw(layers, mc.player, camera.getPosition(), now, partialTick);
        });
    }

    private static void drawScent(PoseStack pose, Camera camera, float partialTick, double now) {
        LivingEntity quarry = ClientScentTracking.nearestQuarry();
        if (SONAR.isEmpty() && WAVES.isEmpty() && quarry == null) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Mesh mesh = new Mesh(buffers.getBuffer(LAYER), pose.last().pose(), camera.getPosition());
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
            WOUNDS.clear();
            SPIRITS.clear();
            FLIGHT_TRAILS.clear();
            SURGING.clear();
            ClientSkillScreenEffects.reset();
            ClientRitualVisuals.setLevel(mc.level);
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
        int count = enhanced ? 38 : 5;
        RandomSource random = scene.random;
        for (int i = 0; i < count; i++) {
            double bend = (random.nextDouble() - 0.5) * 1.8;
            Vec3 direction = strike.add(side.scale(bend)).normalize();
            Vec3 point = center.add(side.scale(bend * width * 0.26)).add(0, (random.nextDouble() - 0.5) * 0.26, 0);
            double speed = 0.16 + random.nextDouble() * 0.26;
            scene.addParticle(enhanced ? BITE_MIST : ParticleTypes.DAMAGE_INDICATOR, point.x, point.y, point.z,
                    direction.x * speed, 0.026 + random.nextDouble() * 0.085, direction.z * speed);
            if (enhanced && i % 3 == 0) {
                scene.addParticle(BloodyBiteWound.BLOOD_DROP, point.x, point.y, point.z,
                        direction.x * speed * 0.85, 0.11, direction.z * speed * 0.85);
            }
        }
    }

    private static Mark mark(int id, long now, long end, boolean poisoned) {
        LivingEntity entity = scene.getEntity(id) instanceof LivingEntity living ? living : null;
        return new Mark(entity, now, end, poisoned);
    }

    private static void tickMarks(Map<Integer, Mark> marks, long now, boolean wounds, boolean enhanced) {
        var entries = marks.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Mark mark = entry.getValue();
            if (now >= mark.end) {
                entries.remove();
                continue;
            }
            if (mark.entity == null) {
                if (scene.getEntity(entry.getKey()) instanceof LivingEntity entity) {
                    mark = new Mark(entity, mark.received, mark.end, mark.poisoned);
                    entry.setValue(mark);
                } else {
                    if (now - mark.received >= 8) entries.remove();
                    continue;
                }
            }
            LivingEntity entity = mark.entity;
            if (!entity.isAlive() || scene.getEntity(entry.getKey()) != entity || !wounds && !(entity instanceof Wolf)) {
                entries.remove();
                continue;
            }
            if (entity.isInvisible() || entity.distanceToSqr(localPlayer) > 48 * 48) continue;
            long phase = now + entity.getId();
            if (wounds) {
                if (phase % 7 == 0) {
                    double radius = entity.getBbWidth() * 0.32;
                    spray(entity.position().add(0, entity.getBbHeight() * 0.49, 0), enhanced ? 2 : 1,
                            radius, BloodyBiteWound.BLOOD_DROP, 0.025);
                }
                if (mark.poisoned && phase % (enhanced ? 4 : 12) == 0) {
                    double a = phase * 0.46;
                    for (int i = 0; i < (enhanced ? 3 : 1); i++) {
                        Vec3 point = radial(entity.position(), entity.getBbWidth() * 0.61, a - i * 0.71,
                                entity.getBbHeight() * (0.20 + i * 0.17));
                        scene.addParticle(POISON_WISP, point.x, point.y, point.z, 0, 0.06, 0);
                    }
                }
            } else if (phase % (enhanced ? 7 : 16) == 0) {
                Vec3 point = entity.position().add(0, 0.23, 0).subtract(entity.getLookAngle().scale(0.44));
                scene.addParticle(ParticleTypes.SOUL_FIRE_FLAME, point.x, point.y, point.z, 0, 0.035, 0);
            }
        }
    }

    private static void tickTrails(long now) {
        var trails = FLIGHT_TRAILS.entrySet().iterator();
        while (trails.hasNext()) {
            var entry = trails.next();
            FlightTrail trail = entry.getValue();
            ArrayDeque<FlightPoint> points = trail.points;
            points.removeIf(point -> now - point.tick >= 13);
            if (scene.getEntity(entry.getKey()) instanceof Player player && ClientPouncePose.inFlight(player)) {
                Vec3 position = player.position().add(0, player.getBbHeight() * 0.40, 0);
                if (points.isEmpty() || position.distanceToSqr(points.getLast().position) > 0.018) {
                    if (!points.isEmpty() && position.distanceToSqr(points.getLast().position) > 10 * 10) points.clear();
                    points.addLast(new FlightPoint(position, now));
                    if (!HWClientConfig.skillVisualEffects() && now % 3 == 0) {
                        scene.addParticle(ParticleTypes.CLOUD, position.x, position.y, position.z, 0, 0.024, 0);
                    }
                }
            }
            if (points.isEmpty()) trails.remove();
        }
    }

    private static void drawTrails(Layers layers, Camera camera, double now, float partialTick) {
        for (var entry : FLIGHT_TRAILS.entrySet()) {
            FlightTrail trail = entry.getValue();
            int color = formColor(trail.form), light = formLight(trail.form);
            boolean local = !camera.isDetached() && camera.getEntity() != null
                    && camera.getEntity().getId() == entry.getKey();
            FlightPoint previous = null;
            for (FlightPoint point : trail.points) {
                if (previous != null) trailSegment(layers, camera, previous, point, now, color, light, local);
                previous = point;
            }
            if (previous != null && scene.getEntity(entry.getKey()) instanceof Player player && ClientPouncePose.inFlight(player)) {
                Vec3 leading = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.40, 0);
                if (leading.distanceToSqr(previous.position) < 100) {
                    trailSegment(layers, camera, previous, new FlightPoint(leading, scene.getGameTime()), now, color, light, local);
                }
            }
        }
    }

    private static void trailSegment(Layers layers, Camera camera, FlightPoint from, FlightPoint to, double now,
                                     int color, int light, boolean local) {
        if (local && Math.min(from.position.distanceToSqr(camera.getPosition()),
                to.position.distanceToSqr(camera.getPosition())) < 2.7) return;
        double a = fade(now - from.tick, 13), b = fade(now - to.tick, 13);
        Vec3 side = UP.cross(to.position.subtract(from.position)).normalize();
        for (int strand : new int[]{-1, 1}) {
            double offset = strand * 0.34;
            Vec3 x = from.position.add(side.scale(offset)).add(0, strand * 0.11, 0);
            Vec3 y = to.position.add(side.scale(offset)).add(0, strand * 0.11, 0);
            beam(layers.aura(), x, y, 0.55, color, a * 0.32, b * 0.32);
            beam(layers.glow(), x, y, 0.15, light, a * 0.66, b * 0.72);
        }
    }

    private static void spray(Vec3 center, int count, double radius, ParticleOptions particle, double speed) {
        double rotation = scene.random.nextDouble() * TAU;
        for (int i = 0; i < count; i++) {
            double angle = rotation + i * TAU / count;
            Vec3 point = radial(center, radius * (0.65 + scene.random.nextDouble() * 0.45), angle,
                    (scene.random.nextDouble() - 0.5) * radius * 0.55);
            scene.addParticle(particle, point.x, point.y, point.z,
                    Math.cos(angle) * speed, speed * (0.4 + scene.random.nextDouble()), Math.sin(angle) * speed);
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

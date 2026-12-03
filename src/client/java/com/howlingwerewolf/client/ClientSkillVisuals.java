/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.ability.MoonbloodSurgeAbility;
import com.howlingwerewolf.network.SkillVisualPacket;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.network.SkillVisualPacket.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.howlingwerewolf.client.ClientSkillGeometry.*;
import static com.howlingwerewolf.client.ClientSkillScenes.*;
import static com.howlingwerewolf.client.SkillParticles.*;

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
    private static final DustColorTransitionOptions POISON_WISP = dust(0x3C771D, 0x203B19, 0.62F);
    private static final DustColorTransitionOptions WILD_WIND = dust(SILVER, AMBER, 0.91F);
    private static final DustColorTransitionOptions MARKED_WIND = dust(CYAN, ICE, 0.93F);

    private static ClientLevel scene;
    private static Player localPlayer;
    private static ClientEffectStyle style;
    private static long burstTick = Long.MIN_VALUE;
    private static long biteTick = Long.MIN_VALUE;
    private static long crashTick = Long.MIN_VALUE;

    private static final class Cue {
        final SkillVisualPacket packet;
        final long start;
        final int duration;
        long lastTick = -1;

        Cue(SkillVisualPacket packet, long start, int duration) {
            this.packet = packet;
            this.start = start;
            this.duration = duration;
        }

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
        int duration = present(style, scene, packet.effect());
        if (duration > 0) addCue(packet, now, duration);
        if (style.usesScreenEffects()) {
            ClientSkillScreenEffects.accept(packet.effect(), now, local, localPlayer);
            if (local) {
                switch (packet.effect()) {
                    case MoonbloodBurst ignored -> burstTick = now;
                    case MoonbloodCrash ignored -> crashTick = now;
                    case BloodyBite ignored -> biteTick = now;
                    default -> {}
                }
            }
        }
        switch (packet.effect()) {
            case ScentWave wave -> {
                if (local) ClientScentTracking.acceptWave(scene, packet.gameTick(), wave);
                if (!style.usesWorldGeometry()) break;
                WAVES.remove(packet.casterId());
                if (WAVES.size() >= MAX_WAVES) WAVES.pollFirstEntry();
                WAVES.put(packet.casterId(), new Wavefront(wave, Math.min(now, packet.gameTick())));
            }
            case Transform transform -> {
                if (scene.getEntity(packet.casterId()) instanceof Player player) {
                    ClientFormPresentation.start(player, transform, now);
                }
            }
            case PounceLaunch launch -> {
                if (duration > 0) {
                    FlightTrail trail = new FlightTrail(launch.form(), new ArrayDeque<>());
                    trail.points.add(new FlightPoint(launch.feet().add(0, 0.58, 0), now));
                    FLIGHT_TRAILS.put(packet.casterId(), trail);
                }
            }
            case WoundMark wound -> {
                if (wound.remainingTicks() <= 0) WOUNDS.remove(packet.casterId());
                else WOUNDS.put(packet.casterId(), mark(packet.casterId(), now, now + wound.remainingTicks(), wound.poisoned()));
            }
            case SpiritTrail ignored -> SPIRITS.put(packet.casterId(), mark(packet.casterId(), now, Long.MAX_VALUE, false));
            default -> {}
        }
    }

    private static int present(ClientEffectStyle activeStyle, ClientLevel level, Effect effect) {
        return switch (activeStyle) {
            case ENHANCED -> EnhancedSkillParticles.present(level, effect);
            case CLASSIC -> {
                ClassicSkillParticles.present(level, effect);
                yield 0;
            }
        };
    }

    private static void addCue(SkillVisualPacket packet, long now, int duration) {
        if (CUES.size() >= MAX_CUES) CUES.removeFirst();
        CUES.addLast(new Cue(packet, now, duration));
    }

    static void sonar(LivingEntity target, int rgb) {
        if (scene != target.level() || !ClientEffectStyle.current().usesWorldGeometry()) return;
        if (SONAR.size() >= MAX_SONAR) SONAR.removeFirst();
        SONAR.addLast(new Sonar(target, rgb, scene.getGameTime()));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (updateScene(mc) == null || mc.isPaused()) return;
        long now = scene.getGameTime();
        ClientRitualVisuals.tick(scene, localPlayer, style);
        boolean enhanced = style.usesWorldGeometry();
        tickMarks(WOUNDS, now, true, enhanced);
        tickMarks(SPIRITS, now, false, enhanced);
        if (!enhanced) return;
        CUES.removeIf(cue -> now - cue.start >= cue.duration);
        SONAR.removeIf(sonar -> now - sonar.start >= 10 || !sonar.target.isAlive());
        WAVES.entrySet().removeIf(entry -> !entry.getValue().tick(scene, entry.getKey(), now,
                entry.getKey() != localPlayer.getId()));
        for (Cue cue : CUES) {
            long age = now - cue.start;
            if (age > cue.lastTick) {
                EnhancedSkillParticles.continueCue(scene, cue.packet.effect(), age);
                cue.lastTick = age;
            }
        }
        tickTrails(now);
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
                long phase = now + entity.getId();
                if (Math.floorMod(phase, 4) == 0) EnhancedSkillParticles.bloodVapor(scene, entity, phase / 4);
            }
            if (now < moonbloodCrashEnd(entity) && Math.floorMod(now + entity.getId(), 17) == 0) {
                emit(scene, ParticleTypes.ASH, entity.position().add(0, 0.13, 0), new Vec3(0, -0.02, 0));
            }
        }
    }

    static boolean hasActiveWorldCues() {
        return scene != null && scene == Minecraft.getInstance().level && ClientEffectStyle.current().usesWorldGeometry()
                && (!CUES.isEmpty() || ClientRitualVisuals.hasActiveAltars());
    }

    static void draw(PoseStack pose, Camera camera, float partialTick) {
        if (scene == null || scene != Minecraft.getInstance().level || !ClientEffectStyle.current().usesWorldGeometry()) return;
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
                        Vec3 heading = caster == null ? EAST : Vec3.directionFromRotation(0, caster.getYRot());
                        ClientSkillScenes.transform(layers, feet, heading, transform, age, firstPersonCaster);
                    }
                    case WolfSpiritSummon summon -> summon(layers, summon, age);
                    case PounceLaunch launch -> launch(layers, launch, age);
                    case PounceImpact impact -> impact(layers, impact, age);
                    case TrialCue trial -> {
                        if (trial.moment() != TrialMoment.REALM_WAVE
                                || scene.getBlockEntity(net.minecraft.core.BlockPos.containing(trial.center()))
                                instanceof com.howlingwerewolf.trial.RitualAltarBlockEntity altar
                                && altar.isTrialActive() && altar.getTrialKind() == trial.trialKind()
                                && cue.packet.gameTick() >= altar.getStageStartedAt()) {
                            ClientRitualVisuals.drawCue(layers, trial, age);
                        }
                    }
                    case AlphaPackSummon summon -> ClientRitualVisuals.drawPackSummon(layers, summon, age);
                    case ClawStrike slash -> {
                        Vec3 center = slash.center();
                        double width = 0.65;
                        if (scene.getEntity(slash.targetId()) instanceof LivingEntity target) {
                            if (target.isInvisible()) break;
                            Vec3 interpolated = target.getPosition(partialTick).add(0, target.getBbHeight() * 0.54, 0);
                            if (center.distanceToSqr(interpolated) < 4.0) center = interpolated;
                            width = target.getBbWidth();
                        }
                        clawStrike(layers, slash, center, width, age, cue.packet.casterId());
                    }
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
        if (SONAR.isEmpty() && WAVES.isEmpty() && quarry == null && !ClientScentFootprints.hasFootprints()) return;
        var buffers = EFFECT_BUFFERS;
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
        ClientScentFootprints.draw(mesh, now);
        buffers.endBatch(LAYER);
    }

    static boolean hasMoonbloodEyes(LivingEntity entity) {
        return ClientEffectStyle.current().usesWorldGeometry() && entity.isAlive() && entity.level() == scene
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
                    ? end + MoonbloodSurgeAbility.MOONBLOOD_CRASH_TICKS : 0L;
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
        ClientEffectStyle current = ClientEffectStyle.current();
        if (scene != mc.level || localPlayer != mc.player) {
            WOUNDS.clear();
            SPIRITS.clear();
            ClientRitualVisuals.setLevel(mc.level);
            resetPresentation();
            scene = mc.level;
            localPlayer = mc.player;
        } else if (style != current) {
            resetPresentation();
        }
        style = current;
        return localPlayer == null ? null : scene;
    }

    private static void resetPresentation() {
        CUES.clear();
        SONAR.clear();
        WAVES.clear();
        FLIGHT_TRAILS.clear();
        SURGING.clear();
        ClientScentFootprints.clear();
        ClientSkillScreenEffects.reset();
        ClientFormPresentation.reset();
        burstTick = biteTick = crashTick = Long.MIN_VALUE;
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
            if (!enhanced || entity.isInvisible() || entity.distanceToSqr(localPlayer) > 48 * 48) continue;
            long phase = now + entity.getId();
            if (wounds) {
                if (phase % 5 == 0) {
                    Vec3 point = entity.position().add(0, entity.getBbHeight() * 0.45, 0);
                    scatter(scene, BloodyBiteWound.BLOOD_DROP, point, 2, entity.getBbWidth() * 0.31, 0.12, 0.042);
                }
                if (mark.poisoned && phase % 6 == 0) {
                    double a = phase * 0.46;
                    for (int i = 0; i < 3; i++) {
                        Vec3 point = radial(entity.position(), entity.getBbWidth() * 0.61, a - i * 0.71,
                                entity.getBbHeight() * (0.20 + i * 0.17));
                        emit(scene, POISON_WISP, point, new Vec3(0, 0.06, 0));
                    }
                    SkillParticles.mist(scene, entity.position().add(0, 0.30, 0), new Vec3(0, 0.05, 0),
                            0x3C6520, 0.67F, 0.38F, 14);
                }
            } else if (phase % 7 == 0) {
                EnhancedSkillParticles.spiritMist(scene, entity);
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
                    if (!points.isEmpty() && player.distanceToSqr(localPlayer) < 32 * 32) {
                        EnhancedSkillParticles.flight(scene, position, position.subtract(points.getLast().position), trail.form);
                    }
                    points.addLast(new FlightPoint(position, now));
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
        for (int claw = -1; claw <= 1; claw++) {
            double offset = claw * 0.35;
            Vec3 x = trailClawPoint(from, side, offset, a);
            Vec3 y = trailClawPoint(to, side, offset, b);
            Vec3 curve = x.lerp(y, 0.53).add(side.scale(offset * 0.30)).add(0, 0.07 * Math.abs(claw), 0);
            double width = (claw == 0 ? 1.0 : 0.76) * (0.52 + 0.38 * Math.max(a, b));
            beam(layers.aura(), x, curve, width, color, a * 0.35, (a + b) * 0.23);
            beam(layers.aura(), curve, y, width, color, (a + b) * 0.23, b * 0.35);
            beam(layers.glow(), x, curve, width * 0.23, light, a * 0.50, (a + b) * 0.31);
            beam(layers.glow(), curve, y, width * 0.17, light, (a + b) * 0.31, b * 0.52);
        }
    }

    private static Vec3 trailClawPoint(FlightPoint point, Vec3 side, double offset, double fade) {
        return point.position.add(side.scale(offset * (1.45 - fade * 0.36)))
                .add(0, Math.sin(point.tick * 0.43 + offset * 4) * 0.13 * offset * (1.6 - fade), 0);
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

        boolean tick(ClientLevel level, int casterId, long now, boolean remote) {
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

            System.arraycopy(ground, 0, previousGround, 0, ground.length);
            double nextRadius = ScentTracking.waveRadius(range, now + 1 - start);
            for (int i = 0; i < ground.length; i++) {
                double a = TAU * i / ground.length;
                double x = wave.origin().x + nextRadius * Math.cos(a), z = wave.origin().z + nextRadius * Math.sin(a);
                ground[i] = ClientScentTracking.surfaceY(level, x, wave.origin().y, z);
            }
            if (!sampled) System.arraycopy(ground, 0, previousGround, 0, ground.length);
            sampled = true;
            if (radius > 0.8 && (remote || rain)) trail(level, radius, now - start, remote);
            return true;
        }

        private void trail(ClientLevel level, double radius, long age, boolean remote) {
            int count = remote ? 12 : 4;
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

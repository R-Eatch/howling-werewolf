package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.network.ScentTrackingPacket;
import com.howlingwerewolf.network.SkillVisualPacket;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * Client-only scent tracking input, expanding terrain-hugging scent wave VFX,
 * wave-gated glowing outlines, sudden reveal particle bursts, and ambient scent wisps.
 */
public final class ClientScentTracking {
    private static final int PARTICLE_INTERVAL_TICKS = 4;
    private static final int MAX_PARTICLE_ENTITIES = 32;
    private static final int FADE_OUT_TICKS = 10;

    private static final Vector3f WHITE_FLASH = new Vector3f(0.96F, 0.99F, 1.0F);
    private static final DustColorTransitionOptions WILD_WAVE_LEAD = new DustColorTransitionOptions(
            new Vector3f(0.92F, 0.96F, 1.0F), new Vector3f(0.90F, 0.72F, 0.36F), 1.35F);
    private static final DustColorTransitionOptions WILD_WAVE_ECHO = new DustColorTransitionOptions(
            new Vector3f(0.84F, 0.89F, 0.96F), new Vector3f(0.76F, 0.64F, 0.42F), 0.95F);
    private static final DustColorTransitionOptions TARGET_WAVE_LEAD = new DustColorTransitionOptions(
            new Vector3f(0.85F, 0.99F, 1.0F), new Vector3f(0.20F, 0.85F, 0.94F), 1.45F);
    private static final DustColorTransitionOptions TARGET_WAVE_ECHO = new DustColorTransitionOptions(
            new Vector3f(0.56F, 0.95F, 1.0F), new Vector3f(0.16F, 0.68F, 0.84F), 0.98F);
    private static final DustParticleOptions WIND_THREAD_CYAN = new DustParticleOptions(
            new Vector3f(0.30F, 0.88F, 0.96F), 0.95F);

    private static long trackedExpireTime = 0L;
    private static long pulseStartTick = 0L;
    private static Vec3 pulseOrigin = Vec3.ZERO;
    private static double pulseMaxRange = 0.0D;
    private static ScentTracking.Mode pulseMode = ScentTracking.Mode.ALL_CREATURES;
    private static ClientLevel pulseLevel;
    private static boolean pulseWaveFinished = false;
    private static LivingEntity nearestQuarry;
    private static Cast cast;
    private static final IntOpenHashSet REVEALED_ENTITIES = new IntOpenHashSet();
    private static final BlockPos.MutableBlockPos SURFACE_POS = new BlockPos.MutableBlockPos();

    private record Cast(ClientLevel level, long gameTick, SkillVisualPacket.ScentWave wave) {}

    static void acceptWave(ClientLevel level, long gameTick, SkillVisualPacket.ScentWave wave) {
        if (pulseLevel == level && pulseMode == wave.mode()
                && trackedExpireTime == gameTick + ScentTracking.DURATION_TICKS) {
            pulseStartTick = Math.min(pulseStartTick, gameTick);
            pulseOrigin = wave.origin();
            return;
        }
        cast = new Cast(level, gameTick, wave);
    }

    public static void onKeyPressed() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.hasAbility(WerewolfAbility.SCENT_TRACKING)) return;

        if (Screen.hasShiftDown()) {
            PacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.CYCLE_MODE));
            return;
        }
        if (!data.isTransformed()) return;
        LivingEntity target = data.getScentMode() == ScentTracking.Mode.TARGET ? ScentTracking.aimedTarget(player) : null;
        PacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.TRIGGER,
                target == null ? -1 : target.getId()));
    }

    public static void cycleModeFromUi() {
        PacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.CYCLE_MODE));
    }

    public static void triggerFromUi() {
        PacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.TRIGGER, -1));
    }

    private static void clearPulse() {
        trackedExpireTime = 0L;
        pulseStartTick = 0L;
        pulseMaxRange = 0.0D;
        pulseLevel = null;
        pulseWaveFinished = false;
        nearestQuarry = null;
        REVEALED_ENTITIES.clear();
        ClientScentFootprints.clear();
    }

    private static boolean syncPulseState(LocalPlayer player, ClientLevel level, WerewolfData data) {
        if (!ScentTracking.isActive(player, data)) {
            if (trackedExpireTime != 0L) clearPulse();
            return false;
        }

        long now = level.getGameTime();
        long expire = data.getScentTrackingExpireTime();
        double effectiveMax = ScentTracking.effectiveRange(player, data);

        if (expire != trackedExpireTime || level != pulseLevel || data.getScentMode() != pulseMode) {
            trackedExpireTime = expire;
            pulseLevel = level;
            pulseMode = data.getScentMode();
            pulseMaxRange = effectiveMax;
            long remaining = expire - now;
            long alreadyElapsed = Math.max(0L, ScentTracking.DURATION_TICKS - remaining);
            if (cast != null && cast.level == level && cast.gameTick + ScentTracking.DURATION_TICKS == expire) {
                pulseStartTick = Math.min(now, cast.gameTick);
                pulseOrigin = cast.wave.origin();
                cast = null;
            } else {
                pulseStartTick = alreadyElapsed <= 10L ? now : now - alreadyElapsed;
                pulseOrigin = player.position();
            }
            pulseWaveFinished = (now - pulseStartTick) >= ScentTracking.waveDurationTicks(pulseMaxRange);
            nearestQuarry = null;
            REVEALED_ENTITIES.clear();
            ClientScentFootprints.clear();
            if (!pulseWaveFinished) {
                spawnOriginBurst(level, player, pulseMode);
            }
        } else {
            pulseMaxRange = effectiveMax;
        }
        return true;
    }

    /** Returns an RGB color for {@code entity} if the local player is actively scent-tracking it, else -1. */
    public static int glowColor(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || entity == null || entity == player) return -1;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (!ScentTracking.isActive(player, data)) return -1;

        if (trackedExpireTime != data.getScentTrackingExpireTime()) {
            syncPulseState(player, level, data);
        }
        if (!pulseWaveFinished && !REVEALED_ENTITIES.contains(entity.getId())) {
            return -1;
        }
        double maxRange = pulseMaxRange > 0.0D ? pulseMaxRange : ScentTracking.effectiveRange(player, data);
        return ClientPerception.scentColor(entity, ScentTracking.classifyColor(player, entity, data, maxRange));
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            if (trackedExpireTime != 0L) clearPulse();
            cast = null;
            return;
        }
        if (cast != null && cast.level != level) cast = null;
        if (minecraft.isPaused()) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (!syncPulseState(player, level, data)) return;

        long now = level.getGameTime();
        boolean enhanced = ClientEffectStyle.current().usesWorldGeometry();
        if (enhanced) ClientScentFootprints.expire(now);
        long elapsed = Math.max(0L, now - pulseStartTick);
        long remaining = data.getScentTrackingExpireTime() - now;
        int waveDuration = ScentTracking.waveDurationTicks(pulseMaxRange);
        double waveRadius = ScentTracking.waveRadius(pulseMaxRange, elapsed);
        boolean wasFinished = pulseWaveFinished;
        pulseWaveFinished = elapsed >= waveDuration;

        if (!wasFinished) {
            spawnWavefrontParticles(level, pulseOrigin, waveRadius, pulseMaxRange, pulseMode, elapsed,
                    enhanced, enhanced && ScentTracking.isEnhancedByFullMoon(player));
        }

        boolean ambientTick = (now % PARTICLE_INTERVAL_TICKS) == 0L;
        if (pulseWaveFinished && !ambientTick) return;

        AABB box = player.getBoundingBox().inflate(pulseMaxRange);
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity != player && entity.isAlive() && !(entity instanceof ArmorStand));
        if (nearby.size() > (enhanced ? ClientScentFootprints.TARGETS_PER_SAMPLE : MAX_PARTICLE_ENTITIES)) {
            nearby.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)));
        }

        int emitted = 0;
        int trackedSteps = 0;
        LivingEntity nearestQuarry = null;
        double nearestQuarryDistSqr = Double.MAX_VALUE;
        RandomSource random = level.random;
        boolean showAmbient = ambientTick && remaining > FADE_OUT_TICKS;

        for (LivingEntity target : nearby) {
            int color = ClientPerception.scentColor(target, ScentTracking.classifyColor(player, target, data, pulseMaxRange));
            if (color < 0) continue;

            double distToOrigin = target.position().distanceTo(pulseOrigin);
            double distToPlayer = target.distanceTo(player);
            if (!pulseWaveFinished && Math.min(distToOrigin, distToPlayer) > waveRadius) {
                continue;
            }

            if (REVEALED_ENTITIES.add(target.getId())) {
                spawnRevealBurst(level, target, color, random);
                if (enhanced) ClientSkillVisuals.sonar(target, color);
            } else if (showAmbient && emitted < MAX_PARTICLE_ENTITIES) {
                spawnScentWisp(level, target, color, random);
                emitted++;
            }
            double trackDistance = pulseMode == ScentTracking.Mode.TARGET ? 48.0 : 26.0;
            if (enhanced && ambientTick && distToPlayer <= trackDistance
                    && trackedSteps < ClientScentFootprints.TARGETS_PER_SAMPLE) {
                ClientScentFootprints.observe(level, target, color, now);
                trackedSteps++;
            }

            if (pulseMode == ScentTracking.Mode.TARGET) {
                double dSqr = target.distanceToSqr(player);
                if (dSqr < nearestQuarryDistSqr) {
                    nearestQuarryDistSqr = dSqr;
                    nearestQuarry = target;
                }
            }
        }

        if (showAmbient && pulseMode == ScentTracking.Mode.TARGET && nearestQuarry != null && nearestQuarryDistSqr > 36.0D) {
            spawnQuarryWindThread(level, player, nearestQuarry, random);
        }
        ClientScentTracking.nearestQuarry = nearestQuarry;
    }

    static LivingEntity nearestQuarry() {
        if (nearestQuarry == null || !nearestQuarry.isAlive() || nearestQuarry.isRemoved()) return null;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || nearestQuarry.level() != player.level()) return null;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        return ScentTracking.isActive(player, data) && data.getScentMode() == ScentTracking.Mode.TARGET
                && ScentTracking.classifyColor(player, nearestQuarry, data, pulseMaxRange) >= 0 ? nearestQuarry : null;
    }

    static ScentTracking.Mode activeMode() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        return ScentTracking.isActive(player, data) ? data.getScentMode() : null;
    }

    private static void spawnOriginBurst(ClientLevel level, LocalPlayer player, ScentTracking.Mode mode) {
        DustColorTransitionOptions lead = mode == ScentTracking.Mode.TARGET ? TARGET_WAVE_LEAD : WILD_WAVE_LEAD;
        double baseX = player.getX();
        double baseY = player.getY() + player.getBbHeight() * 0.65D;
        double baseZ = player.getZ();
        int count = 16;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0D * i) / count;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            level.addParticle(lead, baseX + cos * 0.7D, baseY, baseZ + sin * 0.7D,
                    cos * 0.14D, 0.025D, sin * 0.14D);
            if ((i & 1) == 0) {
                level.addParticle(ParticleTypes.CLOUD, baseX + cos * 0.45D, baseY - 0.15D, baseZ + sin * 0.45D,
                        cos * 0.09D, 0.015D, sin * 0.09D);
            }
        }
    }

    private static void spawnWavefrontParticles(ClientLevel level, Vec3 origin, double radius, double maxRange,
                                                ScentTracking.Mode mode, long elapsed, boolean enhanced, boolean fullMoon) {
        if (radius < 0.8D) return;
        DustColorTransitionOptions lead = mode == ScentTracking.Mode.TARGET ? TARGET_WAVE_LEAD : WILD_WAVE_LEAD;
        DustColorTransitionOptions echo = mode == ScentTracking.Mode.TARGET ? TARGET_WAVE_ECHO : WILD_WAVE_ECHO;
        RandomSource random = level.random;

        int ringCount = Mth.clamp((int) (radius * 1.4D) + 12, 14, 52);
        double phase = (elapsed * 0.23D) % (Math.PI * 2.0D);
        double fadeEdge = maxRange > 0.0D ? Math.max(0.0D, 1.0D - (radius / maxRange) * 0.25D) : 1.0D;

        for (int i = 0; i < ringCount; i++) {
            double theta = phase + (Math.PI * 2.0D * i) / ringCount;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            double x = origin.x + cos * radius;
            double z = origin.z + sin * radius;
            double groundY = surfaceY(level, x, origin.y, z);
            double undulate = 0.22D + 0.24D * Math.sin(theta * 3.0D + elapsed * 0.18D);
            level.addParticle(lead, x, groundY + undulate, z,
                    cos * 0.04D * fadeEdge, 0.025D, sin * 0.04D * fadeEdge);

            if (i % 5 == 0) {
                double windY = groundY + 0.95D + random.nextDouble() * 0.65D;
                level.addParticle(echo, x, windY, z,
                        cos * 0.08D, 0.02D, sin * 0.08D);
            }
            if (i % 9 == 0) {
                level.addParticle(ParticleTypes.CLOUD, x, groundY + 0.45D, z,
                        cos * 0.05D, 0.012D, sin * 0.05D);
            }
            if (enhanced && i % 6 == 0) {
                Vec3 drift = new Vec3(cos * 0.09, 0.024, sin * 0.09);
                SkillParticles.mist(level, new Vec3(x, groundY + 0.16, z), drift,
                        i % 12 == 0 ? 0xC3E5F5 : 0x79AFAE, 0.85F, 0.50F, 20);
                level.addParticle(fullMoon ? ParticleTypes.END_ROD : ParticleTypes.POOF,
                        x + cos * 0.32, groundY + 0.26, z + sin * 0.32, cos * 0.06, 0.027, sin * 0.06);
            }
        }

        double echoRadius = radius - 4.2D;
        if (echoRadius > 1.2D) {
            int echoCount = Math.max(8, ringCount / 3);
            double echoPhase = -phase * 0.7D;
            for (int i = 0; i < echoCount; i++) {
                double theta = echoPhase + (Math.PI * 2.0D * i) / echoCount;
                double x = origin.x + Math.cos(theta) * echoRadius;
                double z = origin.z + Math.sin(theta) * echoRadius;
                double groundY = surfaceY(level, x, origin.y, z);
                level.addParticle(echo, x, groundY + 0.60D + random.nextDouble() * 0.45D, z,
                        0.0D, 0.03D, 0.0D);
            }
        }
    }

    static double surfaceY(ClientLevel level, double x, double referenceY, double z) {
        int bx = Mth.floor(x);
        int by = Mth.floor(referenceY);
        int bz = Mth.floor(z);
        SURFACE_POS.set(bx, by, bz);
        if (!level.hasChunkAt(SURFACE_POS)) {
            return referenceY + 0.2D;
        }
        if (!level.getBlockState(SURFACE_POS).getCollisionShape(level, SURFACE_POS).isEmpty()) {
            for (int dy = 1; dy <= 3; dy++) {
                SURFACE_POS.set(bx, by + dy, bz);
                if (level.getBlockState(SURFACE_POS).getCollisionShape(level, SURFACE_POS).isEmpty()) {
                    return by + dy + 0.08D;
                }
            }
            return referenceY + 0.35D;
        }
        for (int dy = 1; dy <= 3; dy++) {
            SURFACE_POS.set(bx, by - dy, bz);
            if (!level.getBlockState(SURFACE_POS).getCollisionShape(level, SURFACE_POS).isEmpty()) {
                return by - dy + 1.08D;
            }
        }
        return referenceY + 0.15D;
    }

    private static void spawnRevealBurst(ClientLevel level, LivingEntity target, int rgb, RandomSource random) {
        Vector3f color = toColorVector(rgb);
        DustColorTransitionOptions flash = new DustColorTransitionOptions(WHITE_FLASH, color, 1.65F);
        DustParticleOptions plume = new DustParticleOptions(color, 1.35F);

        double halfW = Math.max(0.42D, target.getBbWidth() * 0.72D);
        double height = Math.max(0.8D, target.getBbHeight());
        double cx = target.getX();
        double cy = target.getY() + height * 0.52D;
        double cz = target.getZ();

        int burstRing = 12;
        for (int i = 0; i < burstRing; i++) {
            double angle = (Math.PI * 2.0D * i) / burstRing;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double yJitter = (random.nextDouble() - 0.5D) * height * 0.55D;
            level.addParticle(flash, cx + cos * halfW, cy + yJitter, cz + sin * halfW,
                    cos * 0.09D, 0.045D, sin * 0.09D);
        }

        for (int i = 0; i < 4; i++) {
            double ox = (random.nextDouble() - 0.5D) * halfW;
            double oz = (random.nextDouble() - 0.5D) * halfW;
            level.addParticle(plume, cx + ox, target.getY() + height + 0.2D + i * 0.28D, cz + oz,
                    0.0D, 0.075D, 0.0D);
        }

        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            level.addParticle(ParticleTypes.END_ROD,
                    cx + Math.cos(angle) * halfW * 0.6D,
                    cy + random.nextDouble() * height * 0.4D,
                    cz + Math.sin(angle) * halfW * 0.6D,
                    Math.cos(angle) * 0.04D, 0.065D, Math.sin(angle) * 0.04D);
        }
    }

    private static void spawnScentWisp(ClientLevel level, LivingEntity target, int rgb, RandomSource random) {
        DustParticleOptions dust = new DustParticleOptions(toColorVector(rgb), 1.15F);
        double halfWidth = Math.max(0.3D, target.getBbWidth() * 0.55D);
        double height = Math.max(0.6D, target.getBbHeight());
        int count = 2;
        for (int i = 0; i < count; i++) {
            double x = target.getX() + (random.nextDouble() * 2.0D - 1.0D) * halfWidth;
            double y = target.getY() + height * (0.35D + random.nextDouble() * 0.65D);
            double z = target.getZ() + (random.nextDouble() * 2.0D - 1.0D) * halfWidth;
            level.addParticle(dust, x, y, z, 0.0D, 0.035D, 0.0D);
        }
    }

    private static void spawnQuarryWindThread(ClientLevel level, LocalPlayer player, LivingEntity quarry, RandomSource random) {
        Vec3 dir = quarry.position().subtract(player.position());
        double horizLen = Math.hypot(dir.x, dir.z);
        if (horizLen < 0.01D) return;
        double nx = dir.x / horizLen;
        double nz = dir.z / horizLen;
        double baseY = player.getY() + player.getBbHeight() * 0.65D;
        for (int i = 0; i < 2; i++) {
            double dist = 1.6D + i * 1.1D + random.nextDouble() * 0.45D;
            double sway = (random.nextDouble() - 0.5D) * 0.35D;
            double px = player.getX() + nx * dist - nz * sway;
            double pz = player.getZ() + nz * dist + nx * sway;
            double py = baseY + (random.nextDouble() - 0.5D) * 0.3D;
            level.addParticle(WIND_THREAD_CYAN, px, py, pz, nx * 0.14D, 0.015D, nz * 0.14D);
        }
    }

    private static Vector3f toColorVector(int rgb) {
        return new Vector3f(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F);
    }

    private ClientScentTracking() {}
}

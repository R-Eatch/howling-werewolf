package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.ability.ScentTracking;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.network.ScentTrackingPacket;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Comparator;
import java.util.List;

/** Client-only scent tracking input, glowing outline color provider, and ambient scent particles. */
public final class ClientScentTracking {
    private static final int PARTICLE_INTERVAL_TICKS = 4;
    private static final int MAX_PARTICLE_ENTITIES = 32;

    public static void onKeyPressed() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !data.hasAbility(WerewolfAbility.SCENT_TRACKING)) return;

        if (InputConstants.isKeyDown(minecraft.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(minecraft.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT)) {
            ClientPacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.CYCLE_MODE));
            return;
        }
        if (!data.isTransformed()) return;
        LivingEntity target = data.getScentMode() == ScentTracking.Mode.TARGET ? ScentTracking.aimedTarget(player) : null;
        ClientPacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.TRIGGER,
                target == null ? -1 : target.getId()));
    }

    public static void cycleModeFromUi() {
        ClientPacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.CYCLE_MODE));
    }

    public static void triggerFromUi() {
        ClientPacketDistributor.sendToServer(new ScentTrackingPacket(ScentTrackingPacket.Action.TRIGGER, -1));
    }

    /** Returns an RGB color for {@code entity} if the local player is actively scent-tracking it, else -1. */
    public static int glowColor(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || entity == null || entity == player) return -1;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (!ScentTracking.isActive(player, data)) return -1;
        return ScentTracking.classifyColor(player, entity, data);
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || (level.getGameTime() % PARTICLE_INTERVAL_TICKS) != 0L) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (!ScentTracking.isActive(player, data)) return;

        double range = ScentTracking.activeRange(data.getScentMode());
        AABB box = player.getBoundingBox().inflate(range);
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity != player && entity.isAlive() && !(entity instanceof ArmorStand));
        if (nearby.size() > MAX_PARTICLE_ENTITIES) {
            nearby.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)));
        }

        int emitted = 0;
        var random = level.getRandom();
        for (LivingEntity target : nearby) {
            int color = ScentTracking.classifyColor(player, target, data);
            if (color < 0) continue;
            spawnScentWisp(level, target, color, random);
            if (++emitted >= MAX_PARTICLE_ENTITIES) break;
        }
    }

    private static void spawnScentWisp(ClientLevel level, LivingEntity target, int rgb, net.minecraft.util.RandomSource random) {
        DustParticleOptions dust = new DustParticleOptions(rgb, 1.15F);
        double halfWidth = Math.max(0.3D, target.getBbWidth() * 0.55D);
        double height = Math.max(0.6D, target.getBbHeight());
        for (int i = 0; i < 2; i++) {
            double x = target.getX() + (random.nextDouble() * 2.0D - 1.0D) * halfWidth;
            double y = target.getY() + height * (0.35D + random.nextDouble() * 0.65D);
            double z = target.getZ() + (random.nextDouble() * 2.0D - 1.0D) * halfWidth;
            Minecraft.getInstance().particleEngine.createParticle(dust, x, y, z, 0.0D, 0.035D, 0.0D);
        }
    }

    private ClientScentTracking() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.combat;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.ModTags;
import com.howlingwerewolf.entity.AlphaMinionEntity;
import com.howlingwerewolf.entity.AlphaWerewolfEntity;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Alpha Werewolf intimidation aura: ordinary hostile mobs flee from transformed Alphas
 * (10 blocks for Werewolf/Quadruped, 16 blocks for Beast). Bosses, Hunters, fellow werewolves,
 * trial/siege mobs, and mobs matching #howlingwerewolf:alpha_fear_immune never flee.
 * Attacking a fleeing mob grants it 10 seconds of cornered defiance so farming stays smooth.
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class AlphaIntimidationService {
    public static final double NORMAL_RADIUS = 10.0D;
    public static final double BEAST_RADIUS = 16.0D;
    public static final float BOSS_HEALTH_EXEMPT_THRESHOLD = 50.0F;
    public static final int DEFIANCE_TICKS = 20 * 10;
    private static final int CUE_COOLDOWN_TICKS = 60;
    public static final String EXEMPT_TAG = "howlingwerewolf.fear_exempt";

    private static final Map<Mob, Long> DEFIANT_UNTIL = new WeakHashMap<>();
    private static final Map<Mob, Long> LAST_FEAR_CUE = new WeakHashMap<>();

    public static double radiusFor(WerewolfData data) {
        if (!data.hasDefeatedAlpha() || !data.isTransformed()) return 0.0D;
        if (HWConfig.SPEC.isLoaded()) {
            if (!HWConfig.ENABLE_ALPHA_INTIMIDATION.get()) return 0.0D;
            return data.isBeastMode()
                    ? HWConfig.BEAST_ALPHA_INTIMIDATION_RADIUS.get()
                    : HWConfig.ALPHA_INTIMIDATION_RADIUS.get();
        }
        return data.isBeastMode() ? BEAST_RADIUS : NORMAL_RADIUS;
    }

    public static boolean isAlphaAuraActive(ServerPlayer player, WerewolfData data) {
        return player.isAlive() && !player.isSpectator()
                && (!HWConfig.SPEC.isLoaded() || HWConfig.ENABLE_ALPHA_INTIMIDATION.get())
                && data.isWerewolf() && data.hasDefeatedAlpha()
                && data.isTransformed();
    }

    public static boolean isEligibleForFear(Mob mob) {
        if (mob == null || !mob.isAlive() || !(mob instanceof Enemy) || !(mob instanceof PathfinderMob)) return false;
        if (mob.getMaxHealth() >= BOSS_HEALTH_EXEMPT_THRESHOLD) return false;
        if (mob.entityTags().contains(EXEMPT_TAG)) return false;
        if (StageTrialEncounters.isTrialMob(mob)) return false;
        if (mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden
                || mob instanceof ElderGuardian || mob instanceof Ravager || mob instanceof Evoker) return false;
        if (mob instanceof HunterEntity || mob instanceof SettlementLeaderEntity
                || mob instanceof WerewolfEntity || mob instanceof TribeWerewolfEntity
                || mob instanceof AlphaWerewolfEntity || mob instanceof AlphaMinionEntity
                || mob instanceof WerewolfCompanionEntity) return false;
        return !HWConfig.isAlphaFearImmune(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()))
                && !mob.getType().builtInRegistryHolder().is(ModTags.ALPHA_FEAR_IMMUNE);
    }

    public static boolean isDefiant(Mob mob, long now) {
        return now < DEFIANT_UNTIL.getOrDefault(mob, 0L);
    }

    /** Called when an Alpha hits a mob: break fear for 10 seconds so it turns to fight back. */
    public static void onAlphaAttacked(ServerPlayer attacker, LivingEntity target) {
        if (!(target instanceof Mob mob) || !mob.isAlive()) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (isAlphaAuraActive(attacker, data) && isEligibleForFear(mob)) {
                DEFIANT_UNTIL.put(mob, mob.level().getGameTime() + DEFIANCE_TICKS);
            }
        });
    }

    public static void tick(ServerPlayer player, WerewolfData data) {
        if (player.tickCount % 5 != 0) return;
        if (!isAlphaAuraActive(player, data)) return;
        double radius = radiusFor(data);
        if (radius <= 0.0D) return;
        ServerLevel level = player.level();
        long now = level.getGameTime();
        AABB box = player.getBoundingBox().inflate(radius, 6.0D, radius);
        double speed = data.isBeastMode() ? 1.42D : 1.28D;
        Vec3 playerPos = player.position();
        for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, box, AlphaIntimidationService::isEligibleForFear)) {
            if (isDefiant(mob, now)) continue;
            if (mob.distanceToSqr(player) > radius * radius) continue;
            if (mob.getTarget() == player) mob.setTarget(null);
            if (mob.getLastHurtByMob() == player) mob.setLastHurtByMob(null);
            boolean walkingTowardAlpha = false;
            var currentPath = mob.getNavigation().getPath();
            if (currentPath != null && !currentPath.isDone()) {
                var targetNode = currentPath.getTarget();
                double targetDistSq = playerPos.distanceToSqr(targetNode.getX() + 0.5D, targetNode.getY(), targetNode.getZ() + 0.5D);
                if (targetDistSq < mob.distanceToSqr(player)) {
                    walkingTowardAlpha = true;
                }
            }
            if (mob.getNavigation().isDone() || player.tickCount % 10 == 0 || walkingTowardAlpha) {
                Vec3 escape = DefaultRandomPos.getPosAway(mob, 12, 5, playerPos);
                if (escape != null && escape.distanceToSqr(playerPos) > mob.distanceToSqr(player)) {
                    mob.getNavigation().moveTo(escape.x, escape.y, escape.z, speed);
                }
            }
            Long lastCue = LAST_FEAR_CUE.get(mob);
            if (lastCue == null || now < lastCue || now - lastCue >= CUE_COOLDOWN_TICKS) {
                LAST_FEAR_CUE.put(mob, now);
                level.sendParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + mob.getBbHeight() + 0.25D,
                        mob.getZ(), 5, 0.2D, 0.15D, 0.2D, 0.02D);
                level.playSound(null, mob.blockPosition(), SoundEvents.SILVERFISH_AMBIENT,
                        SoundSource.HOSTILE, 0.35F, 1.55F);
            }
        }
    }

    @SubscribeEvent
    public static void preventRetarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (!(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) return;
        if (!isEligibleForFear(mob)) return;
        if (isDefiant(mob, mob.level().getGameTime())) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!isAlphaAuraActive(player, data)) return;
            double radius = radiusFor(data) + 2.0D;
            if (mob.distanceToSqr(player) <= radius * radius) {
                event.setNewAboutToBeSetTarget(null);
            }
        });
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        DEFIANT_UNTIL.clear();
        LAST_FEAR_CUE.clear();
    }

    private AlphaIntimidationService() {}
}

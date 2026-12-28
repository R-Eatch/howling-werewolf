/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

final class SilverSnareAbility {
    private SilverSnareAbility() {}

    private static final DustParticleOptions SNARE_THROW_DUST = new DustParticleOptions(new Vector3f(0.56F, 0.92F, 0.96F), 0.95F);
    private static final DustParticleOptions SNARE_WOLFSBANE_DUST = new DustParticleOptions(new Vector3f(0.68F, 0.44F, 0.96F), 0.85F);

    private record PendingSnareThrow(ServerLevel level, UUID casterId, Vec3 start, Vec3 impact,
                                     HunterSkillRules.SnareStats stats, long launchTick, int flightTicks) {}
    private record SnareZone(long id, ServerLevel level, Vec3 center, UUID casterId, long expiresAt, HunterSkillRules.SnareStats stats) {
        boolean contains(LivingEntity target) {
            return HunterAbilityService.isInsideSnareCylinder(center, stats.radius(), target);
        }
    }
    private record AntiHeal(long until, float reduction) {}
    private static long nextSnareId = 1L;
    private static final List<PendingSnareThrow> PENDING_SNARE_THROWS = new ArrayList<>();
    private static final List<SnareZone> SNARE_ZONES = new ArrayList<>();
    private static final Map<LivingEntity, Map<Long, AntiHeal>> ANTI_HEAL = new WeakHashMap<>();

    static void clear() {
        PENDING_SNARE_THROWS.clear();
        SNARE_ZONES.clear();
        ANTI_HEAL.clear();
    }

    static void cancel(UUID id) {
        PENDING_SNARE_THROWS.removeIf(t -> id.equals(t.casterId));
        SNARE_ZONES.removeIf(z -> id.equals(z.casterId));
        // Previously applied anti-heal and debuffs retain their own short expiry.
    }

    static void clearVisuals(ServerPlayer player) {
        HunterNetwork.sendWorldVisual(player.serverLevel(), player.blockPosition(), new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.CLEAR_SNARES, player.position(), player.position(), 0, 0, 0, 0));
    }

    /** Returns how many active deployed Silver Snare zones currently belong to {@code casterId}. */
    public static int activeSnareCount(UUID casterId) {
        if (casterId == null) return 0;
        int count = 0;
        for (SnareZone zone : SNARE_ZONES) {
            if (casterId.equals(zone.casterId)) count++;
        }
        return count;
    }

    /** Returns how many Silver Snare throws are currently arcing mid-air for {@code casterId}. */
    public static int pendingSnareThrowCount(UUID casterId) {
        if (casterId == null) return 0;
        int count = 0;
        for (PendingSnareThrow thr : PENDING_SNARE_THROWS) {
            if (casterId.equals(thr.casterId)) count++;
        }
        return count;
    }

    static void cast(ServerPlayer player, HunterData data, long now,
                                        @org.jetbrains.annotations.Nullable Vec3 requestedTarget) {
        HunterSkillRules.SnareStats stats = HunterSkillRules.snare(data.getSkillLevel(HunterSkill.SILVER_SNARE));
        data.startSnare(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.SILVER_SNARE);
        ServerLevel level = player.serverLevel();
        Vec3 start = SnareTargeting.throwStart(player);
        Vec3 impact = SnareTargeting.resolveServerTarget(player, requestedTarget);
        int flightTicks = SnareTargeting.flightTicks(start, impact);
        double radius = stats.radius();
        int snareDur = stats.durationTicks();

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 0.9F, 1.15F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.65F);
        level.sendParticles(SNARE_THROW_DUST, start.x, start.y, start.z, 6, 0.12, 0.12, 0.12, 0.02);

        PENDING_SNARE_THROWS.add(new PendingSnareThrow(level, player.getUUID(), start, impact, stats, now, flightTicks));
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.SILVER_SNARE_ZONE,
                start, impact, (float) radius, data.getTierLevel(), stats.level(), flightTicks + snareDur));
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.snare_cast")
                .withStyle(ChatFormatting.DARK_AQUA), true);
    }

    private static void deploySnareZone(PendingSnareThrow thr, long now) {
        ServerLevel level = thr.level;
        Vec3 impact = thr.impact;
        double radius = thr.stats.radius();
        int snareDur = thr.stats.durationTicks();

        for (int i = 0; i < 6; i++) {
            double a = i * (Mth.TWO_PI / 6.0D);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    impact.x + Math.cos(a) * radius, impact.y + 0.3D, impact.z + Math.sin(a) * radius,
                    3, 0.05, 0.45, 0.05, 0.02);
        }
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 1.0F, 1.25F);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.1F, 1.4F);

        int casterZones = 0;
        int oldestIdx = -1;
        for (int i = 0; i < SNARE_ZONES.size(); i++) {
            if (SNARE_ZONES.get(i).casterId.equals(thr.casterId)) {
                if (oldestIdx < 0) oldestIdx = i;
                casterZones++;
            }
        }
        if (casterZones >= HunterAbilityService.MAX_ACTIVE_SNARES_PER_CASTER && oldestIdx >= 0) {
            SNARE_ZONES.remove(oldestIdx);
        }
        SNARE_ZONES.add(new SnareZone(nextSnareId++, level, impact, thr.casterId, now + snareDur, thr.stats));
    }

    /** Highest Snare vulnerability bonus affecting {@code target} (0.08 / 0.12 / 0.15 by skill level). */
    public static float snareVulnerabilityBonus(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return 0.0F;
        if (SNARE_ZONES.isEmpty()) return 0.0F;
        float best = 0.0F;
        for (SnareZone zone : SNARE_ZONES) {
            if (zone.level == level
                    && HunterAbilityService.canAffectTarget(level, zone.casterId, target)
                    && zone.contains(target)) {
                best = Math.max(best, zone.stats.damageVulnerability());
            }
        }
        return best;
    }

    static void tick(ServerTickEvent.Post event) {
        // 2b. Advance in-flight Silver Snare parabolic throws and deploy ground zones upon landing.
        if (!PENDING_SNARE_THROWS.isEmpty()) {
            Iterator<PendingSnareThrow> thrIt = PENDING_SNARE_THROWS.iterator();
            while (thrIt.hasNext()) {
                PendingSnareThrow thr = thrIt.next();
                ServerPlayer caster = thr.level.getServer().getPlayerList().getPlayer(thr.casterId);
                if (!HunterApi.canParticipate(caster) || caster.level() != thr.level || !HunterApi.isHunter(caster)) {
                    thrIt.remove();
                    continue;
                }
                long now = thr.level.getGameTime();
                long elapsed = now - thr.launchTick;
                if (elapsed >= thr.flightTicks) {
                    thrIt.remove();
                    deploySnareZone(thr, now);
                } else if (elapsed > 0) {
                    double t = (double) elapsed / thr.flightTicks;
                    Vec3 pos = SnareTargeting.arcPoint(thr.start, thr.impact, t);
                    thr.level.sendParticles(SNARE_THROW_DUST, pos.x, pos.y, pos.z, 2, 0.05, 0.05, 0.05, 0.01);
                    thr.level.sendParticles(SNARE_WOLFSBANE_DUST, pos.x, pos.y, pos.z, 1, 0.08, 0.08, 0.08, 0.01);
                }
            }
        }

        // 3. Tick active Silver Snare zones and prune expired per-zone anti-heal entries.
        if (!ANTI_HEAL.isEmpty() && event.getServer().getTickCount() % 40 == 0) {
            Iterator<Map.Entry<LivingEntity, Map<Long, AntiHeal>>> ahIt = ANTI_HEAL.entrySet().iterator();
            while (ahIt.hasNext()) {
                var entry = ahIt.next();
                LivingEntity target = entry.getKey();
                if (target == null || !target.isAlive() || target.isRemoved()) {
                    ahIt.remove();
                    continue;
                }
                long targetNow = target.level().getGameTime();
                entry.getValue().entrySet().removeIf(e -> targetNow >= e.getValue().until);
                if (entry.getValue().isEmpty()) ahIt.remove();
            }
        }
        if (SNARE_ZONES.isEmpty()) return;
        Iterator<SnareZone> it = SNARE_ZONES.iterator();
        while (it.hasNext()) {
            SnareZone zone = it.next();
            long now = zone.level.getGameTime();
            if (now >= zone.expiresAt) {
                it.remove();
                continue;
            }
            double r = zone.stats.radius();
            if (now % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double a = (i * Mth.TWO_PI / 12.0D) + now * 0.05D;
                    double px = zone.center.x + Math.cos(a) * r;
                    double pz = zone.center.z + Math.sin(a) * r;
                    zone.level.sendParticles(ParticleTypes.END_ROD, px, zone.center.y + 0.2D, pz, 1, 0, 0, 0, 0);
                }
                zone.level.sendParticles(ParticleTypes.SNEEZE, zone.center.x, zone.center.y + 0.4D, zone.center.z,
                        4, r * 0.45D, 0.25D, r * 0.45D, 0.01D);
            }
            if (now % 5 == 0) {
                // Coarse AABB pre-filter followed by the exact horizontal cylinder + +/-3Y check (P2-04).
                AABB box = new AABB(zone.center, zone.center).inflate(r + 1.0D, HunterAbilityService.SNARE_VERTICAL_HALF_HEIGHT + 1.0D, r + 1.0D);
                for (LivingEntity victim : zone.level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> HunterAbilityService.canAffectTarget(zone.level, zone.casterId, e) && zone.contains(e))) {
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, zone.stats.slowAmplifier(), false, true));
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 25, zone.stats.weaknessAmplifier(), false, true));
                    // Track anti-heal per SnareZone ID so a weaker snare never extends an expired stronger snare (P2-05).
                    ANTI_HEAL.computeIfAbsent(victim, ignored -> new HashMap<>())
                            .put(zone.id, new AntiHeal(now + 25L, zone.stats.healReduction()));
                    Vec3 vel = victim.getDeltaMovement();
                    if (vel.y > 0.1D || vel.horizontalDistanceSqr() > 0.12D) {
                        victim.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, -0.15D), vel.z * 0.25D);
                        victim.hurtMarked = true;
                    }
                }
            }
        }
    }

    /** Returns the highest unexpired anti-heal reduction currently active on {@code entity}, pruning expired sources. */
    public static float activeAntiHealReduction(LivingEntity entity) {
        if (entity == null) return 0.0F;
        Map<Long, AntiHeal> sources = ANTI_HEAL.get(entity);
        if (sources == null || sources.isEmpty()) return 0.0F;
        long now = entity.level().getGameTime();
        float maxReduction = 0.0F;
        Iterator<Map.Entry<Long, AntiHeal>> it = sources.entrySet().iterator();
        while (it.hasNext()) {
            AntiHeal ah = it.next().getValue();
            if (now >= ah.until) {
                it.remove();
            } else if (ah.reduction > maxReduction) {
                maxReduction = ah.reduction;
            }
        }
        if (sources.isEmpty()) ANTI_HEAL.remove(entity);
        return maxReduction;
    }

}

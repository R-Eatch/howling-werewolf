/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Authoritative combat & runtime logic for the three tactical Silver-Oath Hunter abilities:
 * 1. Hawkeye (Tier 1): 32-block highlight + next 4 silver hits pierce 50% armor/enchant/effect/werewolf DR & +20% damage
 * 2. Silver Snare (Tier 2): 4.5-block silver-wolfsbane trap zone for 8s (only affects enemies/werewolves — never caster/villagers)
 * 3. Moon Judgment (Tier 3): 20s cleanse + orbiting silver motes + deferred i-frame-safe 3-stack Silver Etch detonation
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterAbilityService {
    private static final double HAWKEYE_RANGE = 32.0D;
    private static final double SNARE_CAST_RANGE = 18.0D;
    private static final double SNARE_RADIUS = 4.5D;

    private record SnareZone(ServerLevel level, Vec3 center, UUID casterId, long expiresAt) {}
    private record PendingBurst(ServerLevel level, UUID attackerId, UUID targetId, float damage) {}

    private static final List<SnareZone> SNARE_ZONES = new ArrayList<>();
    private static final List<PendingBurst> PENDING_BURSTS = new ArrayList<>();
    private static final Map<LivingEntity, Long> ANTI_HEAL_UNTIL = new WeakHashMap<>();
    private static final Map<LivingEntity, Integer> SILVER_ETCH_STACKS = new WeakHashMap<>();
    private static final Map<DamageContainer, Boolean> HAWKEYE_CONTAINERS = new IdentityHashMap<>();
    private static final ThreadLocal<Boolean> APPLYING_JUDGMENT_BURST = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static boolean isApplyingJudgmentBurst() {
        return Boolean.TRUE.equals(APPLYING_JUDGMENT_BURST.get());
    }

    /** Consumed by WerewolfDamageEvents to halve natural DR (preserving Lv.20 Beast 100% immunity). */
    public static boolean isHawkeyePiercing(DamageContainer container) {
        return container != null && Boolean.TRUE.equals(HAWKEYE_CONTAINERS.get(container));
    }

    public static void cast(ServerPlayer player, HunterSkill skill) {
        cast(player, skill, null);
    }

    public static void cast(ServerPlayer player, HunterSkill skill, @org.jetbrains.annotations.Nullable Vec3 targetPos) {
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || !data.isHunter() || !data.hunterPathEnabled()) return;
        if (!data.hasSkill(skill)) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.skill_locked",
                    skill.requiredTier()).withStyle(ChatFormatting.RED));
            return;
        }
        long now = player.level().getGameTime();
        long cdEnd = data.cooldownEnd(skill);
        if (!data.isNoCooldown() && now < cdEnd) {
            int secs = (int) Math.ceil((cdEnd - now) / 20.0D);
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_cooldown", secs)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }

        switch (skill) {
            case HAWKEYE -> castHawkeye(player, data, now);
            case SILVER_SNARE -> castSilverSnare(player, data, now, targetPos);
            case MOON_JUDGMENT -> castMoonJudgment(player, data, now);
        }
        HunterNetwork.sync(player, data);
    }

    private static void castHawkeye(ServerPlayer player, HunterData data, long now) {
        data.startHawkeye(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.HAWKEYE);
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.HAWKEYE_PULSE,
                player.position(), player.getLookAngle(), (float) HAWKEYE_RANGE, data.getTierLevel(), 0, 18));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.35F);

        // 360-degree crisp silver-cyan scouting ring around the hunter.
        for (int i = 0; i < 24; i++) {
            double a = i * (Mth.TWO_PI / 24.0D);
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + Math.cos(a) * 1.8D, player.getY() + 0.35D, player.getZ() + Math.sin(a) * 1.8D,
                    1, Math.cos(a) * 0.15D, 0.02D, Math.sin(a) * 0.15D, 0.08D);
        }

        AABB box = player.getBoundingBox().inflate(HAWKEYE_RANGE);
        int marked = 0;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && (e instanceof Enemy || SettlementCombat.isWerewolf(e)))) {
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, HunterSkill.HAWKEYE.durationTicks(), 0, false, false));
            level.sendParticles(ParticleTypes.GLOW, entity.getX(), entity.getY() + entity.getBbHeight() * 0.7,
                    entity.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
            marked++;
        }
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.hawkeye_cast", marked)
                .withStyle(ChatFormatting.AQUA), true);
    }

    private static void castSilverSnare(ServerPlayer player, HunterData data, long now,
                                        @org.jetbrains.annotations.Nullable Vec3 requestedTarget) {
        data.startSnare(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.SILVER_SNARE);
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 impact = SnareTargeting.resolveServerTarget(player, requestedTarget);

        for (int i = 1; i <= 12; i++) {
            Vec3 p = eye.lerp(impact, i / 12.0D);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        // Impact hexagonal burst.
        for (int i = 0; i < 6; i++) {
            double a = i * (Mth.TWO_PI / 6.0D);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    impact.x + Math.cos(a) * SNARE_RADIUS, impact.y + 0.3D, impact.z + Math.sin(a) * SNARE_RADIUS,
                    3, 0.05, 0.45, 0.05, 0.02);
        }
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 1.0F, 1.25F);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.1F, 1.4F);
        int snareDur = HunterSkill.SILVER_SNARE.durationTicks();
        SNARE_ZONES.add(new SnareZone(level, impact, player.getUUID(), now + snareDur));
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.SILVER_SNARE_ZONE,
                eye.add(player.getLookAngle().scale(0.6)), impact, (float) SNARE_RADIUS, data.getTierLevel(), 0, snareDur));
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.snare_cast")
                .withStyle(ChatFormatting.DARK_AQUA), true);
    }

    private static void castMoonJudgment(ServerPlayer player, HunterData data, long now) {
        data.startJudgment(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.MOON_JUDGMENT);
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.MOON_JUDGMENT_CAST,
                player.position(), player.getLookAngle(), 6.5F, data.getTierLevel(), 0, 36));
        ServerLevel level = player.serverLevel();

        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.WITHER);
        player.removeEffect(MobEffects.DARKNESS);
        int dur = HunterSkill.MOON_JUDGMENT.durationTicks();
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 0, false, true, true));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, dur, 0, false, true, true));

        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 1.35F);
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9F, 1.5F);
        for (int i = 0; i < 24; i++) {
            double a = i * (Mth.TWO_PI / 24.0D);
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + Math.cos(a) * 1.4D, player.getY() + 0.9D, player.getZ() + Math.sin(a) * 1.4D,
                    1, 0, 0.35D, 0, 0.04D);
        }
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.judgment_cast")
                .withStyle(ChatFormatting.GOLD), true);
    }

    /** Only enemies or werewolves (and never the caster) suffer Snare vulnerability. */
    public static boolean isAffectedBySnare(LivingEntity target) {
        if (!(target instanceof Enemy || SettlementCombat.isWerewolf(target))) return false;
        for (SnareZone zone : SNARE_ZONES) {
            if (zone.level == target.level()
                    && !target.getUUID().equals(zone.casterId)
                    && target.position().distanceToSqr(zone.center) <= SNARE_RADIUS * SNARE_RADIUS) {
                return true;
            }
        }
        return false;
    }

    /** Subtle orbiting silver motes while Moon Judgment is active. */
    @SubscribeEvent
    public static void tickJudgmentAura(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 6 != 0) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || !data.isJudgmentActive(player.level().getGameTime())) return;
        double baseAngle = player.tickCount * 0.25D;
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 3; i++) {
            double a = baseAngle + i * (Mth.TWO_PI / 3.0D);
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + Math.cos(a) * 0.85D, player.getY() + 1.15D + Math.sin(a * 2) * 0.15D,
                    player.getZ() + Math.sin(a) * 0.85D, 1, 0, 0, 0, 0);
        }
    }

    @SubscribeEvent
    public static void tickSnareAndPendingBursts(ServerTickEvent.Post event) {
        // 1. Flush deferred Silver Etch detonations cleanly outside LivingDamageEvent.Post and vanilla i-frames.
        if (!PENDING_BURSTS.isEmpty()) {
            List<PendingBurst> batch = new ArrayList<>(PENDING_BURSTS);
            PENDING_BURSTS.clear();
            for (PendingBurst burst : batch) {
                Entity targetEntity = burst.level.getEntity(burst.targetId);
                if (!(targetEntity instanceof LivingEntity target) || !target.isAlive()) continue;
                ServerPlayer attacker = burst.level.getServer().getPlayerList().getPlayer(burst.attackerId);
                DamageSource src = attacker != null
                        ? burst.level.damageSources().indirectMagic(attacker, attacker)
                        : burst.level.damageSources().magic();
                int savedInvuln = target.invulnerableTime;
                target.invulnerableTime = 0;
                APPLYING_JUDGMENT_BURST.set(Boolean.TRUE);
                try {
                    WerewolfDamageEvents.applyDamage(target, src, burst.damage);
                } finally {
                    APPLYING_JUDGMENT_BURST.remove();
                    if (target.isAlive() && target.invulnerableTime < savedInvuln) {
                        target.invulnerableTime = savedInvuln;
                    }
                }
            }
        }
        HAWKEYE_CONTAINERS.clear();

        // 2. Tick active Silver Snare zones.
        if (SNARE_ZONES.isEmpty()) return;
        Iterator<SnareZone> it = SNARE_ZONES.iterator();
        while (it.hasNext()) {
            SnareZone zone = it.next();
            long now = zone.level.getGameTime();
            if (now >= zone.expiresAt) {
                it.remove();
                continue;
            }
            if (now % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double a = (i * Mth.TWO_PI / 12.0D) + now * 0.05D;
                    double px = zone.center.x + Math.cos(a) * SNARE_RADIUS;
                    double pz = zone.center.z + Math.sin(a) * SNARE_RADIUS;
                    zone.level.sendParticles(ParticleTypes.END_ROD, px, zone.center.y + 0.2D, pz, 1, 0, 0, 0, 0);
                }
                zone.level.sendParticles(ParticleTypes.SNEEZE, zone.center.x, zone.center.y + 0.4D, zone.center.z,
                        4, SNARE_RADIUS * 0.45D, 0.25D, SNARE_RADIUS * 0.45D, 0.01D);
            }
            if (now % 5 == 0) {
                AABB box = new AABB(zone.center, zone.center).inflate(SNARE_RADIUS, 3.0D, SNARE_RADIUS);
                for (LivingEntity victim : zone.level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e.isAlive() && !e.getUUID().equals(zone.casterId)
                                && (e instanceof Enemy || SettlementCombat.isWerewolf(e)))) {
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 2, false, true));
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 25, 1, false, true));
                    ANTI_HEAL_UNTIL.put(victim, now + 25);
                    Vec3 vel = victim.getDeltaMovement();
                    if (vel.y > 0.1D || vel.horizontalDistanceSqr() > 0.12D) {
                        victim.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, -0.15D), vel.z * 0.25D);
                        victim.hurtMarked = true;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void blockSnareHealing(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        if (entity.level().getGameTime() < ANTI_HEAL_UNTIL.getOrDefault(entity, 0L)) {
            event.setCanceled(true);
        }
    }

    /** Applies Hawkeye 50% real armor/enchant/effect pierce + 20% boost & Snare +20% enemy vulnerability. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void applySkillDamageModifiers(LivingDamageEvent.Pre event) {
        if (isApplyingJudgmentBurst()) return;
        LivingEntity target = event.getEntity();
        float dmg = event.getNewDamage();
        if (dmg <= 0.0F) return;

        if (isAffectedBySnare(target)) {
            dmg *= 1.20F;
        }

        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker) {
            HunterData hunter = HunterApi.get(attacker).orElse(null);
            if (hunter != null && hunter.isHunter() && usesValidHunterWeapon(attacker, source)) {
                long now = attacker.level().getGameTime();
                if (hunter.consumeHawkeyeCharge(now)) {
                    DamageContainer container = event.getContainer();
                    HAWKEYE_CONTAINERS.put(container, Boolean.TRUE);
                    float vanillaReduced = container.getReduction(DamageContainer.Reduction.ARMOR)
                            + container.getReduction(DamageContainer.Reduction.ENCHANTMENTS)
                            + container.getReduction(DamageContainer.Reduction.MOB_EFFECTS);
                    dmg = (dmg + vanillaReduced * 0.50F) * 1.20F;
                    attacker.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            target.getX(), target.getY() + target.getBbHeight() * 0.65, target.getZ(),
                            12, 0.3, 0.3, 0.3, 0.1);
                    HunterNetwork.syncToSelf(attacker, hunter);
                }
            }
        }
        event.setNewDamage(dmg);
    }

    /** Accumulates Moon Judgment Silver-Etch stacks and schedules clean 3-stack detonation. */
    @SubscribeEvent
    public static void applyMoonJudgmentStacks(LivingDamageEvent.Post event) {
        if (isApplyingJudgmentBurst()) return;
        if (event.getNewDamage() <= 0.0F) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker)) return;
        LivingEntity target = event.getEntity();
        if (!target.isAlive()) return;
        HunterData hunter = HunterApi.get(attacker).orElse(null);
        if (hunter == null || !hunter.isJudgmentActive(attacker.level().getGameTime())) return;
        if (!usesValidHunterWeapon(attacker, source)) return;

        ServerLevel level = attacker.serverLevel();
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 6, 0.35, 0.35, 0.35, 0.06);
        int stacks = SILVER_ETCH_STACKS.getOrDefault(target, 0) + 1;
        if (stacks >= 3) {
            SILVER_ETCH_STACKS.remove(target);
            boolean wolf = SettlementCombat.isWerewolf(target);
            float burst = wolf
                    ? Math.min(35.0F, Math.max(12.0F, target.getMaxHealth() * 0.08F))
                    : Math.min(25.0F, Math.max(10.0F, target.getMaxHealth() * 0.05F));
            PENDING_BURSTS.add(new PendingBurst(level, attacker.getUUID(), target.getUUID(), burst));
            Vec3 detCenter = target.position().add(0, target.getBbHeight() * 0.55, 0);
            HunterNetwork.sendVisual(attacker, new HunterSkillVisualPacket(
                    attacker.getId(), HunterSkillVisualPacket.Kind.JUDGMENT_DETONATE,
                    detCenter, attacker.getLookAngle(), 2.8F, hunter.getTierLevel(), 2, 16));
            level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.75F, 1.55F);
            level.sendParticles(ParticleTypes.FLASH, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(), 1, 0, 0, 0, 0);
            // Silver cross-slash detonation particles.
            for (int i = -4; i <= 4; i++) {
                double d = i * 0.22D;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + d, target.getY() + target.getBbHeight() * 0.5 + d,
                        target.getZ(), 1, 0, 0, 0, 0.02);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + d, target.getY() + target.getBbHeight() * 0.5 - d,
                        target.getZ(), 1, 0, 0, 0, 0.02);
            }
        } else {
            SILVER_ETCH_STACKS.put(target, stacks);
        }
    }

    private static boolean usesValidHunterWeapon(ServerPlayer attacker, DamageSource source) {
        boolean crossbow = HunterCrossbowItem.firedArrow(source);
        ItemStack weapon = crossbow && source.getDirectEntity() instanceof AbstractArrow arrow
                ? arrow.getWeaponItem() : attacker.getMainHandItem();
        if (weapon == null || weapon.isEmpty()) return false;
        HunterGearKind kind = HunterGearKind.of(weapon);
        if (kind == HunterGearKind.SWORD) {
            if (!source.is(DamageTypes.PLAYER_ATTACK) || crossbow) return false;
        } else if (kind == HunterGearKind.CROSSBOW) {
            if (!crossbow) return false;
        } else {
            return false;
        }
        return HunterApi.canUseEquipmentTier(attacker, HunterForgeRules.getTier(weapon));
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SNARE_ZONES.clear();
        PENDING_BURSTS.clear();
        ANTI_HEAL_UNTIL.clear();
        SILVER_ETCH_STACKS.clear();
        HAWKEYE_CONTAINERS.clear();
    }

    private HunterAbilityService() {}
}

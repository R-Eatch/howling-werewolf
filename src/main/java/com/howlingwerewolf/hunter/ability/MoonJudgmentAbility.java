/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.identity.SkillEffects;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

final class MoonJudgmentAbility {
    private MoonJudgmentAbility() {}

    private static final int SILVER_ETCH_DURATION_TICKS = HunterAbilityService.SILVER_ETCH_DURATION_TICKS; // 10 seconds
    private static final DustParticleOptions ETCH_DUST_1 = new DustParticleOptions(new Vector3f(0.56F, 0.90F, 1.00F), 0.90F);
    private static final DustParticleOptions ETCH_DUST_2 = new DustParticleOptions(new Vector3f(1.00F, 0.84F, 0.35F), 1.12F);
    private record PendingBurst(ServerLevel level, UUID attackerId, UUID targetId, float damage) {}
    private record EtchState(ServerLevel level, int stacks, long expiresAt) {}
    private static final List<PendingBurst> PENDING_BURSTS = new ArrayList<>();
    private static final Map<LivingEntity, EtchState> SILVER_ETCH_STACKS = new WeakHashMap<>();
    private static final ThreadLocal<DamageSource> APPLYING_JUDGMENT_BURST = new ThreadLocal<>();

    static void clear() {
        PENDING_BURSTS.clear();
        SILVER_ETCH_STACKS.clear();
    }

    static void cancel(UUID casterId) { PENDING_BURSTS.removeIf(b -> casterId.equals(b.attackerId)); }

    /** Returns the active, unexpired Silver Etch stack count (0..2) currently marked on {@code target}. */
    public static int activeEtchStacks(LivingEntity target) {
        if (target == null) return 0;
        EtchState st = SILVER_ETCH_STACKS.get(target);
        if (st == null || target.level() != st.level || st.level.getGameTime() >= st.expiresAt) return 0;
        return st.stacks;
    }

    public static boolean isApplyingJudgmentBurst() {
        return APPLYING_JUDGMENT_BURST.get() != null;
    }

    public static boolean isJudgmentBurst(DamageSource source) {
        return source == APPLYING_JUDGMENT_BURST.get();
    }

    /**
     * Counter-Werewolf & Counter-Beast Aegis during active Moon Judgment:
     * - Werewolf non-Void damage: 20% / 28% / 35% reduction
     * - Werewolf Beast Void (FELL_OUT_OF_WORLD) damage: 30% / 42% / 55% reduction
     */
    public static float applyMoonJudgmentAegis(ServerPlayer hunterPlayer, HunterData hunter,
                                               DamageSource source, float damage) {
        if (damage <= 0.0F || hunterPlayer == null || hunter == null
                || !hunter.isJudgmentActive(hunterPlayer.level().getGameTime())) {
            return damage;
        }
        if (!Identity.exposedWolf(source.getEntity())) {
            return damage;
        }
        HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(hunter.getSkillLevel(HunterSkill.MOON_JUDGMENT));
        float dr = source.is(DamageTypes.FELL_OUT_OF_WORLD) ? stats.beastVoidDr() : stats.werewolfDr();
        return damage * Math.max(0.0F, 1.0F - dr);
    }

    static void cast(ServerPlayer player, HunterData data, long now) {
        HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(data.getSkillLevel(HunterSkill.MOON_JUDGMENT));
        data.startJudgment(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.MOON_JUDGMENT);
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.MOON_JUDGMENT_CAST,
                player.position(), player.getLookAngle(), 6.5F, data.getTierLevel(), stats.level(), 36));
        ServerLevel level = player.serverLevel();

        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.WITHER);
        player.removeEffect(MobEffects.DARKNESS);
        int dur = stats.durationTicks();
        SkillEffects.add(player, SkillEffects.Path.HUNTER, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, stats.speedAmplifier(), false, true, true));
        SkillEffects.add(player, SkillEffects.Path.HUNTER, new MobEffectInstance(MobEffects.DIG_SPEED, dur, 0, false, true, true));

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

    /** Subtle orbiting silver motes while Moon Judgment is active. */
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

    static void tick() {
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
                var accessor = (com.howlingwerewolf.mixin.LivingEntityAccessor) target;
                float savedLastHurt = accessor.howlingwerewolf$getLastHurt();
                target.invulnerableTime = 0;
                DamageSource prev = APPLYING_JUDGMENT_BURST.get();
                APPLYING_JUDGMENT_BURST.set(src);
                try {
                    WerewolfDamageEvents.applyDamage(target, src, burst.damage);
                } finally {
                    if (prev == null) APPLYING_JUDGMENT_BURST.remove();
                    else APPLYING_JUDGMENT_BURST.set(prev);
                    if (target.isAlive()) {
                        accessor.howlingwerewolf$setLastHurt(Math.max(savedLastHurt, accessor.howlingwerewolf$getLastHurt()));
                        if (target.invulnerableTime < savedInvuln) {
                            target.invulnerableTime = savedInvuln;
                        }
                    }
                }
            }
        }
        HawkeyeAbility.clear();

        // 2. Expire and render visible orbiting Silver Etch marks (10s lifetime, shared across Hunters).
        if (!SILVER_ETCH_STACKS.isEmpty()) {
            Iterator<Map.Entry<LivingEntity, EtchState>> etchIt = SILVER_ETCH_STACKS.entrySet().iterator();
            while (etchIt.hasNext()) {
                var entry = etchIt.next();
                LivingEntity marked = entry.getKey();
                EtchState st = entry.getValue();
                if (marked == null || !marked.isAlive() || marked.isRemoved() || marked.level() != st.level) {
                    etchIt.remove();
                    continue;
                }
                long now = st.level.getGameTime();
                if (now >= st.expiresAt) {
                    etchIt.remove();
                    continue;
                }
                long remaining = st.expiresAt - now;
                long cadence = remaining < 40L ? 8L : 4L;
                if (now % cadence == 0L) {
                    renderSilverEtchVfx(st.level, marked, st.stacks, now);
                }
            }
        }
    }

    /** Accumulates Moon Judgment Silver-Etch stacks and schedules clean 3-stack detonation + self-heal. */
    public static void applyMoonJudgmentStacks(LivingDamageEvent.Post event) {
        if (isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        if (event.getNewDamage() <= 0.0F) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker)) return;
        LivingEntity target = event.getEntity();
        if (!target.isAlive() || target == attacker || !HunterApi.canParticipate(attacker)) return;
        HunterData hunter = HunterApi.get(attacker).orElse(null);
        if (hunter == null || !hunter.isJudgmentActive(attacker.level().getGameTime())) return;
        if (!HunterAbilityService.usesValidHunterWeapon(attacker, source)) return;

        ServerLevel level = attacker.serverLevel();
        long now = level.getGameTime();
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 6, 0.35, 0.35, 0.35, 0.06);
        EtchState prevState = SILVER_ETCH_STACKS.get(target);
        int existing = (prevState != null && prevState.level == level && now < prevState.expiresAt) ? prevState.stacks : 0;
        int stacks = existing + 1;
        if (stacks >= 3) {
            SILVER_ETCH_STACKS.remove(target);
            HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(hunter.getSkillLevel(HunterSkill.MOON_JUDGMENT));
            boolean wolf = Identity.exposedWolf(target);
            float burst = wolf
                    ? Math.min(stats.wolfMaxBurst(), Math.max(stats.wolfMinBurst(), target.getMaxHealth() * 0.075F))
                    : Math.min(stats.nonWolfMaxBurst(), Math.max(stats.nonWolfMinBurst(), target.getMaxHealth() * 0.05F));
            PENDING_BURSTS.add(new PendingBurst(level, attacker.getUUID(), target.getUUID(), burst));
            if (stats.detonateHeal() > 0.0F && attacker.isAlive()) {
                attacker.heal(stats.detonateHeal());
                level.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + 1.5D, attacker.getZ(),
                        2, 0.25, 0.2, 0.25, 0.02);
            }
            Vec3 detCenter = target.position().add(0, target.getBbHeight() * 0.55, 0);
            HunterNetwork.sendVisual(attacker, new HunterSkillVisualPacket(
                    attacker.getId(), HunterSkillVisualPacket.Kind.JUDGMENT_DETONATE,
                    detCenter, attacker.getLookAngle(), 2.8F, hunter.getTierLevel(), stats.level(), 16));
            level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.75F, 1.55F);
            level.sendParticles(ParticleTypes.FLASH, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(), 1, 0, 0, 0, 0);
            for (int i = -4; i <= 4; i++) {
                double d = i * 0.22D;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + d, target.getY() + target.getBbHeight() * 0.5 + d,
                        target.getZ(), 1, 0, 0, 0, 0.02);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + d, target.getY() + target.getBbHeight() * 0.5 - d,
                        target.getZ(), 1, 0, 0, 0, 0.02);
            }
        } else {
            SILVER_ETCH_STACKS.put(target, new EtchState(level, stacks, now + SILVER_ETCH_DURATION_TICKS));
            spawnSilverEtchApplyPulse(level, target, stacks);
        }
    }

    /** Immediate crisp ring + chime when a 1st or 2nd Silver Etch stack lands on a target. */
    private static void spawnSilverEtchApplyPulse(ServerLevel level, LivingEntity target, int stacks) {
        double r = Math.max(0.55D, target.getBbWidth() * 0.75D);
        double midY = target.getY() + target.getBbHeight() * 0.58D;
        DustParticleOptions dust = stacks >= 2 ? ETCH_DUST_2 : ETCH_DUST_1;
        int pts = stacks >= 2 ? 12 : 8;
        for (int i = 0; i < pts; i++) {
            double a = i * (Mth.TWO_PI / pts);
            double ox = Math.cos(a) * r;
            double oz = Math.sin(a) * r;
            level.sendParticles(dust, target.getX() + ox, midY, target.getZ() + oz, 1, 0, 0, 0, 0);
            if (stacks >= 2 && i % 2 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX() + ox, midY + 0.18D, target.getZ() + oz,
                        1, 0, 0.04D, 0, 0.02D);
            }
        }
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                stacks >= 2 ? 0.80F : 0.55F, stacks >= 2 ? 1.65F : 1.25F);
    }

    /** Continuous visible stack indicator orbiting the marked target (1 cyan-silver rune vs 2 golden twin runes). */
    private static void renderSilverEtchVfx(ServerLevel level, LivingEntity target, int stacks, long now) {
        double r = Math.max(0.55D, target.getBbWidth() * 0.72D);
        double midY = target.getY() + target.getBbHeight() * 0.58D;
        double headY = target.getY() + target.getBbHeight() + 0.34D;
        double baseAngle = now * (stacks >= 2 ? 0.34D : 0.20D);
        DustParticleOptions dust = stacks >= 2 ? ETCH_DUST_2 : ETCH_DUST_1;
        for (int i = 0; i < stacks; i++) {
            double a = baseAngle + i * (Mth.TWO_PI / stacks);
            double px = target.getX() + Math.cos(a) * r;
            double pz = target.getZ() + Math.sin(a) * r;
            double py = midY + Math.sin(a * 2.0D) * 0.16D;
            level.sendParticles(dust, px, py, pz, 2, 0.04D, 0.04D, 0.04D, 0.0D);
            level.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0, 0, 0, 0);
        }
        if (stacks >= 2) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() - 0.18D, headY, target.getZ(), 1, 0, 0.01D, 0, 0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX() + 0.18D, headY, target.getZ(), 1, 0, 0.01D, 0, 0);
            if (now % 8L == 0L) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), headY, target.getZ(), 2, 0.16D, 0.06D, 0.16D, 0.02D);
            }
        } else {
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), headY, target.getZ(), 1, 0, 0, 0, 0);
        }
    }

}

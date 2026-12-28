/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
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
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Authoritative combat & runtime logic for the three upgradeable (Lv.1-Lv.3) Silver-Oath Hunter abilities:
 * 1. Hawkeye (Tier 1): 32-block highlight + next 2/3/3 silver hits gain +8/10/12% dmg, 15/20/25% vanilla DR pierce,
 *    and capped werewolf natural DR strip (min(8/12/16%, dr * 20/25/30%); never breaks Lv.20 Beast 100% immunity)
 * 2. Silver Snare (Tier 2): 4.0/4.5/5.0-block silver-wolfsbane trap zone for 6/7/8s with Slowness I/II/II,
 *    Weakness I/I/II, 50/70/85% healing reduction, and +8/12/15% enemy vulnerability
 * 3. Moon Judgment (Tier 3): Counter-Werewolf & Counter-Beast trump card (14/16/18s cleanse, Speed I/I/II + Haste I,
 *    20/28/35% werewolf DR, 30/42/55% Beast Void DR, 3-stack Silver Etch detonation + 1.5/2.5/3.5 HP self-heal)
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterAbilityService {
    private static final double HAWKEYE_RANGE = 32.0D;
    public static final double SNARE_VERTICAL_HALF_HEIGHT = 3.0D;
    private static final long MIN_CAST_INTERVAL_TICKS = 10L;
    public static final int MAX_ACTIVE_SNARES_PER_CASTER = 3;
    public static final int SILVER_ETCH_DURATION_TICKS = 200; // 10 seconds
    private static final DustParticleOptions ETCH_DUST_1 = new DustParticleOptions(new Vector3f(0.56F, 0.90F, 1.00F), 0.90F);
    private static final DustParticleOptions ETCH_DUST_2 = new DustParticleOptions(new Vector3f(1.00F, 0.84F, 0.35F), 1.12F);
    private static final DustParticleOptions SNARE_THROW_DUST = new DustParticleOptions(new Vector3f(0.56F, 0.92F, 0.96F), 0.95F);
    private static final DustParticleOptions SNARE_WOLFSBANE_DUST = new DustParticleOptions(new Vector3f(0.68F, 0.44F, 0.96F), 0.85F);

    private record PendingSnareThrow(ServerLevel level, UUID casterId, Vec3 start, Vec3 impact,
                                     HunterSkillRules.SnareStats stats, long launchTick, int flightTicks) {}
    private record SnareZone(long id, ServerLevel level, Vec3 center, UUID casterId, long expiresAt, HunterSkillRules.SnareStats stats) {
        boolean contains(LivingEntity target) {
            return isInsideSnareCylinder(center, stats.radius(), target);
        }
    }
    private record AntiHeal(long until, float reduction) {}
    private record PendingBurst(ServerLevel level, UUID attackerId, UUID targetId, float damage) {}
    private record EtchState(ServerLevel level, int stacks, long expiresAt) {}
    private record HawkeyePreVanilla(int level, float preVanillaDamage, float preAbsorption) {}

    private static long nextSnareId = 1L;
    private static final List<PendingSnareThrow> PENDING_SNARE_THROWS = new ArrayList<>();
    private static final List<SnareZone> SNARE_ZONES = new ArrayList<>();
    private static final List<PendingBurst> PENDING_BURSTS = new ArrayList<>();
    private static final Map<LivingEntity, Map<Long, AntiHeal>> ANTI_HEAL = new WeakHashMap<>();
    private static final Map<LivingEntity, EtchState> SILVER_ETCH_STACKS = new WeakHashMap<>();
    private static final Map<DamageSource, Integer> HAWKEYE_SOURCES = new IdentityHashMap<>();
    private static final Map<DamageSource, HawkeyePreVanilla> HAWKEYE_PRE_VANILLA = new IdentityHashMap<>();
    private static final Map<UUID, Long> LAST_CAST_TICK = new HashMap<>();
    private static final ThreadLocal<DamageSource> APPLYING_JUDGMENT_BURST = new ThreadLocal<>();

    /**
     * Unified Silver Snare cylinder check (P2-04): horizontal circle of radius {@code radius}
     * and vertical span +/- {@link #SNARE_VERTICAL_HALF_HEIGHT} (3.0) blocks from {@code center.y}.
     */
    public static boolean isInsideSnareCylinder(Vec3 center, double radius, LivingEntity target) {
        if (center == null || target == null) return false;
        double dx = target.getX() - center.x;
        double dz = target.getZ() - center.z;
        if (dx * dx + dz * dz > radius * radius) return false;
        return Math.abs(target.getY() - center.y) <= SNARE_VERTICAL_HALF_HEIGHT;
    }

    /** Clears all active snare zones, in-flight snare throws, pending bursts, anti-heal sources, and cast throttle belonging to {@code casterId}. */
    public static void clearCaster(UUID casterId) {
        if (casterId == null) return;
        LAST_CAST_TICK.remove(casterId);
        PENDING_BURSTS.removeIf(b -> casterId.equals(b.attackerId));
        clearCasterSnares(casterId);
    }

    /** Removes active Silver Snare zones and in-flight throws owned by {@code casterId} (used when SILVER_SNARE becomes locked by config). */
    public static void clearCasterSnares(UUID casterId) {
        if (casterId == null) return;
        PENDING_SNARE_THROWS.removeIf(t -> casterId.equals(t.casterId));
        List<Long> removedZoneIds = new ArrayList<>();
        Iterator<SnareZone> it = SNARE_ZONES.iterator();
        while (it.hasNext()) {
            SnareZone z = it.next();
            if (casterId.equals(z.casterId)) {
                removedZoneIds.add(z.id);
                it.remove();
            }
        }
        if (!removedZoneIds.isEmpty()) {
            Iterator<Map.Entry<LivingEntity, Map<Long, AntiHeal>>> ahIt = ANTI_HEAL.entrySet().iterator();
            while (ahIt.hasNext()) {
                Map<Long, AntiHeal> sources = ahIt.next().getValue();
                for (Long zid : removedZoneIds) sources.remove(zid);
                if (sources.isEmpty()) ahIt.remove();
            }
        }
    }

    /** Returns the active, unexpired Silver Etch stack count (0..2) currently marked on {@code target}. */
    public static int activeEtchStacks(LivingEntity target) {
        if (target == null) return 0;
        EtchState st = SILVER_ETCH_STACKS.get(target);
        if (st == null || target.level() != st.level || st.level.getGameTime() >= st.expiresAt) return 0;
        return st.stacks;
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

    public static boolean isApplyingJudgmentBurst() {
        return APPLYING_JUDGMENT_BURST.get() != null;
    }

    public static boolean isJudgmentBurst(DamageSource source) {
        return source != null && source == APPLYING_JUDGMENT_BURST.get();
    }

    public static boolean isHawkeyePiercing(DamageSource source) {
        return source != null && HAWKEYE_SOURCES.containsKey(source);
    }

    /**
     * Consumed by WerewolfDamageEvents: strips a capped slice of werewolf natural DR according to Hawkeye level
     * (Lv.1: min(8%, 20% of DR); Lv.2: min(12%, 25% of DR); Lv.3: min(16%, 30% of DR)).
     * Preserves Lv.20 Beast 100% physical immunity untouched.
     */
    public static double applyHawkeyeNaturalDrPierce(DamageSource source, double reduction) {
        Integer level = source == null ? null : HAWKEYE_SOURCES.get(source);
        if (level == null || reduction <= 0.0D || reduction >= 1.0D) return reduction;
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(level);
        double strip = Math.min(stats.naturalDrStripCap(), reduction * stats.naturalDrStripRatio());
        return Math.max(0.0D, reduction - strip);
    }

    /**
     * Called at the end of WerewolfDamageEvents.finalizeWerewolfDamage (LivingHurtEvent LOWEST) right before
     * vanilla armor, enchantments, Resistance, and Absorption run so LivingDamageEvent can refund
     * vanillaPierce * vanillaReduced on Forge 1.20.1.
     */
    public static void recordHawkeyePreVanilla(DamageSource source, LivingEntity target, float preVanillaDamage) {
        if (source == null || target == null || preVanillaDamage <= 0.0F) return;
        Integer level = HAWKEYE_SOURCES.get(source);
        if (level != null) {
            HAWKEYE_PRE_VANILLA.put(source, new HawkeyePreVanilla(level, preVanillaDamage, target.getAbsorptionAmount()));
        }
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
        if (!SettlementCombat.isWerewolf(source.getEntity())) {
            return damage;
        }
        HunterSkillRules.JudgmentStats stats = HunterSkillRules.judgment(hunter.getSkillLevel(HunterSkill.MOON_JUDGMENT));
        float dr = source.is(DamageTypes.FELL_OUT_OF_WORLD) ? stats.beastVoidDr() : stats.werewolfDr();
        return damage * Math.max(0.0F, 1.0F - dr);
    }

    public static void clearActiveEffects() {
        PENDING_SNARE_THROWS.clear();
        SNARE_ZONES.clear();
        PENDING_BURSTS.clear();
        ANTI_HEAL.clear();
        SILVER_ETCH_STACKS.clear();
        HAWKEYE_SOURCES.clear();
        HAWKEYE_PRE_VANILLA.clear();
        LAST_CAST_TICK.clear();
    }

    public static void cast(ServerPlayer player, HunterSkill skill) {
        cast(player, skill, null);
    }

    public static void cast(ServerPlayer player, HunterSkill skill, @org.jetbrains.annotations.Nullable Vec3 targetPos) {
        if (!HunterApi.canParticipate(player)) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return;
        if (!data.hunterPathEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.isHunter()) return;
        if (!data.skillsEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.hasSkill(skill)) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.skill_locked",
                    skill.requiredTier()).withStyle(ChatFormatting.RED));
            return;
        }
        long now = player.level().getGameTime();
        Long lastCast = LAST_CAST_TICK.get(player.getUUID());
        if (lastCast != null && now >= lastCast && now - lastCast < MIN_CAST_INTERVAL_TICKS) {
            return;
        }
        long cdEnd = data.cooldownEnd(skill);
        if (!data.isNoCooldown() && now < cdEnd) {
            int secs = (int) Math.ceil((cdEnd - now) / 20.0D);
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_cooldown", secs)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        LAST_CAST_TICK.put(player.getUUID(), now);

        switch (skill) {
            case HAWKEYE -> castHawkeye(player, data, now);
            case SILVER_SNARE -> castSilverSnare(player, data, now, targetPos);
            case MOON_JUDGMENT -> castMoonJudgment(player, data, now);
        }
        HunterNetwork.sync(player, data);
    }

    private static void castHawkeye(ServerPlayer player, HunterData data, long now) {
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(data.getSkillLevel(HunterSkill.HAWKEYE));
        data.startHawkeye(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.HAWKEYE);
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.HAWKEYE_PULSE,
                player.position(), player.getLookAngle(), (float) HAWKEYE_RANGE, data.getTierLevel(), stats.level(), 18));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.35F);

        for (int i = 0; i < 24; i++) {
            double a = i * (Mth.TWO_PI / 24.0D);
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + Math.cos(a) * 1.8D, player.getY() + 0.35D, player.getZ() + Math.sin(a) * 1.8D,
                    1, Math.cos(a) * 0.15D, 0.02D, Math.sin(a) * 0.15D, 0.08D);
        }

        AABB box = player.getBoundingBox().inflate(HAWKEYE_RANGE);
        int marked = 0;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> canAffectTarget(level, player.getUUID(), e))) {
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, stats.durationTicks(), 0, false, false));
            level.sendParticles(ParticleTypes.GLOW, entity.getX(), entity.getY() + entity.getBbHeight() * 0.7,
                    entity.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
            marked++;
        }
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.hawkeye_cast", marked)
                .withStyle(ChatFormatting.AQUA), true);
    }

    private static void castSilverSnare(ServerPlayer player, HunterData data, long now,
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
        if (casterZones >= MAX_ACTIVE_SNARES_PER_CASTER && oldestIdx >= 0) {
            SNARE_ZONES.remove(oldestIdx);
        }
        SNARE_ZONES.add(new SnareZone(nextSnareId++, level, impact, thr.casterId, now + snareDur, thr.stats));
    }

    private static void castMoonJudgment(ServerPlayer player, HunterData data, long now) {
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
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, stats.speedAmplifier(), false, true, true));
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

    /** Respects Creative/Spectator, self-exclusion, server PvP rules, team allies, and friendly companions. */
    private static boolean canAffectTarget(ServerLevel level, @org.jetbrains.annotations.Nullable UUID casterId, LivingEntity target) {
        if (target == null || !target.isAlive()) return false;
        if (casterId != null && casterId.equals(target.getUUID())) return false;
        if (target instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) return false;
        if (!(target instanceof Enemy || SettlementCombat.isWerewolf(target))) return false;
        if (target instanceof ServerPlayer victim) {
            if (!level.getServer().isPvpAllowed()) return false;
            ServerPlayer caster = casterId == null ? null : level.getServer().getPlayerList().getPlayer(casterId);
            if (caster != null && (!caster.canHarmPlayer(victim) || caster.isAlliedTo(victim))) return false;
        } else if (target instanceof com.howlingwerewolf.entity.WerewolfCompanionEntity companion) {
            var rec = companion.record();
            UUID ownerId = rec != null ? rec.owner : null;
            if (ownerId != null) {
                if (ownerId.equals(casterId)) return false;
                if (!level.getServer().isPvpAllowed()) return false;
                ServerPlayer caster = casterId == null ? null : level.getServer().getPlayerList().getPlayer(casterId);
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
                if (caster != null && owner != null && (!caster.canHarmPlayer(owner) || caster.isAlliedTo(owner))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Highest Snare vulnerability bonus affecting {@code target} (0.08 / 0.12 / 0.15 by skill level). */
    public static float snareVulnerabilityBonus(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return 0.0F;
        if (!(target instanceof Enemy || SettlementCombat.isWerewolf(target))) return 0.0F;
        float best = 0.0F;
        for (SnareZone zone : SNARE_ZONES) {
            if (zone.level == level
                    && canAffectTarget(level, zone.casterId, target)
                    && zone.contains(target)) {
                best = Math.max(best, zone.stats.damageVulnerability());
            }
        }
        return best;
    }

    /** Only enemies or werewolves (and never the caster) suffer Snare vulnerability. */
    public static boolean isAffectedBySnare(LivingEntity target) {
        return snareVulnerabilityBonus(target) > 0.0F;
    }

    /** Subtle orbiting silver motes while Moon Judgment is active. */
    @SubscribeEvent
    public static void tickJudgmentAura(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 6 != 0) return;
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
    public static void tickSnareAndPendingBursts(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!com.howlingwerewolf.HWConfig.isHunterSkillsEnabled()) {
            clearActiveEffects();
            return;
        }

        // 1. Flush deferred Silver Etch detonations cleanly outside LivingDamageEvent and vanilla i-frames.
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
                    target.hurt(src, burst.damage);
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
        HAWKEYE_SOURCES.clear();
        HAWKEYE_PRE_VANILLA.clear();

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
                AABB box = new AABB(zone.center, zone.center).inflate(r + 1.0D, SNARE_VERTICAL_HALF_HEIGHT + 1.0D, r + 1.0D);
                for (LivingEntity victim : zone.level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> canAffectTarget(zone.level, zone.casterId, e) && zone.contains(e))) {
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

    /** Reduces enemy healing by 50% / 70% / 85% while inside Silver Snare rather than binary 100% cancellation. */
    @SubscribeEvent
    public static void blockSnareHealing(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        float reduction = activeAntiHealReduction(entity);
        if (reduction <= 0.0F) return;
        float remaining = event.getAmount() * Math.max(0.0F, 1.0F - reduction);
        if (remaining <= 0.001F) {
            event.setCanceled(true);
        } else {
            event.setAmount(remaining);
        }
    }

    /** Applies Hawkeye Lv.1-3 damage boost + marks source for DR pierce & Snare +8/12/15% enemy vulnerability. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void applySkillDamageModifiers(LivingHurtEvent event) {
        if (isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        LivingEntity target = event.getEntity();
        float dmg = event.getAmount();
        if (dmg <= 0.0F) return;

        float snareVuln = snareVulnerabilityBonus(target);
        if (snareVuln > 0.0F) {
            dmg *= (1.0F + snareVuln);
        }

        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && target != attacker) {
            HunterData hunter = HunterApi.get(attacker).orElse(null);
            if (hunter != null && hunter.isHunter() && usesValidHunterWeapon(attacker, source)) {
                long now = attacker.level().getGameTime();
                if (hunter.consumeHawkeyeCharge(now)) {
                    int hawkLvl = hunter.getSkillLevel(HunterSkill.HAWKEYE);
                    HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(hawkLvl);
                    HAWKEYE_SOURCES.put(source, hawkLvl);
                    dmg *= (1.0F + stats.damageBonus());
                    attacker.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            target.getX(), target.getY() + target.getBbHeight() * 0.65, target.getZ(),
                            12, 0.3, 0.3, 0.3, 0.1);
                    HunterNetwork.syncToSelf(attacker, hunter);
                }
            }
        }
        event.setAmount(dmg);
    }

    /** Refunds vanilla armor/enchant/effect reduction according to Hawkeye's vanillaPierce percentage. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyHawkeyeVanillaPierce(LivingDamageEvent event) {
        if (isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        DamageSource source = event.getSource();
        HawkeyePreVanilla pre = HAWKEYE_PRE_VANILLA.remove(source);
        if (pre == null) return;
        LivingEntity target = event.getEntity();
        float absorbed = Math.max(0.0F, pre.preAbsorption - target.getAbsorptionAmount());
        float vanillaReduced = Math.max(0.0F, pre.preVanillaDamage - absorbed - event.getAmount());
        if (vanillaReduced > 0.0F) {
            HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(pre.level);
            event.setAmount(event.getAmount() + vanillaReduced * stats.vanillaPierce());
        }
    }

    /** Accumulates Moon Judgment Silver-Etch stacks and schedules clean 3-stack detonation + self-heal. */
    @SubscribeEvent
    public static void applyMoonJudgmentStacks(LivingDamageEvent event) {
        if (isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        if (event.getAmount() <= 0.0F) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker)) return;
        LivingEntity target = event.getEntity();
        if (!target.isAlive() || target == attacker || !HunterApi.canParticipate(attacker)) return;
        HunterData hunter = HunterApi.get(attacker).orElse(null);
        if (hunter == null || !hunter.isJudgmentActive(attacker.level().getGameTime())) return;
        if (!usesValidHunterWeapon(attacker, source)) return;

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
            boolean wolf = SettlementCombat.isWerewolf(target);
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
            level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.75F, 1.55F);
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

    private static boolean usesValidHunterWeapon(ServerPlayer attacker, DamageSource source) {
        boolean crossbow = HunterCrossbowItem.firedArrow(source);
        if (crossbow) {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) return false;
            return HunterApi.canUseEquipmentTier(attacker, HunterForgeRules.getArrowGearData(arrow).tier());
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon == null || weapon.isEmpty()) return false;
        if (HunterGearKind.of(weapon) != HunterGearKind.SWORD) return false;
        if (!source.is(DamageTypes.PLAYER_ATTACK)) return false;
        return HunterApi.canUseEquipmentTier(attacker, HunterForgeRules.getTier(weapon));
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_CAST_TICK.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        clearActiveEffects();
    }

    private HunterAbilityService() {}
}

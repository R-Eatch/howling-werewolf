/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.trial;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterService;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative runtime for the three Silver-Oath Hunter promotion trials:
 * - Explicitly tracks killed trial mobs (chunk unloads or portals can never award a free win)
 * - Blocks dimension travel on trial mobs and safely probes collision-free blink destinations
 * - Clears all active state cleanly on ServerStoppingEvent
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterTrialManager {
    public static final String TRIAL_MOB_TAG = "howlingwerewolf.hunter_trial_mob";
    private static final int MAX_MISSING_TICKS = 100;
    private static final Map<UUID, ActiveTrial> ACTIVE = new ConcurrentHashMap<>();

    private static final class ActiveTrial {
        final UUID ownerId;
        final ServerLevel level;
        final BlockPos center;
        final HunterTrialType type;
        final boolean adminForced;
        final boolean fullMoonBonus;
        final ServerBossEvent bossBar;
        final Set<UUID> activeMobIds = new HashSet<>();
        UUID bossId;
        boolean bossDroppedCores;
        int wave;
        int waveInitialCount = 1;
        int missingTicks;
        long startedAt;
        long nextSpecialAt;
        boolean phaseTwoTriggered;

        ActiveTrial(ServerPlayer owner, HunterTrialType type, boolean adminForced) {
            this.ownerId = owner.getUUID();
            this.level = owner.serverLevel();
            this.center = owner.blockPosition().immutable();
            this.type = type;
            this.adminForced = adminForced;
            this.fullMoonBonus = HunterEquipmentEvents.isOverworldFullMoonNight(level);
            this.startedAt = level.getGameTime();
            this.nextSpecialAt = startedAt + 140;
            this.bossBar = new ServerBossEvent(
                    Component.translatable("bossbar.howlingwerewolf.hunter_trial." + type.id()),
                    type == HunterTrialType.MOON_RECKONING ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE,
                    BossEvent.BossBarOverlay.NOTCHED_10);
            this.bossBar.addPlayer(owner);
        }
    }

    public static boolean hasActiveTrial(UUID playerId) {
        return ACTIVE.containsKey(playerId);
    }

    public static void cancelFor(ServerPlayer player) {
        if (player == null) return;
        ActiveTrial trial = ACTIVE.remove(player.getUUID());
        if (trial != null) cleanupTrial(trial, player, true);
    }

    /** Shared eligibility check enforced during active trial ticking and before granting promotion/rewards (P2-03). */
    public static boolean isEligibleForTrial(ServerPlayer owner, HunterTrialType type, boolean adminForced) {
        if (!com.howlingwerewolf.HWConfig.isHunterTrialsEnabled()) return false;
        if (!HunterApi.canParticipate(owner)) return false;
        HunterData data = HunterApi.get(owner).orElse(null);
        if (data == null || !data.isHunter()) return false;
        if (type.targetTier() > data.maxHunterTier()) return false;
        if (!adminForced) {
            if (data.getTierLevel() < type.requiredTier()) return false;
            if (type.requiredSiegeWins() > 0 && data.getVillageSiegeWins() < type.requiredSiegeWins()) return false;
        }
        return true;
    }

    public static boolean tryStart(ServerPlayer player, HunterTrialType trial) {
        return tryStart(player, trial, false);
    }

    public static boolean tryStart(ServerPlayer player, HunterTrialType trial, boolean adminForced) {
        HunterData data = HunterApi.get(player).orElse(null);
        if (!HunterApi.canParticipate(player) || data == null) return false;
        if (!data.hunterPathEnabled()) {
            reject(player, "message.howlingwerewolf.hunter.path_disabled");
            return false;
        }
        if (!data.trialsEnabled()) {
            reject(player, "message.howlingwerewolf.hunter.trials_disabled");
            return false;
        }
        if (trial.targetTier() > data.maxHunterTier()) {
            reject(player, "message.howlingwerewolf.hunter.trial.tier_capped", data.maxHunterTier());
            return false;
        }
        if ((!data.isHunter() && !adminForced) || HunterService.hasWolfBlood(player)) {
            reject(player, "message.howlingwerewolf.hunter.trial.not_hunter");
            return false;
        }
        if (ACTIVE.containsKey(player.getUUID())) {
            reject(player, "message.howlingwerewolf.hunter.trial.already_active");
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) {
            reject(player, "message.howlingwerewolf.hunter.trial.overworld_only");
            return false;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            reject(player, "message.howlingwerewolf.hunter.trial.not_peaceful");
            return false;
        }
        long day = level.getDayTime() / 24000L;
        if (!adminForced) {
            long tod = level.getDayTime() % 24000L;
            if (tod < 13000L || tod >= 23000L) {
                reject(player, "message.howlingwerewolf.hunter.trial.night_only");
                return false;
            }
            if (data.getTierLevel() < trial.requiredTier()) {
                reject(player, "message.howlingwerewolf.hunter.trial.tier_prereq", trial.requiredTier());
                return false;
            }
            if (trial.requiredSiegeWins() > 0 && data.getVillageSiegeWins() < trial.requiredSiegeWins()) {
                reject(player, "message.howlingwerewolf.hunter.trial.siege_prereq",
                        trial.requiredSiegeWins(), data.getVillageSiegeWins());
                return false;
            }
            int contractCdDays = com.howlingwerewolf.HWConfig.SPEC.isLoaded()
                    ? com.howlingwerewolf.HWConfig.HUNTER_TRIAL_COOLDOWN_DAYS.get() : 1;
            long remaining = data.remainingContractCooldownDays(day, contractCdDays);
            if (remaining > 0L) {
                reject(player, "message.howlingwerewolf.hunter.trial.cooldown", remaining);
                return false;
            }
        }

        ActiveTrial active = new ActiveTrial(player, trial, adminForced);
        ACTIVE.put(player.getUUID(), active);
        if (!spawnWave(active, player, 1)) {
            ACTIVE.remove(player.getUUID());
            cleanupTrial(active, player, true);
            return false;
        }
        if (adminForced && !data.isHunter()) HunterService.ensureHunter(player);
        if (!adminForced) {
            data.setLastContractUseDay(day);
            HunterNetwork.sync(player, data);
        }
        HunterNetwork.sendCue(player, HunterNetwork.Cue.CONTRACT_IGNITE);
        level.playSound(null, active.center, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.3F, 1.15F);
        level.sendParticles(ParticleTypes.END_ROD, active.center.getX() + 0.5, active.center.getY() + 1.2,
                active.center.getZ() + 0.5, 40, 1.4, 1.0, 1.4, 0.08);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.begin", trial.displayName())
                .withStyle(ChatFormatting.AQUA));
        announceWave(active, player);
        return true;
    }

    @SubscribeEvent
    public static void blockTrialMobPortals(EntityTravelToDimensionEvent event) {
        if (event.getEntity().getTags().contains(TRIAL_MOB_TAG)) {
            event.setCanceled(true);
        }
    }

    // A saved contract mob is only valid while the original in-memory encounter still owns it.
    @SubscribeEvent
    public static void onMobReload(EntityJoinLevelEvent event) {
        Entity mob = event.getEntity();
        if (!event.loadedFromDisk() || event.getLevel().isClientSide || !mob.getTags().contains(TRIAL_MOB_TAG)) return;
        if (ACTIVE.values().stream().noneMatch(t -> t.level == event.getLevel() && t.activeMobIds.contains(mob.getUUID()))) {
            event.setCanceled(true);
        }
    }

    // Drops are emitted only after the cancellable LivingDeathEvent has completed.
    @SubscribeEvent(receiveCanceled = true)
    public static void onTrialMobDeath(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!event.getEntity().getTags().contains(TRIAL_MOB_TAG)) return;
        UUID id = event.getEntity().getUUID();
        for (ActiveTrial trial : ACTIVE.values()) {
            if (trial.activeMobIds.remove(id)) {
                if (trial.type == HunterTrialType.MOON_RECKONING && id.equals(trial.bossId) && !trial.bossDroppedCores) {
                    ServerPlayer owner = trial.level.getServer().getPlayerList().getPlayer(trial.ownerId);
                    if (owner != null && HunterApi.tierLevel(owner) >= HunterTier.MAX_TIER) {
                        trial.bossDroppedCores = true;
                        float secondChance = trial.fullMoonBonus ? 0.65F : 0.40F;
                        int count = 1 + (trial.level.getRandom().nextFloat() < secondChance ? 1 : 0);
                        event.getEntity().spawnAtLocation(new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), count));
                        trial.level.sendParticles(ParticleTypes.END_ROD, event.getEntity().getX(),
                                event.getEntity().getY() + 1.0D, event.getEntity().getZ(),
                                24, 0.5, 0.6, 0.5, 0.08);
                        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.core_boss_drop", count)
                                .withStyle(ChatFormatting.GOLD));
                    }
                }
                break;
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ACTIVE.isEmpty()) return;
        Iterator<Map.Entry<UUID, ActiveTrial>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveTrial trial = it.next().getValue();
            if (!tickTrial(trial)) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ActiveTrial trial = ACTIVE.remove(player.getUUID());
            if (trial != null) cleanupTrial(trial, player, true);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ActiveTrial trial : ACTIVE.values()) {
            cleanupTrial(trial, null, false);
        }
        ACTIVE.clear();
    }

    private static boolean tickTrial(ActiveTrial trial) {
        ServerPlayer owner = trial.level.getServer().getPlayerList().getPlayer(trial.ownerId);
        if (!isEligibleForTrial(owner, trial.type, trial.adminForced)
                || owner.serverLevel() != trial.level
                || trial.level.getDifficulty() == Difficulty.PEACEFUL) {
            cleanupTrial(trial, owner, true);
            return false;
        }
        Vec3 centerVec = Vec3.atBottomCenterOf(trial.center);
        double distSq = owner.position().distanceToSqr(centerVec);
        double maxR = trial.type.arenaRadius() + 4.5D;
        if (distSq > maxR * maxR) {
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.left_arena")
                    .withStyle(ChatFormatting.RED));
            cleanupTrial(trial, owner, true);
            return false;
        }
        if (distSq > (trial.type.arenaRadius() - 0.8D) * (trial.type.arenaRadius() - 0.8D)) {
            Vec3 pull = centerVec.subtract(owner.position()).normalize().scale(0.32D);
            owner.push(pull.x, 0.05D, pull.z);
            owner.hurtMarked = true;
        }

        long now = trial.level.getGameTime();
        if (now % 8 == 0) drawArenaRing(trial);

        int alive = 0;
        boolean missing = false;
        float bossProgress = 0.0F;
        boolean hasBoss = false;
        Mob liveBoss = null;
        // Iterate over a snapshot so boss specials spawning reinforcements can NEVER cause ConcurrentModificationException!
        for (UUID id : new java.util.ArrayList<>(trial.activeMobIds)) {
            Entity e = trial.level.getEntity(id);
            if (e instanceof Mob mob) {
                if (mob.isAlive() && !mob.isDeadOrDying()) {
                    alive++;
                    if (mob.getTarget() != owner) mob.setTarget(owner);
                    double mobDistSq = mob.position().distanceToSqr(centerVec);
                    if (mobDistSq > trial.type.arenaRadius() * trial.type.arenaRadius()) {
                        Vec3 back = centerVec.subtract(mob.position()).normalize().scale(0.5D);
                        mob.setDeltaMovement(back.x, 0.15D, back.z);
                    }
                    if (id.equals(trial.bossId)) {
                        hasBoss = true;
                        liveBoss = mob;
                        bossProgress = Mth.clamp(mob.getHealth() / Math.max(1.0F, mob.getMaxHealth()), 0.0F, 1.0F);
                    }
                } else {
                    missing = true; // No confirmed death, e.g. another mod canceled it.
                }
            } else {
                // Entity unloaded or vanished without death event — NEVER treat as killed!
                missing = true;
            }
        }
        if (liveBoss != null) {
            tickBossSpecials(trial, owner, liveBoss, now);
        }

        if (missing) {
            trial.missingTicks++;
            if (trial.missingTicks >= MAX_MISSING_TICKS) {
                cleanupTrial(trial, owner, true);
                return false;
            }
        } else {
            trial.missingTicks = 0;
        }

        if (hasBoss) {
            trial.bossBar.setProgress(bossProgress);
        } else {
            trial.bossBar.setProgress(Mth.clamp((float) alive / Math.max(1, trial.waveInitialCount), 0.05F, 1.0F));
        }

        if (trial.activeMobIds.isEmpty()) {
            if (trial.wave < trial.type.waveCount()) {
                if (!spawnWave(trial, owner, trial.wave + 1)) {
                    cleanupTrial(trial, owner, true);
                    return false;
                }
                announceWave(trial, owner);
            } else {
                completeVictory(trial, owner);
                return false;
            }
        }
        return true;
    }

    private static void announceWave(ActiveTrial trial, ServerPlayer owner) {
        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.wave",
                trial.type.displayName(), trial.wave, trial.type.waveCount()).withStyle(ChatFormatting.GOLD));
        trial.level.playSound(null, trial.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.9F, 1.15F);
    }

    private static boolean spawnWave(ActiveTrial trial, ServerPlayer owner, int wave) {
        trial.wave = wave;
        trial.activeMobIds.clear();
        Difficulty diff = trial.level.getDifficulty();
        double diffScale = diff == Difficulty.HARD ? 1.25D : (diff == Difficulty.EASY ? 0.80D : 1.0D);

        switch (trial.type) {
            case FOREST_PURGE -> {
                if (wave == 1) {
                    for (int i = 0; i < 4; i++) {
                        if (spawnTrialWolf(trial, owner, false, 30.0D * diffScale, 5.5D * diffScale, 1.0D, null) == null) return false;
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, false, 32.0D * diffScale, 6.0D * diffScale, 1.0D, null) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, false, 120.0D * diffScale, 8.5D * diffScale, 1.22D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.forest_purge").withStyle(ChatFormatting.AQUA));
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 5.0D);
                        setAttr(boss, Attributes.MOVEMENT_SPEED, 0.34D);
                        trial.bossId = boss.getUUID();
                    }
                }
            }
            case TRIBE_CRACKDOWN -> {
                if (wave == 1) {
                    for (int i = 0; i < 4; i++) {
                        Mob m = spawnTrialWolf(trial, owner, true, 42.0D * diffScale, 7.5D * diffScale, 1.05D, null);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 44.0D * diffScale, 7.8D * diffScale, 1.05D, null) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, true, 200.0D * diffScale, 11.5D * diffScale, 1.35D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.tribe_crackdown").withStyle(ChatFormatting.RED));
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 9.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.50D);
                        boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
                        trial.bossId = boss.getUUID();
                    }
                }
            }
            case MOON_RECKONING -> {
                if (wave == 1) {
                    for (int i = 0; i < 5; i++) {
                        Mob m = spawnTrialWolf(trial, owner, i % 2 == 0, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null) == null) return false;
                    }
                    // Tier 3 promotion boss: Eclipse Pack Archon (balanced for Tier 2 hunters; true Alpha is summoned on the Anvil).
                    Mob boss = spawnTrialWolf(trial, owner, true, 255.0D * diffScale, 13.0D * diffScale, 1.42D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.moon_reckoning").withStyle(ChatFormatting.LIGHT_PURPLE));
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 11.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.60D);
                        setAttr(boss, Attributes.MOVEMENT_SPEED, 0.34D);
                        boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
                        boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
                        trial.level.playSound(null, boss.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.6F, 0.72F);
                        trial.bossId = boss.getUUID();
                    }
                }
            }
        }
        trial.waveInitialCount = trial.activeMobIds.size();
        return trial.waveInitialCount > 0 && (wave < trial.type.waveCount() || trial.bossId != null);
    }

    private static Mob spawnTrialWolf(ActiveTrial trial, ServerPlayer owner, boolean tribeVariant,
                                      double maxHealth, double attackDamage, double scale, Component customName) {
        Mob mob;
        if (tribeVariant) {
            TribeWerewolfEntity entity = ModEntities.TRIBE_WEREWOLF.get().create(trial.level);
            if (entity == null) return null;
            mob = entity;
        } else {
            WerewolfEntity entity = ModEntities.WEREWOLF.get().create(trial.level);
            if (entity == null) return null;
            mob = entity;
        }
        applyScale(mob, scale);
        mob.refreshDimensions();
        if (!placeMobSafely(trial.level, trial.center, mob, 7.0D, 12.0D)) {
            return null;
        }
        mob.setPersistenceRequired();
        mob.addTag(TRIAL_MOB_TAG);
        mob.addTag(AlphaIntimidationService.EXEMPT_TAG);
        setAttr(mob, Attributes.MAX_HEALTH, maxHealth);
        mob.setHealth((float) maxHealth);
        setAttr(mob, Attributes.ATTACK_DAMAGE, attackDamage);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 600, 0, false, false));
        if (customName != null) {
            mob.setCustomName(customName);
            mob.setCustomNameVisible(true);
        }
        mob.setTarget(owner);
        if (!trial.level.addFreshEntity(mob)) return null;
        trial.activeMobIds.add(mob.getUUID());
        trial.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0, mob.getZ(),
                14, 0.4, 0.7, 0.4, 0.05);
        return mob;
    }

    /** Probes collision-free, non-lava floor positions so underground/hillside starts can never suffocate trial mobs. */
    private static boolean placeMobSafely(ServerLevel level, BlockPos center, Mob mob, double minDist, double maxDist) {
        var rng = level.getRandom();
        double[][] bands = { {minDist, maxDist}, {3.0D, minDist}, {1.0D, 3.5D} };
        for (double[] band : bands) {
            int attempts = band[0] >= minDist ? 24 : 12;
            for (int i = 0; i < attempts; i++) {
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double dist = band[0] + rng.nextDouble() * (band[1] - band[0]);
                int sx = Mth.floor(center.getX() + Math.cos(angle) * dist);
                int sz = Mth.floor(center.getZ() + Math.sin(angle) * dist);
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
                if (Math.abs(surfaceY - center.getY()) <= 6 && tryPlaceAt(level, mob, sx, surfaceY, sz, rng.nextFloat() * 360.0F)) {
                    return true;
                }
                for (int dy = 0; dy <= 5; dy++) {
                    if (tryPlaceAt(level, mob, sx, center.getY() + dy, sz, rng.nextFloat() * 360.0F)) return true;
                    if (dy > 0 && tryPlaceAt(level, mob, sx, center.getY() - dy, sz, rng.nextFloat() * 360.0F)) return true;
                }
            }
        }
        return tryPlaceAt(level, mob, center.getX(), center.getY(), center.getZ(), rng.nextFloat() * 360.0F);
    }

    private static boolean tryPlaceAt(ServerLevel level, Mob mob, int x, int y, int z, float yaw) {
        if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 3) return false;
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.hasChunkAt(pos)) return false;
        BlockPos below = pos.below();
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return false;
        if (level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA)
                || level.getFluidState(below).is(net.minecraft.tags.FluidTags.LAVA)) return false;
        mob.moveTo(x + 0.5D, y + 0.05D, z + 0.5D, yaw, 0.0F);
        return level.noCollision(mob);
    }

    private static void tickBossSpecials(ActiveTrial trial, ServerPlayer owner, Mob boss, long now) {
        if (trial.type == HunterTrialType.TRIBE_CRACKDOWN && now >= trial.nextSpecialAt) {
            trial.nextSpecialAt = now + 20 * 14;
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 5, 1));
            trial.level.playSound(null, boss.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.3F, 0.8F);
            trial.level.sendParticles(ParticleTypes.CRIMSON_SPORE, boss.getX(), boss.getY() + 1.2, boss.getZ(),
                    20, 0.9, 0.6, 0.9, 0.05);
        } else if (trial.type == HunterTrialType.MOON_RECKONING) {
            if (!trial.phaseTwoTriggered && boss.getHealth() <= boss.getMaxHealth() * 0.5F) {
                trial.phaseTwoTriggered = true;
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 60, 1));
                boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 60, 1));
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 10, 0));
                trial.level.playSound(null, boss.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.8F, 0.68F);
                trial.level.sendParticles(ParticleTypes.WITCH, boss.getX(), boss.getY() + 1.4, boss.getZ(),
                        36, 1.2, 1.0, 1.2, 0.08);
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.moon_boss_enrage",
                        boss.getDisplayName()).withStyle(ChatFormatting.DARK_PURPLE));
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null);
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null);
            }
            if (now >= trial.nextSpecialAt) {
                trial.nextSpecialAt = now + (trial.phaseTwoTriggered ? 20 * 11 : 20 * 14);
                safeBossBlinkOrLunge(trial.level, boss, owner);
            }
        }
    }

    /** Probes collision-free supported offsets around the player so the boss never suffocates in walls. */
    private static void safeBossBlinkOrLunge(ServerLevel level, Mob boss, ServerPlayer owner) {
        Vec3 look = new Vec3(owner.getLookAngle().x, 0, owner.getLookAngle().z);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        look = look.normalize();
        Vec3 right = new Vec3(-look.z, 0, look.x);

        Vec3[] candidates = {
                owner.position().subtract(look.scale(2.5D)),
                owner.position().subtract(look.scale(2.0D)).add(right.scale(1.6D)),
                owner.position().subtract(look.scale(2.0D)).subtract(right.scale(1.6D)),
                owner.position().add(right.scale(2.4D)),
                owner.position().subtract(right.scale(2.4D)),
                owner.position().add(look.scale(2.2D))
        };

        for (Vec3 candidate : candidates) {
            double y = owner.getY();
            BlockPos below = BlockPos.containing(candidate.x, y - 0.5D, candidate.z);
            if (!level.getBlockState(below).isSolidRender(level, below)) continue;
            AABB moved = boss.getBoundingBox().move(candidate.x - boss.getX(), y - boss.getY(), candidate.z - boss.getZ());
            if (level.noCollision(boss, moved)) {
                boss.teleportTo(candidate.x, y, candidate.z);
                level.playSound(null, boss.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.85F);
                level.sendParticles(ParticleTypes.PORTAL, boss.getX(), boss.getY() + 1.0, boss.getZ(),
                        24, 0.5, 0.8, 0.5, 0.12);
                return;
            }
        }
        // Fallback when surrounded by walls: fierce forward lunge instead of wall-clipping.
        Vec3 lunge = owner.position().subtract(boss.position()).normalize().scale(0.85D);
        boss.setDeltaMovement(lunge.x, 0.35D, lunge.z);
        boss.hurtMarked = true;
    }

    private static void completeVictory(ActiveTrial trial, ServerPlayer owner) {
        if (!isEligibleForTrial(owner, trial.type, trial.adminForced)) {
            cleanupTrial(trial, owner, true);
            return;
        }
        trial.bossBar.removeAllPlayers();
        HunterData data = HunterApi.get(owner).orElse(null);
        if (data != null && data.isHunter()) {
            boolean firstClear = data.markTrialCleared(trial.type);
            com.howlingwerewolf.hunter.HunterAdvancements.trialCleared(owner, trial.type);
            HunterNetwork.sync(owner, data);
            if (firstClear) {
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.promoted",
                        trial.type.targetTier(),
                        Component.translatable(HunterTier.byLevel(trial.type.targetTier()).translationKey()))
                        .withStyle(ChatFormatting.GOLD));
            } else {
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.repeat_victory",
                        trial.type.displayName()).withStyle(ChatFormatting.AQUA));
            }
            grantRewards(trial, owner, firstClear);
        }
        trial.level.playSound(null, owner.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2F, 1.05F);
        trial.level.sendParticles(ParticleTypes.END_ROD, owner.getX(), owner.getY() + 1.2, owner.getZ(),
                48, 1.4, 1.2, 1.4, 0.12);
    }

    /** First clears grant generous promotion bundles; repeat clears stay balanced (non-infinite loop). */
    private static void grantRewards(ActiveTrial trial, ServerPlayer owner, boolean firstClear) {
        switch (trial.type) {
            case FOREST_PURGE -> {
                if (firstClear) {
                    give(owner, new ItemStack(ModItems.SILVER_INGOT.get(), 6));
                    give(owner, new ItemStack(ModItems.WEREWOLF_PELT.get(), 4));
                    give(owner, new ItemStack(HunterItems.WOLF_FANG.get(), 2));
                } else {
                    give(owner, new ItemStack(ModItems.SILVER_INGOT.get(), 2));
                    give(owner, new ItemStack(HunterItems.WOLF_FANG.get(), 1));
                }
            }
            case TRIBE_CRACKDOWN -> {
                if (firstClear) {
                    give(owner, new ItemStack(ModItems.SILVER_INGOT.get(), 10));
                    give(owner, new ItemStack(HunterItems.WOLF_FANG.get(), 4));
                    give(owner, new ItemStack(ModItems.MOONBANE_PEARL.get(), 1));
                } else {
                    give(owner, new ItemStack(ModItems.SILVER_INGOT.get(), 4));
                    give(owner, new ItemStack(HunterItems.WOLF_FANG.get(), 2));
                }
            }
            case MOON_RECKONING -> {
                if (!trial.bossDroppedCores) {
                    float secondChance = trial.fullMoonBonus ? 0.65F : 0.40F;
                    int cores = 1 + (trial.level.getRandom().nextFloat() < secondChance ? 1 : 0);
                    give(owner, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), cores));
                    if (cores > 1) {
                        owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.core_boss_drop", cores)
                                .withStyle(ChatFormatting.GOLD));
                    }
                }
                give(owner, new ItemStack(HunterItems.WOLF_FANG.get(), firstClear ? 6 : 3));
                if (firstClear) {
                    give(owner, new ItemStack(ModItems.MOONBANE_PEARL.get(), 2));
                }
            }
        }
    }

    private static void cleanupTrial(ActiveTrial trial, ServerPlayer owner, boolean failed) {
        trial.bossBar.removeAllPlayers();
        if (trial.bossId != null) {
            for (WerewolfEntity minion : trial.level.getEntitiesOfClass(WerewolfEntity.class,
                    new AABB(trial.center).inflate(56.0D),
                    w -> trial.bossId.equals(w.getAlphaOwner()))) {
                minion.discard();
            }
        }
        for (UUID id : trial.activeMobIds) {
            Entity e = trial.level.getEntity(id);
            if (e != null) e.discard();
        }
        trial.activeMobIds.clear();
        if (failed && owner != null) {
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.failed",
                    trial.type.displayName()).withStyle(ChatFormatting.RED));
        }
    }

    private static void drawArenaRing(ActiveTrial trial) {
        double r = trial.type.arenaRadius();
        int points = 36;
        for (int i = 0; i < points; i++) {
            double a = i * (Mth.TWO_PI / points);
            double x = trial.center.getX() + 0.5D + Math.cos(a) * r;
            double z = trial.center.getZ() + 0.5D + Math.sin(a) * r;
            trial.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, trial.center.getY() + 0.4D, z,
                    1, 0.0D, 0.15D, 0.0D, 0.01D);
        }
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void setAttr(Mob mob, Attribute attr, double val) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }

    private static void applyScale(Mob mob, double scale) {
        if (mob instanceof WerewolfEntity w) w.setHunterScale((float) scale);
        else if (mob instanceof TribeWerewolfEntity t) t.setHunterScale((float) scale);
    }

    private static void reject(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }

    private HunterTrialManager() {}
}

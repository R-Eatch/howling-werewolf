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
import com.howlingwerewolf.hunter.HunterSpawnPlacer;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.HunterTrialType;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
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
    public static final String CONTRACT_BOSS_DR_TAG = "howlingwerewolf.contract_boss_dr";
    public static final int ACTIVATION_TICKS = 60;
    private static final int MAX_MISSING_TICKS = 100;
    private static final Map<UUID, ActiveTrial> ACTIVE = new ConcurrentHashMap<>();

    /** Innate natural damage reduction granted to Tier II & Tier III Hunting Contract Bosses without inflating HP. */
    public static float contractBossNaturalDr(HunterTrialType type) {
        if (type == null) return 0.0F;
        return switch (type) {
            case FOREST_PURGE -> 0.0F;
            case TRIBE_CRACKDOWN -> 0.20F;
            case MOON_RECKONING -> 0.30F;
        };
    }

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

        ActiveTrial(ServerPlayer owner, BlockPos anvilPos, HunterTrialType type, boolean adminForced) {
            this.ownerId = owner.getUUID();
            this.level = owner.serverLevel();
            this.center = anvilPos.immutable();
            this.type = type;
            this.adminForced = adminForced;
            this.fullMoonBonus = HunterEquipmentEvents.isOverworldFullMoonNight(level);
            this.startedAt = level.getGameTime();
            this.nextSpecialAt = startedAt + ACTIVATION_TICKS + 140;
            this.bossBar = new ServerBossEvent(
                    Component.translatable("bossbar.howlingwerewolf.hunter_trial." + type.id()),
                    type == HunterTrialType.MOON_RECKONING ? BossEvent.BossBarColor.PURPLE
                            : (type == HunterTrialType.TRIBE_CRACKDOWN ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE),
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
        if (trial != null) cleanupTrial(trial, player, true, false);
    }

    /** Terminates an active contract trial immediately when its anchor Tempering Anvil is broken. */
    public static void failForAnvil(SilverForgeBlockEntity anvil, boolean broken) {
        if (anvil == null || !(anvil.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = anvil.getBlockPos();
        UUID ownerId = anvil.getTrialOwner();
        ActiveTrial found = null;
        if (ownerId != null) {
            ActiveTrial candidate = ACTIVE.get(ownerId);
            if (candidate != null && candidate.level == level && candidate.center.equals(pos)) {
                found = ACTIVE.remove(ownerId);
            }
        }
        if (found == null) {
            for (var it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
                ActiveTrial candidate = it.next().getValue();
                if (candidate.level == level && candidate.center.equals(pos)) {
                    found = candidate;
                    it.remove();
                    break;
                }
            }
        }
        if (found != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(found.ownerId);
            cleanupTrial(found, owner, true, broken);
        }
        anvil.resetTrial();
    }

    /** Clears orphaned contract-phase state on an anvil after server restart if no in-memory trial owns it. */
    public static void tickAnvil(SilverForgeBlockEntity anvil) {
        if (anvil == null || !(anvil.getLevel() instanceof ServerLevel level)) return;
        UUID ownerId = anvil.getTrialOwner();
        ActiveTrial active = ownerId == null ? null : ACTIVE.get(ownerId);
        if (active == null || active.level != level || active.type != anvil.getActiveContract()
                || !active.center.equals(anvil.getBlockPos())) {
            anvil.resetTrial();
        }
    }

    /** Pre-checks whether a player can start a contract trial here (used by admin command before placing an anvil). */
    public static boolean canStartHere(ServerPlayer player, HunterTrialType trial, boolean adminForced) {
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
        if (ACTIVE.containsKey(player.getUUID()) || HunterAlphaTrialManager.hasActiveTrial(player.getUUID())) {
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
        return true;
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

    public static boolean tryStart(ServerPlayer player, SilverForgeBlockEntity anvil, HunterTrialType trial, boolean adminForced) {
        if (anvil == null || trial == null) return false;
        if (!canStartHere(player, trial, adminForced)) return false;
        ServerLevel level = player.serverLevel();
        BlockPos center = anvil.getBlockPos();
        if (anvil.getLevel() != level || level.getBlockEntity(center) != anvil) return false;
        if (anvil.isTrialActive()) {
            reject(player, "message.howlingwerewolf.hunter.alpha_trial.anvil_busy");
            return false;
        }
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return false;
        long day = level.getDayTime() / 24000L;
        if (!adminForced) {
            long tod = Math.floorMod(level.getDayTime(), 24000L);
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
            if (anvil.getPlacedContract() != trial || anvil.hasAlphaOfferings()) {
                reject(player, "message.howlingwerewolf.hunter.trial.requires_anvil");
                return false;
            }
            anvil.consumeContractForTrial();
        }

        if (adminForced && !data.isHunter()) HunterService.ensureHunter(player);
        if (!adminForced) {
            data.setLastContractUseDay(day);
            HunterNetwork.sync(player, data);
        }

        anvil.startContractTrial(player.getUUID(), trial);
        ActiveTrial active = new ActiveTrial(player, center, trial, adminForced);
        ACTIVE.put(player.getUUID(), active);

        HunterNetwork.sendCue(player, HunterNetwork.Cue.CONTRACT_IGNITE);
        broadcastVisual(level, center, player.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_IGNITE,
                Vec3.atBottomCenterOf(center), Vec3.atBottomCenterOf(center),
                (float) trial.arenaRadius(), trial.targetTier(), 1, ACTIVATION_TICKS);
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.3F, 1.05F);
        level.playSound(null, center, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 0.95F);
        level.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 1.2,
                center.getZ() + 0.5, 40, 1.4, 1.0, 1.4, 0.08);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.begin", trial.displayName())
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** Applies innate natural damage reduction to Tier II & Tier III Hunting Contract Bosses. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyContractBossNaturalDr(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !target.getTags().contains(TRIAL_MOB_TAG)) return;
        float dr = target.getPersistentData().getFloat(CONTRACT_BOSS_DR_TAG);
        if (dr <= 0.0F || event.getAmount() <= 0.0F) return;
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        double effective = event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD) ? dr * 0.5D : dr;
        effective = HunterAbilityService.applyHawkeyeNaturalDrPierce(event.getSource(), effective);
        event.setAmount(Math.max(0.0F, event.getAmount() * (float) (1.0D - effective)));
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
            if (trial != null) cleanupTrial(trial, player, true, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ActiveTrial trial : ACTIVE.values()) {
            cleanupTrial(trial, null, false, false);
        }
        ACTIVE.clear();
    }

    private static boolean tickTrial(ActiveTrial trial) {
        ServerPlayer owner = trial.level.getServer().getPlayerList().getPlayer(trial.ownerId);
        if (!isEligibleForTrial(owner, trial.type, trial.adminForced)
                || owner.serverLevel() != trial.level
                || trial.level.getDifficulty() == Difficulty.PEACEFUL) {
            cleanupTrial(trial, owner, true, false);
            return false;
        }
        if (!trial.level.getBlockState(trial.center).is(HunterBlocks.SILVER_FORGE_ANVIL.get())
                || !(trial.level.getBlockEntity(trial.center) instanceof SilverForgeBlockEntity anvil)
                || !anvil.isContractTrialActive() || anvil.getActiveContract() != trial.type
                || !trial.ownerId.equals(anvil.getTrialOwner())) {
            cleanupTrial(trial, owner, true, true);
            return false;
        }

        Vec3 centerVec = Vec3.atBottomCenterOf(trial.center);
        double dx = owner.getX() - centerVec.x;
        double dz = owner.getZ() - centerVec.z;
        double horizDist = Math.hypot(dx, dz);
        double vertDist = Math.abs(owner.getY() - trial.center.getY());
        double radius = trial.type.arenaRadius();
        if (horizDist > radius + 4.5D || vertDist > radius + 4.5D) {
            owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.left_arena")
                    .withStyle(ChatFormatting.RED));
            cleanupTrial(trial, owner, true, false);
            return false;
        }
        if (horizDist > radius - 1.1D) {
            Vec3 pull = centerVec.subtract(owner.position()).multiply(1.0D, 0.0D, 1.0D).normalize().scale(0.55D);
            owner.setDeltaMovement(pull.x, 0.22D, pull.z);
            owner.hurtMarked = true;
            if (anvil.allowBarrierRipple(owner.getId(), trial.level.getGameTime())) {
                Vec3 normal = new Vec3(dx, 0.0D, dz).normalize();
                double h = Mth.clamp(owner.getY() + owner.getBbHeight() * 0.5D - centerVec.y, 0.6D, 8.0D);
                Vec3 hitPos = centerVec.add(normal.scale(radius)).add(0.0D, h, 0.0D);
                broadcastVisual(trial.level, trial.center, -1, HunterSkillVisualPacket.Kind.ALPHA_TRIAL_BARRIER_HIT,
                        centerVec, hitPos, (float) radius, trial.type.targetTier(), trial.wave == 0 ? 0 : 1, 16);
                trial.level.playSound(null, BlockPos.containing(hitPos), SoundEvents.AMETHYST_CLUSTER_HIT,
                        SoundSource.BLOCKS, 0.85F, 1.25F);
            }
        }

        // Phase 0: 3-second Tempering Anvil ritual ignition before Wave 1 arrives.
        if (trial.wave == 0) {
            anvil.advanceRitualTick();
            int ticks = anvil.getRitualTicks();
            trial.bossBar.setProgress(Mth.clamp((float) ticks / Math.max(1, ACTIVATION_TICKS), 0.05F, 1.0F));
            if (ticks == ACTIVATION_TICKS / 2) {
                trial.level.playSound(null, trial.center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.3F, 1.15F);
                trial.level.playSound(null, trial.center, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.3F, 0.85F);
            }
            if (ticks >= ACTIVATION_TICKS) {
                anvil.beginContractBattlePhase();
                if (!spawnWave(trial, owner, 1)) {
                    cleanupTrial(trial, owner, true, false);
                    return false;
                }
                broadcastVisual(trial.level, trial.center, owner.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_ARRIVE,
                        centerVec, centerVec, (float) radius, trial.type.targetTier(), 0, 36);
                announceWave(trial, owner);
            }
            return true;
        }

        long now = trial.level.getGameTime();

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
                    double mobHoriz = Math.hypot(mob.getX() - centerVec.x, mob.getZ() - centerVec.z);
                    if (mobHoriz > radius - 0.8D) {
                        Vec3 back = centerVec.subtract(mob.position()).multiply(1.0D, 0.0D, 1.0D).normalize().scale(0.55D);
                        mob.setDeltaMovement(back.x, 0.20D, back.z);
                        mob.hurtMarked = true;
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
                cleanupTrial(trial, owner, true, false);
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
                    cleanupTrial(trial, owner, true, false);
                    return false;
                }
                announceWave(trial, owner);
            } else {
                completeVictory(trial, owner, anvil);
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
        double waveAngle = trial.level.getRandom().nextDouble() * Mth.TWO_PI;

        switch (trial.type) {
            case FOREST_PURGE -> {
                if (wave == 1) {
                    for (int i = 0; i < 4; i++) {
                        if (spawnTrialWolf(trial, owner, false, 30.0D * diffScale, 5.5D * diffScale, 1.0D, null, waveAngle, i, 4) == null) return false;
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, false, 32.0D * diffScale, 6.0D * diffScale, 1.0D, null, waveAngle, i, 3) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, false, 120.0D * diffScale, 8.5D * diffScale, 1.22D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.forest_purge").withStyle(ChatFormatting.AQUA), waveAngle, 2, 3);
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
                        Mob m = spawnTrialWolf(trial, owner, true, 42.0D * diffScale, 7.5D * diffScale, 1.05D, null, waveAngle, i, 4);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 44.0D * diffScale, 7.8D * diffScale, 1.05D, null, waveAngle, i, 3) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, true, 200.0D * diffScale, 11.5D * diffScale, 1.35D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.tribe_crackdown").withStyle(ChatFormatting.RED), waveAngle, 2, 3);
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 9.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.50D);
                        boss.getPersistentData().putFloat(CONTRACT_BOSS_DR_TAG, contractBossNaturalDr(HunterTrialType.TRIBE_CRACKDOWN));
                        boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
                        trial.bossId = boss.getUUID();
                    }
                }
            }
            case MOON_RECKONING -> {
                if (wave == 1) {
                    for (int i = 0; i < 5; i++) {
                        Mob m = spawnTrialWolf(trial, owner, i % 2 == 0, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null, waveAngle, i, 5);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null, waveAngle, i, 3) == null) return false;
                    }
                    // Tier 3 promotion boss: Eclipse Pack Archon (balanced for Tier 2 hunters; true Alpha is summoned on the Anvil).
                    Mob boss = spawnTrialWolf(trial, owner, true, 255.0D * diffScale, 13.0D * diffScale, 1.42D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.moon_reckoning").withStyle(ChatFormatting.LIGHT_PURPLE), waveAngle, 2, 3);
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 11.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.60D);
                        setAttr(boss, Attributes.MOVEMENT_SPEED, 0.34D);
                        boss.getPersistentData().putFloat(CONTRACT_BOSS_DR_TAG, contractBossNaturalDr(HunterTrialType.MOON_RECKONING));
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
                                      double maxHealth, double attackDamage, double scale, Component customName,
                                      double waveBaseAngle, int slotIndex, int slotCount) {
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
        if (!HunterSpawnPlacer.placeMob(trial.level, trial.center, mob,
                7.0D, 12.0D, 6, 12, waveBaseAngle, slotIndex, slotCount, false)) {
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
                double reinforceAngle = trial.level.getRandom().nextDouble() * Mth.TWO_PI;
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null, reinforceAngle, 0, 2);
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null, reinforceAngle, 1, 2);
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

    private static void completeVictory(ActiveTrial trial, ServerPlayer owner, SilverForgeBlockEntity anvil) {
        if (!isEligibleForTrial(owner, trial.type, trial.adminForced)) {
            cleanupTrial(trial, owner, true, false);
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
        Vec3 centerVec = Vec3.atBottomCenterOf(trial.center);
        broadcastVisual(trial.level, trial.center, owner.getId(), HunterSkillVisualPacket.Kind.ALPHA_TRIAL_VICTORY,
                centerVec, owner.position(), (float) trial.type.arenaRadius(), trial.type.targetTier(), 0, 70);
        anvil.resetTrial();
        trial.level.playSound(null, trial.center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2F, 1.05F);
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

    private static void cleanupTrial(ActiveTrial trial, ServerPlayer owner, boolean failed, boolean anvilBroken) {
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
        if (trial.level.hasChunkAt(trial.center)
                && trial.level.getBlockEntity(trial.center) instanceof SilverForgeBlockEntity anvil
                && anvil.isContractTrialActive()
                && trial.ownerId.equals(anvil.getTrialOwner())) {
            anvil.resetTrial();
        }
        if (failed) {
            trial.level.playSound(null, trial.center, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.1F, 0.62F);
        }
        if (failed && owner != null) {
            if (anvilBroken) {
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.failed_broken",
                        trial.type.displayName()).withStyle(ChatFormatting.DARK_RED));
            } else {
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.failed",
                        trial.type.displayName()).withStyle(ChatFormatting.RED));
            }
        }
    }

    private static void broadcastVisual(ServerLevel level, BlockPos center, int casterId,
                                        HunterSkillVisualPacket.Kind kind, Vec3 origin, Vec3 target,
                                        float radius, int tier, int step, int duration) {
        HunterNetwork.sendWorldVisual(level, center,
                new HunterSkillVisualPacket(casterId, kind, origin, target, radius, tier, step, duration));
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

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.siege;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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
 * Village Wolf Siege defense event for Silver-Oath Hunters.
 * - Explicitly tracks kills (walking outside chunk load range or pushing raiders into portals never wins)
 * - Enforces per-village active cooldown (1 MC day) and natural cooldown (configured days)
 * - Aborts cleanly if player breaks oath, dies, logs out, abandons the village, or server stops
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VillageSiegeManager {
    public static final String SIEGE_MOB_TAG = "howlingwerewolf.village_siege_mob";
    public static final String SIEGE_ALLY_TAG = "howlingwerewolf.village_siege_ally";
    private static final double VILLAGE_SCAN_RADIUS = 56.0D;
    private static final double ABANDON_RADIUS = 72.0D;
    private static final int MAX_MISSING_TICKS = 100;

    public enum TriggerSource {
        MANUAL,
        NATURAL,
        ADMIN
    }

    private static final Map<UUID, ActiveSiege> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<Long, Long> NATURAL_COOLDOWN_UNTIL_DAY = new ConcurrentHashMap<>();

    private static final class ActiveSiege {
        final UUID leaderPlayerId;
        final ServerLevel level;
        final BlockPos center;
        final int hunterTier;
        final int totalWaves;
        final boolean adminForced;
        final ServerBossEvent bossBar;
        final Set<UUID> activeMobIds = new HashSet<>();
        final Set<UUID> alliedHunterIds = new HashSet<>();
        UUID bossId;
        boolean bossDroppedCores;
        int wave;
        int awayTicks;
        int missingTicks;
        int waveInitialCount = 1;

        ActiveSiege(ServerPlayer player, BlockPos center, int hunterTier, boolean adminForced) {
            this.leaderPlayerId = player.getUUID();
            this.level = player.serverLevel();
            this.center = center.immutable();
            this.hunterTier = hunterTier;
            this.totalWaves = hunterTier >= 2 ? 4 : 3;
            this.adminForced = adminForced;
            this.bossBar = new ServerBossEvent(
                    Component.translatable("bossbar.howlingwerewolf.village_siege", 1, totalWaves),
                    BossEvent.BossBarColor.BLUE,
                    BossEvent.BossBarOverlay.NOTCHED_6);
            this.bossBar.addPlayer(player);
        }
    }

    public static boolean hasActiveSiege(UUID playerId) {
        return ACTIVE.containsKey(playerId);
    }

    public static void cancelFor(ServerPlayer player) {
        if (player == null) return;
        ActiveSiege siege = ACTIVE.remove(player.getUUID());
        if (siege != null) failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_generic");
    }

    /** Clears natural siege village cooldowns (and optionally the target player's manual siege cooldown). */
    public static void clearSiegeCooldowns(ServerPlayer player) {
        NATURAL_COOLDOWN_UNTIL_DAY.clear();
        if (player != null) {
            HunterApi.get(player).ifPresent(data -> {
                data.resetManualSiegeCooldown();
                HunterNetwork.sync(player, data);
            });
        }
    }

    @SubscribeEvent
    public static void onBellInteract(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(Blocks.BELL)) return;
        ItemStack held = event.getItemStack();
        if (!held.is(ModItems.SILVER_INGOT.get()) && !held.is(ModItems.WEREWOLF_PELT.get())) return;
        if (!HunterApi.isHunter(player)) return;

        if (tryStart(player, event.getPos(), TriggerSource.MANUAL)) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    public static boolean tryStart(ServerPlayer player, BlockPos center, boolean adminForced) {
        return tryStart(player, center, adminForced ? TriggerSource.ADMIN : TriggerSource.MANUAL);
    }

    public static boolean tryStart(ServerPlayer player, BlockPos center, TriggerSource source) {
        if (!HunterApi.canParticipate(player)) return false;
        boolean adminForced = source == TriggerSource.ADMIN;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null || !data.hunterPathEnabled()) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        if (!data.villageSiegeEnabled()) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.disabled")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        if (!data.isHunter()) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.not_hunter")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        if (ACTIVE.containsKey(player.getUUID())) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.already_active")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.overworld_only")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            if (source != TriggerSource.NATURAL) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.not_peaceful")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        long regionKey = regionKey(center);
        long day = level.getDayTime() / 24000L;
        if (source == TriggerSource.MANUAL) {
            long tod = level.getDayTime() % 24000L;
            if (tod < 12500L || tod >= 23200L) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.night_only")
                        .withStyle(ChatFormatting.RED));
                return false;
            }
            int manualCdDays = HWConfig.SPEC.isLoaded() ? HWConfig.VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS.get() : 1;
            long remaining = data.remainingManualSiegeCooldownDays(day, manualCdDays);
            if (remaining > 0L) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.cooldown",
                        remaining).withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (countVillagersNear(level, center) < 1) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.need_villagers")
                        .withStyle(ChatFormatting.RED));
                return false;
            }
        } else if (source == TriggerSource.NATURAL) {
            if (countVillagersNear(level, center) < 1) return false;
        }

        ActiveSiege siege = new ActiveSiege(player, center, data.getTierLevel(), adminForced);
        ACTIVE.put(player.getUUID(), siege);
        spawnAlliedReinforcements(siege, player, siege.hunterTier >= 2 ? 2 : 1, true);
        if (!spawnWave(siege, player, 1)) {
            ACTIVE.remove(player.getUUID());
            failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_generic");
            return false;
        }
        if (source == TriggerSource.MANUAL) {
            data.setLastManualSiegeDay(day);
            HunterNetwork.sync(player, data);
        } else if (source == TriggerSource.NATURAL) {
            int natCd = HWConfig.SPEC.isLoaded() ? HWConfig.VILLAGE_SIEGE_COOLDOWN_DAYS.get() : 5;
            if (natCd > 0) NATURAL_COOLDOWN_UNTIL_DAY.put(regionKey, day + natCd);
        }

        HunterNetwork.sendCue(player, HunterNetwork.Cue.VILLAGE_BELL);
        level.playSound(null, center, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.8F, 1.0F);
        level.playSound(null, center, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.6F, 0.82F);
        level.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 0.5,
                36, 1.2, 2.2, 1.2, 0.08);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.begin", siege.totalWaves)
                .withStyle(ChatFormatting.AQUA));
        announceWave(siege, player);
        return true;
    }

    @SubscribeEvent
    public static void blockSiegeMobPortals(EntityTravelToDimensionEvent event) {
        if (event.getEntity().getTags().contains(SIEGE_MOB_TAG)
                || event.getEntity().getTags().contains(SIEGE_ALLY_TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMobReload(EntityJoinLevelEvent event) {
        Entity mob = event.getEntity();
        if (!event.loadedFromDisk() || event.getLevel().isClientSide
                || !(mob.getTags().contains(SIEGE_MOB_TAG) || mob.getTags().contains(SIEGE_ALLY_TAG))) return;
        if (ACTIVE.values().stream().noneMatch(s -> s.level == event.getLevel()
                && (s.activeMobIds.contains(mob.getUUID()) || s.alliedHunterIds.contains(mob.getUUID())))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onSiegeMobDeath(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!event.getEntity().getTags().contains(SIEGE_MOB_TAG)) return;
        UUID id = event.getEntity().getUUID();
        for (ActiveSiege siege : ACTIVE.values()) {
            if (siege.activeMobIds.remove(id)) {
                if (id.equals(siege.bossId) && !siege.bossDroppedCores && siege.hunterTier >= 3) {
                    siege.bossDroppedCores = true;
                    boolean fullMoon = HunterEquipmentEvents.isOverworldFullMoonNight(siege.level);
                    int cores = 1 + (siege.level.getRandom().nextFloat() < (fullMoon ? 0.60F : 0.35F) ? 1 : 0);
                    event.getEntity().spawnAtLocation(new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), cores));
                    siege.level.sendParticles(ParticleTypes.END_ROD, event.getEntity().getX(),
                            event.getEntity().getY() + 1.0D, event.getEntity().getZ(),
                            24, 0.5, 0.6, 0.5, 0.08);
                    ServerPlayer leader = siege.level.getServer().getPlayerList().getPlayer(siege.leaderPlayerId);
                    if (leader != null) {
                        leader.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.core_boss_drop", cores)
                                .withStyle(ChatFormatting.GOLD));
                    }
                }
                break;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ActiveSiege siege = ACTIVE.remove(player.getUUID());
            if (siege != null) failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_generic");
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ActiveSiege siege : ACTIVE.values()) {
            failSiege(siege, null, "message.howlingwerewolf.hunter.siege.failed_generic");
        }
        ACTIVE.clear();
        NATURAL_COOLDOWN_UNTIL_DAY.clear();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ServerLevel overworld = event.getServer().overworld();
        long time = overworld.getGameTime();

        if (time % 2400 == 0 && HWConfig.isVillageWolfSiegeEnabled()
                && HWConfig.VILLAGE_SIEGE_NATURAL_CHANCE.get() > 0.0D
                && overworld.getDifficulty() != Difficulty.PEACEFUL) {
            long tod = overworld.getDayTime() % 24000L;
            if (tod >= 13200L && tod < 21000L) {
                long day = overworld.getDayTime() / 24000L;
                double baseChance = HWConfig.VILLAGE_SIEGE_NATURAL_CHANCE.get();
                if (HunterEquipmentEvents.isOverworldFullMoonNight(overworld)) baseChance = Math.min(1.0D, baseChance * 1.5D);
                for (ServerPlayer player : overworld.players()) {
                    if (!HunterApi.canParticipate(player) || ACTIVE.containsKey(player.getUUID()) || !HunterApi.isHunter(player)) continue;
                    BlockPos pos = player.blockPosition();
                    long key = regionKey(pos);
                    if (day < NATURAL_COOLDOWN_UNTIL_DAY.getOrDefault(key, Long.MIN_VALUE)) continue;
                    if (countVillagersNear(overworld, pos) < 2) continue;
                    if (overworld.getRandom().nextDouble() < baseChance) {
                        tryStart(player, pos, TriggerSource.NATURAL);
                    }
                }
            }
        }

        if (ACTIVE.isEmpty()) return;
        Iterator<Map.Entry<UUID, ActiveSiege>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveSiege siege = it.next().getValue();
            if (!tickSiege(siege)) it.remove();
        }
    }

    private static boolean tickSiege(ActiveSiege siege) {
        ServerPlayer player = siege.level.getServer().getPlayerList().getPlayer(siege.leaderPlayerId);
        if (!HWConfig.isVillageWolfSiegeEnabled()
                || !HunterApi.canParticipate(player) || player.serverLevel() != siege.level
                || siege.level.getDifficulty() == Difficulty.PEACEFUL
                || !HunterApi.isHunter(player)) {
            failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_generic");
            return false;
        }
        if (player.blockPosition().distSqr(siege.center) > ABANDON_RADIUS * ABANDON_RADIUS) {
            siege.awayTicks++;
            if (siege.awayTicks > 20 * 12) {
                failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_abandoned");
                return false;
            }
        } else {
            siege.awayTicks = 0;
        }

        if (!siege.adminForced && siege.level.getGameTime() % 20 == 0
                && countVillagersNear(siege.level, siege.center) == 0) {
            failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_villagers");
            return false;
        }

        int alive = 0;
        boolean missing = false;
        Mob firstAlive = null;
        Iterator<UUID> mobIt = siege.activeMobIds.iterator();
        while (mobIt.hasNext()) {
            UUID id = mobIt.next();
            Entity e = siege.level.getEntity(id);
            if (e instanceof Mob mob) {
                if (mob.isAlive() && !mob.isDeadOrDying()) {
                    alive++;
                    if (firstAlive == null) firstAlive = mob;
                    if (mob.getTarget() == null || !mob.getTarget().isAlive()) {
                        Villager nearest = siege.level.getEntitiesOfClass(Villager.class,
                                        mob.getBoundingBox().inflate(32.0D), Villager::isAlive)
                                .stream().findFirst().orElse(null);
                        mob.setTarget(nearest != null ? nearest : player);
                    }
                } else {
                    missing = true; // Wait for a confirmed death, never infer it from zero health.
                }
            } else {
                missing = true;
            }
        }

        if (missing) {
            siege.missingTicks++;
            if (siege.missingTicks >= MAX_MISSING_TICKS) {
                failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_abandoned");
                return false;
            }
        } else {
            siege.missingTicks = 0;
        }

        if (firstAlive != null && siege.level.getGameTime() % 40 == 0) {
            AABB villageBox = new AABB(siege.center).inflate(64.0D);
            for (HunterEntity ally : siege.level.getEntitiesOfClass(HunterEntity.class, villageBox, HunterEntity::isAlive)) {
                if (ally.getTarget() == null) ally.setTarget(firstAlive);
            }
            for (SettlementLeaderEntity leader : siege.level.getEntitiesOfClass(SettlementLeaderEntity.class, villageBox,
                    l -> l.isAlive() && l.isWarden())) {
                if (leader.getTarget() == null) leader.setTarget(firstAlive);
            }
        }

        siege.bossBar.setName(Component.translatable("bossbar.howlingwerewolf.village_siege", siege.wave, siege.totalWaves));
        siege.bossBar.setProgress(Mth.clamp((float) alive / Math.max(1, siege.waveInitialCount), 0.05F, 1.0F));

        if (siege.activeMobIds.isEmpty()) {
            if (siege.wave < siege.totalWaves) {
                if (!spawnWave(siege, player, siege.wave + 1)) {
                    failSiege(siege, player, "message.howlingwerewolf.hunter.siege.failed_generic");
                    return false;
                }
                announceWave(siege, player);
            } else {
                completeVictory(siege, player);
                return false;
            }
        }
        return true;
    }

    private static void announceWave(ActiveSiege siege, ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.wave",
                siege.wave, siege.totalWaves).withStyle(ChatFormatting.GOLD));
        siege.level.playSound(null, siege.center, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 1.5F, 0.78F);
    }

    private static boolean spawnWave(ActiveSiege siege, ServerPlayer player, int wave) {
        siege.wave = wave;
        siege.activeMobIds.clear();
        Difficulty diff = siege.level.getDifficulty();
        double diffScale = diff == Difficulty.HARD ? 1.25D : (diff == Difficulty.EASY ? 0.80D : 1.0D);
        double tierHpScale = 1.0D + siege.hunterTier * 0.36D;
        double tierDmgScale = 1.0D + siege.hunterTier * 0.26D;
        double raiderArmor = siege.hunterTier * 2.5D;

        int count = 4 + wave + siege.hunterTier * 2;
        boolean finalWave = (wave == siege.totalWaves);

        for (int i = 0; i < count; i++) {
            boolean tribe = (siege.hunterTier >= 2 && i % 3 != 0)
                    || (siege.hunterTier == 1 && i % 2 == 0)
                    || (wave >= 2 && i % 2 == 0);
            Mob raider = spawnRaider(siege, player, tribe,
                    34.0D * diffScale * tierHpScale,
                    6.2D * diffScale * tierDmgScale,
                    1.0D + (tribe && siege.hunterTier >= 2 ? 0.05D : 0.0D),
                    null);
            if (raider == null) return false;
            if (raiderArmor > 0.0D) {
                setAttr(raider, Attributes.ARMOR, raiderArmor);
            }
            if (siege.hunterTier >= 2 && i == 0 && !finalWave) {
                setAttr(raider, Attributes.MAX_HEALTH, (68.0D + siege.hunterTier * 26.0D) * diffScale);
                raider.setHealth(raider.getMaxHealth());
                applyScale(raider, 1.18D);
                raider.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
                raider.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            }
        }
        if (finalWave) {
            if (countAliveAllies(siege) == 0) {
                spawnAlliedReinforcements(siege, player, 1, false);
            }
            Mob boss = spawnRaider(siege, player, true,
                    (115.0D + siege.hunterTier * 52.0D) * diffScale,
                    (8.5D + siege.hunterTier * 2.5D) * diffScale,
                    1.32D + siege.hunterTier * 0.04D,
                    Component.translatable("entity.howlingwerewolf.siege_packleader").withStyle(ChatFormatting.RED));
            if (boss == null) return false;
            siege.bossId = boss.getUUID();
            setAttr(boss, Attributes.ARMOR, 5.0D + siege.hunterTier * 2.5D);
            boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, siege.hunterTier >= 2 ? 1 : 0));
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            if (siege.hunterTier >= 3) {
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 300, 0));
            }
            for (int b = 0; b < siege.hunterTier; b++) {
                Mob guard = spawnRaider(siege, player, true,
                        (62.0D + siege.hunterTier * 20.0D) * diffScale,
                        (7.2D + siege.hunterTier * 1.4D) * diffScale,
                        1.14D,
                        null);
                if (guard == null) return false;
                setAttr(guard, Attributes.ARMOR, 4.0D + siege.hunterTier * 2.0D);
                guard.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            }
        }
        siege.waveInitialCount = siege.activeMobIds.size();
        return siege.waveInitialCount > 0 && (!finalWave || siege.bossId != null);
    }

    private static void spawnAlliedReinforcements(ActiveSiege siege, ServerPlayer player, int count, boolean announce) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            HunterEntity ally = ModEntities.HUNTER.get().create(siege.level);
            if (ally == null) continue;
            if (!placeMobSafely(siege.level, siege.center, ally, 7.0D, 12.0D)) continue;
            ally.setPersistenceRequired();
            ally.addTag(SIEGE_ALLY_TAG);
            ally.setCustomName(Component.translatable("entity.howlingwerewolf.siege_hunter_ally")
                    .withStyle(ChatFormatting.AQUA));
            ally.setCustomNameVisible(true);
            double allyHp = 38.0D + siege.hunterTier * 10.0D;
            setAttr(ally, Attributes.MAX_HEALTH, allyHp);
            ally.setHealth((float) allyHp);
            setAttr(ally, Attributes.ARMOR, 6.0D + siege.hunterTier * 2.0D);
            setAttr(ally, Attributes.ATTACK_DAMAGE, 4.5D + siege.hunterTier * 1.2D);
            boolean ranged = (i % 2 == 1);
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new ItemStack(ranged ? ModItems.HUNTER_CROSSBOW.get() : ModItems.SILVER_SWORD.get()));
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.SILVERHIDE_CHESTPLATE.get()));
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(ModItems.SILVERHIDE_BOOTS.get()));
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                ally.setDropChance(slot, 0.0F);
            }
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 400, 0, false, false));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 400, 0, false, false));
            if (siege.level.addFreshEntity(ally)) {
                siege.alliedHunterIds.add(ally.getUUID());
                siege.level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.1D, ally.getZ(),
                        16, 0.4D, 0.7D, 0.4D, 0.05D);
                spawned++;
            }
        }
        if (announce && spawned > 0) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.allies_arrived", spawned)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static int countAliveAllies(ActiveSiege siege) {
        int alive = 0;
        for (UUID id : siege.alliedHunterIds) {
            Entity e = siege.level.getEntity(id);
            if (e != null && e.isAlive()) alive++;
        }
        return alive;
    }

    private static void dismissAllies(ActiveSiege siege, boolean particles) {
        for (UUID id : siege.alliedHunterIds) {
            Entity e = siege.level.getEntity(id);
            if (e != null) {
                if (particles) {
                    siege.level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1.0D, e.getZ(),
                            14, 0.35D, 0.65D, 0.35D, 0.04D);
                }
                e.discard();
            }
        }
        siege.alliedHunterIds.clear();
    }

    private static Mob spawnRaider(ActiveSiege siege, ServerPlayer player, boolean tribe,
                                   double hp, double dmg, double scale, Component name) {
        Mob mob;
        if (tribe) {
            TribeWerewolfEntity t = ModEntities.TRIBE_WEREWOLF.get().create(siege.level);
            if (t == null) return null;
            mob = t;
        } else {
            WerewolfEntity w = ModEntities.WEREWOLF.get().create(siege.level);
            if (w == null) return null;
            mob = w;
        }
        applyScale(mob, scale);
        mob.refreshDimensions();
        if (!placeMobSafely(siege.level, siege.center, mob, 14.0D, 24.0D)) {
            return null;
        }
        mob.setPersistenceRequired();
        mob.addTag(SIEGE_MOB_TAG);
        mob.addTag(AlphaIntimidationService.EXEMPT_TAG);
        setAttr(mob, Attributes.MAX_HEALTH, hp);
        mob.setHealth((float) hp);
        setAttr(mob, Attributes.ATTACK_DAMAGE, dmg);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 400, 0, false, false));
        if (name != null) {
            mob.setCustomName(name);
            mob.setCustomNameVisible(true);
        }
        mob.setTarget(player);
        if (!siege.level.addFreshEntity(mob)) return null;
        siege.activeMobIds.add(mob.getUUID());
        return mob;
    }

    /** Probes collision-free, non-lava floor positions so underground/cliffside sieges cannot suffocate raiders. */
    private static boolean placeMobSafely(ServerLevel level, BlockPos center, Mob mob, double minDist, double maxDist) {
        var rng = level.getRandom();
        double[][] bands = { {minDist, maxDist}, {6.0D, minDist}, {1.5D, 6.0D} };
        for (double[] band : bands) {
            int attempts = band[0] >= minDist ? 28 : 14;
            for (int i = 0; i < attempts; i++) {
                double angle = rng.nextDouble() * Mth.TWO_PI;
                double dist = band[0] + rng.nextDouble() * (band[1] - band[0]);
                int sx = Mth.floor(center.getX() + Math.cos(angle) * dist);
                int sz = Mth.floor(center.getZ() + Math.sin(angle) * dist);
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
                if (Math.abs(surfaceY - center.getY()) <= 10 && tryPlaceAt(level, mob, sx, surfaceY, sz, rng.nextFloat() * 360.0F)) {
                    return true;
                }
                for (int dy = 0; dy <= 6; dy++) {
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

    private static void completeVictory(ActiveSiege siege, ServerPlayer player) {
        siege.bossBar.removeAllPlayers();
        dismissAllies(siege, true);
        HunterData data = HunterApi.get(player).orElse(null);
        int newRep = 0;
        if (data != null && data.isHunter()) {
            newRep = data.recordVillageSiegeVictory();
            com.howlingwerewolf.hunter.HunterAdvancements.villageSavior(player);
            HunterNetwork.sync(player, data);
        }
        player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 20 * 60 * 20, Math.max(0, newRep - 1)));
        give(player, new ItemStack(ModItems.SILVER_INGOT.get(), 4 + siege.hunterTier * 2));
        give(player, new ItemStack(ModItems.WEREWOLF_PELT.get(), 3 + siege.hunterTier));
        give(player, new ItemStack(HunterItems.WOLF_FANG.get(), 1 + siege.hunterTier));
        give(player, new ItemStack(HunterItems.LUNAR_QUENCH_DUST.get(), 1 + siege.hunterTier / 2));
        if (siege.hunterTier >= 1) {
            give(player, new ItemStack(HunterItems.SILVER_REPAIR_KIT.get(), 1));
        }
        give(player, new ItemStack(Items.EMERALD, 6 + newRep * 2));
        if (siege.hunterTier >= 3 && !siege.bossDroppedCores) {
            boolean fullMoon = HunterEquipmentEvents.isOverworldFullMoonNight(siege.level);
            int cores = 1 + (siege.level.getRandom().nextFloat() < (fullMoon ? 0.60F : 0.35F) ? 1 : 0);
            give(player, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), cores));
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.core_boss_drop", cores)
                    .withStyle(ChatFormatting.GOLD));
        }

        siege.level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.3F, 1.1F);
        siege.level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 2.2, player.getZ(),
                42, 1.5, 1.2, 1.5, 0.14);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.victory",
                newRep,
                Math.round((data != null ? data.villagerDiscountRate() : 0.0F) * 100),
                Math.round((data != null ? data.wardenDiscountRate() : 0.0F) * 100))
                .withStyle(ChatFormatting.GOLD));
    }

    private static void failSiege(ActiveSiege siege, ServerPlayer player, String reasonKey) {
        siege.bossBar.removeAllPlayers();
        dismissAllies(siege, player != null);
        for (UUID id : siege.activeMobIds) {
            Entity e = siege.level.getEntity(id);
            if (e != null) e.discard();
        }
        siege.activeMobIds.clear();
        if (player != null) {
            player.sendSystemMessage(Component.translatable(reasonKey).withStyle(ChatFormatting.RED));
        }
    }

    private static int countVillagersNear(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(VILLAGE_SCAN_RADIUS), Villager::isAlive).size();
    }

    private static long regionKey(BlockPos pos) {
        return (((long) (pos.getX() >> 6)) << 32) ^ ((pos.getZ() >> 6) & 0xFFFFFFFFL);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static void setAttr(Mob mob, Attribute attr, double val) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }

    private static void applyScale(Mob mob, double scale) {
        if (mob instanceof WerewolfEntity w) w.setHunterScale((float) scale);
        else if (mob instanceof TribeWerewolfEntity t) t.setHunterScale((float) scale);
    }

    private VillageSiegeManager() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial.stage;

import com.howlingwerewolf.capability.ModAttachments;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

public final class StageTrialEncounters {
    private static final String ALTAR = "Altar";
    private static final String OWNER = "Owner";
    private static final String START = "StartedAt";
    private static final String COMPANION_ATTACKER = "CompanionAttacker";
    private static final String COMPANION_THREAT_UNTIL = "CompanionThreatUntil";
    private static final int[] SPAWN_HEIGHTS = {0, -1, 1, -2, 2, -3, 3, -4, 4};
    private static final double INNER_WARD = 14;
    private static final double WARD_HEIGHT = 12;

    private record Spawn(EntityType<? extends Mob> type, int weight, int cap, int firstWave) {
        Spawn(EntityType<? extends Mob> type, int weight) {
            this(type, weight, 7, 1);
        }
    }

    private static final List<Spawn> OVERWORLD = List.of(
            new Spawn(EntityTypes.ZOMBIE, 5), new Spawn(EntityTypes.SKELETON, 4), new Spawn(EntityTypes.SPIDER, 4),
            new Spawn(EntityTypes.CREEPER, 3), new Spawn(EntityTypes.PILLAGER, 3),
            new Spawn(EntityTypes.WITCH, 2, 1, 1), new Spawn(EntityTypes.VINDICATOR, 3, 1, 2));
    private static final List<Spawn> NETHER = List.of(
            new Spawn(EntityTypes.WITHER_SKELETON, 4), new Spawn(EntityTypes.BLAZE, 1, 2, 1),
            new Spawn(EntityTypes.PIGLIN_BRUTE, 2), new Spawn(EntityTypes.PIGLIN, 5),
            new Spawn(EntityTypes.HOGLIN, 3), new Spawn(EntityTypes.MAGMA_CUBE, 4));
    private static List<Spawn> endPool() {
        return List.of(new Spawn(EntityTypes.ENDERMAN, 6), new Spawn(EntityTypes.SHULKER, 1, 1, 1),
                new Spawn(EntityTypes.ENDERMITE, 4, 2, 1), new Spawn(EntityTypes.PHANTOM, 4, 2, 1),
                new Spawn(ModEntities.HUNTER.get(), 4, 2, 1));
    }

    static List<Mob> spawnWave(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner,
                               StageTrialType stage, int wave) {
        List<Spawn> pool = switch (stage) {
            case OVERWORLD -> OVERWORLD;
            case NETHER -> NETHER;
            case END -> endPool();
        };
        RandomSource random = level.getRandom();
        int count = 4 + random.nextInt(4);
        boolean finalWave = wave == StageTrialType.WAVES;
        List<Mob> spawned = new ArrayList<>(count + 1);
        var counts = new HashMap<EntityType<?>, Integer>();
        BlockPos center = altar.getBlockPos();
        double startAngle = random.nextDouble() * Math.TAU;
        for (int i = 0; i < count + (finalWave ? 1 : 0); i++) {
            Mob mob;
            if (i == count) {
                mob = StageTrialBosses.create(level, stage);
            } else {
                var eligible = pool.stream().filter(entry -> wave >= entry.firstWave
                        && counts.getOrDefault(entry.type, 0) < entry.cap).toList();
                EntityType<? extends Mob> type = choose(random, eligible);
                counts.merge(type, 1, Integer::sum);
                mob = type.create(level, EntitySpawnReason.TRIGGERED);
            }
            if (mob == null || !spawn(level, altar, owner, stage, mob, startAngle + i * Math.TAU / (count + 1))) {
                spawned.forEach(Entity::discard);
                return List.of();
            }
            spawned.add(mob);
        }
        return spawned;
    }

    private static EntityType<? extends Mob> choose(RandomSource random, List<Spawn> choices) {
        int roll = random.nextInt(choices.stream().mapToInt(Spawn::weight).sum());
        for (Spawn choice : choices) {
            roll -= choice.weight;
            if (roll < 0) return choice.type;
        }
        throw new IllegalStateException("Empty realm trial mob pool");
    }

    private static boolean spawn(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner,
                                 StageTrialType stage, Mob mob, double angle) {
        BlockPos center = altar.getBlockPos();
        CompoundTag state = state(mob);
        state.putLong(ALTAR, center.asLong());
        state.store(OWNER, UUIDUtil.CODEC, owner.getUUID());
        state.putLong(START, altar.getStageStartedAt());
        mark(mob, state);
        if (!StageTrialBosses.isBoss(mob)) {
            prepareNativeMob(mob);
            scaleWaveHealth(mob, stage);
        }
        configure(mob);

        double radius = 6 + level.getRandom().nextDouble() * 3;
        BlockPos preferred = BlockPos.containing(Vec3.atBottomCenterOf(center)
                .add(Math.cos(angle) * radius, 1, Math.sin(angle) * radius));
        Predicate<Vec3> inRing = position -> insideWard(position, center, 11) && !insideWard(position, center, 4);
        BlockPos spot = findSpot(level, mob, preferred, center, 4, inRing);
        if (spot == null) spot = findSpot(level, mob, center.above(), center, 11, inRing);
        if (spot == null) return false;
        mob.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, owner.getYRot() + 180, 0);
        setTarget(mob, owner);
        return level.addFreshEntity(mob);
    }

    private static void prepareNativeMob(Mob mob) {
        // Explicit equipment avoids natural spawn extras such as jockeys and patrol captains.
        var type = mob.getType();
        if (type == EntityTypes.SKELETON) mob.setItemSlot(EquipmentSlot.MAINHAND, Items.BOW.getDefaultInstance());
        if (type == EntityTypes.PILLAGER) mob.setItemSlot(EquipmentSlot.MAINHAND, Items.CROSSBOW.getDefaultInstance());
        if (type == EntityTypes.VINDICATOR || type == EntityTypes.PIGLIN_BRUTE) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, Items.IRON_AXE.getDefaultInstance());
        }
        if (type == EntityTypes.WITHER_SKELETON) mob.setItemSlot(EquipmentSlot.MAINHAND, Items.STONE_SWORD.getDefaultInstance());
        if (mob instanceof Piglin) {
            var weapon = mob.getRandom().nextBoolean() ? Items.GOLDEN_SWORD : Items.CROSSBOW;
            mob.setItemSlot(EquipmentSlot.MAINHAND, weapon.getDefaultInstance());
        }
        if (mob instanceof AbstractPiglin piglin) piglin.setImmuneToZombification(true);
        if (mob instanceof Hoglin hoglin) hoglin.setImmuneToZombification(true);
        if (mob instanceof MagmaCube magma) magma.setSize(2, true);
        if (type == EntityTypes.ENDERMITE) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5);
        }
        if (type == ModEntities.HUNTER.get()) {
            var weapon = (mob.getRandom().nextBoolean() ? ModItems.SILVER_SWORD : ModItems.HUNTER_CROSSBOW).get();
            var stack = weapon.getDefaultInstance();
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            mob.setItemSlot(EquipmentSlot.MAINHAND, stack);
        }
    }

    private static void scaleWaveHealth(Mob mob, StageTrialType stage) {
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * stage.waveHealthMultiplier());
        mob.setHealth(mob.getMaxHealth());
    }

    private static void configure(Mob mob) {
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        refreshGlow(mob);
    }

    private static void refreshGlow(Mob mob) {
        var glow = mob.getEffect(MobEffects.GLOWING);
        if (glow == null || glow.getDuration() < 40) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false, false));
        }
    }

    static boolean tick(ServerLevel level, RitualAltarBlockEntity altar, ServerPlayer owner, Mob mob) {
        BlockPos center = altar.getBlockPos();
        if (!insideWard(mob.position(), center, AlphaTrialManager.BARRIER_RADIUS)) {
            BlockPos safe = findSpot(level, mob, center.above(), center, 11, position -> true);
            if (safe == null) return false;
            mob.teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.resetFallDistance();
        }
        if (mob instanceof Phantom && mob.getY() > center.getY() + 8) {
            mob.setDeltaMovement(mob.getDeltaMovement().add(0, -0.10, 0));
        }
        refreshGlow(mob);
        LivingEntity retaliate = companionAttacker(mob, level);
        LivingEntity target = retaliate == null ? owner : retaliate;
        setTarget(mob, target);
        StageTrialBosses.tick(level, altar, mob, target, owner);
        return true;
    }

    private static void setTarget(Mob mob, LivingEntity target) {
        if (mob instanceof AbstractPiglin || mob instanceof Hoglin) {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
            if (mob instanceof AbstractPiglin) {
                mob.getBrain().setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, target.getUUID(), 40);
            }
            mob.getBrain().eraseMemory(MemoryModuleType.AVOID_TARGET);
        } else if (mob.getTarget() != target) {
            mob.setTarget(target);
            if (mob instanceof Enderman enderman) {
                enderman.setPersistentAngerTarget(EntityReference.of(target));
                enderman.startPersistentAngerTimer();
            }
        }
    }

    static @Nullable BlockPos findSpot(ServerLevel level, Mob mob, BlockPos near, BlockPos center, int radius,
                                       Predicate<Vec3> accepts) {
        for (BlockPos column : BlockPos.spiralAround(near, radius, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            for (int dy : SPAWN_HEIGHTS) {
                BlockPos feet = column.offset(0, dy, 0);
                Vec3 position = Vec3.atBottomCenterOf(feet);
                if (!insideWard(position, center, AlphaTrialManager.BARRIER_RADIUS - 0.75) || !accepts.test(position)) continue;
                BlockPos floor = feet.below();
                if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
                var bounds = mob.getBoundingBox().move(position.subtract(mob.position()));
                if (level.noCollision(mob, bounds) && !level.containsAnyLiquid(bounds)
                        && level.isUnobstructed(mob, net.minecraft.world.phys.shapes.Shapes.create(bounds))) {
                    return feet.immutable();
                }
            }
        }
        return null;
    }

    static boolean insideWard(Vec3 position, BlockPos center, double radius) {
        return Math.abs(position.y - center.getY()) <= WARD_HEIGHT
                && position.subtract(Vec3.atBottomCenterOf(center)).horizontalDistanceSqr() <= radius * radius;
    }

    static CompoundTag state(Entity entity) {
        CompoundTag tag = entity.getAttached(ModAttachments.REALM_TRIAL_MOB);
        return tag == null ? new CompoundTag() : tag;
    }

    static void mark(Entity entity, CompoundTag state) {
        entity.setAttached(ModAttachments.REALM_TRIAL_MOB, state);
    }

    static boolean belongsTo(Mob mob, RitualAltarBlockEntity altar) {
        CompoundTag state = state(mob);
        return isTrialMob(mob) && state.getLongOr(ALTAR, 0) == altar.getBlockPos().asLong()
                && state.read(OWNER, UUIDUtil.CODEC).filter(id -> id.equals(altar.getTrialOwner())).isPresent()
                && state.getLongOr(START, -1) == altar.getStageStartedAt();
    }

    public static @Nullable RitualAltarBlockEntity activeAltar(Mob mob, ServerLevel level) {
        BlockPos center = BlockPos.of(state(mob).getLongOr(ALTAR, 0));
        if (!level.hasChunkAt(center)) return null;
        return level.getBlockEntity(center) instanceof RitualAltarBlockEntity altar
                && altar.isTrialActive() && altar.getStageType() != null && belongsTo(mob, altar) ? altar : null;
    }

    static boolean isParticipant(LivingEntity target, UUID ownerId) {
        if (target instanceof ServerPlayer player) return ownerId.equals(player.getUUID());
        if (target instanceof WerewolfCompanionEntity companion) {
            ServerPlayer owner = companion.owner();
            return owner != null && ownerId.equals(owner.getUUID());
        }
        return false;
    }

    public static boolean isTrialMob(Entity entity) { return entity.hasAttached(ModAttachments.REALM_TRIAL_MOB); }
    public static boolean isBoss(Entity entity) { return StageTrialBosses.isBoss(entity); }
    public static boolean isFireImmune(Entity entity) { return StageTrialBosses.isBoss(entity, StageTrialType.NETHER); }
    public static boolean isWindingUp(Entity entity) { return StageTrialBosses.isWindingUp(entity); }

    public static boolean allowsTarget(Mob mob, @Nullable LivingEntity target) {
        if (target == null || !isTrialMob(mob)) return true;
        CompoundTag state = state(mob);
        return state.read(OWNER, UUIDUtil.CODEC).filter(owner -> isParticipant(target, owner)).isPresent();
    }

    public static void retaliateAgainstCompanion(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Mob mob) || !isTrialMob(mob)
                || !(source.getEntity() instanceof WerewolfCompanionEntity companion)) return;
        CompoundTag state = state(victim);
        if (!allowsTarget(mob, companion)) return;
        state.store(COMPANION_ATTACKER, UUIDUtil.CODEC, companion.getUUID());
        state.putLong(COMPANION_THREAT_UNTIL, victim.level().getGameTime() + 100);
    }

    private static @Nullable LivingEntity companionAttacker(Mob mob, ServerLevel level) {
        CompoundTag state = state(mob);
        if (state.getLongOr(COMPANION_THREAT_UNTIL, 0) <= level.getGameTime()) return null;
        Entity attacker = state.read(COMPANION_ATTACKER, UUIDUtil.CODEC).map(level::getEntity).orElse(null);
        return attacker instanceof WerewolfCompanionEntity companion && companion.isAlive()
                && allowsTarget(mob, companion)
                && insideWard(companion.position(), BlockPos.of(state.getLongOr(ALTAR, 0)), AlphaTrialManager.BARRIER_RADIUS)
                ? companion : null;
    }

    public static boolean isInfighting(LivingEntity victim, DamageSource source) {
        return isTrialMob(victim) && source.getEntity() != null && isTrialMob(source.getEntity());
    }

    public static float reduceBossDamage(LivingEntity victim, DamageSource source, float damage) {
        StageTrialType stage = StageTrialBosses.kind(victim);
        return stage != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.GENERIC_KILL)
                ? damage * stage.bossDamageMultiplier() : damage;
    }

    public static boolean allowsTeleport(Entity entity, double x, double y, double z) {
        return !isTrialMob(entity) || insideWard(new Vec3(x, y, z), BlockPos.of(state(entity).getLongOr(ALTAR, 0)), INNER_WARD);
    }

    public static void prepareSplitChild(MagmaCube parent, MagmaCube child, RitualAltarBlockEntity altar) {
        mark(child, state(parent).copy());
        scaleWaveHealth(child, altar.getStageType());
        configure(child);
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && isTrialMob(mob)) configure(mob);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register(StageTrialEncounters::forgetDefeatedMob);
    }

    private static void forgetDefeatedMob(Entity entity, ServerLevel level) {
        if (!(entity instanceof Mob mob) || !isTrialMob(mob)
                || mob.getRemovalReason() == null || !mob.getRemovalReason().shouldDestroy()) return;
        RitualAltarBlockEntity altar = activeAltar(mob, level);
        if (altar != null) altar.removeStageMob(mob.getUUID());
    }

    public static void cleanUpOrphan(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !mob.isAlive() || !isTrialMob(mob)) return;
        BlockPos center = BlockPos.of(state(mob).getLongOr(ALTAR, 0));
        if (!level.hasChunkAt(center)) return;
        RitualAltarBlockEntity altar = activeAltar(mob, level);
        if (altar == null || !altar.tracksStageMob(mob.getUUID())) mob.discard();
    }

    private StageTrialEncounters() {}
}

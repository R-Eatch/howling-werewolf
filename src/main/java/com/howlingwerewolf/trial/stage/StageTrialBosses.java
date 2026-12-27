/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial.stage;

import com.howlingwerewolf.ModernSkin;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

final class StageTrialBosses {
    private static final String BOSS_KIND = "BossKind";
    private static final String WINDUP = "Windup";
    private static final String IMPACT = "Impact";
    private static final double FIRE_RADIUS = 5.5;
    private static final int FIRE_EXPANSION_TICKS = 9;
    private static final int DASH_TICKS = 8;
    private static final int[] VOLLEY_ANGLES = {-10, 0, 10};
    private static final float VOLLEY_SPEED = 1.65F;

    private enum Move {
        POUNCE(120, 14, 4, 10), HOWL(170, 18, 0, 5.5),
        CINDER_RING(150, 20, 0, 5.5), LUNGE(110, 12, 4.5, 12),
        VOLLEY(105, 8, 4, 14), SLAM(150, 16, 0, 4.8);

        final int cooldown;
        final int warning;
        final double minRange;
        final double maxRange;

        Move(int cooldown, int warning, double minRange, double maxRange) {
            this.cooldown = cooldown;
            this.warning = warning;
            this.minRange = minRange;
            this.maxRange = maxRange;
        }

        String cooldownKey() { return "Next" + name(); }

        boolean inRange(double distanceSqr) {
            return distanceSqr >= minRange * minRange && distanceSqr <= maxRange * maxRange;
        }
    }

    static @Nullable Mob create(ServerLevel level, StageTrialType stage) {
        Mob boss = stage == StageTrialType.END ? ModEntities.HUNTER.get().create(level, EntitySpawnReason.TRIGGERED)
                : ModEntities.WEREWOLF.get().create(level, EntitySpawnReason.TRIGGERED);
        if (boss == null) return null;

        Difficulty difficulty = level.getDifficulty();
        CompoundTag state = StageTrialEncounters.state(boss);
        state.putByte(BOSS_KIND, (byte) stage.stageNumber());
        for (Move move : moves(stage)) state.putLong(move.cooldownKey(), level.getGameTime() + move.cooldown);
        StageTrialEncounters.mark(boss, state);

        switch (stage) {
            case OVERWORLD -> {
                stats(boss, scaled(difficulty, 70, 90, 115), 4, scaled(difficulty, 4, 5, 6.5F), 0.31, 0.30, 1.12);
                name(boss, "forest_wolf", ChatFormatting.GREEN);
                ((WerewolfEntity) boss).setTrialCoats(ModernSkin.ASHEN, WerewolfSkin.ASHEN);
            }
            case NETHER -> {
                stats(boss, scaled(difficulty, 175, 220, 275), 10,
                        StageTrialType.netherBossAttack(scaled(difficulty, 10, 12, 15)), 0.34, 0.60, 1.28);
                name(boss, "nether_boss", ChatFormatting.GOLD);
                ((WerewolfEntity) boss).setTrialCoats(ModernSkin.RUSTY, WerewolfSkin.ADRIAN);
            }
            case END -> {
                // Compensate for v1.8.0 T0 Silverhide (46% -> 9.76% vs wolf) and Silver Sword (1.5x -> 1.3x) rebalance
                // so the Werewolf End Trial Captain preserves its exact v1.7.0 effective HP and melee pressure.
                stats(boss, scaled(difficulty, 368, 450, 550), 10, scaled(difficulty, 7.5F, 9.25F, 11.5F), 0.34, 0.65, 1.18);
                name(boss, "hunter_captain", ChatFormatting.AQUA);
                equip(boss, EquipmentSlot.HEAD, new ItemStack(ModItems.SILVERHIDE_HELMET.get()));
                equip(boss, EquipmentSlot.CHEST, new ItemStack(ModItems.SILVERHIDE_CHESTPLATE.get()));
                equip(boss, EquipmentSlot.LEGS, new ItemStack(ModItems.SILVERHIDE_LEGGINGS.get()));
                equip(boss, EquipmentSlot.FEET, new ItemStack(ModItems.SILVERHIDE_BOOTS.get()));
                equip(boss, EquipmentSlot.MAINHAND, new ItemStack(ModItems.SILVER_SWORD.get()));
                boss.setItemSlot(EquipmentSlot.OFFHAND, Items.CROSSBOW.getDefaultInstance());
            }
        }
        return boss;
    }

    private static List<Move> moves(StageTrialType stage) {
        return switch (stage) {
            case OVERWORLD -> List.of(Move.HOWL, Move.POUNCE);
            case NETHER -> List.of(Move.CINDER_RING, Move.LUNGE);
            case END -> List.of(Move.SLAM, Move.VOLLEY);
        };
    }

    private static void stats(Mob boss, double health, double armor, double attack, double speed, double knockback, double scale) {
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        boss.getAttribute(Attributes.ARMOR).setBaseValue(armor);
        boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack);
        boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(knockback);
        boss.getAttribute(Attributes.SCALE).setBaseValue(scale);
        boss.refreshDimensions();
        boss.setHealth(boss.getMaxHealth());
    }

    private static void equip(Mob boss, EquipmentSlot slot, ItemStack stack) {
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        boss.setItemSlot(slot, stack);
    }

    private static void name(Mob boss, String key, ChatFormatting color) {
        boss.setCustomName(Component.translatable("entity.howlingwerewolf.trial_" + key).withStyle(color, ChatFormatting.BOLD));
        boss.setCustomNameVisible(true);
    }

    private static float scaled(Difficulty difficulty, float easy, float normal, float hard) {
        return switch (difficulty) {
            case EASY -> easy;
            case HARD -> hard;
            default -> normal;
        };
    }

    static @Nullable StageTrialType kind(Entity entity) {
        return StageTrialType.byNumber(StageTrialEncounters.state(entity).getByteOr(BOSS_KIND, (byte) 0));
    }

    static boolean isBoss(Entity entity) { return kind(entity) != null; }
    static boolean isBoss(Entity entity, StageTrialType stage) { return kind(entity) == stage; }

    static boolean isWindingUp(Entity entity) {
        return isBoss(entity) && StageTrialEncounters.state(entity).getLongOr(IMPACT, 0) > entity.level().getGameTime();
    }

    static void tick(ServerLevel level, RitualAltarBlockEntity altar, Mob boss, LivingEntity target, ServerPlayer owner) {
        StageTrialType stage = kind(boss);
        if (stage == null) return;
        long now = level.getGameTime();
        if (stage == StageTrialType.NETHER && now % 4 == 0) fireAura(level, boss, now);
        CompoundTag state = StageTrialEncounters.state(boss);
        for (Move move : moves(stage)) {
            if (!state.getStringOr(WINDUP, "").equals(move.name())) continue;
            resolveMove(level, altar, boss, stage == StageTrialType.END ? owner : target, state, move, now);
            return;
        }
        LivingEntity aim = stage == StageTrialType.END ? owner : target;
        for (Move move : moves(stage)) {
            if (now < state.getLongOr(move.cooldownKey(), 0) || !move.inRange(boss.distanceToSqr(aim))) continue;
            if (move == Move.VOLLEY && !boss.hasLineOfSight(aim)) continue;
            state.putString(WINDUP, move.name());
            state.putLong(IMPACT, now + move.warning);
            state.putLong(move.cooldownKey(), now + move.cooldown);
            warn(level, boss, move);
            resolveMove(level, altar, boss, aim, state, move, now);
            return;
        }
    }

    private static void warn(ServerLevel level, Mob boss, Move move) {
        switch (move) {
            case VOLLEY -> level.playSound(null, boss, SoundEvents.CROSSBOW_LOADING_START.value(), SoundSource.HOSTILE, 1.3F, 1.04F);
            case SLAM -> level.playSound(null, boss, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.8F, 0.65F);
            case CINDER_RING, LUNGE -> level.playSound(null, boss, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.3F, 0.65F);
            case POUNCE -> level.playSound(null, boss, ModSounds.classicWolfSounds().growlSound().value(), SoundSource.HOSTILE, 1.0F, 1.05F);
            case HOWL -> level.playSound(null, boss, ModSounds.STAGE_TRIAL_HOWL, SoundSource.HOSTILE, 1.4F, 0.90F);
        }
    }

    private static void resolveMove(ServerLevel level, RitualAltarBlockEntity altar, Mob boss, LivingEntity target,
                                    CompoundTag state, Move move, long now) {
        int age = (int) (now - state.getLongOr(IMPACT, 0));
        if (age < 0) {
            if (move == Move.LUNGE || move == Move.POUNCE) boss.setPose(Pose.CROUCHING);
            boss.getNavigation().stop();
            boss.setDeltaMovement(boss.getDeltaMovement().multiply(0.35, 1, 0.35));
            boss.getLookControl().setLookAt(target, 30, 30);
            if (now % 2 == 0) telegraph(level, boss, move, 1 + age / (double) move.warning);
            return;
        }

        switch (move) {
            case VOLLEY -> volley(level, boss, target);
            case SLAM, HOWL -> shockwave(level, altar, boss, move == Move.SLAM);
            case CINDER_RING -> {
                if (age == 0) setPoint(state, boss.position());
                if (age < FIRE_EXPANSION_TICKS) {
                    cinderRing(level, altar, boss, state, age);
                    return;
                }
            }
            case LUNGE, POUNCE -> {
                boss.setPose(Pose.STANDING);
                if (age < DASH_TICKS) {
                    dash(level, altar, boss, target, state, age, move == Move.LUNGE);
                    return;
                }
            }
        }
        state.remove(WINDUP);
        state.remove(IMPACT);
        state.remove("MoveHits");
    }

    private static void telegraph(ServerLevel level, Mob boss, Move move, double progress) {
        switch (move) {
            case VOLLEY -> level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getEyeY() - 0.25, boss.getZ(),
                    4, 0.25, 0.18, 0.25, 0.017);
            case SLAM -> ring(level, ParticleTypes.END_ROD, boss.position().add(0, 0.18, 0), 4.5, 28, progress);
            case CINDER_RING -> ring(level, ParticleTypes.SMALL_FLAME, boss.position().add(0, 0.1 + progress, 0),
                    1.3 + progress, 25, progress);
            case LUNGE -> level.sendParticles(ParticleTypes.FLAME, boss.getX(), boss.getY() + 0.45, boss.getZ(),
                    14, 0.45, 0.22, 0.45, 0.04);
            case POUNCE -> level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, boss.getX(), boss.getY() + 0.40, boss.getZ(),
                    9, 0.48, 0.24, 0.48, 0.017);
            case HOWL -> ring(level, ParticleTypes.SPORE_BLOSSOM_AIR, boss.position().add(0, 0.25, 0),
                    0.9 + 3.6 * progress, 24, progress);
        }
    }

    private static void volley(ServerLevel level, Mob boss, LivingEntity target) {
        Vec3 horizontal = target.position().subtract(boss.position()).multiply(1, 0, 1);
        for (int angle : VOLLEY_ANGLES) {
            ItemStack silver = Items.TIPPED_ARROW.getDefaultInstance();
            silver.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0xD6E9FA), List.of(), Optional.empty()));
            Arrow arrow = new Arrow(level, boss, silver, boss.getOffhandItem());
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            // Vanilla multiplies arrow base damage by impact speed.
            arrow.setBaseDamage(scaled(level.getDifficulty(), 5, 6.5F, 8) / VOLLEY_SPEED);
            Vec3 aim = horizontal.yRot((float) Math.toRadians(angle));
            arrow.shoot(aim.x, target.getY(0.55) - arrow.getY() + horizontal.length() * 0.08, aim.z, VOLLEY_SPEED, 0.0F);
            level.addFreshEntity(arrow);
        }
        level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getEyeY() - 0.2, boss.getZ(),
                14, 0.25, 0.15, 0.25, 0.07);
        level.playSound(null, boss, SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1.5F, 1.12F);
    }

    private static void shockwave(ServerLevel level, RitualAltarBlockEntity altar, Mob boss, boolean silver) {
        Vec3 feet = boss.position();
        double radius = 4.5;
        ring(level, silver ? ParticleTypes.END_ROD : ParticleTypes.SPORE_BLOSSOM_AIR,
                feet.add(0, 0.25, 0), radius, 42, 0);
        if (silver) level.playSound(null, boss, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.5F, 0.9F);
        else boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0));
        float damage = silver ? scaled(level.getDifficulty(), 6.5F, 8.5F, 11) : scaled(level.getDifficulty(), 3, 4, 5);
        for (LivingEntity target : participants(level, altar, feet, radius, 2)) {
            if (feet.distanceToSqr(target.position()) > radius * radius) continue;
            DamageSource source = level.damageSources().indirectMagic(boss, boss);
            if (target.hurtServer(level, source, damage) && silver) {
                target.knockback(0.9, boss.getX() - target.getX(), boss.getZ() - target.getZ(), source, damage);
            }
        }
    }

    private static void cinderRing(ServerLevel level, RitualAltarBlockEntity altar, Mob boss, CompoundTag state, int age) {
        Vec3 origin = getPoint(state);
        double radius = FIRE_RADIUS * (age + 1) / FIRE_EXPANSION_TICKS;
        double previous = FIRE_RADIUS * age / FIRE_EXPANSION_TICKS;
        ring(level, ParticleTypes.FLAME, origin.add(0, 0.18, 0), radius, 16 + age * 2, age * 0.13);
        DamageSource fire = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(DamageTypes.ON_FIRE), boss);
        for (LivingEntity target : participants(level, altar, origin, radius, 0.9)) {
            double distance = target.position().subtract(origin).horizontalDistance();
            if (distance <= radius && distance >= Math.max(0, previous - 0.45)
                    && Math.abs(target.getY() - origin.y) <= 0.85 && markHit(state, target)
                    && !target.hasEffect(MobEffects.FIRE_RESISTANCE)
                    && target.hurtServer(level, fire, scaled(level.getDifficulty(), 5, 6.3F, 7.7F))) {
                target.igniteForSeconds(4);
            }
        }
    }

    private static void dash(ServerLevel level, RitualAltarBlockEntity altar, Mob boss, LivingEntity target,
                             CompoundTag state, int age, boolean blazing) {
        if (age == 0) setPoint(state, target.position().subtract(boss.position()).multiply(1, 0, 1).normalize());
        Vec3 direction = getPoint(state);
        Vec3 feet = boss.position();
        Vec3 velocity = direction.scale(blazing ? 1.45 : 1.25);
        boss.getNavigation().stop();
        if (StageTrialEncounters.insideWard(feet.add(velocity), altar.getBlockPos(), 17)) {
            double lift = !blazing && age == 0 ? 0.34 : boss.getDeltaMovement().y;
            boss.setDeltaMovement(velocity.x, lift, velocity.z);
        }
        level.sendParticles(blazing ? ParticleTypes.FLAME : ParticleTypes.SPORE_BLOSSOM_AIR, boss.getX(), boss.getY() + 0.45, boss.getZ(),
                14, 0.55, 0.35, 0.55, 0.06);
        DamageSource source = level.damageSources().mobAttack(boss);
        float damage = (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (LivingEntity hit : participants(level, altar, feet, 2.1, 1.4)) {
            if (hit.distanceToSqr(boss) <= 2.1 * 2.1 && boss.hasLineOfSight(hit) && markHit(state, hit)
                    && hit.hurtServer(level, source, damage)) {
                if (!blazing) hit.knockback(0.38, boss.getX() - hit.getX(), boss.getZ() - hit.getZ(), source, damage);
                else if (!hit.hasEffect(MobEffects.FIRE_RESISTANCE)) hit.igniteForSeconds(2);
            }
        }
    }

    private static List<LivingEntity> participants(ServerLevel level, RitualAltarBlockEntity altar,
                                                   Vec3 origin, double radius, double height) {
        var area = new AABB(origin, origin).inflate(radius, height, radius);
        return level.getEntitiesOfClass(LivingEntity.class, area, target -> target.isAlive()
                && StageTrialEncounters.isParticipant(target, altar.getTrialOwner()));
    }

    private static boolean markHit(CompoundTag state, LivingEntity target) {
        String key = target.getStringUUID();
        CompoundTag hits = state.getCompoundOrEmpty("MoveHits");
        if (hits.contains(key)) return false;
        hits.putBoolean(key, true);
        state.put("MoveHits", hits);
        return true;
    }

    private static void setPoint(CompoundTag state, Vec3 point) {
        state.putDouble("MoveX", point.x);
        state.putDouble("MoveY", point.y);
        state.putDouble("MoveZ", point.z);
    }

    private static Vec3 getPoint(CompoundTag state) {
        return new Vec3(state.getDoubleOr("MoveX", 0), state.getDoubleOr("MoveY", 0), state.getDoubleOr("MoveZ", 0));
    }

    private static void fireAura(ServerLevel level, Mob boss, long tick) {
        Vec3 middle = boss.position().add(0, boss.getBbHeight() * 0.48, 0);
        double angle = (tick % 96) * Math.TAU / 96;
        ring(level, ParticleTypes.FLAME, middle, 0.86, 5, angle);
        Vec3 ember = middle.add(Math.cos(angle) * 0.67, 0.32 * Math.sin(angle), Math.sin(angle) * 0.67);
        level.sendParticles(ParticleTypes.LAVA,
                ember.x, ember.y, ember.z, 2, 0.08, 0.12, 0.08, 0.01);
    }

    private static void ring(ServerLevel level, SimpleParticleType particle, Vec3 center,
                             double radius, int points, double rotation) {
        for (int i = 0; i < points; i++) {
            double angle = i * Math.TAU / points + rotation;
            level.sendParticles(particle, center.x + Math.cos(angle) * radius, center.y,
                    center.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
    }

    private StageTrialBosses() {}
}

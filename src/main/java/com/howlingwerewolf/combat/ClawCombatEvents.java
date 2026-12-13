package com.howlingwerewolf.combat;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.ability.BloodyBiteAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

public final class ClawCombatEvents {
    private static final double QUADRUPED_JUMP_MULTIPLIER = 1.50D;

    private static final ThreadLocal<SplashHit> LONG_CLAW_SPLASH = new ThreadLocal<>();
    private static final ThreadLocal<ClawHit> RAW_CLAW_HIT = new ThreadLocal<>();
    private static final ThreadLocal<ClawSwing> CLAW_SWING = new ThreadLocal<>();
    private static final Map<ServerPlayer, Boolean> NEXT_CLAW_REVERSED = new WeakHashMap<>();
    private static final ItemStack[] IRON_CLAW_SPEED_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL),
            new ItemStack(Items.IRON_HOE), new ItemStack(Items.SHEARS)
    };
    private static final ItemStack[] IRON_CLAW_HARVEST_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL)
    };

    static void afterDamage(LivingEntity target, DamageSource source, float amount) {
        boolean melee = source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee || !(source.getEntity() instanceof ServerPlayer attacker) || target == attacker
                || BloodyBiteAbility.isApplyingDamage(source, target)) return;
        if (!isApplyingSplash(source, target)) lifesteal(attacker, amount);
        if (!attacker.getMainHandItem().isEmpty()) return;
        WerewolfData data = WerewolfApi.get(attacker).orElse(null);
        if (data == null || !data.isTransformed()) return;
        if (data.usesAbility(WerewolfAbility.FIRE_CLAWS)) target.igniteForSeconds(8.0F);
        ClawHit hit = RAW_CLAW_HIT.get();
        if (hit == null || hit.source() != source || hit.target() != target) return;
        RAW_CLAW_HIT.remove();
        if (hit.critical() != null) showClawStrike(attacker, target, data, hit.critical());
        if (hit.rawDamage() > 0.0F && data.usesAbility(WerewolfAbility.LONG_CLAWS)) {
            longClawSplash(attacker, target, source, hit.rawDamage() * 0.5F);
        }
    }

    private static void longClawSplash(ServerPlayer attacker, LivingEntity target, DamageSource source, float splashDamage) {
        // Secondary targets apply their own mitigation to half of the pre-Moon Rend hit.
        for (LivingEntity secondary : target.level().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(2.0D, 1.0D, 2.0D), entity ->
                        entity != target && entity != attacker && entity.isAlive()
                                && FeralAttack.allowsSplash(attacker, entity)
                                && !(entity instanceof WerewolfCompanionEntity companion && companion.isRecruited())
                                && !attacker.isAlliedTo(entity) && !isOwnedBy(entity, attacker))) {
            SplashHit previous = LONG_CLAW_SPLASH.get();
            LONG_CLAW_SPLASH.set(new SplashHit(source, secondary));
            try {
                WerewolfDamageEvents.applyDamage(secondary, source, splashDamage);
            } finally {
                if (previous == null) LONG_CLAW_SPLASH.remove();
                else LONG_CLAW_SPLASH.set(previous);
            }
        }
    }

    private static void lifesteal(ServerPlayer attacker, float amount) {
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.LIFESTEAL);
            float ratio = rank == 1 ? 0.10F : rank == 2 ? 0.15F : rank >= 3 ? 0.20F : 0.0F;
            if (ratio > 0.0F) attacker.heal(amount * ratio);
        });
    }

    public static void prepareClawAttack(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            WerewolfApi.get(serverPlayer).ifPresent(data -> WerewolfAttributeModifiers.refreshClawDamage(serverPlayer, data));
        }
    }

    /** The primary vanilla hurt invocation supplies the exact source and critical result. */
    public static boolean withClawSwing(Entity entity, DamageSource source, boolean critical, BooleanSupplier hurt) {
        if (!(entity instanceof LivingEntity target) || !(source.getDirectEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return hurt.getAsBoolean();
        ClawSwing previous = CLAW_SWING.get();
        CLAW_SWING.set(new ClawSwing(source, target, critical));
        try {
            return hurt.getAsBoolean();
        } finally {
            if (previous == null) CLAW_SWING.remove();
            else CLAW_SWING.set(previous);
        }
    }

    static boolean withClawHit(ServerPlayer attacker, WerewolfData data, LivingEntity target, DamageSource original,
                               DamageSource applied, float rawDamage, BooleanSupplier hurt) {
        if (target == attacker || !attacker.getMainHandItem().isEmpty()) return hurt.getAsBoolean();
        ClawSwing swing = CLAW_SWING.get();
        Boolean critical = null;
        if (swing != null && swing.source() == original && swing.target() == target) {
            critical = swing.critical();
            CLAW_SWING.remove();
        }
        if (!data.usesAbility(WerewolfAbility.LONG_CLAWS)) rawDamage = 0.0F;
        if (rawDamage <= 0.0F && critical == null) return hurt.getAsBoolean();
        ClawHit previous = RAW_CLAW_HIT.get();
        RAW_CLAW_HIT.set(new ClawHit(applied, target, rawDamage, critical));
        try {
            return hurt.getAsBoolean();
        } finally {
            if (previous == null) RAW_CLAW_HIT.remove();
            else RAW_CLAW_HIT.set(previous);
        }
    }

    private static void showClawStrike(ServerPlayer attacker, LivingEntity target, WerewolfData data, boolean critical) {
        long now = attacker.level().getGameTime();
        boolean reversed = NEXT_CLAW_REVERSED.getOrDefault(attacker, false);
        NEXT_CLAW_REVERSED.put(attacker, !reversed);
        int flags = (data.usesAbility(WerewolfAbility.LONG_CLAWS) ? SkillVisualPacket.ClawStrike.LONG_CLAWS : 0)
                | (data.usesAbility(WerewolfAbility.FIRE_CLAWS) ? SkillVisualPacket.ClawStrike.FIRE_CLAWS : 0)
                | (now < data.getMoonbloodCrashTime() ? SkillVisualPacket.ClawStrike.MOONBLOOD : 0)
                | (critical ? SkillVisualPacket.ClawStrike.CRITICAL : 0)
                | (reversed ? SkillVisualPacket.ClawStrike.REVERSE : 0);
        Vec3 direction = target.position().subtract(attacker.position()).multiply(1, 0, 1);
        if (direction.horizontalDistanceSqr() < 1.0E-6) {
            direction = Vec3.directionFromRotation(0, attacker.getYRot());
        }
        float heading = (float) Math.atan2(direction.z, direction.x);
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.54, 0);
        ModNetwork.showSkill(attacker, target,
                new SkillVisualPacket.ClawStrike(target.getId(), center, heading, data.getForm(), flags));
    }

    public static boolean preventMaxRankFallImpact(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        return WerewolfApi.get(player).map(data -> {
            if (!data.isTransformed() || data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) < 2) return false;
            // Suppress the impact, sound and camera shake before vanilla calls hurt.
            player.resetFallDistance();
            return true;
        }).orElse(false);
    }

    public static void jumpBoost(LivingEntity entity) {
        if (!(entity instanceof Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.JUMP);
            double mobilityFactor = WerewolfAttributeModifiers.armorMobilityFactor(player, data);
            double formMultiplier = data.isBeastMode() ? 1.5D
                    : data.isQuadrupedMode() ? QUADRUPED_JUMP_MULTIPLIER : 1.0D;
            if (rank <= 0 && formMultiplier <= 1.0D) return;
            double desiredHeight = (1.252D + rank * 1.2D * mobilityFactor) * formMultiplier;
            double velocity = velocityForJumpHeight(desiredHeight);
            double bonus = velocity - 0.42D;
            player.setDeltaMovement(player.getDeltaMovement().add(0.0D, bonus, 0.0D));
        });
    }

    public static float toolClawBreakSpeed(Player player, BlockState state, float speed) {
        return WerewolfApi.get(player).filter(data -> canUseToolClaws(player, data))
                .map(data -> speed * bestIronToolSpeed(state)).orElse(speed);
    }

    public static boolean toolClawHarvestCheck(Player player, BlockState state, boolean harvest) {
        if (harvest) return true;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null || !canUseToolClaws(player, data)) return false;
        for (ItemStack tool : IRON_CLAW_HARVEST_TOOLS) {
            if (tool.isCorrectToolForDrops(state)) return true;
        }
        return false;
    }

    private static double velocityForJumpHeight(double desiredHeight) {
        double low = 0.42D;
        double high = 1.5D;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) * 0.5D;
            if (simulatedJumpHeight(mid) < desiredHeight) low = mid; else high = mid;
        }
        return high;
    }

    private static double simulatedJumpHeight(double initialVelocity) {
        double height = 0.0D;
        double velocity = initialVelocity;
        for (int tick = 0; tick < 80 && velocity > 0.0D; tick++) {
            height += velocity;
            velocity = (velocity - 0.08D) * 0.98D;
        }
        return height;
    }

    private static boolean canUseToolClaws(Player player, WerewolfData data) {
        return data.isTransformed() && data.usesAbility(WerewolfAbility.TOOL_CLAWS)
                && player.getMainHandItem().isEmpty();
    }

    private static float bestIronToolSpeed(BlockState state) {
        float speed = 1.0F;
        for (ItemStack tool : IRON_CLAW_SPEED_TOOLS) speed = Math.max(speed, tool.getDestroySpeed(state));
        return speed;
    }

    private static boolean isOwnedBy(LivingEntity entity, ServerPlayer player) {
        return entity instanceof TamableAnimal tameable && tameable.isOwnedBy(player);
    }

    private record SplashHit(DamageSource source, LivingEntity target) {}
    private record ClawSwing(DamageSource source, LivingEntity target, boolean critical) {}
    private record ClawHit(DamageSource source, LivingEntity target, float rawDamage, Boolean critical) {}

    static boolean isApplyingSplash(DamageSource source, LivingEntity target) {
        SplashHit splash = LONG_CLAW_SPLASH.get();
        return splash != null && splash.source() == source && splash.target() == target;
    }

    public static void clearTransientTracking(ServerPlayer player) {
        NEXT_CLAW_REVERSED.remove(player);
    }

    private ClawCombatEvents() {}
}

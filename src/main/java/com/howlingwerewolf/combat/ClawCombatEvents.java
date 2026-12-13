package com.howlingwerewolf.combat;

import com.howlingwerewolf.HowlingWerewolf;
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
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.enchanting.EnchantedEntityLootEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class ClawCombatEvents {
    private static final double QUADRUPED_JUMP_MULTIPLIER = 1.50D;

    private static final ThreadLocal<SplashHit> LONG_CLAW_SPLASH = new ThreadLocal<>();
    private static final Map<DamageContainer, ClawHit> CLAW_HITS = new IdentityHashMap<>();
    private static final LinkedHashMap<DamageSource, ClawSwing> CLAW_SWINGS = new LinkedHashMap<>();
    private static final Map<ServerPlayer, Boolean> NEXT_CLAW_REVERSED = new WeakHashMap<>();
    // Subscribers load before item components are bound. Defer comparison stacks until gameplay.
    private static final class ClawTools {
        private static final ItemStack[] SPEED = {
                new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL),
                new ItemStack(Items.IRON_HOE), new ItemStack(Items.SHEARS)
        };
        private static final ItemStack[] HARVEST = {
                new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL)
        };
    }
    @SubscribeEvent
    public static void lifesteal(LivingDamageEvent.Post event) {
        if (isApplyingSplash(event.getSource(), event.getEntity())
                || BloodyBiteAbility.isApplyingDamage(event.getSource(), event.getEntity())) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getEntity() == attacker) return;
        boolean melee = event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee || event.getHealthDamage() <= 0.0F) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.LIFESTEAL);
            float ratio = rank == 1 ? 0.10F : rank == 2 ? 0.15F : rank >= 3 ? 0.20F : 0.0F;
            if (ratio > 0.0F) attacker.heal(event.getHealthDamage() * ratio);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void longClawSplash(LivingDamageEvent.Post event) {
        DamageContainer damage = activeClawDamage(event);
        ClawHit hit = CLAW_HITS.remove(damage);
        if (hit == null || hit.rawDamage() <= 0.0F || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.usesAbility(WerewolfAbility.LONG_CLAWS)) return;
            // The secondary hit starts with half of the primary hit's pre-mitigation
            // damage. Each secondary target then applies its own armor and reductions.
            float splashDamage = hit.rawDamage() * 0.5F;
            LivingEntity primaryTarget = event.getEntity();
            for (LivingEntity secondary : primaryTarget.level().getEntitiesOfClass(LivingEntity.class,
                    primaryTarget.getBoundingBox().inflate(2.0D, 1.0D, 2.0D), entity ->
                            entity != primaryTarget && entity != attacker && entity.isAlive()
                                    && FeralAttack.allowsSplash(attacker, entity)
                                    && !(entity instanceof WerewolfCompanionEntity companion && companion.isRecruited())
                                    && !attacker.isAlliedTo(entity) && !isOwnedBy(entity, attacker))) {
                DamageSource source = event.getSource();
                SplashHit previous = LONG_CLAW_SPLASH.get();
                LONG_CLAW_SPLASH.set(new SplashHit(source, secondary));
                try {
                    WerewolfDamageEvents.applyDamage(secondary, source, splashDamage);
                } finally {
                    if (previous == null) LONG_CLAW_SPLASH.remove();
                    else LONG_CLAW_SPLASH.set(previous);
                }
            }
        });
    }

    @SubscribeEvent
    public static void fireClawAttack(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (!target.isDeadOrDying()) igniteFireClaw(target, event.getSource(), event.getHealthDamage());
    }

    // 26.1.2 fires the Post damage event after die() has generated loot.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fireClawBeforeLoot(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        var containers = target.damageContainers;
        if (containers == null || containers.isEmpty()) return;
        DamageContainer hit = containers.peek();
        if (hit.getSource() == event.getSource()) igniteFireClaw(target, event.getSource(), hit.getNewDamage());
    }

    private static void igniteFireClaw(LivingEntity target, DamageSource source, float damage) {
        if (BloodyBiteAbility.isApplyingDamage(source, target) || damage <= 0.0F
                || !(source.getEntity() instanceof ServerPlayer attacker)
                || target == attacker || !attacker.getMainHandItem().isEmpty()) return;
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (data.isTransformed() && data.usesAbility(WerewolfAbility.FIRE_CLAWS)) {
                target.igniteForSeconds(8.0F);
            }
        });
    }

    @SubscribeEvent
    public static void prepareClawAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WerewolfApi.get(player).ifPresent(data -> WerewolfAttributeModifiers.refreshClawDamage(player, data));
        }
    }

    public static void rememberMeleeSource(Entity target, DamageSource source) {
        // ServerPlayer's enchantment pass receives the exact source before CriticalHitEvent.
        if (target instanceof LivingEntity living && source.is(DamageTypes.PLAYER_ATTACK)
                && source.getDirectEntity() instanceof ServerPlayer attacker && attacker.getMainHandItem().isEmpty()
                && WerewolfApi.get(attacker).map(WerewolfData::isTransformed).orElse(false)) {
            CLAW_SWINGS.putIfAbsent(source, new ClawSwing(living, null));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void recordClawSwing(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker) || !attacker.getMainHandItem().isEmpty()
                || !(event.getTarget() instanceof LivingEntity target)
                || !WerewolfApi.get(attacker).map(WerewolfData::isTransformed).orElse(false)) return;
        for (var entry : CLAW_SWINGS.reversed().entrySet()) {
            ClawSwing swing = entry.getValue();
            if (entry.getKey().getEntity() == attacker && swing.target() == target && swing.critical() == null) {
                entry.setValue(new ClawSwing(target, event.isCriticalHit()));
                break;
            }
        }
    }

    @SubscribeEvent
    public static void showClawStrike(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return;
        LivingEntity target = event.getEntity();
        ClawHit hit = CLAW_HITS.get(activeClawDamage(event));
        if (hit == null || hit.critical() == null) return;
        long now = attacker.level().getGameTime();
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            boolean reversed = NEXT_CLAW_REVERSED.getOrDefault(attacker, false);
            NEXT_CLAW_REVERSED.put(attacker, !reversed);
            int flags = (data.usesAbility(WerewolfAbility.LONG_CLAWS) ? SkillVisualPacket.ClawStrike.LONG_CLAWS : 0)
                    | (data.usesAbility(WerewolfAbility.FIRE_CLAWS) ? SkillVisualPacket.ClawStrike.FIRE_CLAWS : 0)
                    | (now < data.getMoonbloodCrashTime() ? SkillVisualPacket.ClawStrike.MOONBLOOD : 0)
                    | (hit.critical() ? SkillVisualPacket.ClawStrike.CRITICAL : 0)
                    | (reversed ? SkillVisualPacket.ClawStrike.REVERSE : 0);
            Vec3 direction = target.position().subtract(attacker.position()).multiply(1, 0, 1);
            if (direction.horizontalDistanceSqr() < 1.0E-6) {
                direction = Vec3.directionFromRotation(0, attacker.getYRot());
            }
            float heading = (float) Math.atan2(direction.z, direction.x);
            Vec3 center = target.position().add(0, target.getBbHeight() * 0.54, 0);
            ModNetwork.showSkill(attacker, target,
                    new SkillVisualPacket.ClawStrike(target.getId(), center, heading, data.getForm(), flags));
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventMaxRankFallImpact(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()
                    || data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) < 2) return;
            // Cancel before vanilla calculates fall damage or enters the hurt pipeline. This
            // suppresses the hurt sound and camera shake instead of merely reducing damage to 0.
            event.setDistance(0.0F);
            event.setDamageMultiplier(0.0F);
            event.setCanceled(true);
            player.fallDistance = 0.0F;
        });
    }

    @SubscribeEvent
    public static void jumpBoost(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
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

    @SubscribeEvent
    public static void toolClawBreakSpeed(PlayerEvent.BreakSpeed event) {
        WerewolfApi.get(event.getEntity()).ifPresent(data -> {
            if (!canUseToolClaws(event.getEntity(), data)) return;
            float toolSpeed = bestIronToolSpeed(event.getState());
            if (toolSpeed > 1.0F) {
                event.setNewSpeed(Math.max(event.getNewSpeed(), event.getOriginalSpeed() * toolSpeed));
            }
        });
    }

    @SubscribeEvent
    public static void toolClawHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (event.canHarvest()) return;
        WerewolfApi.get(event.getEntity()).ifPresent(data -> {
            if (!canUseToolClaws(event.getEntity(), data)) return;
            for (ItemStack tool : ClawTools.HARVEST) {
                if (tool.isCorrectToolForDrops(event.getTargetBlock())) {
                    event.setCanHarvest(true);
                    return;
                }
            }
        });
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
        for (ItemStack tool : ClawTools.SPEED) speed = Math.max(speed, tool.getDestroySpeed(state));
        return speed;
    }

    private static boolean isOwnedBy(LivingEntity entity, ServerPlayer player) {
        return entity instanceof TamableAnimal tameable && tameable.isOwnedBy(player);
    }

    private record SplashHit(DamageSource source, LivingEntity target) {}
    private record ClawSwing(LivingEntity target, Boolean critical) {}
    private record ClawHit(LivingEntity target, float moonRend, float rawDamage, Boolean critical) {}

    static boolean isApplyingSplash(DamageSource source, LivingEntity target) {
        SplashHit splash = LONG_CLAW_SPLASH.get();
        return splash != null && splash.source() == source && splash.target() == target;
    }

    static Boolean takeClawSwing(DamageSource source, LivingEntity target) {
        ClawSwing swing = CLAW_SWINGS.get(source);
        return swing != null && swing.target() == target ? CLAW_SWINGS.remove(source).critical() : null;
    }

    static void recordMoonRend(DamageContainer damage, LivingEntity target, float amount) {
        CLAW_HITS.put(damage, new ClawHit(target, amount, 0.0F, null));
    }

    static float takeMoonRend(DamageContainer damage) {
        ClawHit hit = CLAW_HITS.remove(damage);
        return hit == null ? 0.0F : hit.moonRend();
    }

    static void recordClawHit(DamageContainer damage, LivingEntity target, float rawDamage, Boolean critical) {
        CLAW_HITS.put(damage, new ClawHit(target, 0.0F, rawDamage, critical));
    }

    private static DamageContainer activeClawDamage(LivingDamageEvent.Post event) {
        var stack = event.getEntity().damageContainers;
        if (CLAW_HITS.isEmpty() || stack == null || stack.isEmpty()) return null;
        DamageContainer current = stack.peek();
        return current.getSource() == event.getSource() ? current : null;
    }

    @SubscribeEvent
    public static void clearDamageTracking(ServerTickEvent.Post event) {
        // Shield blocks, invulnerability and late cancellations can leave a hit without a Post event.
        CLAW_HITS.clear();
        CLAW_SWINGS.clear();
    }

    public static void clearTransientTracking(ServerPlayer player) {
        NEXT_CLAW_REVERSED.remove(player);
        CLAW_SWINGS.entrySet().removeIf(entry ->
                entry.getKey().getEntity() == player || entry.getValue().target() == player);
        CLAW_HITS.entrySet().removeIf(entry ->
                entry.getKey().getSource().getEntity() == player || entry.getValue().target() == player);
    }

    /** Empty stacks never reach equipped-enchantment queries; modify the actual loot query. */
    @SubscribeEvent
    public static void provideClawLooting(EnchantedEntityLootEvent event) {
        if (!event.getEnchantment().is(Enchantments.LOOTING)
                || !(event.getDamageSource().getEntity() instanceof ServerPlayer player)
                || !player.getMainHandItem().isEmpty()) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.CLAW_EFFICIENCY);
            if (rank > event.getEnchantmentLevel()) {
                event.setEnchantmentLevel(rank);
            }
        });
    }

    private ClawCombatEvents() {}
}

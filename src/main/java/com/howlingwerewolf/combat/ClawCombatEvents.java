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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LootingLevelEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class ClawCombatEvents {
    private static final double QUADRUPED_JUMP_MULTIPLIER = 1.50D;

    private static final ThreadLocal<SplashHit> LONG_CLAW_SPLASH = new ThreadLocal<>();
    private static final ThreadLocal<ClawHit> HURT_FRAME = new ThreadLocal<>();
    private static final ThreadLocal<ClawSwing> ACTIVE_SWING = new ThreadLocal<>();
    private static final Map<ServerPlayer, CriticalHitEvent> PENDING_SWINGS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> NEXT_CLAW_REVERSED = new WeakHashMap<>();
    private static final ItemStack[] IRON_CLAW_SPEED_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL),
            new ItemStack(Items.IRON_HOE), new ItemStack(Items.SHEARS)
    };
    private static final ItemStack[] IRON_CLAW_HARVEST_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL)
    };

    @SubscribeEvent
    public static void lifesteal(LivingDamageEvent event) {
        if (isApplyingSplash(event.getSource(), event.getEntity())
                || BloodyBiteAbility.isApplyingDamage(event.getSource(), event.getEntity())) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getEntity() == attacker) return;
        boolean melee = event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee || event.getAmount() <= 0.0F) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.LIFESTEAL);
            float ratio = rank == 1 ? 0.10F : rank == 2 ? 0.15F : rank >= 3 ? 0.20F : 0.0F;
            if (ratio > 0.0F) attacker.heal(event.getAmount() * ratio);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void longClawSplash(LivingDamageEvent event) {
        ClawHit hit = activeClawHit(event.getSource(), event.getEntity());
        if (hit == null || hit.rawDamage <= 0.0F || event.getAmount() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.usesAbility(WerewolfAbility.LONG_CLAWS)) return;
            // The secondary hit starts with half of the primary hit's pre-mitigation
            // damage. Each secondary target then applies its own armor and reductions.
            float splashDamage = hit.rawDamage * 0.5F;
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
                    secondary.hurt(source, splashDamage);
                } finally {
                    if (previous == null) LONG_CLAW_SPLASH.remove();
                    else LONG_CLAW_SPLASH.set(previous);
                }
            }
        });
    }

    @SubscribeEvent
    public static void fireClawAttack(LivingDamageEvent event) {
        if (BloodyBiteAbility.isApplyingDamage(event.getSource(), event.getEntity()) || event.getAmount() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getEntity() == attacker || !attacker.getMainHandItem().isEmpty()) return;
        boolean melee = event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (data.isTransformed() && data.usesAbility(WerewolfAbility.FIRE_CLAWS)) {
                event.getEntity().setSecondsOnFire(8);
            }
        });
    }

    @SubscribeEvent
    public static void prepareClawAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PENDING_SWINGS.remove(player);
            WerewolfApi.get(player).ifPresent(data -> WerewolfAttributeModifiers.refreshClawDamage(player, data));
        }
    }

    @SubscribeEvent
    public static void recordClawSwing(CriticalHitEvent event) {
        if (event.getEntity() instanceof ServerPlayer attacker && attacker.getMainHandItem().isEmpty()
                && event.getTarget() instanceof LivingEntity
                && WerewolfApi.get(attacker).map(WerewolfData::isTransformed).orElse(false)) {
            PENDING_SWINGS.put(attacker, event);
        }
    }

    /** Owns the swing record for the duration of the vanilla primary hit, including canceled hits. */
    public static boolean hurtPrimary(Entity entity, DamageSource source, float amount) {
        if (!(entity instanceof LivingEntity target) || !(source.getEntity() instanceof ServerPlayer attacker)) {
            return entity.hurt(source, amount);
        }
        DamageSource selected = WerewolfDamageEvents.beastMeleeSource(target, source);
        CriticalHitEvent critical = PENDING_SWINGS.remove(attacker);
        if (critical == null || critical.getTarget() != target) return target.hurt(selected, amount);

        Event.Result result = critical.getResult();
        boolean wasCritical = result == Event.Result.ALLOW || (result == Event.Result.DEFAULT && critical.isVanillaCritical());
        ClawSwing previous = ACTIVE_SWING.get();
        ACTIVE_SWING.set(new ClawSwing(selected, target, wasCritical));
        try {
            return target.hurt(selected, amount);
        } finally {
            if (previous == null) ACTIVE_SWING.remove();
            else ACTIVE_SWING.set(previous);
        }
    }

    @SubscribeEvent
    public static void showClawStrike(LivingDamageEvent event) {
        if (event.getAmount() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return;
        LivingEntity target = event.getEntity();
        ClawHit hit = activeClawHit(event.getSource(), target);
        if (hit == null || hit.critical == null || !hit.captured) return;
        long now = attacker.level().getGameTime();
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            boolean reversed = NEXT_CLAW_REVERSED.getOrDefault(attacker, false);
            NEXT_CLAW_REVERSED.put(attacker, !reversed);
            int flags = (data.usesAbility(WerewolfAbility.LONG_CLAWS) ? SkillVisualPacket.ClawStrike.LONG_CLAWS : 0)
                    | (data.usesAbility(WerewolfAbility.FIRE_CLAWS) ? SkillVisualPacket.ClawStrike.FIRE_CLAWS : 0)
                    | (now < data.getMoonbloodCrashTime() ? SkillVisualPacket.ClawStrike.MOONBLOOD : 0)
                    | (hit.critical ? SkillVisualPacket.ClawStrike.CRITICAL : 0)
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
        if (event.getEntity() instanceof ServerPlayer player && WerewolfApi.get(player)
                .map(data -> data.getPounceFlight() != null && data.getPounceFlight().launched()).orElse(false)) {
            event.setCanceled(true);
            return;
        }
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
            for (ItemStack tool : IRON_CLAW_HARVEST_TOOLS) {
                if (tool.isCorrectToolForDrops(event.getTargetBlock())) {
                    event.setCanHarvest(true);
                    return;
                }
            }
        });
    }

    @SubscribeEvent
    public static void clawLooting(LootingLevelEvent event) {
        DamageSource source = event.getDamageSource();
        if (source == null || !(source.getEntity() instanceof ServerPlayer player)
                || !player.getMainHandItem().isEmpty()) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.CLAW_EFFICIENCY);
            if (rank > event.getLootingLevel()) event.setLootingLevel(rank);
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
        for (ItemStack tool : IRON_CLAW_SPEED_TOOLS) speed = Math.max(speed, tool.getDestroySpeed(state));
        return speed;
    }

    private static boolean isOwnedBy(LivingEntity entity, ServerPlayer player) {
        return entity instanceof TamableAnimal tameable && player.getUUID().equals(tameable.getOwnerUUID());
    }

    private record SplashHit(DamageSource source, LivingEntity target) {}
    private record ClawSwing(DamageSource source, LivingEntity target, boolean critical) {}

    private static final class ClawHit {
        private final DamageSource source;
        private final LivingEntity target;
        private final Boolean critical;
        private float moonRend;
        private float rawDamage;
        private boolean captured;

        private ClawHit(DamageSource source, LivingEntity target, Boolean critical) {
            this.source = source;
            this.target = target;
            this.critical = critical;
        }
    }

    static boolean isApplyingSplash(DamageSource source, LivingEntity target) {
        SplashHit splash = LONG_CLAW_SPLASH.get();
        return splash != null && splash.source() == source && splash.target() == target;
    }

    /** Forge calls ActuallyHurt for both players and mobs. Bracket its two damage events here. */
    public static void withClawHit(LivingEntity target, DamageSource source, Runnable hurt) {
        if (!WerewolfDamageEvents.isPrimaryMeleeSource(source) || isApplyingSplash(source, target)
                || BloodyBiteAbility.isApplyingDamage(source, target)
                || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == target
                || !attacker.getMainHandItem().isEmpty()
                || !WerewolfApi.get(attacker).map(WerewolfData::isTransformed).orElse(false)) {
            hurt.run();
            return;
        }
        ClawSwing swing = ACTIVE_SWING.get();
        Boolean critical = swing != null && swing.source() == source && swing.target() == target ? swing.critical() : null;
        ClawHit previous = HURT_FRAME.get();
        HURT_FRAME.set(new ClawHit(source, target, critical));
        try {
            hurt.run();
        } finally {
            if (previous == null) HURT_FRAME.remove();
            else HURT_FRAME.set(previous);
        }
    }

    private static ClawHit activeClawHit(DamageSource source, LivingEntity target) {
        ClawHit hit = HURT_FRAME.get();
        return hit != null && hit.source == source && hit.target == target ? hit : null;
    }

    static void recordMoonRend(DamageSource source, LivingEntity target, float amount) {
        ClawHit hit = activeClawHit(source, target);
        if (hit != null) hit.moonRend = amount;
    }

    static void captureRawClawDamage(DamageSource source, LivingEntity target, float amount) {
        ClawHit hit = activeClawHit(source, target);
        if (hit != null) {
            hit.rawDamage = Math.max(0.0F, amount - hit.moonRend);
            hit.captured = true;
        }
    }

    @SubscribeEvent
    public static void clearUnusedSwings(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) PENDING_SWINGS.clear();
    }

    public static void clearTransientTracking(ServerPlayer player) {
        NEXT_CLAW_REVERSED.remove(player);
        PENDING_SWINGS.remove(player);
    }

    private ClawCombatEvents() {}
}

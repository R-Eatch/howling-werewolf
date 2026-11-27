package com.howlingwerewolf.event;

import java.util.List;
import java.util.ArrayList;
import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.WolfSpiritRegistry;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.content.PeltArmor;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.AlphaBadgeEquipment;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.content.ModTags;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.Collection;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfGameplayEvents {
    private static final ResourceLocation CLAW_DAMAGE_ID = modifierId("claw_damage");
    private static final ResourceLocation WEREWOLF_SPEED_ID = modifierId("werewolf_speed");
    private static final ResourceLocation AUTO_STEP_ID = modifierId("auto_step");
    private static final ResourceLocation KNOCKBACK_RESISTANCE_ID = modifierId("knockback_resistance");
    private static final ResourceLocation BEAST_SPEED_ID = modifierId("beast_speed");
    private static final ResourceLocation QUADRUPED_SPEED_ID = modifierId("quadruped_speed");
    private static final ResourceLocation BEAST_MAX_HEALTH_ID = modifierId("beast_max_health");
    private static final ResourceLocation CLAW_BLOCK_REACH_ID = modifierId("claw_block_reach");
    private static final ResourceLocation CLAW_ENTITY_REACH_ID = modifierId("claw_entity_reach");
    private static final int SPIRIT_DURATION_TICKS = 20 * 60 * 4;
    private static final int SPIRIT_COOLDOWN_TICKS = 20 * 120;
    private static final int BLOODY_BITE_COOLDOWN_TICKS = 20 * 60;
    private static final int BLOODY_BITE_EFFECT_TICKS = 20 * 15;
    private static final int MOONBLOOD_REGENERATION_TICKS = 20 * 45;
    private static final int MOONBLOOD_ABSORPTION_TICKS = 20 * 60;
    private static final int MOONBLOOD_RESISTANCE_I_TICKS = 20 * 60;
    private static final int MOONBLOOD_RESISTANCE_II_TICKS = 20 * 25;
    public static final int MOONBLOOD_RESISTANCE_III_TICKS = 20 * 10;
    public static final int MOONBLOOD_SURGE_TICKS = 20 * 90;
    public static final int MOONBLOOD_CRASH_TICKS = 20 * 60;
    private static final int MOONBLOOD_COOLDOWN_TICKS = 20 * 60 * 4;
    private static final double MOONBLOOD_COMPANION_RADIUS = 16.0D;
    private static final int BEAST_TRANSITION_HUNGER_TICKS = 20 * 60;
    private static final int HUMAN_TO_WEREWOLF_STRENGTH_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_WEAKNESS_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_SLOWNESS_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_MINING_FATIGUE_TICKS = 20 * 15;
    private static final int NIGHT_VISION_DURATION_TICKS = 20 * 20;
    private static final int NIGHT_VISION_REFRESH_INTERVAL_TICKS = 20 * 3;
    private static final int TOTEM_XP_INTERVAL_TICKS = 20 * 60;
    private static final float BEAST_ATTACK_MULTIPLIER = 2.0F;
    private static final float QUADRUPED_ATTACK_MULTIPLIER = 0.75F;
    private static final double QUADRUPED_SPEED_MULTIPLIER = 1.75D;
    private static final double QUADRUPED_JUMP_MULTIPLIER = 1.50D;
    private static final float BLOODY_BITE_MULTIPLIER = 1.8F;
    private static final double BEAST_DEFENSE_MULTIPLIER = 1.25D;
    private static final float WEREWOLF_FIRE_MULTIPLIER = 1.5F;
    private static final ThreadLocal<Boolean> LONG_CLAW_SPLASH = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> BLOODY_BITE_DAMAGE = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<RawClawHit> RAW_CLAW_HIT = new ThreadLocal<>();
    private static final ThreadLocal<DamageSource> BEAST_VOID_MELEE = new ThreadLocal<>();
    private static final ThreadLocal<ClawSwing> CLAW_SWING = new ThreadLocal<>();
    private static final Map<ServerPlayer, Boolean> NEXT_CLAW_REVERSED = new WeakHashMap<>();
    private static final ItemStack[] IRON_CLAW_SPEED_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL),
            new ItemStack(Items.IRON_HOE), new ItemStack(Items.SHEARS)
    };
    private static final ItemStack[] IRON_CLAW_HARVEST_TOOLS = {
            new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL)
    };
    private static final Map<UUID, FoodSnapshot> FOOD_SNAPSHOTS = new HashMap<>();
    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<>();
    private static final Set<UUID> AUTOMATIC_NIGHT_VISION = new HashSet<>();
    private static final Map<UUID, SafeGround> SAFE_GROUND = new HashMap<>();
    private static final Set<UUID> VOID_RETURNS = new HashSet<>();

    @SubscribeEvent
    public static void playerTickPre(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) beginHungerTracking(player);
    }

    @SubscribeEvent
    public static void playerTickPost(PlayerTickEvent.Post event) {
        // Eye origins are cached by Entity. Refresh on pose changes on both logical sides;
        // Camera retains vanilla eye-height smoothing and collision dimensions stay unchanged.
        WerewolfApi.get(event.getEntity()).ifPresent(data -> {
            var player = event.getEntity();
            if (player.isAlive() && data.isTransformed() && data.getModelSet() == com.howlingwerewolf.WerewolfModelSet.MODERN) {
                float eye = com.howlingwerewolf.WerewolfModelPose.eyeHeight(data.getForm(), player.getPose(),
                        com.howlingwerewolf.WerewolfModelPose.isBeastSprint(player, data));
                if (Math.abs(player.getEyeHeight() - eye) > 0.005F) player.refreshDimensions();
            }
        });
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            processAwakeningAndMoon(player, data);
            processMoonbloodCrash(player, data);
            refreshWerewolfModifiers(player, data);
            processFormRules(player, data);
            PounceAbility.tick(player, data);
            processTotemExperience(player, data);
            processSpiritWolves(player, data);
            if (data.getLevel() >= WerewolfData.getMaxLevel() && player.tickCount % 20 == 0) {
                WerewolfGuide.lastAlpha(player);
            }
            if (player.tickCount % 5 == 0 && data.isWerewolf() && HWConfig.PRESERVE_ALPHA_BADGE_ON_REVIVAL.get()
                    && player.onGround() && !player.isPassenger() && !player.isInLava() && !player.isOnFire()) {
                SAFE_GROUND.put(player.getUUID(), new SafeGround(player.level().dimension(), player.position()));
            }
        });
        if (!VOID_RETURNS.isEmpty() && VOID_RETURNS.remove(player.getUUID())) returnFromVoid(player);
        finishHungerTracking(player);
    }

    private record SafeGround(ResourceKey<Level> dimension, Vec3 position) {}

    /** Moves a badge-revived player out of the void: last safe ground, then respawn point, then world spawn. */
    private static void returnFromVoid(ServerPlayer player) {
        MinecraftServer server = player.server;
        SafeGround ground = SAFE_GROUND.get(player.getUUID());
        ServerLevel level = ground == null ? null : server.getLevel(ground.dimension());
        Vec3 target = level != null && standable(level, player, ground.position()) ? ground.position() : null;
        if (target == null && player.getRespawnPosition() != null
                && (level = server.getLevel(player.getRespawnDimension())) != null) {
            // keepInventory = true: a respawn anchor is not drained by a badge revival.
            var respawn = player.findRespawnPositionAndUseSpawnBlock(true, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
            if (!respawn.missingRespawnBlock()) {
                level = respawn.newLevel();
                target = respawn.pos();
            }
        }
        if (target == null) {
            level = server.overworld();
            target = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    level.getSharedSpawnPos()));
        }
        player.teleportTo(level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
    }

    private static boolean standable(ServerLevel level, ServerPlayer player, Vec3 position) {
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(position);
        return level.noCollision(player, box) && !level.noCollision(player, box.expandTowards(0.0D, -0.25D, 0.0D));
    }

    private static void processFormRules(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed()) {
            clearAutomaticNightVision(player);
            removeSpiritWolves(player, data);
            return;
        }
        if (player.tickCount % 50 == 0) {
            int regeneration = data.getTreeSkillRank(WerewolfTreeSkill.REGENERATION);
            if (regeneration > 0 && player.getHealth() < player.getMaxHealth()) player.heal(regeneration * 0.5F);
        }
        if (player.tickCount % NIGHT_VISION_REFRESH_INTERVAL_TICKS == 0) {
            if (data.hasAbility(WerewolfAbility.NIGHT_VISION) && data.isNightVisionEnabled()) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
                        NIGHT_VISION_DURATION_TICKS, 0, true, false, false));
                AUTOMATIC_NIGHT_VISION.add(player.getUUID());
            } else {
                clearAutomaticNightVision(player);
            }
        }
        removeResistedEffects(player, data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE));
        if (data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) enforceEmptyClawSlot(player, data.getClawHotbarSlot());
        enforceFormEquipmentRules(player, data);
    }

    private static void processAwakeningAndMoon(ServerPlayer player, WerewolfData data) {
        ServerLevel overworld = player.getServer().overworld();
        long absoluteDayTime = overworld.getDayTime();
        long timeOfDay = Math.floorMod(absoluteDayTime, 24000L);
        boolean night = timeOfDay >= 13000L && timeOfDay < 23000L;
        boolean inOverworld = player.serverLevel().dimension() == Level.OVERWORLD;
        boolean fullMoon = inOverworld && night && overworld.getMoonPhase() == 0;

        if (data.isInfected() && night && data.getAwakeningDayTime() >= 0L
                && absoluteDayTime >= data.getAwakeningDayTime()) {
            WerewolfForm previous = data.getForm();
            data.setInfected(false);
            data.setWerewolf(true);
            data.setTransformed(true);
            data.setMoonForced(fullMoon);
            applyHumanWerewolfTransitionEffects(player, data, true);
            playTransformation(player, true);
            showTransformation(player, previous, data);
            player.refreshDimensions();
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.awakened").withStyle(ChatFormatting.DARK_PURPLE));
            ModNetwork.sync(player, data);
        }

        if (!data.isWerewolf() || player.tickCount % 20 != 0) return;
        if (!inOverworld) {
            // Leaving the Overworld removes the lunar lock without changing the player's current form.
            if (data.isMoonForced()) {
                data.setMoonForced(false);
                ModNetwork.sync(player, data);
            }
            return;
        }
        if (fullMoon) WerewolfGuide.firstFullMoon(player);
        if (fullMoon && !data.isTransformed()) {
            WerewolfForm previous = data.getForm();
            data.setTransformed(true);
            data.setMoonForced(true);
            applyHumanWerewolfTransitionEffects(player, data, true);
            playTransformation(player, true);
            player.refreshDimensions();
            showTransformation(player, previous, data);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.full_moon").withStyle(ChatFormatting.RED));
            ModNetwork.sync(player, data);
        } else if (fullMoon && !data.isMoonForced()) {
            data.setMoonForced(true);
            ModNetwork.sync(player, data);
        } else if (!fullMoon && data.isMoonForced()) {
            WerewolfForm previous = data.getForm();
            data.setMoonForced(false);
            data.setTransformed(false);
            applyHumanWerewolfTransitionEffects(player, data, false);
            removeSpiritWolves(player, data);
            playTransformation(player, false);
            player.refreshDimensions();
            showTransformation(player, previous, data);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moon_sets").withStyle(ChatFormatting.GRAY));
            ModNetwork.sync(player, data);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beastVoidMeleeDamage(LivingIncomingDamageEvent event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get() || !HWConfig.BEAST_VOID_DAMAGE.get()
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.isBeastMode()) return;
            // Convert at the attack entrance. Recursing from LivingHurt happens in the middle of
            // damage processing and can be rejected or partially overwritten by the outer hit.
            event.setCanceled(true);
            Holder<DamageType> voidType = attacker.level().registryAccess()
                    .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
            float damage = event.getAmount() * BEAST_ATTACK_MULTIPLIER
                    + moonRendDamage(attacker, event.getEntity(), data);
            DamageSource source = new DamageSource(voidType, attacker, attacker);
            DamageSource previous = BEAST_VOID_MELEE.get();
            BEAST_VOID_MELEE.set(source);
            try {
                event.getEntity().hurt(source, damage);
            } finally {
                if (previous == null) BEAST_VOID_MELEE.remove();
                else BEAST_VOID_MELEE.set(previous);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void captureRawClawDamage(LivingIncomingDamageEvent event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get()
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getEntity() == attacker || !attacker.getMainHandItem().isEmpty()) return;
        if (!isPrimaryMeleeSource(event.getSource())) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.usesAbility(WerewolfAbility.LONG_CLAWS)) return;
            // Both primary paths have already applied the form multiplier and added Moon Rend.
            float rawAmount = Math.max(0.0F, event.getAmount() - moonRendDamage(attacker, event.getEntity(), data));
            RAW_CLAW_HIT.set(new RawClawHit(event.getSource(), event.getEntity().getId(), rawAmount));
        });
    }

    private static boolean isPrimaryMeleeSource(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) || source == BEAST_VOID_MELEE.get();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void formMeleeDamage(LivingIncomingDamageEvent event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            if (data.isBeastMode() && HWConfig.BEAST_VOID_DAMAGE.get()) return;
            float damage = event.getAmount() * attackMultiplier(data)
                    + moonRendDamage(attacker, event.getEntity(), data);
            event.setAmount(damage);
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void livingHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        WerewolfApi.get(victim).ifPresent(data -> {
            Entity infectionSource = event.getSource().getEntity();
            double infectionChance = infectionSource instanceof Wolf wolf && !wolf.isTame()
                    ? HWConfig.WOLF_INFECTION_CHANCE.get()
                    : (infectionSource instanceof WerewolfEntity werewolf && !werewolf.isSummonedByAlpha()
                            || infectionSource instanceof TribeWerewolfEntity
                            || infectionSource instanceof SettlementLeaderEntity leader && !leader.isWarden())
                    ? HWConfig.FERAL_WEREWOLF_INFECTION_CHANCE.get() : -1.0D;
            if (!data.isWerewolf() && !data.isInfected() && event.getAmount() > 0.0F
                    && infectionChance >= 0.0D
                    && victim.getRandom().nextDouble() < infectionChance) {
                infect(victim, data);
                victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
                victim.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.0F);
                victim.sendSystemMessage(Component.translatable("message.howlingwerewolf.infected").withStyle(ChatFormatting.LIGHT_PURPLE));
                ModNetwork.sync(victim, data);
            }
            if (!data.isWerewolf() || !data.isTransformed()) return;
            DamageSource source = event.getSource();
            boolean killImmune = source.is(DamageTypes.GENERIC_KILL)
                    && data.isBeastMode() && data.getLevel() >= WerewolfData.getMaxLevel();
            boolean fallImmune = source.is(DamageTypes.FALL)
                    && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) >= 2;
            if (killImmune || fallImmune || naturalReduction(victim, data, source) >= 1.0D) {
                event.setCanceled(true);
            }
        });
    }

    private static double naturalReduction(ServerPlayer victim, WerewolfData data, DamageSource source) {
        if (source.is(DamageTypes.GENERIC_KILL)) return 0.0D;
        double rawReduction = data.getLevel() * 0.02D + data.getTreeSkillRank(WerewolfTreeSkill.DEFENSE) * 0.08D;
        int armorPieces = data.getForm() == WerewolfForm.WEREWOLF && data.hasAbility(WerewolfAbility.ARMORED_INSTINCT)
                ? countArmorBearingPieces(victim) : 0;
        double armorSuppression = Math.max(0.0D, 1.0D - armorPieces * 0.25D);
        double cap = data.isBeastMode() ? 1.0D : 0.90D;
        double formMultiplier = data.isBeastMode() ? BEAST_DEFENSE_MULTIPLIER : 1.0D;
        double reduction = Math.min(cap, rawReduction * armorSuppression * formMultiplier);
        return source.is(DamageTypes.FELL_OUT_OF_WORLD) ? reduction * 0.5D : reduction;
    }

    // Spell modifiers may rebuild damage from the original hit before this stage.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finalizeWerewolfDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        float damage = HunterCrossbowItem.damage(victim, source, event.getNewDamage());
        if (victim instanceof ServerPlayer player) {
            WerewolfData data = WerewolfApi.get(player).orElse(null);
            if (data != null && data.isWerewolf() && data.isTransformed()) {
                if (source.is(DamageTypeTags.IS_FIRE)) damage *= WEREWOLF_FIRE_MULTIPLIER;
                if (!HunterCrossbowItem.firedArrow(source) && source.getEntity() instanceof LivingEntity attacker
                        && attacker.getMainHandItem().is(ModTags.SILVER_WEAPONS)) {
                    damage *= 1.5F;
                    if (damage > 0.0F) player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                }
                if (!source.is(DamageTypes.GENERIC_KILL)) {
                    double reduction = naturalReduction(player, data, source);
                    damage = reduction >= 1.0D ? 0.0F : damage * (float) (1.0D - reduction);
                }
                if (source.is(DamageTypes.FALL)
                        && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) == 1) damage *= 0.5F;
            }
        }
        damage = PeltArmor.reduce(victim, source, damage);
        event.setNewDamage(Math.max(0.0F, damage));
    }

    @SubscribeEvent
    public static void afterLivingDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        HunterCrossbowItem.onDamage(event.getEntity(), event.getSource());
        if (event.getEntity() instanceof ServerPlayer player)
            com.howlingwerewolf.entity.SettlementCombat.defendPlayer(player, event.getSource().getEntity());
    }

    @SubscribeEvent
    public static void lifesteal(LivingDamageEvent.Post event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getEntity() == attacker) return;
        boolean melee = event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee || event.getNewDamage() <= 0.0F) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.LIFESTEAL);
            float ratio = rank == 1 ? 0.10F : rank == 2 ? 0.15F : rank >= 3 ? 0.20F : 0.0F;
            if (ratio > 0.0F) attacker.heal(event.getNewDamage() * ratio);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void longClawSplash(LivingDamageEvent.Post event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get() || event.getNewDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getEntity() == attacker) return;
        if (!isPrimaryMeleeSource(event.getSource()) || !attacker.getMainHandItem().isEmpty()) return;
        RawClawHit rawHit = RAW_CLAW_HIT.get();
        if (rawHit == null || rawHit.source() != event.getSource()
                || rawHit.targetId() != event.getEntity().getId()) return;
        RAW_CLAW_HIT.remove();
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.usesAbility(WerewolfAbility.LONG_CLAWS)) return;
            // The secondary hit starts with half of the primary hit's pre-mitigation
            // damage. Each secondary target then applies its own armor and reductions.
            float splashDamage = rawHit.amount() * 0.5F;
            if (splashDamage <= 0.0F) return;
            LivingEntity primaryTarget = event.getEntity();
            LONG_CLAW_SPLASH.set(true);
            try {
                for (LivingEntity secondary : primaryTarget.level().getEntitiesOfClass(LivingEntity.class,
                        primaryTarget.getBoundingBox().inflate(2.0D, 1.0D, 2.0D), entity ->
                                entity != primaryTarget && entity != attacker && entity.isAlive()
                                        && !(entity instanceof com.howlingwerewolf.entity.WerewolfCompanionEntity companion && companion.isRecruited())
                                        && !attacker.isAlliedTo(entity) && !isOwnedBy(entity, attacker))) {
                    secondary.hurt(event.getSource(), splashDamage);
                }
            } finally {
                LONG_CLAW_SPLASH.set(false);
            }
        });
    }

    @SubscribeEvent
    public static void fireClawAttack(LivingDamageEvent.Post event) {
        if (BLOODY_BITE_DAMAGE.get() || event.getNewDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getEntity() == attacker || !attacker.getMainHandItem().isEmpty()) return;
        boolean melee = event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        if (!melee) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (data.isTransformed() && data.usesAbility(WerewolfAbility.FIRE_CLAWS)) {
                event.getEntity().igniteForSeconds(8.0F);
            }
        });
    }

    /**
     * Optional full-moon rule. Beds work from tick 12542 but the moon forces the change only at 13000,
     * so the whole bloodline is held from dusk; otherwise sleeping just before the change skips the night.
     */
    @SubscribeEvent
    public static void fullMoonSleep(CanPlayerSleepEvent event) {
        // Only when vanilla would let the player sleep; its own reasons (day, monsters) keep their messages.
        ServerPlayer player = event.getEntity();
        if (!HWConfig.PREVENT_FULL_MOON_SLEEP.get() || event.getProblem() != null
                || player.level().dimension() != Level.OVERWORLD) return;
        ServerLevel level = player.serverLevel();
        if (level.getMoonPhase() != 0 || Math.floorMod(level.getDayTime(), 24000L) < 12000L) return;
        if (!WerewolfApi.get(player).map(WerewolfData::isWerewolf).orElse(false)) return;
        event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.full_moon_no_sleep")
                .withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventDeathWithBadge(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // A preserved badge ignores damage types; a consumed one keeps the totem-like limits.
        // 不消耗徽章时不看伤害类型；消耗徽章时保持和不死图腾一致的限制。
        boolean preserve = HWConfig.PRESERVE_ALPHA_BADGE_ON_REVIVAL.get();
        if (!preserve && event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            boolean protectedByBadge = preserve ? AlphaBadgeEquipment.hasBadge(player)
                    : AlphaBadgeEquipment.consumeBadge(player);
            if (!protectedByBadge) return;
            event.setCanceled(true);
            // Only a real fall below the world returns the player; void-typed attacks inside it do not.
            if (event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                    && player.getY() < player.level().getMinBuildHeight()) VOID_RETURNS.add(player.getUUID());
            player.setHealth(1.0F);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
            ServerLevel level = player.serverLevel();
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0D, player.getZ(),
                    30, 0.5D, 1.0D, 0.5D, 0.1D);
            level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
            ModNetwork.showBadgeActivation(player);
        });
    }

    @SubscribeEvent
    public static void prepareClawAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CLAW_SWING.remove();
            RAW_CLAW_HIT.remove();
            WerewolfApi.get(player).ifPresent(data -> refreshClawDamage(player, data));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void recordClawSwing(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker) || !attacker.getMainHandItem().isEmpty()
                || !(event.getTarget() instanceof LivingEntity target)
                || !WerewolfApi.get(attacker).map(WerewolfData::isTransformed).orElse(false)) return;
        CLAW_SWING.set(new ClawSwing(attacker.getId(), target.getId(), attacker.level().getGameTime(),
                event.isCriticalHit()));
    }

    @SubscribeEvent
    public static void showClawStrike(LivingDamageEvent.Post event) {
        if (LONG_CLAW_SPLASH.get() || BLOODY_BITE_DAMAGE.get() || event.getNewDamage() <= 0.0F
                || !isPrimaryMeleeSource(event.getSource())
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !attacker.getMainHandItem().isEmpty()) return;
        LivingEntity target = event.getEntity();
        ClawSwing swing = CLAW_SWING.get();
        long now = attacker.level().getGameTime();
        if (swing == null || swing.attackerId() != attacker.getId() || swing.targetId() != target.getId()
                || swing.tick() != now) return;
        CLAW_SWING.remove();
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            boolean reversed = NEXT_CLAW_REVERSED.getOrDefault(attacker, false);
            NEXT_CLAW_REVERSED.put(attacker, !reversed);
            int flags = (data.usesAbility(WerewolfAbility.LONG_CLAWS) ? SkillVisualPacket.ClawStrike.LONG_CLAWS : 0)
                    | (data.usesAbility(WerewolfAbility.FIRE_CLAWS) ? SkillVisualPacket.ClawStrike.FIRE_CLAWS : 0)
                    | (now < data.getMoonbloodCrashTime() ? SkillVisualPacket.ClawStrike.MOONBLOOD : 0)
                    | (swing.critical() ? SkillVisualPacket.ClawStrike.CRITICAL : 0)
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

    @SubscribeEvent
    public static void livingDeathExperience(LivingDeathEvent event) {
        ServerPlayer player = event.getSource().getEntity() instanceof ServerPlayer directPlayer
                ? directPlayer
                : event.getEntity().getKillCredit() instanceof ServerPlayer creditedPlayer ? creditedPlayer : null;
        if (player == null || event.getEntity() instanceof net.minecraft.world.entity.player.Player
                || event.getEntity() instanceof ArmorStand) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            LivingEntity target = event.getEntity();
            int mastery = data.getTreeSkillRank(WerewolfTreeSkill.HUNTING_MASTERY);
            float multiplier = mastery >= 2 ? 0.75F : mastery == 1 ? 0.60F : 0.50F;
            int amount = Math.max(1, (int)Math.ceil(target.getMaxHealth() * multiplier));
            int levels = data.addScaledExperience(amount);
            if (levels > 0) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.level_up",
                        data.getLevel())
                        .withStyle(ChatFormatting.GOLD));
            }
            ModNetwork.sync(player, data);
        });
    }

    @SubscribeEvent
    public static void restrictFood(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getItem().getFoodProperties(player) == null) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && !data.hasAbility(WerewolfAbility.HARD_LIFE)
                    && !com.howlingwerewolf.content.WerewolfDiet.isAllowedMeat(event.getItem())) {
                event.setCanceled(true);
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.meat_only")
                        .withStyle(ChatFormatting.RED), true);
            }
        });
    }

    @SubscribeEvent
    public static void restrictCake(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(player.level().getBlockState(event.getPos()).getBlock() instanceof CakeBlock)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && !data.hasAbility(WerewolfAbility.HARD_LIFE)) {
                event.setUseBlock(TriState.FALSE);
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.meat_only")
                        .withStyle(ChatFormatting.RED), true);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventMaxRankFallImpact(LivingFallEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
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
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.JUMP);
            double mobilityFactor = armorMobilityFactor(player, data);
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
    public static void formSize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && data.isBeastMode()) {
                boolean crouching = event.getPose() == net.minecraft.world.entity.Pose.CROUCHING;
                // Keep a small clearance inside exact 1x3 (or crouched 1x2) block openings.
                // A hitbox equal to the opening leaves no tolerance for centering or collision math.
                event.setNewSize(EntityDimensions.scalable(0.95F, crouching ? 1.95F : 2.95F)
                        .withEyeHeight(data.getModelSet() == com.howlingwerewolf.WerewolfModelSet.MODERN
                                ? com.howlingwerewolf.WerewolfModelPose.eyeHeight(data.getForm(), event.getPose(),
                                com.howlingwerewolf.WerewolfModelPose.isBeastSprint(player, data)) : crouching ? 1.8F : 2.7F));
            } else if (data.isTransformed() && data.isQuadrupedMode()) {
                event.setNewSize(EntityDimensions.scalable(0.6F, 0.85F).withEyeHeight(data.getModelSet() == com.howlingwerewolf.WerewolfModelSet.MODERN
                                ? com.howlingwerewolf.WerewolfModelPose.eyeHeight(data.getForm(), event.getPose(), false) : 0.68F));
            }
        });
    }

    public static void requestTransform(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf()) return;
            if (data.isMoonForced() && data.isTransformed()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moon_forced").withStyle(ChatFormatting.RED));
                return;
            }
            WerewolfForm previous = data.getForm();
            boolean transforming = !data.isTransformed();
            data.setTransformed(transforming);
            applyHumanWerewolfTransitionEffects(player, data, transforming);
            if (!transforming) removeSpiritWolves(player, data);
            playTransformation(player, transforming);
            showTransformation(player, previous, data);
            refreshWerewolfModifiers(player, data);
            player.refreshDimensions();
            player.sendSystemMessage(Component.translatable(transforming
                    ? "message.howlingwerewolf.werewolf_on" : "message.howlingwerewolf.human_on")
                    .withStyle(transforming ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY));
            ModNetwork.sync(player, data);
        });
    }

    public static void toggleBeastMode(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            if (!data.hasDefeatedAlpha()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.beast_locked")
                        .withStyle(ChatFormatting.DARK_RED));
                return;
            }
            WerewolfForm previous = data.getForm();
            data.setBeastMode(!data.isBeastMode());
            enforceFormEquipmentRules(player, data);
            refreshWerewolfModifiers(player, data);
            player.refreshDimensions();
            playBeastTransformation(player, data.isBeastMode());
            showTransformation(player, previous, data);
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER,
                    BEAST_TRANSITION_HUNGER_TICKS, 0));
            player.sendSystemMessage(Component.translatable(data.isBeastMode()
                            ? "message.howlingwerewolf.beast_on" : "message.howlingwerewolf.beast_off")
                    .withStyle(data.isBeastMode() ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY));
            if (data.isBeastMode()) WerewolfGuide.firstBeastTransformation(player);
            ModNetwork.sync(player, data);
        });
    }

    public static void toggleQuadrupedMode(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()
                    || !data.hasAbility(WerewolfAbility.QUADRUPED_FORM)) return;
            WerewolfForm previous = data.getForm();
            boolean entering = !data.isQuadrupedMode();
            data.setQuadrupedMode(entering);
            enforceFormEquipmentRules(player, data);
            refreshWerewolfModifiers(player, data);
            player.refreshDimensions();
            playQuadrupedTransformation(player, entering);
            showTransformation(player, previous, data);
            player.sendSystemMessage(Component.translatable(entering
                            ? "message.howlingwerewolf.quadruped_on"
                            : "message.howlingwerewolf.quadruped_off")
                    .withStyle(entering ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY));
            ModNetwork.sync(player, data);
        });
    }

    public static void toggleNightVision(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.hasAbility(WerewolfAbility.NIGHT_VISION)) return;
            data.setNightVisionEnabled(!data.isNightVisionEnabled());
            if (!data.isNightVisionEnabled()) clearAutomaticNightVision(player);
            player.sendSystemMessage(Component.translatable(data.isNightVisionEnabled()
                    ? "message.howlingwerewolf.night_vision_on" : "message.howlingwerewolf.night_vision_off"));
            ModNetwork.sync(player, data);
        });
    }

    public static void useAbility(ServerPlayer player, WerewolfAbility ability, int targetId) {
        if (ability == WerewolfAbility.SUMMON_WOLF_SPIRIT) summonWolfSpirits(player);
        else if (ability == WerewolfAbility.BLOODY_BITE) bloodyBite(player, targetId);
        else if (ability == WerewolfAbility.MOONBLOOD_SURGE) useMoonbloodSurge(player);
    }

    private static void bloodyBite(ServerPlayer player, int targetId) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.BLOODY_BITE)) return;
            if (!player.getMainHandItem().isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_requires_claws")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            long gameTime = player.serverLevel().getGameTime();
            if (gameTime < data.getBloodyBiteCooldownEnd()) {
                long seconds = (data.getBloodyBiteCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            Entity entity = player.serverLevel().getEntity(targetId);
            if (!(entity instanceof LivingEntity target) || !target.isAlive() || target == player
                    || player.isAlliedTo(target) || isOwnedBy(target, player)) {
                sendBloodyBiteTargetError(player);
                return;
            }
            double reach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            double allowedDistance = reach + target.getBbWidth() * 0.5D;
            if (player.distanceToSqr(target) > allowedDistance * allowedDistance || !player.hasLineOfSight(target)) {
                sendBloodyBiteTargetError(player);
                return;
            }

            refreshClawDamage(player, data);
            float clawDamage = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            clawDamage *= attackMultiplier(data);
            float biteDamage = clawDamage * BLOODY_BITE_MULTIPLIER;
            DamageSource source;
            if (data.isBeastMode() && HWConfig.BEAST_VOID_DAMAGE.get()) {
                Holder<DamageType> voidType = player.level().registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
                source = new DamageSource(voidType, player, player);
            } else {
                source = player.damageSources().playerAttack(player);
            }

            boolean hurt;
            BLOODY_BITE_DAMAGE.set(true);
            try {
                hurt = target.hurt(source, biteDamage);
            } finally {
                BLOODY_BITE_DAMAGE.set(false);
            }
            if (!hurt) return;

            BloodyBiteWound.apply(target, player, BLOODY_BITE_EFFECT_TICKS);
            data.setBloodyBiteCooldownEnd(gameTime + BLOODY_BITE_COOLDOWN_TICKS);
            player.swing(InteractionHand.MAIN_HAND, true);
            ServerLevel level = player.serverLevel();
            Vec3 strike = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
            if (strike.lengthSqr() < 1.0E-6) {
                strike = Vec3.directionFromRotation(0.0F, player.getYRot());
            }
            ModNetwork.showSkill(player, target, new SkillVisualPacket.BloodyBite(target.getId(), target.position(),
                    strike.normalize(), target.getBbWidth(), target.getBbHeight()));
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 1.0F, 0.75F);
            level.playSound(null, target.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.PLAYERS, 0.76F, 0.65F);
            WerewolfGuide.firstActiveSkill(player);
            ModNetwork.sync(player, data);
        });
    }

    private static void sendBloodyBiteTargetError(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.bloody_bite_no_target")
                .withStyle(ChatFormatting.GRAY));
    }

    private static void summonWolfSpirits(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.SUMMON_WOLF_SPIRIT)) return;
            MinecraftServer server = player.level().getServer();
            long gameTime = server.overworld().getGameTime();
            if (gameTime < data.getWolfSpiritCooldownEnd()) {
                long seconds = (data.getWolfSpiritCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.spirit_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            ServerLevel level = player.serverLevel();
            List<Wolf> spawned = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                Wolf wolf = EntityType.WOLF.create(level);
                if (wolf == null) continue;
                double angle = Math.PI * 2.0D * i / 5.0D;
                wolf.moveTo(player.getX() + Math.cos(angle) * 2.0D, player.getY(),
                        player.getZ() + Math.sin(angle) * 2.0D, player.getYRot(), 0.0F);
                wolf.tame(player);
                wolf.setOwnerUUID(player.getUUID());
                setWolfCollarColor(wolf, DyeColor.LIGHT_BLUE);
                wolf.setGlowingTag(true);
                wolf.setPersistenceRequired();
                wolf.setCustomName(Component.translatable("entity.howlingwerewolf.wolf_spirit"));
                if (!level.addFreshEntity(wolf)) continue;
                spawned.add(wolf);
            }
            if (spawned.isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.spirit_spawn_rejected")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            removeSpiritWolves(player, data);
            long expiry = gameTime + SPIRIT_DURATION_TICKS;
            WolfSpiritRegistry spirits = WolfSpiritRegistry.get(server);
            for (Wolf wolf : spawned) {
                spirits.remember(wolf.getUUID(), expiry);
                data.getSpiritWolfIds().add(wolf.getUUID());
                ModNetwork.showSkill(wolf, new SkillVisualPacket.SpiritTrail());
            }
            ModNetwork.showSkill(player, spawned, new SkillVisualPacket.WolfSpiritSummon(
                    player.position(), spawned.stream().map(Entity::position).toList()));
            data.markSpiritRegistryInitialized();
            data.setWolfSpiritExpireTime(expiry);
            data.setWolfSpiritCooldownEnd(gameTime + SPIRIT_COOLDOWN_TICKS);
            level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(),
                    SoundSource.PLAYERS, 1.0F, 0.8F);
            WerewolfGuide.firstActiveSkill(player);
            ModNetwork.sync(player, data);
        });
    }

    private static void setWolfCollarColor(Wolf wolf, DyeColor color) {
        // Vanilla 1.21.1 made Wolf#setCollarColor private. Round-trip the complete subclass data
        // through its stable CollarColor NBT key so the spirit keeps its tame/owner state.
        CompoundTag wolfData = new CompoundTag();
        wolf.addAdditionalSaveData(wolfData);
        wolfData.putByte("CollarColor", (byte) color.getId());
        wolf.readAdditionalSaveData(wolfData);
    }

    private static void useMoonbloodSurge(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.MOONBLOOD_SURGE)) return;
            long gameTime = player.serverLevel().getGameTime();
            if (gameTime < data.getMoonbloodSurgeCooldownEnd()) {
                long seconds = (data.getMoonbloodSurgeCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable(
                                "message.howlingwerewolf.moonblood_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }

            applyMoonbloodSurge(player, 0);
            data.setMoonbloodCrashVisualEnd(0L);
            data.setMoonbloodCrashTime(gameTime + MOONBLOOD_SURGE_TICKS);
            data.setMoonbloodSurgeCooldownEnd(gameTime + MOONBLOOD_COOLDOWN_TICKS);
            ServerLevel level = player.serverLevel();
            ModNetwork.showSkill(player, new SkillVisualPacket.MoonbloodBurst(player.position()));
            // The surge also reaches the caster's own recruited companions nearby, crash included.
            // 月血沸腾同时作用于附近属于施放者的已招募随从，结束后的虚脱也一样。
            for (WerewolfCompanionEntity companion : level.getEntitiesOfClass(WerewolfCompanionEntity.class,
                    player.getBoundingBox().inflate(MOONBLOOD_COMPANION_RADIUS), companion -> companion.isAlive()
                            && companion.isRecruited() && companion.record() != null
                            && companion.record().belongsTo(player.getUUID())
                            && companion.distanceToSqr(player) <= MOONBLOOD_COMPANION_RADIUS * MOONBLOOD_COMPANION_RADIUS)) {
                if (companion.startMoonblood(gameTime)) {
                    ModNetwork.showSkill(player, companion, new SkillVisualPacket.MoonbloodResonance(
                            player.position().add(0, player.getBbHeight() * 0.56, 0),
                            companion.position().add(0, companion.getBbHeight() * 0.56, 0), companion.position()));
                }
            }
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.PLAYERS, 1.35F, 0.72F);
            float howlPitch = 0.94F + player.getRandom().nextFloat() * 0.12F;
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.MOONBLOOD_HOWL.get(),
                    SoundSource.PLAYERS, 2.2F, howlPitch);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moonblood_on")
                    .withStyle(ChatFormatting.DARK_RED));
            WerewolfGuide.howlingWerewolf(player);
            ModNetwork.sync(player, data);
        });
    }

    /** Apply the remaining part of the original surge, including the current resistance stage. */
    public static void applyMoonbloodSurge(LivingEntity target, int elapsedTicks) {
        addRemainingEffect(target, MobEffects.REGENERATION, MOONBLOOD_REGENERATION_TICKS - elapsedTicks, 2);
        addRemainingEffect(target, MobEffects.ABSORPTION, MOONBLOOD_ABSORPTION_TICKS - elapsedTicks, 3);
        // Add the resistance stages from weakest/longest to strongest/shortest. Vanilla's
        // hidden-effect chain counts all durations down together, yielding 10s III, 15s II,
        // then 35s I without custom timers. / 从弱到强叠加隐藏效果，得到 10 秒 III、
        // 15 秒 II、35 秒 I 的连续递减抗性。
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_I_TICKS - elapsedTicks, 0);
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_II_TICKS - elapsedTicks, 1);
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_III_TICKS - elapsedTicks, 2);
        int remaining = MOONBLOOD_SURGE_TICKS - elapsedTicks;
        addRemainingEffect(target, MobEffects.DAMAGE_BOOST, remaining, 1);
        addRemainingEffect(target, MobEffects.MOVEMENT_SPEED, remaining, 1);
        addRemainingEffect(target, MobEffects.JUMP, remaining, 0);
        addRemainingEffect(target, MobEffects.FIRE_RESISTANCE, remaining, 0);
    }

    private static void addRemainingEffect(LivingEntity target, net.minecraft.core.Holder<MobEffect> effect, int duration, int amplifier) {
        if (duration > 0) target.addEffect(new MobEffectInstance(effect, duration, amplifier));
    }

    /** The crash after a surge; the caster's Resistance rank still clears the penalties it resists. */
    public static void applyMoonbloodCrash(LivingEntity target, int resistanceRank, int remainingTicks) {
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, remainingTicks, 1));
        target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, remainingTicks, 2));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, remainingTicks, 0));
        removeResistedEffects(target, resistanceRank);
        if (remainingTicks == MOONBLOOD_CRASH_TICKS && target.level() instanceof ServerLevel) {
            ModNetwork.showSkill(target, new SkillVisualPacket.MoonbloodCrash(target.position(), target.getBbHeight()));
        }
    }

    private static void processMoonbloodCrash(ServerPlayer player, WerewolfData data) {
        long crashTime = data.getMoonbloodCrashTime();
        if (crashTime <= 0L || player.serverLevel().getGameTime() < crashTime) return;
        data.setMoonbloodCrashTime(0L);
        data.setMoonbloodCrashVisualEnd(player.serverLevel().getGameTime() + MOONBLOOD_CRASH_TICKS);
        applyMoonbloodCrash(player, data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE), MOONBLOOD_CRASH_TICKS);
        player.playNotifySound(SoundEvents.WOLF_WHINE, SoundSource.PLAYERS, 1.0F, 0.65F);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moonblood_crash")
                .withStyle(ChatFormatting.DARK_GRAY));
        ModNetwork.sync(player, data);
    }

    public static void infect(ServerPlayer player, WerewolfData data) {
        data.setWerewolf(false);
        data.setTransformed(false);
        data.setMoonForced(false);
        data.setInfected(true);
        data.setAwakeningDayTime(calculateNextNight(player.getServer().overworld().getDayTime()));
        WerewolfGuide.infection(player);
    }

    public static void awaken(ServerPlayer player, WerewolfData data) {
        WerewolfForm previous = data.getForm();
        data.setInfected(false);
        data.setWerewolf(true);
        data.setTransformed(true);
        data.setMoonForced(false);
        data.setAwakeningDayTime(-1L);
        applyHumanWerewolfTransitionEffects(player, data, true);
        playTransformation(player, true);
        showTransformation(player, previous, data);
        refreshWerewolfModifiers(player, data);
        player.refreshDimensions();
        WerewolfGuide.infection(player);
    }

    public static void refreshWerewolfModifiers(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed()) {
            removeWerewolfModifiers(player);
            return;
        }
        double mobilityFactor = armorMobilityFactor(player, data);
        refreshAutoStep(player, data);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID,
                "howlingwerewolf speed", data.getTreeSkillRank(WerewolfTreeSkill.SPEED) * 0.02D
                        * mobilityFactor);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID,
                "howlingwerewolf beast speed", data.isBeastMode() ? 0.50D : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID,
                "howlingwerewolf quadruped speed",
                data.isQuadrupedMode() ? QUADRUPED_SPEED_MULTIPLIER - 1.0D : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTransientModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID,
                "howlingwerewolf knockback resistance",
                data.getTreeSkillRank(WerewolfTreeSkill.KNOCKBACK_RESISTANCE) * 0.50D);
        setTransientModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID,
                "howlingwerewolf beast max health", data.isBeastMode() ? 20.0D : 0.0D);
        clampHealthToMaximum(player);
        double reach = player.getMainHandItem().isEmpty()
                ? data.getTreeSkillRank(WerewolfTreeSkill.CLAW_EFFICIENCY) * 0.8D : 0.0D;
        setTransientModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), CLAW_BLOCK_REACH_ID,
                "howlingwerewolf claw block reach", reach);
        setTransientModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), CLAW_ENTITY_REACH_ID,
                "howlingwerewolf claw entity reach", reach);
        refreshClawDamage(player, data);
    }

    private static void refreshClawDamage(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed() || !player.getMainHandItem().isEmpty()) {
            removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
            return;
        }
        double damage = Math.max(0.0D, (4 + data.getLevel() / 5) * data.clawDamageMultiplier()
                * HWConfig.WEREWOLF_CLAW_DAMAGE_MULTIPLIER.get());
        setTransientModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID,
                "howlingwerewolf claw damage", damage - 1.0D);
    }

    public static void removeWerewolfModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.STEP_HEIGHT), AUTO_STEP_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), WEREWOLF_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BEAST_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), QUADRUPED_SPEED_ID);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), CLAW_DAMAGE_ID);
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_RESISTANCE_ID);
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), BEAST_MAX_HEALTH_ID);
        removeModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), CLAW_BLOCK_REACH_ID);
        removeModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), CLAW_ENTITY_REACH_ID);
        clearAutomaticNightVision(player);
        clampHealthToMaximum(player);
    }

    public static void removeSpiritWolves(ServerPlayer player, WerewolfData data) {
        if (data.getSpiritWolfIds().isEmpty()) return;
        MinecraftServer server = player.level().getServer();
        WolfSpiritRegistry spirits = WolfSpiritRegistry.get(server);
        migrateSpiritWolves(data, spirits);
        for (UUID id : data.getSpiritWolfIds()) {
            spirits.revoke(id);
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof Wolf wolf) {
                    wolf.discard();
                    spirits.forget(id);
                    break;
                }
            }
        }
        data.getSpiritWolfIds().clear();
        data.setWolfSpiritExpireTime(0L);
    }

    private static void migrateSpiritWolves(WerewolfData data, WolfSpiritRegistry spirits) {
        if (data.isSpiritRegistryInitialized()) return;
        for (UUID id : data.getSpiritWolfIds()) spirits.remember(id, data.getWolfSpiritExpireTime());
        data.markSpiritRegistryInitialized();
    }

    public static void clearTransientTracking(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer serverPlayer) clearAutomaticNightVision(serverPlayer);
        UUID id = player.getUUID();
        FOOD_SNAPSHOTS.remove(id);
        LAST_EXHAUSTION.remove(id);
        AUTOMATIC_NIGHT_VISION.remove(id);
        SAFE_GROUND.remove(id);
        VOID_RETURNS.remove(id);
    }

    private static void processSpiritWolves(ServerPlayer player, WerewolfData data) {
        if (player.tickCount % 20 != 0 || data.getSpiritWolfIds().isEmpty()) return;
        MinecraftServer server = player.level().getServer();
        if (!data.isTransformed() || server.overworld().getGameTime() >= data.getWolfSpiritExpireTime()) {
            removeSpiritWolves(player, data);
            ModNetwork.sync(player, data);
        } else if (!data.isSpiritRegistryInitialized()) {
            migrateSpiritWolves(data, WolfSpiritRegistry.get(server));
        }
    }

    private static void enforceFormEquipmentRules(ServerPlayer player, WerewolfData data) {
        boolean mayWearEquipment = data.getForm() == WerewolfForm.WEREWOLF
                && data.hasAbility(WerewolfAbility.ARMORED_INSTINCT);
        if (mayWearEquipment) return;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            player.setItemSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    private static double armorMobilityFactor(net.minecraft.world.entity.player.Player player,
                                               WerewolfData data) {
        if (data.getForm() != WerewolfForm.WEREWOLF
                || !data.hasAbility(WerewolfAbility.ARMORED_INSTINCT)) return 1.0D;
        return Math.max(0.0D, 1.0D - countArmorBearingPieces(player) * 0.175D);
    }

    private static float attackMultiplier(WerewolfData data) {
        if (data.isBeastMode()) return BEAST_ATTACK_MULTIPLIER;
        if (data.isQuadrupedMode()) return QUADRUPED_ATTACK_MULTIPLIER;
        return 1.0F;
    }

    private static float moonRendDamage(ServerPlayer attacker, LivingEntity target, WerewolfData data) {
        if (!attacker.getMainHandItem().isEmpty()) return 0.0F;
        int rank = data.getTreeSkillRank(WerewolfTreeSkill.MOON_REND);
        return rank <= 0 ? 0.0F : target.getMaxHealth() * 0.006F * rank;
    }

    private static void enforceEmptyClawSlot(ServerPlayer player, int reservedSlot) {
        ItemStack stack = player.getInventory().getItem(reservedSlot);
        if (stack.isEmpty()) return;
        if (inventoryCapacityExcludingReserved(player, stack, reservedSlot) < stack.getCount()) return;
        player.getInventory().setItem(reservedSlot, ItemStack.EMPTY);
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && !remaining.isEmpty(); slot++) {
            if (slot == reservedSlot) continue;
            ItemStack existing = player.getInventory().getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int moved = Math.min(remaining.getCount(), existing.getMaxStackSize() - existing.getCount());
                if (moved > 0) { existing.grow(moved); remaining.shrink(moved); }
            }
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && !remaining.isEmpty(); slot++) {
            if (slot == reservedSlot || !player.getInventory().getItem(slot).isEmpty()) continue;
            player.getInventory().setItem(slot, remaining.copy());
            remaining.setCount(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preventReservedSlotPickupWhenInventoryIsFull(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) return;
            ItemStack incoming = event.getItemEntity().getItem();
            int capacity = inventoryCapacityExcludingReserved(player, incoming, data.getClawHotbarSlot());
            if (capacity <= 0) {
                event.setCanPickup(TriState.FALSE);
            } else if (capacity < incoming.getCount()) {
                // Vanilla would use the reserved claw slot for the remainder. Pick up only
                // what the other 35 slots can hold and leave the rest in the item entity.
                event.setCanPickup(TriState.FALSE);
                int moved = moveIntoInventoryExcludingReserved(player, incoming,
                        data.getClawHotbarSlot(), capacity);
                if (moved > 0) {
                    var pickedUpItem = incoming.getItem();
                    incoming.shrink(moved);
                    player.take(event.getItemEntity(), moved);
                    player.awardStat(Stats.ITEM_PICKED_UP.get(pickedUpItem), moved);
                    player.onItemPickup(event.getItemEntity());
                    if (incoming.isEmpty()) event.getItemEntity().discard();
                }
            }
        });
    }

    private static int moveIntoInventoryExcludingReserved(ServerPlayer player, ItemStack incoming,
                                                           int reservedSlot, int requested) {
        int remaining = requested;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            if (slot == reservedSlot) continue;
            ItemStack existing = player.getInventory().getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, incoming)) continue;
            int moved = Math.min(remaining, Math.min(existing.getMaxStackSize(),
                    player.getInventory().getMaxStackSize()) - existing.getCount());
            if (moved > 0) {
                existing.grow(moved);
                remaining -= moved;
            }
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            if (slot == reservedSlot || !player.getInventory().getItem(slot).isEmpty()) continue;
            int moved = Math.min(remaining, Math.min(incoming.getMaxStackSize(),
                    player.getInventory().getMaxStackSize()));
            ItemStack inserted = incoming.copy();
            inserted.setCount(moved);
            player.getInventory().setItem(slot, inserted);
            remaining -= moved;
        }
        if (remaining != requested) player.getInventory().setChanged();
        return requested - remaining;
    }

    private static int inventoryCapacityExcludingReserved(ServerPlayer player, ItemStack incoming,
                                                           int reservedSlot) {
        int capacity = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot == reservedSlot) continue;
            ItemStack existing = player.getInventory().getItem(slot);
            if (existing.isEmpty()) {
                capacity += incoming.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(existing, incoming)) {
                capacity += Math.max(0, Math.min(existing.getMaxStackSize(),
                        player.getInventory().getMaxStackSize()) - existing.getCount());
            }
            if (capacity >= incoming.getCount()) return capacity;
        }
        return capacity;
    }

    private static void beginHungerTracking(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!WerewolfApi.get(player).map(WerewolfData::isWerewolf).orElse(false)) {
            FOOD_SNAPSHOTS.remove(id);
            LAST_EXHAUSTION.remove(id);
            return;
        }
        FoodData food = player.getFoodData();
        float multiplier = hungerMultiplier(player);
        Float previous = LAST_EXHAUSTION.get(id);
        if (previous != null && multiplier > 1.0F) {
            float outsideTick = food.getExhaustionLevel() - previous;
            if (outsideTick > 0.0F) food.addExhaustion(outsideTick * (multiplier - 1.0F));
        }
        FOOD_SNAPSHOTS.put(id, new FoodSnapshot(food.getExhaustionLevel(),
                food.getSaturationLevel(), food.getFoodLevel(), multiplier));
    }

    private static void finishHungerTracking(ServerPlayer player) {
        UUID id = player.getUUID();
        FoodSnapshot start = FOOD_SNAPSHOTS.remove(id);
        if (start == null) {
            LAST_EXHAUSTION.remove(id);
            return;
        }
        FoodData food = player.getFoodData();
        if (start.multiplier > 1.0F) {
            float thresholdUse = Math.max(0.0F, start.saturation - food.getSaturationLevel())
                    + Math.max(0, start.food - food.getFoodLevel());
            float added = food.getExhaustionLevel() - start.exhaustion + thresholdUse * 4.0F;
            if (added > 0.0F) food.addExhaustion(added * (start.multiplier - 1.0F));
        }
        LAST_EXHAUSTION.put(id, food.getExhaustionLevel());
    }

    private static float hungerMultiplier(ServerPlayer player) {
        final float[] result = {1.0F};
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed()) return;
            int rank = data.getTreeSkillRank(WerewolfTreeSkill.SATIETY);
            result[0] = 1.5F - Math.min(3, rank) * (0.5F / 3.0F);
        });
        return result[0];
    }

    private static void refreshAutoStep(ServerPlayer player, WerewolfData data) {
        AttributeInstance stepHeight = player.getAttribute(Attributes.STEP_HEIGHT);
        if (!HWConfig.ENABLE_WEREWOLF_AUTO_STEP.get() || stepHeight == null) {
            removeModifier(stepHeight, AUTO_STEP_ID);
            return;
        }
        double height = data.isBeastMode() ? 2.0D : data.isQuadrupedMode() ? 1.0D : 1.5D;
        setTransientModifier(stepHeight, AUTO_STEP_ID, "howlingwerewolf auto step",
                Math.max(0.0D, height - stepHeight.getBaseValue()));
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

    private static void setTransientModifier(AttributeInstance instance, ResourceLocation id, String name,
                                             double amount) {
        setTransientModifier(instance, id, name, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void setTransientModifier(AttributeInstance instance, ResourceLocation id, String name,
                                             double amount,
                                             AttributeModifier.Operation operation) {
        if (instance == null) return;
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null && Math.abs(existing.amount() - amount) < 1.0E-6D
                && existing.operation() == operation) return;
        if (existing != null) instance.removeModifier(id);
        if (amount != 0.0D) instance.addTransientModifier(
                new AttributeModifier(id, amount, operation));
    }

    private static void removeModifier(AttributeInstance instance, ResourceLocation id) {
        if (instance != null) instance.removeModifier(id);
    }

    private static ResourceLocation modifierId(String path) {
        return ResourceLocation.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, path);
    }

    private static void clampHealthToMaximum(ServerPlayer player) {
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void clearAutomaticNightVision(ServerPlayer player) {
        if (!AUTOMATIC_NIGHT_VISION.remove(player.getUUID())) return;
        MobEffectInstance effect = player.getEffect(MobEffects.NIGHT_VISION);
        if (effect != null && effect.getAmplifier() == 0 && effect.getDuration() <= NIGHT_VISION_DURATION_TICKS
                && effect.isAmbient() && !effect.isVisible() && !effect.showIcon()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    public static int countArmorBearingPieces(net.minecraft.world.entity.player.Player player) {
        int count = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            boolean hasArmorModifier = stack.getAttributeModifiers().modifiers().stream()
                    .anyMatch(entry -> entry.slot().test(slot)
                            && entry.attribute().equals(Attributes.ARMOR)
                            && entry.modifier().amount() > 0.0D);
            if (hasArmorModifier) count++;
        }
        return count;
    }

    private static void processTotemExperience(ServerPlayer player, WerewolfData data) {
        if (!data.isWerewolf() || !AlphaBadgeEquipment.hasBadge(player)) {
            data.setTotemExperienceTicks(0);
            return;
        }
        int ticks = data.getTotemExperienceTicks() + 1;
        if (ticks < TOTEM_XP_INTERVAL_TICKS) {
            data.setTotemExperienceTicks(ticks);
            return;
        }
        data.setTotemExperienceTicks(0);
        boolean gainedExperience = data.getLevel() < WerewolfData.getMaxLevel();
        int levels = data.addScaledExperience(10);
        if (gainedExperience) {
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.25F);
        }
        if (levels > 0) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.level_up",
                    data.getLevel())
                    .withStyle(ChatFormatting.GOLD));
        }
        ModNetwork.sync(player, data);
    }

    private static boolean canUseToolClaws(net.minecraft.world.entity.player.Player player, WerewolfData data) {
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

    private record RawClawHit(DamageSource source, int targetId, float amount) {}
    private record ClawSwing(int attackerId, int targetId, long tick, boolean critical) {}

    private static long calculateNextNight(long dayTime) {
        long timeOfDay = Math.floorMod(dayTime, 24000L);
        return timeOfDay < 13000L ? dayTime + (13000L - timeOfDay)
                : dayTime + (24000L - timeOfDay) + 13000L;
    }

    private static void removeResistedEffects(LivingEntity player, int rank) {
        if (rank >= 1) player.removeEffect(MobEffects.WEAKNESS);
        if (rank >= 2) player.removeEffect(MobEffects.POISON);
        if (rank >= 3) player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (rank >= 4) {
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            player.removeEffect(MobEffects.BLINDNESS);
        }
        if (rank >= 5) {
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.DARKNESS);
        }
    }

    private static void applyHumanWerewolfTransitionEffects(ServerPlayer player, WerewolfData data,
                                                             boolean enteringWerewolfForm) {
        if (enteringWerewolfForm) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,
                    HUMAN_TO_WEREWOLF_STRENGTH_TICKS, 0));
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                WEREWOLF_TO_HUMAN_WEAKNESS_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                WEREWOLF_TO_HUMAN_SLOWNESS_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN,
                WEREWOLF_TO_HUMAN_MINING_FATIGUE_TICKS, 0));
        int resistance = data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE);
        if (resistance >= 1) player.removeEffect(MobEffects.WEAKNESS);
        if (resistance >= 3) player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (resistance >= 4) player.removeEffect(MobEffects.DIG_SLOWDOWN);
    }

    public static void playBeastTransformation(ServerPlayer player, boolean enteringBeastForm) {
        ServerLevel level = player.serverLevel();
        if (enteringBeastForm) {
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_GROWL,
                    SoundSource.PLAYERS, 1.35F, 0.55F);
            level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR,
                    SoundSource.PLAYERS, 0.95F, 0.72F);
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_WHINE,
                    SoundSource.PLAYERS, 1.0F, 0.82F);
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_AMBIENT,
                    SoundSource.PLAYERS, 0.75F, 0.92F);
        }
    }

    public static void playQuadrupedTransformation(ServerPlayer player, boolean enteringQuadrupedForm) {
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), enteringQuadrupedForm
                        ? SoundEvents.WOLF_GROWL : SoundEvents.WOLF_AMBIENT,
                SoundSource.PLAYERS, 1.0F, enteringQuadrupedForm ? 0.78F : 0.96F);
    }

    public static void showTransformation(ServerPlayer player, WerewolfForm previous, WerewolfData data) {
        if (previous == data.getForm()) return;
        ModNetwork.showSkill(player, new SkillVisualPacket.Transform(player.position(), previous, data.getForm(),
                previous == WerewolfForm.HUMAN && data.isMoonForced() ? SkillVisualPacket.TransformCause.FULL_MOON
                        : SkillVisualPacket.TransformCause.VOLUNTARY));
    }

    public static void playTransformation(ServerPlayer player, boolean transforming) {
        ServerLevel level = player.serverLevel();
        if (transforming) {
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_GROWL,
                    SoundSource.PLAYERS, 1.25F, 0.72F);
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_AMBIENT,
                    SoundSource.PLAYERS, 1.0F, 0.58F);
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_WHINE,
                    SoundSource.PLAYERS, 0.9F, 1.08F);
        }
    }

    private record FoodSnapshot(float exhaustion, float saturation, int food, float multiplier) {}
    private WerewolfGameplayEvents() {}
}

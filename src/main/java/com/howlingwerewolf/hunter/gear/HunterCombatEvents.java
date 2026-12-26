/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.combat.WerewolfDamageEvents;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.content.SilverSwordItem;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterTier;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative combat calculations for Silver-Oath Hunter gear tiers, affixes, Tier 4 Eclipse Void strikes,
 * Tier 4 shield-like sword guard blocking, silver slash trails, and werewolf drops on Forge 1.20.1.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterCombatEvents {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    public static final float MAX_TOTAL_WEREWOLF_DR = 0.20F;
    private static final float BASE_PELT_WOLF_DR_PER_PIECE = 0.015F;
    private static final float TIER4_VOID_RATIO_NORMAL = 0.35F;
    private static final float TIER4_VOID_RATIO_WEREWOLF = 0.50F;
    public static final float TIER4_BLOCK_VOID_REDUCTION = 0.55F;

    private record PendingVoidStrike(ServerLevel level, UUID attackerId, UUID targetId, float damage, boolean respectInvuln) {}

    private static final Map<UUID, long[]> SWORD_COMBO_TRACK = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID, Map<UUID, Long>> LAST_VOID_STRIKE_TICK = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<DamageSource, Boolean> PARTIAL_IFRAME_SOURCES = new IdentityHashMap<>();
    private static final Map<DamageSource, Float> PENDING_SOURCE_VOID = new IdentityHashMap<>();
    private static final List<PendingVoidStrike> PENDING_VOID_STRIKES = new ArrayList<>();
    private static final ThreadLocal<DamageSource> APPLYING_ECLIPSE_VOID = new ThreadLocal<>();

    public static boolean isUnqualifiedHunterWeapon(ServerPlayer attacker, ItemStack weapon) {
        if (attacker == null || weapon == null || weapon.isEmpty()) return false;
        HunterGearKind kind = HunterGearKind.of(weapon);
        if (kind != HunterGearKind.SWORD && kind != HunterGearKind.CROSSBOW) return false;
        int tier = HunterForgeRules.getTier(weapon);
        return tier > 0 && !HunterApi.canUseEquipmentTier(attacker, tier);
    }

    private static final DustParticleOptions[] TIER_SLASH_DUST = {
            new DustParticleOptions(new Vector3f(0.84F, 0.90F, 0.96F), 0.75F), // Tier 0 silver-white
            new DustParticleOptions(new Vector3f(0.38F, 0.80F, 1.00F), 0.90F), // Tier 1 frost-blue
            new DustParticleOptions(new Vector3f(0.76F, 0.48F, 1.00F), 1.00F), // Tier 2 moon-amethyst
            new DustParticleOptions(new Vector3f(1.00F, 0.84F, 0.38F), 1.15F), // Tier 3 consecrated gold
            new DustParticleOptions(new Vector3f(1.00F, 0.46F, 0.62F), 1.32F)  // Tier 4 sovereign eclipse crimson-gold
    };

    public static boolean isApplyingEclipseVoid() {
        return APPLYING_ECLIPSE_VOID.get() != null;
    }

    public static boolean isEclipseVoidSource(DamageSource source) {
        return source != null && source == APPLYING_ECLIPSE_VOID.get();
    }

    private static boolean isFrontalGuardAngle(ServerPlayer defender, DamageSource source) {
        Vec3 srcPos = source.getSourcePosition();
        if (srcPos == null) return false;
        // Derive horizontal facing strictly from yaw (matching vanilla Shield) so looking straight up/down cannot grant 360° block.
        Vec3 lookHoriz = Vec3.directionFromRotation(0.0F, defender.getYHeadRot());
        Vec3 toSource = srcPos.subtract(defender.position());
        Vec3 toHoriz = new Vec3(toSource.x, 0.0D, toSource.z);
        if (toHoriz.lengthSqr() > 1e-6) {
            return lookHoriz.dot(toHoriz.normalize()) >= 0.05D;
        }
        return true;
    }

    /**
     * Forge 1.20.1 sets {@code LivingEntity#invulnerableTime = 20} inside {@code hurt()} BEFORE firing
     * {@link LivingHurtEvent}, so checking {@code target.invulnerableTime <= 10} inside {@code LivingHurtEvent}
     * would reject every fresh hit. Capture the pre-hurt i-frame state here before vanilla mutates it.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void capturePreHurtInvuln(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (event.getEntity().invulnerableTime > 10) {
            PARTIAL_IFRAME_SOURCES.put(event.getSource(), Boolean.TRUE);
        }
    }

    /**
     * Tier 4 (Sovereign Eclipse) Silver Sword frontal Right-Click Guard Block for normal attacks (100% block).
     * Frontal attacker-caused Void melee (55% block) is handled in {@link #handleTier4SwordVoidBlock(LivingHurtEvent)}.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void handleTier4SwordBlock(LivingAttackEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        if (!defender.isUsingItem()) return;
        ItemStack guardWeapon = defender.getUseItem();
        if (!SilverSwordItem.canBlockWith(defender, guardWeapon)) return;

        DamageSource source = event.getSource();
        if (isUnblockableEnvironment(source)) return;
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) return; // Handled in LivingHurtEvent for 55% void reduction.
        if (source.is(DamageTypeTags.BYPASSES_SHIELD)) return;
        if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) return;
        // Ignore hits that vanilla i-frames would reject so they cannot burn durability or trigger axe guard break.
        if (!source.is(DamageTypeTags.BYPASSES_COOLDOWN) && defender.invulnerableTime > 10
                && event.getAmount() <= ((com.howlingwerewolf.mixin.LivingEntityAccessor) defender).howlingwerewolf$getLastHurt()) {
            return;
        }
        if (!isFrontalGuardAngle(defender, source)) return;

        float incoming = event.getAmount();
        ServerLevel level = defender.serverLevel();
        InteractionHand usedHand = defender.getUsedItemHand();

        event.setCanceled(true);
        int durCost = Math.max(1, 1 + (int) Math.floor(incoming * 0.25F));
        guardWeapon.hurtAndBreak(durCost, defender, p -> p.broadcastBreakEvent(usedHand));

        boolean disabledByAxe = false;
        if (source.getDirectEntity() == source.getEntity() && source.getDirectEntity() instanceof LivingEntity meleeAttacker) {
            meleeAttacker.knockback(0.45D, defender.getX() - meleeAttacker.getX(), defender.getZ() - meleeAttacker.getZ());
            ItemStack attackerItem = meleeAttacker.getMainHandItem();
            if (attackerItem.getItem() instanceof AxeItem || attackerItem.canDisableShield(guardWeapon, defender, meleeAttacker)) {
                disabledByAxe = true;
                defender.stopUsingItem();
                defender.getCooldowns().addCooldown(ModItems.SILVER_SWORD.get(), 100);
                level.playSound(null, defender.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        if (!disabledByAxe) {
            level.playSound(null, defender.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.95F, 1.25F);
            level.playSound(null, defender.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.28F, 1.85F);
        }
        spawnParrySparks(level, defender, false);
        HunterNetwork.sendCue(defender, HunterNetwork.Cue.SWORD_PARRY);
    }

    /** Tier 4 Silver Sword frontal Right-Click Guard Block against attacker-caused Void melee (55% blocked). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void handleTier4SwordVoidBlock(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        if (!defender.isUsingItem()) return;
        DamageSource source = event.getSource();
        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.getEntity() == null) return;
        ItemStack guardWeapon = defender.getUseItem();
        if (!SilverSwordItem.canBlockWith(defender, guardWeapon)) return;
        if (!isFrontalGuardAngle(defender, source)) return;

        float incoming = event.getAmount();
        ServerLevel level = defender.serverLevel();
        InteractionHand usedHand = defender.getUsedItemHand();

        float reduced = incoming * (1.0F - TIER4_BLOCK_VOID_REDUCTION);
        event.setAmount(reduced);
        int durCost = Math.max(2, 2 + (int) Math.ceil(incoming / 5.0F));
        guardWeapon.hurtAndBreak(durCost, defender, p -> p.broadcastBreakEvent(usedHand));
        level.playSound(null, defender.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.15F);
        level.playSound(null, defender.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 0.85F);
        spawnParrySparks(level, defender, true);
        HunterNetwork.sendCue(defender, HunterNetwork.Cue.SWORD_PARRY);
        if (incoming >= 10.0F) {
            defender.stopUsingItem();
            defender.getCooldowns().addCooldown(ModItems.SILVER_SWORD.get(), 30);
        }
    }

    private static boolean isUnblockableEnvironment(DamageSource source) {
        return source.is(DamageTypes.GENERIC_KILL)
                || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.ON_FIRE)
                || source.is(DamageTypes.IN_FIRE)
                || source.is(DamageTypes.LAVA)
                || source.is(DamageTypes.MAGIC)
                || source.is(DamageTypes.INDIRECT_MAGIC)
                || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.OUTSIDE_BORDER)
                || source.is(DamageTypes.FREEZE)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.FLY_INTO_WALL)
                || source.is(DamageTypes.HOT_FLOOR)
                || source.is(DamageTypes.SONIC_BOOM);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyHunterWeaponDamage(LivingHurtEvent event) {
        if (HunterAbilityService.isApplyingJudgmentBurst() || isApplyingEclipseVoid()) return;
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || target == attacker) return;

        boolean crossbowHit = HunterCrossbowItem.firedArrow(source);
        HunterGearKind kind;
        HunterGearData gear;
        if (crossbowHit) {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) return;
            kind = HunterGearKind.CROSSBOW;
            gear = HunterForgeRules.getArrowGearData(arrow);
        } else {
            ItemStack weapon = attacker.getMainHandItem();
            if (weapon.isEmpty()) return;
            kind = HunterGearKind.of(weapon);
            if (kind != HunterGearKind.SWORD || !source.is(DamageTypes.PLAYER_ATTACK)) return;
            gear = HunterForgeRules.getData(weapon);
        }

        HunterData hunter = HunterApi.get(attacker).orElse(null);

        // Enforce tier requirement on weapons of tier >= 1.
        if (gear.tier() > 0 && (hunter == null || !hunter.canUseEquipmentTier(gear.tier()))) {
            event.setAmount(Math.min(event.getAmount(), 2.0F));
            HunterEquipmentEvents.notifyTierBlocked(attacker, gear.tier());
            return;
        }

        float dmg = event.getAmount();
        HunterTier gearTier = gear.hunterTier();
        boolean isWerewolfTarget = SettlementCombat.isWerewolf(target);
        float cfgSwordBase = HWConfig.silverWeaponWerewolfMultiplier();
        float wolfScale = cfgSwordBase / 1.3F;

        // When disableHunterPath is true, keep only base anti-werewolf silver scaling (no forged affixes/crits/passives/void).
        if (!HWConfig.isHunterPathEnabled()) {
            if (kind == HunterGearKind.SWORD && isWerewolfTarget && !(target instanceof ServerPlayer)) {
                event.setAmount(dmg * cfgSwordBase);
            }
            return;
        }

        if (kind == HunterGearKind.SWORD) {
            if (isWerewolfTarget) {
                // Exact formula: base cfgSwordBase is applied in WerewolfDamageEvents for werewolf players.
                float totalWolfMult = Math.max(1.0F, (gearTier.swordWerewolfMultiplier() + (float) gear.stat(HunterAffix.SWORD_WEREWOLF_DMG)) * wolfScale);
                float factor = target instanceof ServerPlayer ? (totalWolfMult / cfgSwordBase) : totalWolfMult;
                dmg *= factor;
            }
            double critChance = gear.stat(HunterAffix.SWORD_CRIT);
            if (critChance > 0.0D && attacker.getRandom().nextDouble() < critChance) {
                float critBonus = 1.15F + (float) (gear.rank(HunterAffix.SWORD_CRIT) * 0.05D);
                dmg *= critBonus;
                spawnSilverCrit(attacker.serverLevel(), target);
            }
        } else {
            // Exact formula: base HunterCrossbowItem.werewolfDamageMultiplier() (= cfgSwordBase) is applied in HunterCrossbowItem.damage.
            float mult = gearTier.crossbowDamageMultiplier() * (1.0F + (float) gear.stat(HunterAffix.BOLT_DAMAGE));
            if (isWerewolfTarget) {
                float totalWolfMult = Math.max(1.0F, (gearTier.crossbowWerewolfMultiplier() + (float) gear.stat(HunterAffix.CROSSBOW_WEREWOLF_DMG)) * wolfScale);
                float crossbowBase = HunterCrossbowItem.werewolfDamageMultiplier();
                mult *= (totalWolfMult / Math.max(0.01F, crossbowBase));
            }
            dmg *= mult;
            double critChance = gear.stat(HunterAffix.CROSSBOW_CRIT);
            if (critChance > 0.0D && attacker.getRandom().nextDouble() < critChance) {
                float critBonus = 1.15F + (float) (gear.rank(HunterAffix.CROSSBOW_CRIT) * 0.05D);
                dmg *= critBonus;
                spawnSilverCrit(attacker.serverLevel(), target);
            }
        }

        // Passive Silver-Oath tier bonus against all hostile mobs (0% / +5% / +10% / +15%).
        if (hunter != null && hunter.isHunter() && (target instanceof Enemy || isWerewolfTarget)) {
            dmg *= (1.0F + hunter.getTier().passiveHostileDamageBonus());
        }

        event.setAmount(dmg);

        // Stage bonus Eclipse Void damage for qualified Tier 4 Silver Swords when enabled in config.
        // Skip partial i-frame hits (captured before vanilla hurt() mutates invulnerableTime) and enforce 10-tick pacing.
        if (kind == HunterGearKind.SWORD && gear.tier() >= HunterTier.MAX_WEAPON_TIER
                && isTier4VoidDamageEnabled() && dmg > 0.05F
                && !Boolean.TRUE.equals(PARTIAL_IFRAME_SOURCES.get(source))) {
            long now = attacker.getServer().getTickCount();
            Long last = LAST_VOID_STRIKE_TICK.getOrDefault(attacker.getUUID(), Map.of()).get(target.getUUID());
            if (last == null || now < last || now - last >= 10L) {
                float fullSilverDmg = (isWerewolfTarget && target instanceof ServerPlayer) ? dmg * cfgSwordBase : dmg;
                float voidSlice = fullSilverDmg * (isWerewolfTarget ? TIER4_VOID_RATIO_WEREWOLF : TIER4_VOID_RATIO_NORMAL);
                PENDING_SOURCE_VOID.put(source, voidSlice);
            }
        }
    }

    /**
     * On Forge 1.20.1, Lv.20 Beast 100% physical immunity cancels in LivingAttackEvent before LivingHurtEvent fires.
     * Capture canceled Beast-immunity swings from qualified Tier 4 Silver Swords here so the Eclipse Void follow-up
     * still fires (subject to standard vanilla i-frames & 10-tick pacing) just like NeoForge 1.21.1.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void captureCanceledBeastVoidStrike(LivingAttackEvent event) {
        if (!event.isCanceled()) return;
        if (HunterAbilityService.isApplyingJudgmentBurst() || isApplyingEclipseVoid()) return;
        DamageSource source = event.getSource();
        if (!WerewolfDamageEvents.wasCanceledByBeastImmunity(source)) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker)) return;
        if (!(event.getEntity() instanceof ServerPlayer beastVictim) || !beastVictim.isAlive() || beastVictim == attacker) return;
        if (!source.is(DamageTypes.PLAYER_ATTACK) || HunterCrossbowItem.firedArrow(source)) return;
        if (!HWConfig.isHunterPathEnabled() || !isTier4VoidDamageEnabled()) return;
        if (beastVictim.invulnerableTime > 10) return;

        ItemStack weapon = attacker.getMainHandItem();
        if (HunterGearKind.of(weapon) != HunterGearKind.SWORD) return;
        HunterGearData gear = HunterForgeRules.getData(weapon);
        if (gear.tier() < HunterTier.MAX_WEAPON_TIER) return;
        HunterData hunter = HunterApi.get(attacker).orElse(null);
        if (hunter == null || !hunter.canUseEquipmentTier(gear.tier())) return;

        long now = attacker.getServer().getTickCount();
        Long last = LAST_VOID_STRIKE_TICK.getOrDefault(attacker.getUUID(), Map.of()).get(beastVictim.getUUID());
        if (last != null && now >= last && now - last < 10L) return;

        float dmg = event.getAmount();
        if (dmg <= 0.05F) return;
        float cfgSwordBase = HWConfig.silverWeaponWerewolfMultiplier();
        float wolfScale = cfgSwordBase / 1.3F;
        float totalWolfMult = Math.max(1.0F, (gear.hunterTier().swordWerewolfMultiplier()
                + (float) gear.stat(HunterAffix.SWORD_WEREWOLF_DMG)) * wolfScale);
        dmg *= totalWolfMult;
        double critChance = gear.stat(HunterAffix.SWORD_CRIT);
        if (critChance > 0.0D && attacker.getRandom().nextDouble() < critChance) {
            dmg *= (1.15F + (float) (gear.rank(HunterAffix.SWORD_CRIT) * 0.05D));
            spawnSilverCrit(attacker.serverLevel(), beastVictim);
        }
        if (hunter.isHunter()) {
            dmg *= (1.0F + hunter.getTier().passiveHostileDamageBonus());
        }
        float voidSlice = dmg * TIER4_VOID_RATIO_WEREWOLF;
        if (voidSlice <= 0.05F) return;

        recordVoidStrikeTick(attacker.getUUID(), beastVictim.getUUID(), now);
        PENDING_VOID_STRIKES.add(new PendingVoidStrike(
                beastVictim.serverLevel(), attacker.getUUID(), beastVictim.getUUID(), voidSlice, true));
    }

    public static boolean isTier4VoidDamageEnabled() {
        return HWConfig.isTier4SwordVoidDamageEnabled();
    }

    /**
     * Computes a player's combined Silverhide armor anti-werewolf damage reduction (base + tier + affixes),
     * clamped once against {@link HWConfig#hunterArmorWerewolfDrCap()} (P2-02).
     */
    public static float playerArmorWerewolfReduction(net.minecraft.world.entity.player.Player victim) {
        if (victim == null) return 0.0F;
        float cap = Mth.clamp(HWConfig.hunterArmorWerewolfDrCap(), 0.0F, 0.80F);
        if (cap <= 0.0F) return 0.0F;
        boolean pathEnabled = HWConfig.isHunterPathEnabled();
        HunterData hunter = HunterApi.get(victim).orElse(null);
        float raw = 0.0F;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = victim.getItemBySlot(slot);
            if (HunterGearKind.of(piece) != HunterGearKind.ARMOR) continue;
            HunterGearData data = HunterForgeRules.getData(piece);
            if (data.tier() > 0 && (hunter == null || !hunter.canUseEquipmentTier(data.tier()))) continue;
            if (pathEnabled) {
                raw += data.hunterTier().armorWerewolfDrPerPiece();
                raw += (float) data.stat(HunterAffix.WEREWOLF_DR);
            } else {
                raw += BASE_PELT_WOLF_DR_PER_PIECE;
            }
        }
        return Math.min(cap, Math.max(0.0F, raw));
    }

    public static void recordVoidStrikeTick(UUID attackerId, UUID targetId, long nowTick) {
        LAST_VOID_STRIKE_TICK.computeIfAbsent(attackerId, ignored -> new java.util.concurrent.ConcurrentHashMap<>())
                .put(targetId, nowTick);
    }

    /** Prunes expired 10-tick Tier 4 Void strike throttle entries and drops empty attacker maps (P3-01). */
    public static void pruneExpiredVoidStrikeTicks(long nowTick) {
        var outer = LAST_VOID_STRIKE_TICK.entrySet().iterator();
        while (outer.hasNext()) {
            Map<UUID, Long> targets = outer.next().getValue();
            targets.entrySet().removeIf(entry -> nowTick < entry.getValue() || nowTick - entry.getValue() >= 10L);
            if (targets.isEmpty()) outer.remove();
        }
    }

    public static int voidStrikeTrackerSize() {
        int total = 0;
        for (Map<UUID, Long> targets : LAST_VOID_STRIKE_TICK.values()) total += targets.size();
        return total;
    }

    @SubscribeEvent
    public static void applyHunterLifestealAndSlashVfx(LivingDamageEvent event) {
        if (!HWConfig.isHunterPathEnabled()) return;
        if (HunterAbilityService.isApplyingJudgmentBurst()) return;
        DamageSource source = event.getSource();
        Float pendingVoid = PENDING_SOURCE_VOID.remove(source);
        float dealt = event.getAmount();
        if (dealt <= 0.0F) return;
        if (!(source.getEntity() instanceof ServerPlayer attacker) || !attacker.isAlive()) return;
        LivingEntity target = event.getEntity();
        if (target == attacker) return;
        boolean eclipseVoid = isEclipseVoidSource(source);
        boolean crossbowHit = HunterCrossbowItem.firedArrow(source);

        HunterGearKind kind;
        HunterGearData gear;
        if (crossbowHit) {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) return;
            kind = HunterGearKind.CROSSBOW;
            gear = HunterForgeRules.getArrowGearData(arrow);
        } else {
            ItemStack weapon = attacker.getMainHandItem();
            if (weapon.isEmpty()) return;
            kind = HunterGearKind.of(weapon);
            if (kind != HunterGearKind.SWORD || (!eclipseVoid && !source.is(DamageTypes.PLAYER_ATTACK))) return;
            gear = HunterForgeRules.getData(weapon);
        }
        if (gear.tier() > 0 && !HunterApi.canUseEquipmentTier(attacker, gear.tier())) return;

        if (!eclipseVoid && kind == HunterGearKind.SWORD && HunterApi.isHunter(attacker)) {
            spawnTierSlashArc(attacker.serverLevel(), attacker, target, gear.tier());
        }

        if (!eclipseVoid && pendingVoid != null && pendingVoid > 0.05F && target.isAlive()
                && target.level() instanceof ServerLevel targetLevel) {
            recordVoidStrikeTick(attacker.getUUID(), target.getUUID(), attacker.getServer().getTickCount());
            PENDING_VOID_STRIKES.add(new PendingVoidStrike(
                    targetLevel, attacker.getUUID(), target.getUUID(), pendingVoid, false));
        }

        double rate = gear.hunterTier().weaponInnateLifesteal() + (kind == HunterGearKind.SWORD
                ? gear.stat(HunterAffix.SWORD_LIFESTEAL)
                : gear.stat(HunterAffix.CROSSBOW_LIFESTEAL));
        double cap = gear.tier() >= HunterTier.MAX_WEAPON_TIER ? 0.20D : 0.15D;
        if (rate > 0.001D) {
            float heal = (float) (dealt * Math.min(cap, rate));
            if (heal > 0.05F) attacker.heal(heal);
        }
    }

    @SubscribeEvent
    public static void flushPendingVoidStrikes(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PARTIAL_IFRAME_SOURCES.clear();
        PENDING_SOURCE_VOID.clear();
        long serverTick = event.getServer().getTickCount();
        if (!LAST_VOID_STRIKE_TICK.isEmpty() && (serverTick % 20L == 0L)) {
            pruneExpiredVoidStrikeTicks(serverTick);
        }
        if (PENDING_VOID_STRIKES.isEmpty()) return;
        List<PendingVoidStrike> batch = new ArrayList<>(PENDING_VOID_STRIKES);
        PENDING_VOID_STRIKES.clear();
        for (PendingVoidStrike strike : batch) {
            Entity entity = strike.level.getEntity(strike.targetId);
            if (!(entity instanceof LivingEntity target) || !target.isAlive()) continue;
            ServerPlayer attacker = strike.level.getServer().getPlayerList().getPlayer(strike.attackerId);
            if (attacker == null || !attacker.isAlive()) continue;
            Holder<DamageType> voidType = strike.level.registryAccess()
                    .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
            DamageSource voidSource = new DamageSource(voidType, attacker, attacker);

            int savedInvuln = target.invulnerableTime;
            var accessor = (com.howlingwerewolf.mixin.LivingEntityAccessor) target;
            float savedLastHurt = accessor.howlingwerewolf$getLastHurt();
            Vec3 savedMotion = target.getDeltaMovement();
            boolean savedHurtMarked = target.hurtMarked;
            if (!strike.respectInvuln) {
                target.invulnerableTime = 0;
            }
            DamageSource prev = APPLYING_ECLIPSE_VOID.get();
            APPLYING_ECLIPSE_VOID.set(voidSource);
            boolean landed = false;
            try {
                landed = target.hurt(voidSource, strike.damage);
            } finally {
                if (prev == null) APPLYING_ECLIPSE_VOID.remove();
                else APPLYING_ECLIPSE_VOID.set(prev);
                if (target.isAlive() && !strike.respectInvuln) {
                    accessor.howlingwerewolf$setLastHurt(Math.max(savedLastHurt, accessor.howlingwerewolf$getLastHurt()));
                    if (target.invulnerableTime < savedInvuln) {
                        target.invulnerableTime = savedInvuln;
                    }
                    target.setDeltaMovement(savedMotion);
                    target.hurtMarked = savedHurtMarked;
                }
            }
            if (landed) {
                spawnEclipseVoidFlash(strike.level, target);
            }
        }
    }

    @SubscribeEvent
    public static void dropWolfFangs(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !HWConfig.isHunterPathEnabled()
                || !entity.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        float chance = 0.0F;
        int maxCount = 1;
        if (entity instanceof WerewolfEntity werewolf && !werewolf.isSummonedByAlpha()) {
            chance = 0.50F;
        } else if (entity instanceof TribeWerewolfEntity) {
            chance = 0.60F;
        } else if (entity instanceof SettlementLeaderEntity leader && !leader.isWarden()) {
            chance = 1.0F;
            maxCount = 2;
        }
        if (chance > 0.0F && entity.getRandom().nextFloat() < chance) {
            int count = maxCount > 1 ? 1 + entity.getRandom().nextInt(maxCount) : 1;
            event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(HunterItems.WOLF_FANG.get(), count)));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SWORD_COMBO_TRACK.remove(id);
        LAST_VOID_STRIKE_TICK.remove(id);
        for (Map<UUID, Long> perAttacker : LAST_VOID_STRIKE_TICK.values()) {
            perAttacker.remove(id);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        PARTIAL_IFRAME_SOURCES.clear();
        PENDING_SOURCE_VOID.clear();
        PENDING_VOID_STRIKES.clear();
        SWORD_COMBO_TRACK.clear();
        LAST_VOID_STRIKE_TICK.clear();
    }

    /** Paints a crisp tier-tinted slash arc & broadcasts a 3D Enhanced luminous crescent matching the 3-hit combo. */
    private static void spawnTierSlashArc(ServerLevel level, ServerPlayer attacker, LivingEntity target, int tier) {
        int clamped = Mth.clamp(tier, 0, TIER_SLASH_DUST.length - 1);
        long now = level.getGameTime();
        long[] track = SWORD_COMBO_TRACK.computeIfAbsent(attacker.getUUID(), ignored -> new long[]{-100L, 2L});
        int comboStep;
        if (now == track[0]) {
            comboStep = (int) track[1];
        } else {
            comboStep = (now - track[0] > 26L) ? 0 : (int) ((track[1] + 1L) % 3L);
            track[0] = now;
            track[1] = comboStep;
        }

        DustParticleOptions dust = TIER_SLASH_DUST[clamped];
        Vec3 forward = target.position().subtract(attacker.position());
        Vec3 horiz = new Vec3(forward.x, 0, forward.z);
        if (horiz.lengthSqr() < 1e-4) horiz = attacker.getLookAngle();
        horiz = horiz.normalize();
        Vec3 right = new Vec3(-horiz.z, 0, horiz.x);
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.58D, 0);

        Vec3 slashOrigin = attacker.position().add(0, attacker.getBbHeight() * 0.62D, 0).add(horiz.scale(0.35D));
        HunterNetwork.sendVisual(attacker, new HunterSkillVisualPacket(
                attacker.getId(), HunterSkillVisualPacket.Kind.SWORD_SLASH,
                slashOrigin, horiz, 1.55F, clamped, comboStep, comboStep == 2 ? 10 : 8));

        boolean reverse = (comboStep == 1);
        int steps = 5 + clamped * 2 + (comboStep == 2 ? 3 : 0);
        for (int i = 0; i < steps; i++) {
            double t = (i / (double) Math.max(1, steps - 1)) * 2.0D - 1.0D;
            double tilt = comboStep == 2 ? 0.0D : (reverse ? -t : t);
            Vec3 p = comboStep == 2
                    ? center.add(0, t * 0.82D, 0).add(horiz.scale(-0.18D))
                    : center.add(right.scale(t * 0.68D)).add(0, tilt * 0.44D, 0).add(horiz.scale(-0.2D));
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
            if ((clamped >= 2 || comboStep == 2) && i % 2 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0.01);
            }
        }
    }

    private static void spawnEclipseVoidFlash(ServerLevel level, LivingEntity target) {
        double cy = target.getY() + target.getBbHeight() * 0.55D;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), cy, target.getZ(), 10, 0.28, 0.32, 0.28, 0.06);
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), cy, target.getZ(), 4, 0.22, 0.22, 0.22, 0.03);
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.45F, 0.72F);
    }

    private static void spawnParrySparks(ServerLevel level, ServerPlayer defender, boolean voidBlock) {
        Vec3 forward = defender.getLookAngle().normalize();
        Vec3 pos = defender.getEyePosition().add(forward.scale(0.65D)).add(0, -0.25D, 0);
        if (voidBlock) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y, pos.z, 12, 0.22, 0.22, 0.22, 0.08);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 10, 0.20, 0.20, 0.20, 0.09);
        } else {
            level.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 8, 0.18, 0.18, 0.18, 0.12);
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 5, 0.15, 0.15, 0.15, 0.04);
        }
    }

    private static void spawnSilverCrit(ServerLevel level, LivingEntity target) {
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 10, 0.3, 0.3, 0.3, 0.12);
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.85F, 1.35F);
    }

    private HunterCombatEvents() {}
}

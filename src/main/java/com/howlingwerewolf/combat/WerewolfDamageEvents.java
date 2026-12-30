package com.howlingwerewolf.combat;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.ability.BloodyBiteAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.content.ModTags;
import com.howlingwerewolf.content.PeltArmor;
import com.howlingwerewolf.entity.SettlementCombat;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;

import java.util.function.Function;

public final class WerewolfDamageEvents {
    private static final float BEAST_ATTACK_MULTIPLIER = 2.0F;
    private static final float QUADRUPED_ATTACK_MULTIPLIER = 0.75F;

    private static final double BEAST_DEFENSE_MULTIPLIER = 1.25D;
    private static final float WEREWOLF_FIRE_MULTIPLIER = 1.5F;

    /** Runs before vanilla's cooldown, blocking and health-damage stages. */
    public static boolean incoming(LivingEntity target, ServerLevel level, DamageSource source, float amount,
                                   Function<Float, Boolean> hurt) {
        if (target.isInvulnerableTo(level, source)) return hurt.apply(amount);
        if (StageTrialEncounters.isInfighting(target, source)) return false;
        HunterCombatEvents.BlockResult guard = HunterCombatEvents.handleTier4SwordBlock(target, source, amount);
        if (guard.canceled()) return false;
        amount = HunterCombatEvents.applyHunterWeaponDamage(target, source, guard.amount());
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer attacker
                && !ClawCombatEvents.isApplyingSplash(source, target) && !BloodyBiteAbility.isApplyingDamage(source, target)
                && !HunterCombatEvents.isUnqualifiedHunterWeapon(attacker, attacker.getMainHandItem())) {
            WerewolfData data = WerewolfApi.get(attacker).orElse(null);
            if (data != null && data.isTransformed()) {
                float rawDamage = amount * attackMultiplier(data);
                float modifiedDamage = rawDamage + moonRendDamage(attacker, target, data);
                if (data.isBeastMode() && HWConfig.BEAST_VOID_DAMAGE.get()) {
                    Holder<DamageType> voidType = attacker.level().registryAccess()
                            .lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
                    DamageSource converted = new DamageSource(voidType, attacker, attacker);
                    ClawCombatEvents.withClawHit(attacker, data, target, source, converted, rawDamage,
                            () -> target.hurtServer(level, converted, modifiedDamage));
                    // The original melee hit was replaced by the nested void-typed hit.
                    return false;
                }
                return !rejectEarly(target, source, modifiedDamage)
                        && ClawCombatEvents.withClawHit(attacker, data, target, source, source, rawDamage,
                                () -> hurt.apply(modifiedDamage));
            }
        }
        if (rejectEarly(target, source, amount)) {
            boolean beastImmune = target instanceof ServerPlayer victim && WerewolfApi.get(victim)
                    .filter(data -> data.isBeastMode() && data.isTransformed())
                    .map(data -> naturalReduction(victim, data, source) >= 1.0D).orElse(false);
            HunterCombatEvents.captureCanceledBeastVoidStrike(target, source, beastImmune);
            return false;
        }
        boolean landed = hurt.apply(amount);
        HunterCombatEvents.clearPendingVoid(source);
        return landed;
    }

    public static boolean applyDamage(LivingEntity target, DamageSource source, float amount) {
        return target.level() instanceof ServerLevel level && target.hurtServer(level, source, amount);
    }

    public static boolean isMaxBeastImmune(WerewolfData data) {
        return data.isWerewolf() && data.isTransformed() && data.isBeastMode()
                && data.getLevel() >= WerewolfData.getMaxLevel()
                && data.getTreeSkillRank(WerewolfTreeSkill.DEFENSE) >= WerewolfTreeSkill.DEFENSE.maxRank();
    }

    private static boolean rejectEarly(LivingEntity target, DamageSource source, float amount) {
        if (!(target instanceof ServerPlayer victim)) return false;
        WerewolfData data = WerewolfApi.get(victim).orElse(null);
        if (data == null) return false;
        if (!data.isWerewolf() && !data.isInfected() && amount > 0.0F && !HunterApi.hasOath(victim)) {
            Entity infectionSource = source.getEntity();
            double infectionChance = infectionSource instanceof Wolf wolf && !wolf.isTame()
                    ? HWConfig.WOLF_INFECTION_CHANCE.get()
                    : (infectionSource instanceof WerewolfEntity werewolf && !werewolf.isSummonedByAlpha()
                            || infectionSource instanceof TribeWerewolfEntity
                            || infectionSource instanceof SettlementLeaderEntity leader && !leader.isWarden())
                    ? HWConfig.FERAL_WEREWOLF_INFECTION_CHANCE.get() : -1.0D;
            if (infectionChance >= 0.0D && amount > 0.0F
                    && com.howlingwerewolf.identity.IdentityTransitions.canBeInfected(victim)
                    && victim.getRandom().nextDouble() < infectionChance) {
                WerewolfFormService.infectFromBite(victim, data);
            }
        }
        if (!data.isWerewolf() || !data.isTransformed()) return false;
        boolean killImmune = source.is(DamageTypes.GENERIC_KILL) && isMaxBeastImmune(data);
        boolean fallImmune = source.is(DamageTypes.FALL)
                && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) >= 2;
        return killImmune || fallImmune || naturalReduction(victim, data, source) >= 1.0D;
    }

    private static double naturalReduction(ServerPlayer victim, WerewolfData data, DamageSource source) {
        if (source.is(DamageTypes.GENERIC_KILL)) return 0.0D;
        double reduction;
        if (isMaxBeastImmune(data)) {
            reduction = 1.0D;
        } else {
            double rawReduction = data.getLevel() * 0.02D + data.getTreeSkillRank(WerewolfTreeSkill.DEFENSE) * 0.08D;
            int armorPieces = data.getForm() == WerewolfForm.WEREWOLF && data.hasAbility(WerewolfAbility.ARMORED_INSTINCT)
                    ? WerewolfAttributeModifiers.countArmorBearingPieces(victim) : 0;
            double armorSuppression = Math.max(0.0D, 1.0D - armorPieces * 0.25D);
            double cap = data.isBeastMode() ? 0.99D : 0.90D;
            double formMultiplier = data.isBeastMode() ? BEAST_DEFENSE_MULTIPLIER : 1.0D;
            reduction = Math.min(cap, rawReduction * armorSuppression * formMultiplier);
        }
        return source.is(DamageTypes.FELL_OUT_OF_WORLD) ? reduction * 0.5D : reduction;
    }

    // Apply after native armor and magic mitigation, before absorbing health damage.
    public static float finalizeDamage(LivingEntity victim, DamageSource source, float damage, float beforeVanillaReduction) {
        if (victim.level().isClientSide()) return damage;
        var skilled = HunterAbilityService.applySkillDamageModifiers(victim, source, damage, beforeVanillaReduction - damage);
        damage = HunterCrossbowItem.damage(victim, source, skilled.damage());
        if (victim instanceof ServerPlayer player) {
            WerewolfData data = WerewolfApi.get(player).orElse(null);
            boolean nativeWolf = data != null && data.isWerewolf() && data.isTransformed();
            if (nativeWolf || Identity.exposedWolf(player)) {
                boolean judgmentBurst = HunterAbilityService.isApplyingJudgmentBurst();
                boolean eclipseVoid = HunterCombatEvents.isEclipseVoidSource(source);
                if (nativeWolf && source.is(DamageTypeTags.IS_FIRE)) damage *= WEREWOLF_FIRE_MULTIPLIER;
                if (!judgmentBurst && !HunterCrossbowItem.firedArrow(source)
                        && source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ModTags.SILVER_WEAPONS)) {
                    if (!eclipseVoid) damage *= HWConfig.silverWeaponWerewolfMultiplier();
                    if (damage > 0.0F) player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                }
            }
            if (nativeWolf) {
                if (source.is(DamageTypes.GENERIC_KILL)) {
                    if (isMaxBeastImmune(data)) damage = 0.0F;
                } else {
                    double reduction = naturalReduction(player, data, source);
                    if (reduction < 1.0D) {
                        reduction = HunterAbilityService.applyHawkeyeNaturalDrPierce(skilled.hawkeyeLevel(), reduction);
                    }
                    damage = reduction >= 1.0D ? 0.0F : damage * (float) (1.0D - reduction);
                }
                if (source.is(DamageTypes.FALL)
                        && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) == 1) damage *= 0.5F;
            }
            // A provider can explicitly authorise both paths. Single-path damage order is unchanged.
            if (!source.is(DamageTypes.GENERIC_KILL)) {
                HunterData hunter = HunterApi.get(player).orElse(null);
                if (hunter != null && hunter.isHunter() && hunter.hunterPathEnabled()) {
                    double hunterDr = hunter.rank().naturalDamageReduction();
                    if (hunterDr > 0.0D) {
                        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) hunterDr *= 0.5D;
                        damage *= (float) (1.0D - hunterDr);
                    }
                    damage = HunterAbilityService.applyMoonJudgmentAegis(player, hunter, source, damage);
                }
            }
        }
        damage = PeltArmor.reduce(victim, source, damage);
        damage = StageTrialEncounters.reduceBossDamage(victim, source, damage);
        damage = com.howlingwerewolf.hunter.trial.HunterTrialManager.applyContractBossNaturalDr(
                victim, source, damage, skilled.hawkeyeLevel());
        return Math.max(0.0F, damage);
    }

    public static void afterDamage(LivingEntity victim, DamageSource source, float damage) {
        if (damage <= 0.0F || victim.level().isClientSide()) return;
        StageTrialEncounters.retaliateAgainstCompanion(victim, source);
        HunterCrossbowItem.onDamage(victim, source);
        HunterCombatEvents.applyHunterLifestealAndSlashVfx(victim, source, damage);
        HunterAbilityService.applyMoonJudgmentStacks(victim, source, damage);
        if (source.getEntity() instanceof ServerPlayer attacker) AlphaIntimidationService.onAlphaAttacked(attacker, victim);
        if (victim instanceof ServerPlayer player) SettlementCombat.defendPlayer(player, source.getEntity());
        com.howlingwerewolf.form.InstinctService.damage(victim, source, damage);
        ClawCombatEvents.afterDamage(victim, source, damage);
    }

    public static float attackMultiplier(WerewolfData data) {
        if (data.isBeastMode()) return BEAST_ATTACK_MULTIPLIER;
        if (data.isQuadrupedMode()) return QUADRUPED_ATTACK_MULTIPLIER;
        return 1.0F;
    }

    private static float moonRendDamage(ServerPlayer attacker, LivingEntity target, WerewolfData data) {
        if (!attacker.getMainHandItem().isEmpty()) return 0.0F;
        int rank = data.getTreeSkillRank(WerewolfTreeSkill.MOON_REND);
        return rank <= 0 ? 0.0F : target.getMaxHealth() * 0.006F * rank;
    }

    private WerewolfDamageEvents() {}
}

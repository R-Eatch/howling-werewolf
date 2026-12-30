/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.combat;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.ability.BloodyBiteAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.content.ModTags;
import com.howlingwerewolf.content.PeltArmor;
import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfEntity;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfDamageEvents {
    private static final float BEAST_ATTACK_MULTIPLIER = 2.0F;
    private static final float QUADRUPED_ATTACK_MULTIPLIER = 0.75F;

    private static final double BEAST_DEFENSE_MULTIPLIER = 1.25D;
    private static final float WEREWOLF_FIRE_MULTIPLIER = 1.5F;

    private static final Map<DamageSource, Boolean> CANCELED_BY_BEAST_IMMUNITY = new IdentityHashMap<>();

    public static boolean wasCanceledByBeastImmunity(DamageSource source) {
        return source != null && Boolean.TRUE.equals(CANCELED_BY_BEAST_IMMUNITY.get(source));
    }

    /** The source has to be selected before Minecraft checks shields, invulnerability and armor. */
    public static DamageSource beastMeleeSource(LivingEntity target, DamageSource original) {
        if (!(original.getEntity() instanceof ServerPlayer attacker) || !original.is(DamageTypes.PLAYER_ATTACK)
                || !HWConfig.BEAST_VOID_DAMAGE.get() || ClawCombatEvents.isApplyingSplash(original, target)
                || BloodyBiteAbility.isApplyingDamage(original, target)
                || HunterCombatEvents.isUnqualifiedHunterWeapon(attacker, attacker.getMainHandItem())
                || !WerewolfApi.get(attacker).map(data -> data.isTransformed() && data.isBeastMode()).orElse(false)) {
            return original;
        }
        Holder<DamageType> type = attacker.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
        return new BeastMeleeSource(type, attacker);
    }

    private static final class BeastMeleeSource extends DamageSource {
        BeastMeleeSource(Holder<DamageType> type, ServerPlayer attacker) {
            super(type, attacker, attacker);
        }
    }

    static boolean isPrimaryMeleeSource(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) || source instanceof BeastMeleeSource;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beastVoidMeleeDamage(LivingHurtEvent event) {
        if (event.getSource() instanceof BeastMeleeSource) applyFormMeleeDamage(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void formMeleeDamage(LivingHurtEvent event) {
        if (event.getSource().is(DamageTypes.PLAYER_ATTACK)) applyFormMeleeDamage(event);
    }

    private static void applyFormMeleeDamage(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (ClawCombatEvents.isApplyingSplash(source, target) || BloodyBiteAbility.isApplyingDamage(source, target)
                || !(source.getEntity() instanceof ServerPlayer attacker)) return;
        if (HunterCombatEvents.isUnqualifiedHunterWeapon(attacker, attacker.getMainHandItem())) {
            event.setAmount(Math.min(event.getAmount(), 2.0F));
            return;
        }
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            float moonRend = moonRendDamage(attacker, target, data);
            event.setAmount(event.getAmount() * attackMultiplier(data) + moonRend);
            ClawCombatEvents.recordMoonRend(source, target, moonRend);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void captureRawClawDamage(LivingHurtEvent event) {
        ClawCombatEvents.captureRawClawDamage(event.getSource(), event.getEntity(), event.getAmount());
    }

    public static boolean isMaxBeastImmune(WerewolfData data) {
        return data.isWerewolf() && data.isTransformed() && data.isBeastMode()
                && data.getLevel() >= WerewolfData.getMaxLevel()
                && data.getTreeSkillRank(WerewolfTreeSkill.DEFENSE) >= WerewolfTreeSkill.DEFENSE.maxRank();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void cancelImmuneAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        WerewolfApi.get(victim).ifPresent(data -> {
            Entity infectionSource = event.getSource().getEntity();
            double infectionChance = infectionSource instanceof Wolf wolf && !wolf.isTame()
                    ? HWConfig.WOLF_INFECTION_CHANCE.get()
                    : (infectionSource instanceof WerewolfEntity werewolf && !werewolf.isSummonedByAlpha()
                            || infectionSource instanceof TribeWerewolfEntity
                            || infectionSource instanceof SettlementLeaderEntity leader && !leader.isWarden())
                    ? HWConfig.FERAL_WEREWOLF_INFECTION_CHANCE.get() : -1.0D;
            if (infectionChance >= 0.0D && event.getAmount() > 0.0F
                    && com.howlingwerewolf.identity.IdentityTransitions.canBeInfected(victim)
                    && victim.getRandom().nextDouble() < infectionChance) {
                WerewolfFormService.infectFromBite(victim, data);
            }
            if (!data.isWerewolf() || !data.isTransformed()) return;
            DamageSource source = event.getSource();
            boolean killImmune = source.is(DamageTypes.GENERIC_KILL) && isMaxBeastImmune(data);
            boolean fallImmune = source.is(DamageTypes.FALL)
                    && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) >= 2;
            boolean natImmune = naturalReduction(victim, data, source) >= 1.0D;
            if (killImmune || fallImmune || natImmune) {
                if (data.isBeastMode() && natImmune) {
                    CANCELED_BY_BEAST_IMMUNITY.put(source, Boolean.TRUE);
                }
                event.setCanceled(true);
            }
        });
    }

    @SubscribeEvent
    public static void clearCanceledImmunityTracker(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !CANCELED_BY_BEAST_IMMUNITY.isEmpty()) {
            CANCELED_BY_BEAST_IMMUNITY.clear();
        }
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

    // Spell modifiers may rebuild damage from the original hit before this stage.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finalizeWerewolfDamage(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide) return;
        float damage = HunterCrossbowItem.damage(victim, source, event.getAmount());
        if (victim instanceof ServerPlayer player) {
            WerewolfData data = WerewolfApi.get(player).orElse(null);
            boolean nativeWolf = data != null && data.isWerewolf() && data.isTransformed();
            if (nativeWolf || Identity.exposedWolf(player)) {
                boolean judgmentBurst = HunterAbilityService.isApplyingJudgmentBurst();
                boolean eclipseVoid = HunterCombatEvents.isEclipseVoidSource(source);
                if (nativeWolf && source.is(DamageTypeTags.IS_FIRE)) damage *= WEREWOLF_FIRE_MULTIPLIER;
                if (!judgmentBurst && !HunterCrossbowItem.firedArrow(source) && source.getEntity() instanceof LivingEntity attacker
                        && attacker.getMainHandItem().is(ModTags.SILVER_WEAPONS)) {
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
                        reduction = HunterAbilityService.applyHawkeyeNaturalDrPierce(source, reduction);
                    }
                    damage = reduction >= 1.0D ? 0.0F : damage * (float) (1.0D - reduction);
                }
                if (source.is(DamageTypes.FALL)
                        && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) == 1) damage *= 0.5F;
            }
            // A provider can explicitly authorise both paths. Single-path damage order is unchanged.
            if (!source.is(DamageTypes.GENERIC_KILL)) {
                var hunter = HunterApi.get(player).orElse(null);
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
        float finalDamage = Math.max(0.0F, damage);
        event.setAmount(finalDamage);
        HunterAbilityService.recordHawkeyePreVanilla(source, victim, finalDamage);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterLivingDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (event.getAmount() <= 0.0F || target.level().isClientSide) return;
        HunterCrossbowItem.onDamage(target, source);
        if (source.getEntity() instanceof ServerPlayer attacker) {
            AlphaIntimidationService.onAlphaAttacked(attacker, target);
        }
        if (target instanceof ServerPlayer player) {
            boolean judgmentBurst = HunterAbilityService.isApplyingJudgmentBurst();
            if (!judgmentBurst && silverWeapon(source) && WerewolfApi.get(player)
                    .map(data -> data.isWerewolf() && data.isTransformed()).orElse(false)) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
            com.howlingwerewolf.entity.SettlementCombat.defendPlayer(player, source.getEntity());
        }
    }

    private static boolean silverWeapon(DamageSource source) {
        return !HunterCrossbowItem.firedArrow(source) && source.getEntity() instanceof LivingEntity attacker
                && attacker.getMainHandItem().is(ModTags.SILVER_WEAPONS);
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

package com.howlingwerewolf.combat;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.HWConfig;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.IdentityHashMap;
import java.util.Map;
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

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;


@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfDamageEvents {
    private static final float BEAST_ATTACK_MULTIPLIER = 2.0F;
    private static final float QUADRUPED_ATTACK_MULTIPLIER = 0.75F;

    private static final double BEAST_DEFENSE_MULTIPLIER = 1.25D;
    private static final float WEREWOLF_FIRE_MULTIPLIER = 1.5F;

    private static final ThreadLocal<BeastMelee> BEAST_VOID_MELEE = new ThreadLocal<>();
    private static final Map<DamageContainer, LivingEntity> CANCELED_DAMAGE = new IdentityHashMap<>();
    private static final Map<DamageContainer, Boolean> CANCELED_BY_BEAST_IMMUNITY = new IdentityHashMap<>();

    private record BeastMelee(DamageSource original, DamageSource converted, float moonRend) {}

    public static boolean wasCanceledByBeastImmunity(DamageContainer container) {
        return container != null && Boolean.TRUE.equals(CANCELED_BY_BEAST_IMMUNITY.get(container));
    }

    public static boolean isMaxBeastImmune(WerewolfData data) {
        return data.isWerewolf() && data.isTransformed() && data.isBeastMode()
                && data.getLevel() >= WerewolfData.getMaxLevel()
                && data.getTreeSkillRank(WerewolfTreeSkill.DEFENSE) >= WerewolfTreeSkill.DEFENSE.maxRank();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleIncomingDamage(LivingIncomingDamageEvent event) {
        beastVoidMeleeDamage(event);
        if (event.isCanceled()) return;
        formMeleeDamage(event);
        livingHurt(event);
    }

    public static void beastVoidMeleeDamage(LivingIncomingDamageEvent event) {
        DamageSource original = event.getSource();
        LivingEntity target = event.getEntity();
        if (ClawCombatEvents.isApplyingSplash(original, target) || BloodyBiteAbility.isApplyingDamage(original, target)
                || !HWConfig.BEAST_VOID_DAMAGE.get() || !(original.getEntity() instanceof ServerPlayer attacker)
                || !original.is(DamageTypes.PLAYER_ATTACK)) return;
        if (com.howlingwerewolf.hunter.gear.HunterCombatEvents.isUnqualifiedHunterWeapon(attacker, attacker.getMainHandItem())) {
            event.setAmount(Math.min(event.getAmount(), 2.0F));
            return;
        }
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed() || !data.isBeastMode()) return;
            // Convert at the attack entrance. Recursing from LivingHurt happens in the middle of
            // damage processing and can be rejected or partially overwritten by the outer hit.
            cancelDamage(event);
            Holder<DamageType> voidType = attacker.level().registryAccess()
                    .lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.FELL_OUT_OF_WORLD);
            float moonRend = moonRendDamage(attacker, target, data);
            float damage = event.getAmount() * BEAST_ATTACK_MULTIPLIER + moonRend;
            DamageSource source = new DamageSource(voidType, attacker, attacker);
            BeastMelee previous = BEAST_VOID_MELEE.get();
            BEAST_VOID_MELEE.set(new BeastMelee(original, source, moonRend));
            try {
                applyDamage(target, source, damage);
            } finally {
                if (previous == null) BEAST_VOID_MELEE.remove();
                else BEAST_VOID_MELEE.set(previous);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void captureRawClawDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (ClawCombatEvents.isApplyingSplash(source, target) || BloodyBiteAbility.isApplyingDamage(source, target)
                || !isPrimaryMeleeSource(source)) return;
        BeastMelee beast = BEAST_VOID_MELEE.get();
        boolean converted = beast != null && beast.converted() == source;
        // Take the swing even on cancellation so a retry with the same source cannot reuse it.
        Boolean critical = ClawCombatEvents.takeClawSwing(converted ? beast.original() : source, target);
        float moonRend = converted ? beast.moonRend() : ClawCombatEvents.takeMoonRend(event.getContainer());
        if (event.isCanceled() || !(source.getEntity() instanceof ServerPlayer attacker)
                || target == attacker || !attacker.getMainHandItem().isEmpty()) return;
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            // Both primary paths have already applied the form multiplier and added Moon Rend.
            float rawAmount = data.usesAbility(WerewolfAbility.LONG_CLAWS)
                    ? Math.max(0.0F, event.getAmount() - moonRend) : 0.0F;
            if (rawAmount > 0.0F || critical != null) {
                ClawCombatEvents.recordClawHit(event.getContainer(), target, rawAmount, critical);
            }
        });
    }

    static boolean isPrimaryMeleeSource(DamageSource source) {
        if (source.is(DamageTypes.PLAYER_ATTACK)) return true;
        BeastMelee beast = BEAST_VOID_MELEE.get();
        return beast != null && beast.converted() == source;
    }

    public static void formMeleeDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (ClawCombatEvents.isApplyingSplash(source, target) || BloodyBiteAbility.isApplyingDamage(source, target)
                || !(source.getEntity() instanceof ServerPlayer attacker) || !source.is(DamageTypes.PLAYER_ATTACK)) return;
        if (com.howlingwerewolf.hunter.gear.HunterCombatEvents.isUnqualifiedHunterWeapon(attacker, attacker.getMainHandItem())) {
            event.setAmount(Math.min(event.getAmount(), 2.0F));
            return;
        }
        WerewolfApi.get(attacker).ifPresent(data -> {
            if (!data.isTransformed()) return;
            if (data.isBeastMode() && HWConfig.BEAST_VOID_DAMAGE.get()) return;
            float moonRend = moonRendDamage(attacker, target, data);
            float damage = event.getAmount() * attackMultiplier(data) + moonRend;
            event.setAmount(damage);
            if (moonRend > 0.0F) ClawCombatEvents.recordMoonRend(event.getContainer(), target, moonRend);
        });
    }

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
                    CANCELED_BY_BEAST_IMMUNITY.put(event.getContainer(), Boolean.TRUE);
                }
                cancelDamage(event);
            }
        });
    }

    public static void cancelIncomingDamage(LivingIncomingDamageEvent event) {
        cancelDamage(event);
    }

    private static void cancelDamage(LivingIncomingDamageEvent event) {
        event.setCanceled(true);
        // NeoForge 21.1.248 returns from LivingEntity.hurt before popping a canceled container.
        CANCELED_DAMAGE.put(event.getContainer(), event.getEntity());
    }

    @SubscribeEvent
    public static void releaseCanceledDamage(ServerTickEvent.Post event) {
        CANCELED_DAMAGE.forEach((container, target) -> {
            if (target.damageContainers != null) target.damageContainers.remove(container);
        });
        CANCELED_DAMAGE.clear();
        CANCELED_BY_BEAST_IMMUNITY.clear();
    }

    public static boolean applyDamage(LivingEntity target, DamageSource source, float amount) {
        if (!(target.level() instanceof ServerLevel level)) return false;
        var containers = target.damageContainers;
        int depth = containers == null ? 0 : containers.size();
        try {
            return target.hurtServer(level, source, amount);
        } finally {
            // Nested mod attacks can be canceled too. Restore the caller's damage stack on return.
            if (containers != null && containers.size() > depth) containers.setSize(depth);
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
    public static void finalizeWerewolfDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        float damage = HunterCrossbowItem.damage(victim, source, event.getNewDamage());
        if (victim instanceof ServerPlayer player) {
            WerewolfData data = WerewolfApi.get(player).orElse(null);
            boolean nativeWolf = data != null && data.isWerewolf() && data.isTransformed();
            if (nativeWolf || Identity.exposedWolf(player)) {
                boolean judgmentBurst = com.howlingwerewolf.hunter.ability.HunterAbilityService.isApplyingJudgmentBurst();
                boolean eclipseVoid = com.howlingwerewolf.hunter.gear.HunterCombatEvents.isEclipseVoidSource(source);
                if (nativeWolf && source.is(DamageTypeTags.IS_FIRE)) damage *= WEREWOLF_FIRE_MULTIPLIER;
                if (!judgmentBurst && isSilverMelee(source)) {
                    if (!eclipseVoid) damage *= HWConfig.silverWeaponWerewolfMultiplier();
                }
            }
            if (nativeWolf) {
                if (source.is(DamageTypes.GENERIC_KILL)) {
                    if (isMaxBeastImmune(data)) damage = 0.0F;
                } else {
                    double reduction = naturalReduction(player, data, source);
                    if (reduction < 1.0D) {
                        reduction = com.howlingwerewolf.hunter.ability.HunterAbilityService
                                .applyHawkeyeNaturalDrPierce(event.getContainer(), reduction);
                    }
                    damage = reduction >= 1.0D ? 0.0F : damage * (float) (1.0D - reduction);
                }
                if (source.is(DamageTypes.FALL)
                        && data.getTreeSkillRank(WerewolfTreeSkill.FALL_RESISTANCE) == 1) damage *= 0.5F;
            }
            // A provider can explicitly authorise both paths. Single-path damage order is unchanged.
            if (!source.is(DamageTypes.GENERIC_KILL)) {
                var hunter = com.howlingwerewolf.hunter.HunterApi.get(player).orElse(null);
                if (hunter != null && hunter.isHunter() && hunter.hunterPathEnabled()) {
                    double hunterDr = hunter.rank().naturalDamageReduction();
                    if (hunterDr > 0.0D) {
                        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) hunterDr *= 0.5D;
                        damage *= (float) (1.0D - hunterDr);
                    }
                    damage = com.howlingwerewolf.hunter.ability.HunterAbilityService
                            .applyMoonJudgmentAegis(player, hunter, source, damage);
                }
            }
        }
        damage = PeltArmor.reduce(victim, source, damage);
        event.setNewDamage(Math.max(0.0F, damage));
    }

    @SubscribeEvent
    public static void afterLivingDamage(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() <= 0) return;
        HunterCrossbowItem.onDamage(event.getEntity(), event.getSource());
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
            AlphaIntimidationService.onAlphaAttacked(attacker, event.getEntity());
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            WerewolfData data = WerewolfApi.get(player).orElse(null);
            boolean nativeWolf = data != null && data.isWerewolf() && data.isTransformed();
            if (!com.howlingwerewolf.hunter.ability.HunterAbilityService.isApplyingJudgmentBurst()
                    && isSilverMelee(event.getSource())
                    && (nativeWolf || Identity.exposedWolf(player))) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
            com.howlingwerewolf.entity.SettlementCombat.defendPlayer(player, event.getSource().getEntity());
        }
    }

    private static boolean isSilverMelee(DamageSource source) {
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

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.HunterCrossbowItem;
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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.joml.Vector3f;

/**
 * Authoritative combat calculations for Silver-Oath Hunter gear tiers, affixes, silver slash trails,
 * and werewolf drops:
 * - Strict weapon tier enforcement on both sword and crossbow
 * - Exact non-inflated anti-werewolf multipliers (Sword: (tierMult + affix)/1.5; Crossbow: (tierMult + affix)/1.25)
 * - Crits, lifesteal, passive Silver-Oath hostile damage bonus, tier-tinted sword slash arcs
 * - Incremental Silverhide armor anti-werewolf DR capped at 80% total
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterCombatEvents {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final float MAX_TOTAL_WEREWOLF_DR = 0.65F;
    private static final java.util.Map<java.util.UUID, long[]> SWORD_COMBO_TRACK = new java.util.concurrent.ConcurrentHashMap<>();
    private static final DustParticleOptions[] TIER_SLASH_DUST = {
            new DustParticleOptions(new Vector3f(0.84F, 0.90F, 0.96F), 0.75F), // Tier 0 silver-white
            new DustParticleOptions(new Vector3f(0.38F, 0.80F, 1.00F), 0.90F), // Tier 1 frost-blue
            new DustParticleOptions(new Vector3f(0.76F, 0.48F, 1.00F), 1.00F), // Tier 2 moon-amethyst
            new DustParticleOptions(new Vector3f(1.00F, 0.84F, 0.38F), 1.15F), // Tier 3 consecrated gold
            new DustParticleOptions(new Vector3f(1.00F, 0.46F, 0.62F), 1.32F)  // Tier 4 sovereign eclipse crimson-gold
    };

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void applyHunterWeaponDamage(LivingIncomingDamageEvent event) {
        if (HunterAbilityService.isApplyingJudgmentBurst()) return;
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (!(source.getEntity() instanceof ServerPlayer attacker)) return;

        boolean crossbowHit = HunterCrossbowItem.firedArrow(source);
        ItemStack weapon = crossbowHit && source.getDirectEntity() instanceof AbstractArrow arrow
                ? arrow.getWeaponItem() : attacker.getMainHandItem();
        if (weapon == null || weapon.isEmpty()) return;

        HunterGearKind kind = HunterGearKind.of(weapon);
        if (kind != HunterGearKind.SWORD && kind != HunterGearKind.CROSSBOW) return;
        if (kind == HunterGearKind.SWORD && (!source.is(DamageTypes.PLAYER_ATTACK) || crossbowHit)) return;
        if (kind == HunterGearKind.CROSSBOW && !crossbowHit) return;

        HunterGearData gear = HunterForgeRules.getData(weapon);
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

        if (kind == HunterGearKind.SWORD) {
            if (isWerewolfTarget) {
                // Exact formula: base 1.5x is applied in WerewolfDamageEvents for werewolf players.
                float totalWolfMult = gearTier.swordWerewolfMultiplier() + (float) gear.stat(HunterAffix.SWORD_WEREWOLF_DMG);
                float factor = target instanceof ServerPlayer ? (totalWolfMult / 1.5F) : totalWolfMult;
                dmg *= factor;
            }
            double critChance = gear.stat(HunterAffix.SWORD_CRIT);
            if (critChance > 0.0D && attacker.getRandom().nextDouble() < critChance) {
                float critBonus = 1.25F + (float) (gear.rank(HunterAffix.SWORD_CRIT) * 0.08D);
                dmg *= critBonus;
                spawnSilverCrit(attacker.serverLevel(), target);
            }
        } else {
            // Exact formula: base 1.25x for werewolves is applied in HunterCrossbowItem.damage.
            float mult = gearTier.crossbowDamageMultiplier() * (1.0F + (float) gear.stat(HunterAffix.BOLT_DAMAGE));
            if (isWerewolfTarget) {
                float totalWolfMult = gearTier.crossbowWerewolfMultiplier() + (float) gear.stat(HunterAffix.CROSSBOW_WEREWOLF_DMG);
                mult *= (totalWolfMult / 1.25F);
            }
            dmg *= mult;
            double critChance = gear.stat(HunterAffix.CROSSBOW_CRIT);
            if (critChance > 0.0D && attacker.getRandom().nextDouble() < critChance) {
                float critBonus = 1.25F + (float) (gear.rank(HunterAffix.CROSSBOW_CRIT) * 0.10D);
                dmg *= critBonus;
                spawnSilverCrit(attacker.serverLevel(), target);
            }
        }

        // Passive Silver-Oath tier bonus against all hostile mobs (so Hunters excel against Nether/End/vanilla bosses).
        if (hunter != null && hunter.isHunter() && (target instanceof Enemy || isWerewolfTarget)) {
            dmg *= (1.0F + hunter.getTier().passiveHostileDamageBonus());
        }

        event.setAmount(dmg);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void applyArmorExtraWerewolfReduction(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        float damage = event.getNewDamage();
        if (damage <= 0.0F || event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        if (!SettlementCombat.isWerewolf(event.getSource().getEntity())) return;

        HunterData hunter = HunterApi.get(victim).orElse(null);
        float baseReduction = 0.0F;
        float extraReduction = 0.0F;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = victim.getItemBySlot(slot);
            if (HunterGearKind.of(piece) != HunterGearKind.ARMOR) continue;
            HunterGearData data = HunterForgeRules.getData(piece);
            if (data.tier() > 0 && (hunter == null || !hunter.canUseEquipmentTier(data.tier()))) continue;
            baseReduction += 0.03F;
            extraReduction += Math.max(0.0F, data.hunterTier().armorWerewolfDrPerPiece() - 0.03F);
            extraReduction += (float) data.stat(HunterAffix.WEREWOLF_DR);
        }
        if (extraReduction <= 0.0001F) return;

        float totalCapRemaining = Math.max(0.0F, MAX_TOTAL_WEREWOLF_DR - baseReduction);
        float effectiveExtra = Math.min(extraReduction, totalCapRemaining);
        float factor = (1.0F - baseReduction) > 0.01F
                ? (1.0F - (baseReduction + effectiveExtra)) / (1.0F - baseReduction)
                : 1.0F;
        event.setNewDamage(Math.max(0.0F, damage * Math.clamp(factor, 0.20F, 1.0F)));
    }

    @SubscribeEvent
    public static void applyHunterLifestealAndSlashVfx(LivingDamageEvent.Post event) {
        if (HunterAbilityService.isApplyingJudgmentBurst()) return;
        float dealt = event.getNewDamage();
        if (dealt <= 0.0F) return;
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || !attacker.isAlive()) return;
        boolean crossbowHit = HunterCrossbowItem.firedArrow(source);
        ItemStack weapon = crossbowHit && source.getDirectEntity() instanceof AbstractArrow arrow
                ? arrow.getWeaponItem() : attacker.getMainHandItem();
        if (weapon == null || weapon.isEmpty()) return;

        HunterGearKind kind = HunterGearKind.of(weapon);
        if (kind != HunterGearKind.SWORD && kind != HunterGearKind.CROSSBOW) return;
        if (kind == HunterGearKind.SWORD && (!source.is(DamageTypes.PLAYER_ATTACK) || crossbowHit)) return;
        if (kind == HunterGearKind.CROSSBOW && !crossbowHit) return;

        HunterGearData gear = HunterForgeRules.getData(weapon);
        if (gear.tier() > 0 && !HunterApi.canUseEquipmentTier(attacker, gear.tier())) return;

        if (kind == HunterGearKind.SWORD && HunterApi.isHunter(attacker)) {
            spawnTierSlashArc(attacker.serverLevel(), attacker, event.getEntity(), gear.tier());
        }

        double rate = gear.hunterTier().weaponInnateLifesteal() + (kind == HunterGearKind.SWORD
                ? gear.stat(HunterAffix.SWORD_LIFESTEAL)
                : gear.stat(HunterAffix.CROSSBOW_LIFESTEAL));
        double cap = gear.tier() >= HunterTier.MAX_WEAPON_TIER ? 0.28D : 0.20D;
        if (rate > 0.001D) {
            float heal = (float) (dealt * Math.min(cap, rate));
            if (heal > 0.05F) attacker.heal(heal);
        }
    }

    @SubscribeEvent
    public static void dropWolfFangs(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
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

    /** Paints a crisp tier-tinted slash arc & broadcasts a 3D Enhanced luminous crescent matching the 3-hit combo. */
    private static void spawnTierSlashArc(ServerLevel level, ServerPlayer attacker, LivingEntity target, int tier) {
        int clamped = Math.clamp(tier, 0, TIER_SLASH_DUST.length - 1);
        long now = level.getGameTime();
        long[] track = SWORD_COMBO_TRACK.computeIfAbsent(attacker.getUUID(), ignored -> new long[]{-100L, 2L});
        int comboStep = (now - track[0] > 26L) ? 0 : (int) ((track[1] + 1L) % 3L);
        track[0] = now;
        track[1] = comboStep;

        DustParticleOptions dust = TIER_SLASH_DUST[clamped];
        Vec3 forward = target.position().subtract(attacker.position());
        Vec3 horiz = new Vec3(forward.x, 0, forward.z);
        if (horiz.lengthSqr() < 1e-4) horiz = attacker.getLookAngle();
        horiz = horiz.normalize();
        Vec3 right = new Vec3(-horiz.z, 0, horiz.x);
        Vec3 center = target.position().add(0, target.getBbHeight() * 0.58D, 0);

        // Broadcast true 3D Enhanced luminous slash crescent (scaled & tinted by weapon tier + combo hit 1/2/3)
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

    private static void spawnSilverCrit(ServerLevel level, LivingEntity target) {
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 10, 0.3, 0.3, 0.3, 0.12);
        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6,
                target.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.85F, 1.35F);
    }

    private HunterCombatEvents() {}
}

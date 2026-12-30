/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.network.HunterSkillVisualPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.IdentityHashMap;
import java.util.Map;

final class HawkeyeAbility {
    private HawkeyeAbility() {}

    private static final double HAWKEYE_RANGE = 32.0D;
    private record HawkeyePreVanilla(int level, float preVanillaDamage, float preAbsorption) {}
    private static final Map<DamageSource, Integer> HAWKEYE_SOURCES = new IdentityHashMap<>();
    private static final Map<DamageSource, HawkeyePreVanilla> HAWKEYE_PRE_VANILLA = new IdentityHashMap<>();

    static void clear() {
        HAWKEYE_SOURCES.clear();
        HAWKEYE_PRE_VANILLA.clear();
    }

    public static boolean isHawkeyePiercing(DamageSource source) {
        return source != null && HAWKEYE_SOURCES.containsKey(source);
    }

    public static double applyHawkeyeNaturalDrPierce(DamageSource source, double reduction) {
        Integer level = source == null ? null : HAWKEYE_SOURCES.get(source);
        if (level == null || reduction <= 0.0D || reduction >= 1.0D) return reduction;
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(level);
        double strip = Math.min(stats.naturalDrStripCap(), reduction * stats.naturalDrStripRatio());
        return Math.max(0.0D, reduction - strip);
    }

    static void cast(ServerPlayer player, HunterData data, long now) {
        HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(data.getSkillLevel(HunterSkill.HAWKEYE));
        data.startHawkeye(now);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.HAWKEYE);
        HunterNetwork.sendVisual(player, new HunterSkillVisualPacket(
                player.getId(), HunterSkillVisualPacket.Kind.HAWKEYE_PULSE,
                player.position(), player.getLookAngle(), (float) HAWKEYE_RANGE, data.getTierLevel(), stats.level(), 18));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.35F);

        for (int i = 0; i < 24; i++) {
            double a = i * (Mth.TWO_PI / 24.0D);
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + Math.cos(a) * 1.8D, player.getY() + 0.35D, player.getZ() + Math.sin(a) * 1.8D,
                    1, Math.cos(a) * 0.15D, 0.02D, Math.sin(a) * 0.15D, 0.08D);
        }

        AABB box = player.getBoundingBox().inflate(HAWKEYE_RANGE);
        int marked = 0;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> HunterAbilityService.canAffectTarget(level, player.getUUID(), e))) {
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, stats.durationTicks(), 0, false, false));
            level.sendParticles(ParticleTypes.GLOW, entity.getX(), entity.getY() + entity.getBbHeight() * 0.7,
                    entity.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
            marked++;
        }
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.hawkeye_cast", marked)
                .withStyle(ChatFormatting.AQUA), true);
    }

    public static void applySkillDamageModifiers(LivingHurtEvent event) {
        if (MoonJudgmentAbility.isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        LivingEntity target = event.getEntity();
        float dmg = event.getAmount();
        if (dmg <= 0.0F) return;

        float snareVuln = SilverSnareAbility.snareVulnerabilityBonus(target);
        if (snareVuln > 0.0F) {
            dmg *= (1.0F + snareVuln);
        }

        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && target != attacker) {
            HunterData hunter = HunterApi.get(attacker).orElse(null);
            if (hunter != null && hunter.isHunter() && HunterAbilityService.usesValidHunterWeapon(attacker, source)) {
                long now = attacker.level().getGameTime();
                if (hunter.consumeHawkeyeCharge(now)) {
                    int hawkLvl = hunter.getSkillLevel(HunterSkill.HAWKEYE);
                    HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(hawkLvl);
                    dmg *= (1.0F + stats.damageBonus());
                    HAWKEYE_SOURCES.put(source, hawkLvl);
                    HAWKEYE_PRE_VANILLA.put(source, new HawkeyePreVanilla(hawkLvl, dmg, target.getAbsorptionAmount()));
                    attacker.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            target.getX(), target.getY() + target.getBbHeight() * 0.65, target.getZ(),
                            12, 0.3, 0.3, 0.3, 0.1);
                    HunterNetwork.syncToSelf(attacker, hunter);
                }
            }
        }
        event.setAmount(dmg);
    }

    public static void recordHawkeyePreVanilla(DamageSource source, LivingEntity target, float preVanillaDamage) {
        if (source == null || target == null || preVanillaDamage <= 0.0F) return;
        Integer level = HAWKEYE_SOURCES.get(source);
        if (level != null) {
            HAWKEYE_PRE_VANILLA.put(source, new HawkeyePreVanilla(level, preVanillaDamage, target.getAbsorptionAmount()));
        }
    }

    public static void applyHawkeyeVanillaPierce(LivingDamageEvent event) {
        if (MoonJudgmentAbility.isApplyingJudgmentBurst() || HunterCombatEvents.isApplyingEclipseVoid()) return;
        DamageSource source = event.getSource();
        HawkeyePreVanilla pre = HAWKEYE_PRE_VANILLA.remove(source);
        if (pre == null) return;
        LivingEntity target = event.getEntity();
        float absorbed = Math.max(0.0F, pre.preAbsorption - target.getAbsorptionAmount());
        float vanillaReduced = Math.max(0.0F, pre.preVanillaDamage - absorbed - event.getAmount());
        if (vanillaReduced > 0.0F) {
            HunterSkillRules.HawkeyeStats stats = HunterSkillRules.hawkeye(pre.level);
            event.setAmount(event.getAmount() + vanillaReduced * stats.vanillaPierce());
        }
    }
}

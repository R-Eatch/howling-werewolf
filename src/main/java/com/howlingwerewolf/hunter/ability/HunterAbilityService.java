/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterAbilityService {
    public static final double SNARE_VERTICAL_HALF_HEIGHT = 3.0D;
    private static final long MIN_CAST_INTERVAL_TICKS = 10L;
    public static final int MAX_ACTIVE_SNARES_PER_CASTER = 3;
    public static final int SILVER_ETCH_DURATION_TICKS = 200; // 10 seconds
    private static final Map<UUID, Long> LAST_CAST_TICK = new HashMap<>();

    public static boolean isInsideSnareCylinder(Vec3 center, double radius, LivingEntity target) {
        if (center == null || target == null) return false;
        double dx = target.getX() - center.x;
        double dz = target.getZ() - center.z;
        if (dx * dx + dz * dz > radius * radius) return false;
        return Math.abs(target.getY() - center.y) <= SNARE_VERTICAL_HALF_HEIGHT;
    }

    public static void endCasts(ServerPlayer player) {
        UUID id = player.getUUID();
        if (activeSnareCount(id) > 0 || pendingSnareThrowCount(id) > 0) SilverSnareAbility.clearVisuals(player);
        clearCaster(id);
    }

    public static void clearCaster(UUID casterId) {
        if (casterId == null) return;
        LAST_CAST_TICK.remove(casterId);
        MoonJudgmentAbility.cancel(casterId);
        SilverSnareAbility.cancel(casterId);
    }

    public static void clearCasterSnares(UUID casterId) { SilverSnareAbility.cancel(casterId); }
    public static int activeEtchStacks(LivingEntity target) { return MoonJudgmentAbility.activeEtchStacks(target); }
    public static int activeSnareCount(UUID id) { return SilverSnareAbility.activeSnareCount(id); }
    public static int pendingSnareThrowCount(UUID id) { return SilverSnareAbility.pendingSnareThrowCount(id); }
    public static boolean isApplyingJudgmentBurst() { return MoonJudgmentAbility.isApplyingJudgmentBurst(); }
    public static boolean isJudgmentBurst(DamageSource source) { return MoonJudgmentAbility.isJudgmentBurst(source); }
    public static boolean isHawkeyePiercing(DamageSource source) { return HawkeyeAbility.isHawkeyePiercing(source); }

    public static void recordHawkeyePreVanilla(DamageSource source, LivingEntity target, float preVanillaDamage) {
        HawkeyeAbility.recordHawkeyePreVanilla(source, target, preVanillaDamage);
    }

    public static double applyHawkeyeNaturalDrPierce(DamageSource source, double reduction) {
        return HawkeyeAbility.applyHawkeyeNaturalDrPierce(source, reduction);
    }

    public static float applyMoonJudgmentAegis(ServerPlayer player, HunterData data, DamageSource source, float damage) {
        return MoonJudgmentAbility.applyMoonJudgmentAegis(player, data, source, damage);
    }

    public static void clearActiveEffects() {
        SilverSnareAbility.clear();
        MoonJudgmentAbility.clear();
        HawkeyeAbility.clear();
        LAST_CAST_TICK.clear();
    }

    public static void cast(ServerPlayer player, HunterSkill skill) {
        cast(player, skill, null);
    }

    public static void cast(ServerPlayer player, HunterSkill skill, @Nullable Vec3 targetPos) {
        if (!HunterApi.canParticipate(player)) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return;
        if (!data.hunterPathEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.isHunter()) return;
        if (!data.skillsEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!data.hasSkill(skill)) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.skill_locked",
                    skill.requiredTier()).withStyle(ChatFormatting.RED));
            return;
        }
        long now = player.level().getGameTime();
        Long lastCast = LAST_CAST_TICK.get(player.getUUID());
        if (lastCast != null && now >= lastCast && now - lastCast < MIN_CAST_INTERVAL_TICKS) {
            return;
        }
        long secs = com.howlingwerewolf.ability.SkillUse.remainingSeconds(data.cooldownEnd(skill), now, data.isNoCooldown());
        if (secs > 0) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_cooldown", secs)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        LAST_CAST_TICK.put(player.getUUID(), now);

        switch (skill) {
            case HAWKEYE -> HawkeyeAbility.cast(player, data, now);
            case SILVER_SNARE -> SilverSnareAbility.cast(player, data, now, targetPos);
            case MOON_JUDGMENT -> MoonJudgmentAbility.cast(player, data, now);
        }
        HunterNetwork.sync(player, data);
    }

    static boolean canAffectTarget(ServerLevel level, @Nullable UUID casterId, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isSpectator()) return false;
        if (target instanceof net.minecraft.world.entity.player.Player p && p.isCreative()) return false;
        var facts = com.howlingwerewolf.identity.Identity.of(target);
        if (!(target instanceof Enemy || facts.transformed() || facts.vampire() && !facts.hunter())) return false;
        ServerPlayer caster = casterId == null ? null : level.getServer().getPlayerList().getPlayer(casterId);
        if (caster != null && com.howlingwerewolf.identity.Relations.protectedTarget(caster, target)) return false;
        if (target instanceof ServerPlayer && !level.getServer().isPvpAllowed()) return false;
        if (target instanceof com.howlingwerewolf.entity.WerewolfCompanionEntity companion && companion.record() != null) {
            UUID ownerId = companion.record().owner;
            if (ownerId != null) {
                if (ownerId.equals(casterId) || !level.getServer().isPvpAllowed()) return false;
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
                if (caster != null && owner != null && (!caster.canHarmPlayer(owner) || caster.isAlliedTo(owner))) return false;
            }
        }
        return true;
    }

    public static float snareVulnerabilityBonus(LivingEntity target) {
        return SilverSnareAbility.snareVulnerabilityBonus(target);
    }

    public static boolean isAffectedBySnare(LivingEntity target) {
        return snareVulnerabilityBonus(target) > 0.0F;
    }

    @SubscribeEvent
    public static void tickJudgmentAura(TickEvent.PlayerTickEvent event) {
        MoonJudgmentAbility.tickJudgmentAura(event);
    }

    @SubscribeEvent
    public static void tickSnareAndPendingBursts(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!com.howlingwerewolf.HWConfig.isHunterSkillsEnabled()) {
            clearActiveEffects();
            return;
        }
        MoonJudgmentAbility.tick();
        HawkeyeAbility.clear();
        SilverSnareAbility.tick(event);
    }

    public static float activeAntiHealReduction(LivingEntity target) {
        return SilverSnareAbility.activeAntiHealReduction(target);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void reduceSnareHealing(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.getAmount() <= 0.0F) return;
        float reduction = activeAntiHealReduction(entity);
        if (reduction > 0.0F) {
            float remaining = event.getAmount() * Math.max(0.0F, 1.0F - reduction);
            if (remaining <= 0.001F) event.setCanceled(true);
            else event.setAmount(remaining);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void applySkillDamageModifiers(LivingHurtEvent event) {
        HawkeyeAbility.applySkillDamageModifiers(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyHawkeyeVanillaPierce(LivingDamageEvent event) {
        HawkeyeAbility.applyHawkeyeVanillaPierce(event);
    }

    @SubscribeEvent
    public static void applyMoonJudgmentStacks(LivingDamageEvent event) {
        MoonJudgmentAbility.applyMoonJudgmentStacks(event);
    }

    static boolean usesValidHunterWeapon(ServerPlayer attacker, DamageSource source) {
        boolean crossbow = HunterCrossbowItem.firedArrow(source);
        if (crossbow) {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) return false;
            return HunterApi.canUseEquipmentTier(attacker, HunterForgeRules.getArrowGearData(arrow).tier());
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon == null || weapon.isEmpty()) return false;
        if (HunterGearKind.of(weapon) != HunterGearKind.SWORD) return false;
        if (!source.is(DamageTypes.PLAYER_ATTACK)) return false;
        return HunterApi.canUseEquipmentTier(attacker, HunterForgeRules.getTier(weapon));
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_CAST_TICK.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        clearActiveEffects();
    }

    private HunterAbilityService() {}
}

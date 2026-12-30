/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.HowlingWerewolf;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative combat & runtime logic for the three upgradeable (Lv.1-Lv.3) Silver-Oath Hunter abilities:
 * 1. Hawkeye (Tier 1): 32-block highlight + next 2/3/3 silver hits gain +8/10/12% dmg, 15/20/25% vanilla DR pierce,
 *    and capped werewolf natural DR strip (min(8/12/16%, dr * 20/25/30%); never breaks Lv.20 Beast 100% immunity)
 * 2. Silver Snare (Tier 2): 4.0/4.5/5.0-block silver-wolfsbane trap zone for 6/7/8s with Slowness I/II/II,
 *    Weakness I/I/II, 50/70/85% healing reduction, and +8/12/15% enemy vulnerability
 * 3. Moon Judgment (Tier 3): Counter-Werewolf & Counter-Beast trump card (14/16/18s cleanse, Speed I/I/II + Haste I,
 *    20/28/35% werewolf DR, 30/42/55% Beast Void DR, 3-stack Silver Etch detonation + 1.5/2.5/3.5 HP self-heal)
 */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterAbilityService {
    public static final double SNARE_VERTICAL_HALF_HEIGHT = 3.0D;
    private static final long MIN_CAST_INTERVAL_TICKS = 10L;
    public static final int MAX_ACTIVE_SNARES_PER_CASTER = 3;
    public static final int SILVER_ETCH_DURATION_TICKS = 200; // 10 seconds
    private static final Map<UUID, Long> LAST_CAST_TICK = new HashMap<>();

    /**
     * Unified Silver Snare cylinder check (P2-04): horizontal circle of radius {@code radius}
     * and vertical span +/- {@link #SNARE_VERTICAL_HALF_HEIGHT} (3.0) blocks from {@code center.y}.
     */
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
    public static boolean isHawkeyePiercing(DamageContainer hit) { return HawkeyeAbility.isHawkeyePiercing(hit); }

    public static double applyHawkeyeNaturalDrPierce(DamageContainer hit, double reduction) {
        return HawkeyeAbility.applyHawkeyeNaturalDrPierce(hit, reduction);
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

    public static void cast(ServerPlayer player, HunterSkill skill, @org.jetbrains.annotations.Nullable Vec3 targetPos) {
        if (!HunterApi.canParticipate(player)) return;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return;
        if (!data.hunterPathEnabled()) {
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!data.isHunter()) return;
        if (!data.skillsEnabled()) {
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                    .withStyle(ChatFormatting.RED));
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
            player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.hunter.skill_cooldown", secs)
                    .withStyle(ChatFormatting.GRAY));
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

    /** Respects Creative/Spectator, self-exclusion, server PvP rules, team allies, and friendly companions. */
    static boolean canAffectTarget(ServerLevel level, @org.jetbrains.annotations.Nullable UUID casterId, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isSpectator()) return false;
        if (target instanceof net.minecraft.world.entity.player.Player p && p.isCreative()) return false;
        var facts = com.howlingwerewolf.identity.Identity.of(target);
        if (!(target instanceof Enemy || facts.transformed() || facts.vampire() && !facts.hunter())) return false;
        ServerPlayer caster = casterId == null ? null : level.getServer().getPlayerList().getPlayer(casterId);
        if (caster != null && com.howlingwerewolf.identity.Relations.protectedTarget(caster, target)) return false;
        if (target instanceof ServerPlayer && !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PVP)) return false;
        if (target instanceof com.howlingwerewolf.entity.WerewolfCompanionEntity companion && companion.record() != null) {
            UUID ownerId = companion.record().owner;
            if (ownerId != null) {
                if (ownerId.equals(casterId) || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PVP)) return false;
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
                if (caster != null && owner != null && (!caster.canHarmPlayer(owner) || caster.isAlliedTo(owner))) return false;
            }
        }
        return true;
    }

    public static float snareVulnerabilityBonus(LivingEntity target) {
        return SilverSnareAbility.snareVulnerabilityBonus(target);
    }

    /** Only enemies or werewolves (and never the caster) suffer Snare vulnerability. */
    public static boolean isAffectedBySnare(LivingEntity target) {
        return snareVulnerabilityBonus(target) > 0.0F;
    }

    /** Subtle orbiting silver motes while Moon Judgment is active. */
    @SubscribeEvent
    public static void tickJudgmentAura(PlayerTickEvent.Post event) {
        MoonJudgmentAbility.tickJudgmentAura(event);
    }

    @SubscribeEvent
    public static void tickSnareAndPendingBursts(ServerTickEvent.Post event) {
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

    /** Reduces enemy healing by 50% / 70% / 85% while inside Silver Snare rather than binary 100% cancellation. */
    @SubscribeEvent
    public static void blockSnareHealing(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        float reduction = activeAntiHealReduction(entity);
        if (reduction <= 0.0F) return;
        float remaining = event.getAmount() * Math.max(0.0F, 1.0F - reduction);
        if (remaining <= 0.001F) {
            event.setCanceled(true);
        } else {
            event.setAmount(remaining);
        }
    }

    /** Applies Hawkeye Lv.1-3 armor/enchant/effect pierce + damage boost & Snare +8/12/15% enemy vulnerability. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void applySkillDamageModifiers(LivingDamageEvent.Pre event) {
        HawkeyeAbility.applySkillDamageModifiers(event);
    }

    /** Accumulates Moon Judgment Silver-Etch stacks and schedules clean 3-stack detonation + self-heal. */
    @SubscribeEvent
    public static void applyMoonJudgmentStacks(LivingDamageEvent.Post event) {
        MoonJudgmentAbility.applyMoonJudgmentStacks(event);
    }

    static boolean usesValidHunterWeapon(ServerPlayer attacker, DamageSource source) {
        ItemStack weapon = HunterGearKind.attackWeapon(attacker, source, false);
        if (weapon.isEmpty()) return false;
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

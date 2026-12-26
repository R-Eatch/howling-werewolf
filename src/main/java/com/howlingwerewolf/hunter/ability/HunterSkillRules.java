/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterForgeRules.ForgeCost;
import com.howlingwerewolf.hunter.gear.HunterForgeRules.MaterialCost;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Authoritative Lv.1-Lv.3 scaling and material upgrade rules for the three active Silver-Oath Hunter skills:
 * - Hawkeye (U): recon highlight + modest damage boost + capped armor & werewolf natural-DR pierce
 * - Silver Snare (I): wolfsbane field with progressive slow/weakness, partial anti-heal (50%/70%/85%) and vulnerability
 * - Moon Judgment (O): Tier 3 anti-Werewolf & anti-Beast trump card (20-35% wolf DR, 30-55% Beast Void DR,
 *   3-stack Silver Etch detonation with self-heal on detonation)
 */
public final class HunterSkillRules {
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 3;

    public record HawkeyeStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            int charges,
            float damageBonus,
            float vanillaPierce,
            float naturalDrStripCap,
            float naturalDrStripRatio) {}

    public record SnareStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            double radius,
            int slowAmplifier,
            int weaknessAmplifier,
            float healReduction,
            float damageVulnerability) {}

    public record JudgmentStats(
            int level,
            int durationTicks,
            int cooldownTicks,
            int speedAmplifier,
            float werewolfDr,
            float beastVoidDr,
            float nonWolfMinBurst,
            float nonWolfMaxBurst,
            float wolfMinBurst,
            float wolfMaxBurst,
            float detonateHeal) {}

    public static int clampLevel(int level) {
        return Mth.clamp(level, MIN_LEVEL, MAX_LEVEL);
    }

    public static HawkeyeStats hawkeye(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new HawkeyeStats(2, 11 * 20, 40 * 20, 3, 0.10F, 0.20F, 0.12F, 0.25F);
            case 3 -> new HawkeyeStats(3, 12 * 20, 35 * 20, 3, 0.12F, 0.25F, 0.16F, 0.30F);
            default -> new HawkeyeStats(1, 10 * 20, 45 * 20, 2, 0.08F, 0.15F, 0.08F, 0.20F);
        };
    }

    public static SnareStats snare(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new SnareStats(2, 7 * 20, 44 * 20, 4.5D, 1, 0, 0.70F, 0.12F);
            case 3 -> new SnareStats(3, 8 * 20, 40 * 20, 5.0D, 1, 1, 0.85F, 0.15F);
            default -> new SnareStats(1, 6 * 20, 48 * 20, 4.0D, 0, 0, 0.50F, 0.08F);
        };
    }

    public static JudgmentStats judgment(int level) {
        return switch (clampLevel(level)) {
            case 2 -> new JudgmentStats(2, 16 * 20, 82 * 20, 0, 0.28F, 0.42F, 10.0F, 20.0F, 12.0F, 26.0F, 2.5F);
            case 3 -> new JudgmentStats(3, 18 * 20, 75 * 20, 1, 0.35F, 0.55F, 12.0F, 24.0F, 14.0F, 32.0F, 3.5F);
            default -> new JudgmentStats(1, 14 * 20, 90 * 20, 0, 0.20F, 0.30F, 8.0F, 16.0F, 10.0F, 20.0F, 1.5F);
        };
    }

    public static int durationTicks(HunterSkill skill, int level) {
        return switch (skill) {
            case HAWKEYE -> hawkeye(level).durationTicks();
            case SILVER_SNARE -> snare(level).durationTicks();
            case MOON_JUDGMENT -> judgment(level).durationTicks();
        };
    }

    public static int cooldownTicks(HunterSkill skill, int level) {
        return switch (skill) {
            case HAWKEYE -> hawkeye(level).cooldownTicks();
            case SILVER_SNARE -> snare(level).cooldownTicks();
            case MOON_JUDGMENT -> judgment(level).cooldownTicks();
        };
    }

    /** Material + vanilla XP level cost to upgrade an unlocked skill from {@code currentLevel} (1 or 2) to the next rank. */
    public static ForgeCost upgradeCost(HunterSkill skill, int currentLevel) {
        if (currentLevel < MIN_LEVEL || currentLevel >= MAX_LEVEL) {
            return new ForgeCost(List.of(), 0);
        }
        return switch (skill) {
            case HAWKEYE -> currentLevel == 1
                    ? new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 8),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 4),
                            new MaterialCost(Items.AMETHYST_SHARD, 8),
                            new MaterialCost(Items.GLOWSTONE_DUST, 8)), 8)
                    : new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 14),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 8),
                            new MaterialCost(Items.DIAMOND, 2),
                            new MaterialCost(ModItems.MOONBANE_PEARL.get(), 1),
                            new MaterialCost(Items.SPYGLASS, 1)), 15);
            case SILVER_SNARE -> currentLevel == 1
                    ? new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 10),
                            new MaterialCost(ModBlocks.WOLFSBANE.get(), 8),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 6),
                            new MaterialCost(Items.CHAIN, 8)), 12)
                    : new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 16),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 8),
                            new MaterialCost(HunterItems.LUNAR_QUENCH_DUST.get(), 4),
                            new MaterialCost(ModItems.MOONBANE_PEARL.get(), 2),
                            new MaterialCost(Items.DIAMOND, 2)), 18);
            case MOON_JUDGMENT -> currentLevel == 1
                    ? new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 16),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 8),
                            new MaterialCost(ModItems.MOONBANE_PEARL.get(), 2),
                            new MaterialCost(HunterItems.ECLIPSE_SILVER_CORE.get(), 1),
                            new MaterialCost(Items.DIAMOND, 4)), 20)
                    : new ForgeCost(List.of(
                            new MaterialCost(ModItems.SILVER_INGOT.get(), 24),
                            new MaterialCost(HunterItems.WOLF_FANG.get(), 12),
                            new MaterialCost(HunterItems.ECLIPSE_SILVER_CORE.get(), 3),
                            new MaterialCost(Items.DIAMOND, 6),
                            new MaterialCost(Items.GLISTERING_MELON_SLICE, 8)), 28);
        };
    }

    /** Server-authoritative handler for upgrading an unlocked Hunter active skill by one level. */
    public static boolean upgradeSkill(ServerPlayer player, HunterSkill skill, int expectedLevel) {
        if (!HunterApi.canParticipate(player)) return false;
        HunterData data = HunterApi.get(player).orElse(null);
        if (data == null) return false;
        if (!data.hunterPathEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.path_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!data.isHunter()) return false;
        if (!data.skillsEnabled()) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skills_disabled")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!data.hasSkill(skill)) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.skill_locked",
                    skill.requiredTier()).withStyle(ChatFormatting.RED));
            return false;
        }
        int current = data.getSkillLevel(skill);
        // Never price a repeated click as an authorization to buy the following level.
        if (current != expectedLevel) return false;
        if (current >= MAX_LEVEL) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_already_max",
                    Component.translatable(skill.translationKey())).withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        ForgeCost cost = upgradeCost(skill, current);
        if (!HunterForgeRules.canAfford(player, cost)) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_upgrade_insufficient")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        HunterForgeRules.consumeCost(player, cost);
        int nextLevel = data.upgradeSkillLevel(skill);
        HunterNetwork.sync(player, data);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.SKILL_UPGRADE);

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9F, 1.35F);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.25F);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.1D, player.getZ(),
                22, 0.55D, 0.65D, 0.55D, 0.08D);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.skill_upgraded",
                Component.translatable(skill.translationKey()), nextLevel).withStyle(ChatFormatting.AQUA));
        return true;
    }

    private HunterSkillRules() {}
}

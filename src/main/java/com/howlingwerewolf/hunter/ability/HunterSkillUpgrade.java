/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.ability;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterForgeRules.ForgeCost;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Server-side purchase transaction. Clients and servers resolve the same shared price. */
public final class HunterSkillUpgrade {
    private HunterSkillUpgrade() {}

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
        if (current >= HunterSkillRules.MAX_LEVEL) {
            player.displayClientMessage(Component.translatable("message.howlingwerewolf.hunter.skill_already_max",
                    Component.translatable(skill.translationKey())).withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        ForgeCost cost = HunterForgeRules.skillUpgradeCost(skill, current);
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
}

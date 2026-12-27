/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Core authoritative state transitions for the Silver-Oath Hunter path. */
public final class HunterService {
    public static boolean awakenFromWolfsbane(ServerPlayer player) {
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.hunterPathEnabled()) return false;
        if (data.hasHunterOath()) return false;
        data.awaken();
        // Brief non-lethal Wolfsbane tempering sensation before silver immunity takes hold (no Poison effect).
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20 * 5, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 10, 0, false, true, true));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.35F);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.45, 0.65, 0.45, 0.06);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.5, 0.5, 0.5, 0.04);
        HunterNetwork.sync(player, data);
        HunterNetwork.sendCue(player, HunterNetwork.Cue.AWAKEN);
        HunterAdvancements.awakened(player);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.awakened")
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    public static boolean hasWolfBlood(ServerPlayer player) {
        return WerewolfApi.get(player).map(w -> w.isWerewolf() || w.isInfected()).orElse(false);
    }

    /** Only an explicit /howlingwerewolf hunter join (or /hw hunter join) may discard werewolf progression. */
    public static void joinDirect(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(w -> {
            if (w.isWerewolf() || w.isInfected()) {
                WerewolfFormService.resetAll(player, w);
            }
        });
        ensureHunter(player);
    }

    public static HunterData ensureHunter(ServerPlayer player) {
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.hasHunterOath()) {
            data.awaken();
        }
        HunterNetwork.sync(player, data);
        return data;
    }

    /**
     * Permanently breaks the Silver-Oath Hunter vow via Werewolf Potion. Clears all hunter tier, trial,
     * skill, and reputation progress without retaining historical ranks.
     */
    public static void breakOathFromPotion(ServerPlayer player) {
        if (!clearOathAndActiveState(player)) return;
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85F, 0.75F);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.oath_broken")
                .withStyle(ChatFormatting.RED));
    }

    /**
     * Admin-only (/howlingwerewolf hunter leave / /hw hunter leave) oath clearing. Uses the exact same full runtime cleanup as potion oath-breaking
     * and succeeds even while {@code disableHunterPath = true}.
     */
    public static boolean breakOathFromAdmin(ServerPlayer player) {
        return clearOathAndActiveState(player);
    }

    private static boolean clearOathAndActiveState(ServerPlayer player) {
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.hasHunterOath()) return false;
        data.clearAllOnOathBreak();
        com.howlingwerewolf.hunter.siege.HunterReputationService.revokeHunterOffers(player);
        com.howlingwerewolf.hunter.trial.HunterTrialManager.cancelFor(player);
        com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager.cancelFor(player);
        com.howlingwerewolf.hunter.siege.VillageSiegeManager.cancelFor(player);
        com.howlingwerewolf.hunter.ability.HunterAbilityService.clearCaster(player.getUUID());
        com.howlingwerewolf.hunter.gear.HunterEquipmentEvents.refreshEquippedGearAttributes(player);
        HunterNetwork.sync(player, data);
        return true;
    }

    public static void grantWolfsbaneRefresher(ServerPlayer player) {
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WEAKNESS);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 6, 0, false, true, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 15, 0, false, true, true));
        player.serverLevel().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.4, 0.5, 0.4, 0.05);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.wolfsbane_tempered")
                .withStyle(ChatFormatting.DARK_AQUA));
    }

    private HunterService() {}
}

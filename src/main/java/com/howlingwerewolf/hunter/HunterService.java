/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.ModItems;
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
import net.minecraft.world.item.ItemStack;

/** Core authoritative state transitions for the Silver-Oath Hunter path. */
public final class HunterService {
    public static boolean awakenFromWolfsbane(ServerPlayer player) {
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.hunterPathEnabled()) return false;
        if (data.isHunter()) return false;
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

    public static HunterData ensureHunter(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(w -> {
            if (w.isWerewolf() || w.isInfected()) {
                WerewolfFormService.resetAll(player, w);
            }
        });
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.isHunter()) {
            data.awaken();
        }
        HunterNetwork.sync(player, data);
        return data;
    }

    public static void joinDirect(ServerPlayer player) {
        ensureHunter(player);
    }

    /** Delivers deferred Tier 3 failure badge refunds safely on respawn/login (never lost in death drop). */
    public static void deliverPendingBadgeRefund(ServerPlayer player) {
        if (!player.isAlive()) return;
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        int count = data.takePendingBadgeRefund();
        if (count <= 0) return;
        ItemStack refund = new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get(), count);
        if (!player.getInventory().add(refund)) {
            player.drop(refund, false);
        }
        HunterNetwork.sync(player, data);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.badge_refunded", count)
                .withStyle(ChatFormatting.YELLOW));
    }

    /**
     * Permanently breaks the Silver-Oath Hunter vow. Clears all hunter tier, trial, and reputation
     * progress without retaining historical ranks.
     */
    public static boolean breakOath(ServerPlayer player, boolean notify) {
        HunterData data = player.getData(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        if (!data.isHunter()) return false;
        data.clearAllOnOathBreak();
        HunterNetwork.sync(player, data);
        if (notify) {
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85F, 0.75F);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.oath_broken")
                    .withStyle(ChatFormatting.RED));
        }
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

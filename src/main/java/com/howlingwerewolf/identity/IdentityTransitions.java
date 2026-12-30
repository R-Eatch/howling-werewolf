/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.identity;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.companion.CompanionManager;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterService;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.siege.HunterReputationService;
import com.howlingwerewolf.trial.AlphaTrialManager;
import com.howlingwerewolf.trial.PlayerActivities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Native progressions only. Recognising foreign blood does not grant permission to edit its owner. */
public final class IdentityTransitions {
    public enum Potion { WOLF, WOLFSBANE }

    private IdentityTransitions() {}

    public static boolean canGainWolfBlood(ServerPlayer player) {
        return !HunterApi.hasOath(player) || Identity.permitsNativeHybrid(player);
    }

    public static boolean canJoinHunters(ServerPlayer player) {
        WerewolfData wolf = WerewolfApi.get(player).orElse(null);
        return (wolf == null || !wolf.hasWolfBlood()) || Identity.permitsNativeHybrid(player);
    }

    public static boolean canBeInfected(ServerPlayer player) {
        Identity id = Identity.of(player);
        return !HunterApi.hasOath(player) && !id.hunter() && !id.wolfBlood();
    }

    /** Preserve both native saves on ambiguous old data. Admin cure/leave selects the surviving path. */
    public static void reconcile(ServerPlayer player) {
        WerewolfData wolf = WerewolfApi.get(player).orElse(null);
        var hunter = HunterApi.get(player).orElse(null);
        if (wolf == null || hunter == null) return;
        boolean conflict = wolf.hasWolfBlood() && hunter.hasHunterOath() && !Identity.permitsNativeHybrid(player);
        boolean changed = wolf.isSuspended() != conflict || hunter.isSuspended() != conflict;
        wolf.suspendForConflict(conflict);
        hunter.suspendForConflict(conflict);
        if (!changed) return;
        if (conflict) {
            HowlingWerewolf.LOGGER.warn("Suspended conflicting HW progressions for {}. Resolve with hunter leave or werewolf cure.", player.getUUID());
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.identity_conflict").withStyle(ChatFormatting.RED));
        }
        HunterEquipmentEvents.refreshEquippedGearAttributes(player);
        HunterNetwork.sync(player, hunter);
    }

    public static boolean drink(ServerPlayer player, Potion potion) {
        var wolf = WerewolfApi.get(player).orElse(null);
        if (wolf == null) {
            message(player, "data_unavailable", ChatFormatting.RED);
            return false;
        }
        if (wolf.isSuspended()) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.identity_conflict").withStyle(ChatFormatting.RED));
            return false;
        }
        if (potion == Potion.WOLF) {
            if (HunterApi.hasOath(player)) HunterService.breakOathFromPotion(player);
            else if (wolf.isWerewolf()) message(player, "already_werewolf", ChatFormatting.GRAY);
            else {
                WerewolfFormService.awakenFromPotion(player, wolf);
                message(player, "potion_awakened", ChatFormatting.DARK_PURPLE);
            }
        } else if (wolf.hasWolfBlood()) {
            WerewolfFormService.resetAll(player, wolf);
            message(player, "cured", ChatFormatting.GREEN);
        } else if (HunterApi.isHunter(player)) {
            HunterService.grantWolfsbaneRefresher(player);
        } else if (!HWConfig.isHunterPathEnabled() || !HunterService.awakenFromWolfsbane(player)) {
            message(player, "hunter.path_disabled", ChatFormatting.GRAY);
        }
        return true;
    }

    private static void message(ServerPlayer player, String key, ChatFormatting color) {
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf." + key).withStyle(color));
    }

    public static void leaveWolf(ServerPlayer player) {
        AlphaTrialManager.cancelForIdentityChange(player);
        com.howlingwerewolf.ability.PounceAbility.cancel(player);
        CompanionManager.shelter(player);
        SkillEffects.clear(player, SkillEffects.Path.WOLF);
    }

    public static void afterOathBreak(ServerPlayer player) {
        HunterReputationService.revokeHunterOffers(player);
        PlayerActivities.endHunterActivities(player);
        HunterAbilityService.endCasts(player);
        SkillEffects.clear(player, SkillEffects.Path.HUNTER);
        HunterEquipmentEvents.refreshEquippedGearAttributes(player);
        var wolf = WerewolfApi.get(player).orElse(null);
        if (wolf != null && wolf.isSuspended()) {
            reconcile(player);
            WerewolfFormService.restoreAndSync(player, wolf);
        }
    }
}

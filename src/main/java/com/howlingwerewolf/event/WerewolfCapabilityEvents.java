package com.howlingwerewolf.event;

import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.WolfSpiritAbility;
import com.howlingwerewolf.capability.ModAttachments;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.combat.ClawCombatEvents;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.howlingwerewolf.trial.AlphaTrialManager;
import net.minecraft.server.level.ServerPlayer;

public final class WerewolfCapabilityEvents {
    public static void copy(ServerPlayer oldPlayer, ServerPlayer player, boolean alive) {
        // Fabric may carry the old attachment across respawn. Keep the progression values independent.
        var data = new WerewolfData();
        data.copyFrom(WerewolfApi.get(oldPlayer).orElseThrow());
        player.setAttached(ModAttachments.WEREWOLF, data);
        player.setAttached(ModAttachments.LEGACY, oldPlayer.getAttachedOrCreate(ModAttachments.LEGACY).copy());
        WerewolfPersistence.copyPersistentRoot(oldPlayer, player);
        if (!alive) {
            WolfSpiritAbility.removeSpiritWolves(player, data);
            com.howlingwerewolf.ability.PounceAbility.clearTransientTracking(oldPlayer);
            ClawCombatEvents.clearTransientTracking(oldPlayer);
            AlphaTrialManager.cancelForDeath(oldPlayer);
            WerewolfFormService.prepareAfterDeath(player, data);
        }
        WerewolfPersistence.save(player, data);
        player.refreshDimensions();
    }

    public static void restoreAndSync(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            WerewolfFormService.restoreAndSync(player, data);
            WerewolfGuide.checkLastAlpha(player, data);
        });
        BloodyBiteWound.trackWound(player, player);
        AlphaTrialManager.deliverPendingFailureMessage(player);
    }

    public static void logout(ServerPlayer player) {
        AlphaTrialManager.onPlayerLogout(player);
        WerewolfApi.get(player).ifPresent(data -> {
            WolfSpiritAbility.removeSpiritWolves(player, data);
            WerewolfPersistence.save(player, data);
        });
        WerewolfFormService.clearTransientTracking(player);
        com.howlingwerewolf.ability.PounceAbility.clearTransientTracking(player);
        WerewolfSurvivalRules.clearTransientTracking(player);
        ClawCombatEvents.clearTransientTracking(player);
    }

    private WerewolfCapabilityEvents() {}
}

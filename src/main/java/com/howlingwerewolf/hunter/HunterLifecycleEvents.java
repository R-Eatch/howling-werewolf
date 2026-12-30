/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;

/** Keeps decoupled HunterData synchronized across login, respawn, dimension change, and tracking. */
public final class HunterLifecycleEvents {
    public static void onLogin(ServerPlayer player) {
        HunterApi.get(player).ifPresent(data -> HunterAdvancements.backfill(player, data));
        sync(player);
    }

    public static void copy(ServerPlayer oldPlayer, ServerPlayer player) {
        HunterApi.get(oldPlayer).ifPresent(oldData -> {
            HunterData copy = new HunterData();
            copy.copyFrom(oldData);
            player.setAttached(com.howlingwerewolf.capability.ModAttachments.HUNTER, copy);
        });
    }

    public static void onRespawn(ServerPlayer player, boolean endConquered) {
        HunterApi.get(player).ifPresent(data -> {
            if (!endConquered) {
                data.clearActiveSkillBuffs();
                com.howlingwerewolf.trial.PlayerActivities.endHunterActivities(player);
                com.howlingwerewolf.hunter.ability.HunterAbilityService.endCasts(player);
            }
            HunterNetwork.sync(player, data);
        });
    }

    public static void onDimensionChange(ServerPlayer player) {
        sync(player);
    }

    public static void onStartTracking(ServerPlayer observer, ServerPlayer target) {
        HunterApi.get(target).ifPresent(data -> ModNetwork.sendToPlayer(observer,
                HunterNetwork.publicPacket(target.getId(), data)));
    }

    private static void sync(ServerPlayer player) {
        HunterApi.get(player).ifPresent(data -> HunterNetwork.sync(player, data));
    }

    private HunterLifecycleEvents() {}
}

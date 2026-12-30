/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Keeps decoupled HunterData synchronized across login, respawn, dimension change, and tracking. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class HunterLifecycleEvents {
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> HunterAdvancements.backfill(player, data));
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> {
                if (!event.isEndConquered()) {
                    data.clearActiveSkillBuffs();
                    com.howlingwerewolf.trial.PlayerActivities.endHunterActivities(player);
                    com.howlingwerewolf.hunter.ability.HunterAbilityService.endCasts(player);
                }
                HunterNetwork.sync(player, data);
            });
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            HunterApi.get(target).ifPresent(data -> PacketDistributor.sendToPlayer(observer,
                    HunterNetwork.publicPacket(target.getId(), data)));
        }
    }

    private static void sync(ServerPlayer player) {
        HunterApi.get(player).ifPresent(data -> HunterNetwork.sync(player, data));
    }

    private HunterLifecycleEvents() {}
}

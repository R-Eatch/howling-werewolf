/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Attaches and keeps decoupled HunterData persistent and synchronized across death,
 * login, respawn, dimension change, save, logout, and player tracking.
 */
@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterLifecycleEvents {
    @SubscribeEvent
    public static void attachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            HunterProvider provider = new HunterProvider();
            event.addCapability(HunterProvider.ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    @SubscribeEvent
    public static void beforeDimensionTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> HunterPersistence.save(player, data));
        }
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        Player replacement = event.getEntity();

        HunterPersistence.copyPersistentRoot(original, replacement);

        original.reviveCaps();
        CompoundTag snapshot;
        try {
            snapshot = HunterApi.get(original)
                    .filter(HunterData::hasStoredOath)
                    .map(HunterData::serializeNBT)
                    .orElseGet(() -> HunterPersistence.readSnapshot(original));
        } finally {
            original.invalidateCaps();
        }
        HunterApi.get(replacement).ifPresent(newData -> {
            if (snapshot != null) newData.deserializeNBT(snapshot);
            if (event.isWasDeath()) {
                newData.clearActiveSkillBuffs();
            }
            HunterPersistence.save(replacement, newData);
        });
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> {
                HunterAdvancements.backfill(player, data);
                HunterNetwork.sync(player, data);
            });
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
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> HunterNetwork.sync(player, data));
        }
    }

    @SubscribeEvent
    public static void onSave(PlayerEvent.SaveToFile event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> HunterPersistence.save(player, data));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> HunterPersistence.save(player, data));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            HunterApi.get(target).ifPresent(data -> ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> observer),
                    HunterNetwork.publicPacket(target.getId(), data)));
        }
    }

    private HunterLifecycleEvents() {}
}

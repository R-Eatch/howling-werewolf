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
        CompoundTag snapshot = HunterPersistence.readSnapshot(original);

        original.reviveCaps();
        CompoundTag liveSnapshot = HunterApi.get(original)
                .map(HunterData::serializeNBT)
                .orElse(null);
        if (liveSnapshot != null) {
            snapshot = liveSnapshot;
        }

        final CompoundTag finalSnapshot = snapshot;
        HunterApi.get(replacement).ifPresent(newData -> {
            if (finalSnapshot != null) {
                newData.deserializeNBT(finalSnapshot);
            } else {
                HunterPersistence.load(replacement, newData);
            }
            if (event.isWasDeath()) {
                newData.clearActiveSkillBuffs();
            }
            HunterPersistence.save(replacement, newData);
        });
        original.invalidateCaps();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> {
                HunterPersistence.recoverIfFresh(player, data);
                HunterAdvancements.backfill(player, data);
                HunterNetwork.sync(player, data);
            });
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> {
                HunterPersistence.recoverIfFresh(player, data);
                data.clearActiveSkillBuffs();
                HunterNetwork.sync(player, data);
            });
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HunterApi.get(player).ifPresent(data -> {
                HunterPersistence.recoverIfFresh(player, data);
                HunterNetwork.sync(player, data);
            });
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
                    HunterNetwork.createSyncPacket(target.getId(), data)));
        }
    }

    private HunterLifecycleEvents() {}
}

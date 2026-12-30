package com.howlingwerewolf.event;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.ability.WolfSpiritAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.combat.ClawCombatEvents;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfCapabilityEvents {
    /** Keep the legacy player-NBT mirror current before a dimension transition. */
    @SubscribeEvent
    public static void beforeDimensionTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WerewolfApi.get(player).ifPresent(data -> WerewolfPersistence.save(player, data));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clonePlayer(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        Player replacement = event.getEntity();

        // The platform has already copied attachments and PlayerPersisted. Import a legacy-only
        // save once, and never replace another mod's entries or resurrect an explicit cure.
        var oldData = original.getData(com.howlingwerewolf.capability.ModAttachments.WEREWOLF);
        WerewolfData newData = replacement.getData(com.howlingwerewolf.capability.ModAttachments.WEREWOLF);
        if (!oldData.hasStoredIdentity() && newData.isDefaultState()) {
            CompoundTag legacySnapshot = WerewolfPersistence.readSnapshot(original);
            if (legacySnapshot != null) newData.deserializeNBT(legacySnapshot);
        }

        if (event.isWasDeath()) {
            if (original instanceof ServerPlayer player) {
                com.howlingwerewolf.ability.PounceAbility.clearTransientTracking(player);
                ClawCombatEvents.clearTransientTracking(player);
                com.howlingwerewolf.trial.AlphaTrialManager.cancelForDeath(player);
            }
            WerewolfFormService.prepareAfterDeath(replacement, newData);
        }

        WerewolfPersistence.save(replacement, newData);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void playerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        restoreAndSync(event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player) {
            com.howlingwerewolf.trial.AlphaTrialManager.deliverPendingFailureMessage(player);
            WerewolfGuide.companions(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void playerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        restoreAndSync(event.getEntity());
    }

    @SubscribeEvent
    public static void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        restoreAndSync(event.getEntity());
    }

    @SubscribeEvent
    public static void playerSave(PlayerEvent.SaveToFile event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WerewolfApi.get(player).ifPresent(data -> WerewolfPersistence.save(player, data));
        }
    }

    @SubscribeEvent
    public static void playerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.howlingwerewolf.trial.AlphaTrialManager.onPlayerLogout(player);
            WerewolfApi.get(player).ifPresent(data -> {
                WolfSpiritAbility.removeSpiritWolves(player, data);
                WerewolfPersistence.save(player, data);
            });
            WerewolfFormService.clearTransientTracking(player);
            com.howlingwerewolf.ability.PounceAbility.clearTransientTracking(player);
            WerewolfSurvivalRules.clearTransientTracking(player);
            ClawCombatEvents.clearTransientTracking(player);
        }
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target) {
            WerewolfApi.get(target).ifPresent(data -> {
                PacketDistributor.sendToPlayer(observer, ModNetwork.publicPacket(target.getId(), data));
                com.howlingwerewolf.network.InstinctSyncPacket.sendPublicTo(observer, target, data.instinct());
            });
        }
    }

    private static void restoreAndSync(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        java.util.Optional<WerewolfData> optional = WerewolfApi.get(serverPlayer);
        if (!optional.isPresent()) {
            HowlingWerewolf.LOGGER.error(
                    "Werewolf capability missing for {} after player lifecycle event. Dimension state cannot be restored.",
                    serverPlayer.getGameProfile().name());
            return;
        }
        optional.ifPresent(data -> {
            // The capability serializer / Clone event is the live authority. The PlayerPersisted
            // mirror is only a recovery path for a genuinely fresh/default provider; never roll a
            // non-default live capability back to an older mirror on login, respawn or travel.
            WerewolfFormService.restoreAndSync(serverPlayer, data);
            WerewolfGuide.checkLastAlpha(serverPlayer, data);
        });
    }

    private WerewolfCapabilityEvents() {}
}

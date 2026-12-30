package com.howlingwerewolf.event;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.content.HunterCrossbowItem;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.HunterLifecycleEvents;
import com.howlingwerewolf.hunter.HunterSkill;
import com.howlingwerewolf.hunter.ability.HunterAbilityService;
import com.howlingwerewolf.hunter.gear.HunterCombatEvents;
import com.howlingwerewolf.hunter.gear.HunterEquipmentEvents;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.siege.HunterReputationService;
import com.howlingwerewolf.hunter.siege.VillageSiegeManager;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import com.howlingwerewolf.ability.WolfSpiritRegistry;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.MinecraftServer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;

public final class FabricEvents {
    public static void register() {
        StageTrialEncounters.register();
        registerHunterEvents();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            WerewolfCapabilityEvents.restoreAndSync(handler.player);
            WerewolfGuide.companions(handler.player);
            HunterLifecycleEvents.onLogin(handler.player);
        });
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> WerewolfFormService.fullMoonSleep(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WerewolfCapabilityEvents.logout(handler.player));
        var lifecyclePhase = ModRegistry.id("after_attachment_transfer");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, lifecyclePhase);
        ServerPlayerEvents.AFTER_RESPAWN.register(lifecyclePhase, (oldPlayer, player, alive) -> {
            WerewolfCapabilityEvents.copy(oldPlayer, player, alive);
            HunterLifecycleEvents.copy(oldPlayer, player);
            WerewolfCapabilityEvents.restoreAndSync(player);
            HunterLifecycleEvents.onRespawn(player, alive);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            WerewolfCapabilityEvents.restoreAndSync(player);
            HunterLifecycleEvents.onDimensionChange(player);
        });
        EntityTrackingEvents.START_TRACKING.register((entity, observer) -> {
            if (entity instanceof ServerPlayer target) {
                HunterLifecycleEvents.onStartTracking(observer, target);
                WerewolfApi.get(target).ifPresent(data -> {
                    ModNetwork.sendToPlayer(observer, ModNetwork.publicPacket(target.getId(), data));
                    com.howlingwerewolf.network.InstinctSyncPacket.sendPublicTo(observer, target, data.instinct());
                });
            }
            if (entity instanceof LivingEntity target) BloodyBiteWound.trackWound(observer, target);
            if (entity instanceof Wolf wolf) WolfSpiritRegistry.trackSpirit(observer, wolf);
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !WerewolfSurvivalRules.preventDeathWithBadge(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(WerewolfSurvivalRules::livingDeathExperience);
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> WerewolfSurvivalRules.restrictCake(player, hit.getBlockPos())
                ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    private static void registerHunterEvents() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            HunterAbilityService.tickSnareAndPendingBursts(server);
            HunterCombatEvents.flushPendingVoidStrikes(server);
            HunterTrialManager.onServerTick(server);
            HunterAlphaTrialManager.onServerTick(server);
            VillageSiegeManager.onServerTick(server);
        });
        ServerEntityEvents.ENTITY_LOAD.register(HunterTrialManager::onMobReload);
        ServerEntityEvents.ENTITY_LOAD.register(VillageSiegeManager::onMobReload);
        ServerLivingEntityEvents.AFTER_DEATH.register(HunterTrialManager::onTrialMobDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register(VillageSiegeManager::onSiegeMobDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register(HunterCombatEvents::dropWolfFangs);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            HunterTrialManager.onLogout(player);
            HunterAlphaTrialManager.onPlayerLogout(player);
            VillageSiegeManager.onLogout(player);
            HunterAbilityService.onPlayerLogout(player);
            HunterCombatEvents.onPlayerLogout(player);
            HunterReputationService.onPlayerLogout(player);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            HunterTrialManager.onServerStopping(server);
            HunterAlphaTrialManager.onServerStopping(server);
            VillageSiegeManager.onServerStopping(server);
            HunterAbilityService.onServerStopping();
            AlphaIntimidationService.onServerStopping();
            HunterCombatEvents.onServerStopping();
            HunterCrossbowItem.onServerStopping();
            HunterEquipmentEvents.onServerStopping();
            HunterReputationService.onServerStopping();
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> player instanceof ServerPlayer serverPlayer
                ? VillageSiegeManager.onBellInteract(serverPlayer, hit.getBlockPos(), hand) : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                HunterReputationService.captureVillagerInteraction(serverPlayer, hand, entity);
            }
            return InteractionResult.PASS;
        });
    }

    public static void reloadHunterConfig(MinecraftServer server) {
        if (!HWConfig.isHunterSkillsEnabled()) HunterAbilityService.clearActiveEffects();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            HunterApi.get(player).ifPresent(data -> {
                data.clearLockedSkillBuffs();
                if (!data.hasSkill(HunterSkill.SILVER_SNARE)) HunterAbilityService.clearCasterSnares(player.getUUID());
                if (!data.hunterPathEnabled()) HunterReputationService.revokeHunterOffers(player);
                HunterEquipmentEvents.refreshEquippedGearAttributes(player);
                HunterNetwork.sync(player, data);
            });
        }
    }

    private FabricEvents() {}
}

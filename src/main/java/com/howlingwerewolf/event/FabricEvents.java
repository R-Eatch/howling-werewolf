package com.howlingwerewolf.event;

import com.howlingwerewolf.ability.BloodyBiteWound;
import com.howlingwerewolf.ability.WolfSpiritRegistry;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.trial.stage.StageTrialEncounters;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;

public final class FabricEvents {
    public static void register() {
        StageTrialEncounters.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            WerewolfCapabilityEvents.restoreAndSync(handler.player);
            WerewolfGuide.companions(handler.player);
        });
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> WerewolfFormService.fullMoonSleep(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WerewolfCapabilityEvents.logout(handler.player));
        var lifecyclePhase = ModRegistry.id("after_attachment_transfer");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, lifecyclePhase);
        ServerPlayerEvents.AFTER_RESPAWN.register(lifecyclePhase, (oldPlayer, player, alive) -> {
            WerewolfCapabilityEvents.copy(oldPlayer, player, alive);
            WerewolfCapabilityEvents.restoreAndSync(player);
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
                WerewolfCapabilityEvents.restoreAndSync(player));
        EntityTrackingEvents.START_TRACKING.register((entity, observer) -> {
            if (entity instanceof ServerPlayer target) {
                WerewolfApi.get(target).ifPresent(data ->
                        ModNetwork.sendToPlayer(observer, ModNetwork.createSyncPacket(target.getId(), data)));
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

    private FabricEvents() {}
}

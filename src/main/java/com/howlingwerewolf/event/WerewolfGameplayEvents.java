package com.howlingwerewolf.event;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfModelPose;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.ability.BloodyBiteAbility;
import com.howlingwerewolf.ability.MoonbloodSurgeAbility;
import com.howlingwerewolf.ability.PounceAbility;
import com.howlingwerewolf.ability.SeismicHowlAbility;
import com.howlingwerewolf.ability.WolfSpiritAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.form.WerewolfAttributeModifiers;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.form.WerewolfSurvivalRules;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfGameplayEvents {
    @SubscribeEvent
    public static void playerTickPre(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) WerewolfSurvivalRules.beginHungerTracking(player);
    }

    @SubscribeEvent
    public static void playerTickPost(PlayerTickEvent.Post event) {
        // Eye origins are cached by Entity. Refresh on pose changes on both logical sides;
        // Camera retains vanilla eye-height smoothing and collision dimensions stay unchanged.
        WerewolfApi.get(event.getEntity()).ifPresent(data -> {
            var player = event.getEntity();
            if (player.isAlive() && data.isTransformed() && data.getModelSet() == WerewolfModelSet.MODERN) {
                float eye = WerewolfModelPose.eyeHeight(data.getForm(), player.getPose(),
                        WerewolfModelPose.isBeastSprint(player, data));
                if (Math.abs(player.getEyeHeight() - eye) > 0.005F) player.refreshDimensions();
            }
        });
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            WerewolfFormService.processAwakeningAndMoon(player, data);
            MoonbloodSurgeAbility.tick(player, data);
            InstinctService.tick(player, data);
            WerewolfAttributeModifiers.refresh(player, data);
            WerewolfFormService.processFormRules(player, data);
            PounceAbility.tick(player, data);
            WerewolfSurvivalRules.processTotemExperience(player, data);
            WolfSpiritAbility.tick(player, data);
            com.howlingwerewolf.combat.AlphaIntimidationService.tick(player, data);
            if (data.hasDefeatedAlpha() && data.getLevel() >= 20 && player.tickCount % 20 == 0) {
                WerewolfGuide.lastAlpha(player);
            }
            WerewolfSurvivalRules.trackSafeGround(player, data);
        });
        WerewolfSurvivalRules.processVoidReturn(player);
        WerewolfSurvivalRules.finishHungerTracking(player);
    }

    public static void useAbility(ServerPlayer player, WerewolfAbility ability, int targetId) {
        if (ability == WerewolfAbility.SUMMON_WOLF_SPIRIT) WolfSpiritAbility.cast(player);
        else if (ability == WerewolfAbility.BLOODY_BITE) BloodyBiteAbility.cast(player, targetId);
        else if (ability == WerewolfAbility.MOONBLOOD_SURGE) MoonbloodSurgeAbility.cast(player);
        else if (ability == WerewolfAbility.SEISMIC_HOWL) SeismicHowlAbility.cast(player);
    }

    private WerewolfGameplayEvents() {}
}

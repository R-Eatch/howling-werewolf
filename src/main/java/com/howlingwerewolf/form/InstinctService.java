/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.form;

import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.combat.FeralAttack;
import com.howlingwerewolf.content.WerewolfDiet;
import com.howlingwerewolf.network.InstinctSyncPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class InstinctService {
    public static double gainMultiplier(ServerPlayer player, WerewolfData data) {
        return InstinctState.gainMultiplier(data.getLevel(), data.getEffectiveMaxLevel(), data.hasDefeatedAlpha(),
                HWServerConfig.GAIN.get(), FullMoonService.fullMoonNight(player));
    }

    public static boolean rejectSkill(ServerPlayer player, WerewolfData data) {
        if (!InstinctRules.blocksSkills(player, data)) return false;
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.instinct.skill_locked"), true);
        return true;
    }

    static boolean rejectForm(ServerPlayer player, WerewolfData data, boolean toHuman) {
        if (!InstinctRules.stage(player, data).blocksForm(toHuman, data.hasDefeatedAlpha())) return false;
        player.displayClientMessage(Component.translatable("message.howlingwerewolf.instinct.form_locked"), true);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event) {
        if (!(event.getAmount() > 0) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker == event.getEntity() || !HWServerConfig.ENABLE_INSTINCT.get()) return;
        if (attacker instanceof ServerPlayer player) {
            WerewolfApi.get(player).filter(WerewolfData::isTransformed)
                    .ifPresent(data -> data.instinct().combat(player.level().getGameTime()));
        }
        // Forge posts this event after mitigation and before applying the final health loss.
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getHealth() <= event.getAmount()) return;
        WerewolfApi.get(player).filter(WerewolfData::isTransformed).ifPresent(data -> {
            InstinctState state = data.instinct();
            if (state.hurt(player.level().getGameTime(), gainMultiplier(player, data), data.isBeastMode())) {
                changed(player, data);
            }
        });
    }

    @SubscribeEvent
    public static void eat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !HWServerConfig.ENABLE_INSTINCT.get()
                || !WerewolfDiet.isAllowedMeat(event.getItem())) return;
        WerewolfApi.get(player).filter(WerewolfData::isWerewolf).ifPresent(data -> {
            if (data.instinct().eat()) changed(player, data);
        });
    }

    /** Also called before sending full snapshots on login, death and forced form changes. */
    static boolean reconcile(ServerPlayer player, WerewolfData data) {
        InstinctState state = data.instinct();
        if (!data.isWerewolf() || !HWServerConfig.ENABLE_INSTINCT.get()) {
            if (state.empty()) return false;
            state.clear();
            return true;
        }
        return state.finishIfNeeded(player.level().getGameTime(), data.isTransformed());
    }

    public static void tick(ServerPlayer player, WerewolfData data) {
        if (!player.isAlive()) return;
        InstinctState state = data.instinct();
        if (reconcile(player, data)) {
            sync(player, data, false, true);
            return;
        }
        if (!data.isWerewolf() || !HWServerConfig.ENABLE_INSTINCT.get() || player.isSpectator()) return;
        long now = player.level().getGameTime();
        Stage stage = state.stageAt(now);
        if (stage.timed()) {
            if (player.tickCount % 20 == 0) haste(player, state);
            if (stage == Stage.FERAL) FeralAttack.tick(player, state);
        } else if (player.tickCount % 20 == 0 && (data.isTransformed() || state.value() > 0)) {
            if (state.second(now, gainMultiplier(player, data), data.isTransformed(), data.isBeastMode(),
                    player.getFoodData().getFoodLevel(),
                    player.getHealth() < player.getMaxHealth() * 0.30F)) changed(player, data);
        }
    }

    public static void setForTesting(ServerPlayer player, WerewolfData data, double amount) {
        InstinctState state = data.instinct();
        long now = player.level().getGameTime();
        Stage previous = state.stageAt(now);
        state.setForTesting(amount, now, data.isBeastMode());
        Stage current = state.stageAt(now);
        WerewolfPersistence.save(player, data);
        sync(player, data, previous != Stage.FERAL && current == Stage.FERAL, previous.timed() || current.timed());
    }

    // Natural changes cannot restart an active timer.
    private static void changed(ServerPlayer player, WerewolfData data) {
        Stage stage = data.instinct().stageAt(player.level().getGameTime());
        sync(player, data, stage == Stage.FERAL, stage.timed());
    }

    private static void sync(ServerPlayer player, WerewolfData data, boolean howl, boolean updateObservers) {
        InstinctState state = data.instinct();
        WerewolfAttributeModifiers.refreshBonuses(player, data);
        if (state.activeAt(player.level().getGameTime())) haste(player, state);
        InstinctSyncPacket.send(player, state, howl, updateObservers);
    }

    private static void haste(ServerPlayer player, InstinctState state) {
        int ticks = (int) Math.min(22, state.end() - player.level().getGameTime());
        if (ticks > 0) com.howlingwerewolf.identity.SkillEffects.add(player, com.howlingwerewolf.identity.SkillEffects.Path.WOLF, new MobEffectInstance(
                MobEffects.DIG_SPEED, ticks, 2, true, false, false));
    }

    private InstinctService() {}
}

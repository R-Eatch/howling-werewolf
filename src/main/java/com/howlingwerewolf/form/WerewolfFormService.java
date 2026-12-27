package com.howlingwerewolf.form;

import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.WerewolfModelPose;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.ability.WolfSpiritAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfFormService {
    private static final int BEAST_TRANSITION_HUNGER_TICKS = 20 * 60;
    private static final int HUMAN_TO_WEREWOLF_STRENGTH_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_WEAKNESS_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_SLOWNESS_TICKS = 20 * 30;
    private static final int WEREWOLF_TO_HUMAN_MINING_FATIGUE_TICKS = 20 * 15;
    private static final int NIGHT_VISION_DURATION_TICKS = 20 * 20;
    private static final int NIGHT_VISION_REFRESH_INTERVAL_TICKS = 20 * 3;

    private static final Set<UUID> AUTOMATIC_NIGHT_VISION = new HashSet<>();

    private enum Presentation { VISUAL, HUMAN, NATURAL, AWAKEN, BEAST, QUADRUPED }

    private static void transition(ServerPlayer player, WerewolfData data, Runnable mutation,
                                   Presentation presentation, Runnable feedback) {
        WerewolfForm previous = data.getForm();
        mutation.run();
        completeTransition(player, data, previous, presentation, feedback);
    }

    private static void completeTransition(ServerPlayer player, WerewolfData data, WerewolfForm previous,
                                           Presentation presentation, Runnable feedback) {
        boolean changed = previous != data.getForm();
        if (presentation == Presentation.BEAST || presentation == Presentation.QUADRUPED) {
            WerewolfSurvivalRules.enforceFormEquipmentRules(player, data);
        }
        // The Post tick refreshes attributes after the Moonblood crash.
        refreshFormState(player, data, presentation != Presentation.NATURAL);

        // The awaken command also renews its original burst when the player is already transformed.
        if (changed || presentation == Presentation.AWAKEN) {
            switch (presentation) {
                case HUMAN, NATURAL, AWAKEN -> {
                    applyHumanWerewolfTransitionEffects(player, data, data.isTransformed());
                    playTransformation(player, data.isTransformed());
                }
                case BEAST -> playBeastTransformation(player, data.isBeastMode());
                case QUADRUPED -> playQuadrupedTransformation(player, data.isQuadrupedMode());
            }
            if (changed) showTransformation(player, previous, data);
        }
        if (feedback != null) feedback.run();
        ModNetwork.sync(player, data);
    }

    private static void refreshFormState(ServerPlayer player, WerewolfData data, boolean refreshAttributes) {
        if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.NIGHT_VISION) || !data.isNightVisionEnabled()) {
            clearAutomaticNightVision(player);
        }
        if (!data.isTransformed()) {
            data.setMoonForced(false);
            WolfSpiritAbility.removeSpiritWolves(player, data);
        }
        InstinctService.reconcile(player, data);
        if (refreshAttributes) WerewolfAttributeModifiers.refresh(player, data);
        player.refreshDimensions();
    }

    public static void requestTransform(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf()) return;
            if (data.isMoonForced() && data.isTransformed()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moon_forced").withStyle(ChatFormatting.RED));
                return;
            }
            boolean transforming = !data.isTransformed();
            if (InstinctService.rejectForm(player, data, !transforming)) return;
            transition(player, data, () -> {
                data.setMoonForced(false);
                data.setTransformed(transforming);
            }, Presentation.HUMAN,
                    () -> player.sendSystemMessage(Component.translatable(transforming
                            ? "message.howlingwerewolf.werewolf_on" : "message.howlingwerewolf.human_on")
                            .withStyle(transforming ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY)));
        });
    }

    private static boolean enforceBeastSetting(ServerPlayer player, WerewolfData data) {
        if (!data.isBeastMode() || HWServerConfig.ENABLE_BEAST_FORM.get()) return false;
        data.setBeastMode(false);
        data.instinct().finishIfNeeded(player.level().getGameTime(), false);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.beast_disabled")
                .withStyle(ChatFormatting.GRAY));
        return true;
    }

    public static void toggleBeastMode(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed()) return;
            if (!data.isBeastMode() && !HWServerConfig.ENABLE_BEAST_FORM.get()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.beast_disabled")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            if (!data.hasDefeatedAlpha()) {
                player.sendSystemMessage(Component.translatable("message.howlingwerewolf.beast_locked").withStyle(ChatFormatting.DARK_RED));
                return;
            }
            if (InstinctService.rejectForm(player, data, false)) return;
            boolean entering = !data.isBeastMode();
            transition(player, data, () -> data.setBeastMode(entering), Presentation.BEAST, () -> {
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, BEAST_TRANSITION_HUNGER_TICKS, 0));
                player.sendSystemMessage(Component.translatable(entering
                                ? "message.howlingwerewolf.beast_on" : "message.howlingwerewolf.beast_off")
                        .withStyle(entering ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY));
                if (entering) WerewolfGuide.firstBeastTransformation(player);
            });
        });
    }

    public static void toggleQuadrupedMode(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed() || !data.hasAbility(WerewolfAbility.QUADRUPED_FORM)) return;
            if (InstinctService.rejectForm(player, data, false)) return;
            boolean entering = !data.isQuadrupedMode();
            transition(player, data, () -> data.setQuadrupedMode(entering), Presentation.QUADRUPED,
                    () -> player.sendSystemMessage(Component.translatable(entering
                                    ? "message.howlingwerewolf.quadruped_on" : "message.howlingwerewolf.quadruped_off")
                            .withStyle(entering ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY)));
        });
    }

    public static void toggleNightVision(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.hasAbility(WerewolfAbility.NIGHT_VISION)) return;
            boolean enabled = !data.isNightVisionEnabled();
            data.setNightVisionEnabled(enabled);
            if (!enabled) clearAutomaticNightVision(player);
            player.sendSystemMessage(Component.translatable(enabled
                    ? "message.howlingwerewolf.night_vision_on" : "message.howlingwerewolf.night_vision_off"));
            ModNetwork.sync(player, data);
        });
    }

    public static void processAwakeningAndMoon(ServerPlayer player, WerewolfData data) {
        if (enforceBeastSetting(player, data)) {
            completeTransition(player, data, WerewolfForm.BEAST, Presentation.VISUAL, null);
        }
        ServerLevel overworld = player.level().getServer().overworld();
        long absoluteDayTime = overworld.getOverworldClockTime();
        boolean night = FullMoonService.night(absoluteDayTime);
        boolean inOverworld = player.level().dimension() == Level.OVERWORLD;
        boolean fullMoon = FullMoonService.fullMoonNight(player);

        if (data.isInfected() && !HunterApi.hasOath(player) && night && data.getAwakeningDayTime() >= 0L && absoluteDayTime >= data.getAwakeningDayTime()) {
            transition(player, data, () -> {
                data.setInfected(false);
                data.setWerewolf(true);
                data.setTransformed(true);
                data.setMoonForced(fullMoon);
            }, Presentation.NATURAL,
                    () -> player.sendSystemMessage(Component.translatable("message.howlingwerewolf.awakened").withStyle(ChatFormatting.DARK_PURPLE)));
        }

        if (!data.isWerewolf() || player.tickCount % 20 != 0) return;
        if (!inOverworld) {
            // Dimension travel releases the lunar lock while retaining the current form.
            if (data.isMoonForced()) setMoonLock(player, data, false);
            return;
        }
        if (fullMoon) WerewolfGuide.firstFullMoon(player);
        if (fullMoon && !data.isTransformed()) {
            transition(player, data, () -> {
                data.setTransformed(true);
                data.setMoonForced(true);
            }, Presentation.NATURAL,
                    () -> player.sendSystemMessage(Component.translatable("message.howlingwerewolf.full_moon").withStyle(ChatFormatting.RED)));
        } else if (fullMoon && !data.isMoonForced()) {
            setMoonLock(player, data, true);
        } else if (!fullMoon && data.isMoonForced()) {
            transition(player, data, () -> {
                data.setMoonForced(false);
                data.setTransformed(false);
            }, Presentation.NATURAL,
                    () -> player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moon_sets").withStyle(ChatFormatting.GRAY)));
        }
    }

    private static void setMoonLock(ServerPlayer player, WerewolfData data, boolean locked) {
        data.setMoonForced(locked);
        ModNetwork.sync(player, data);
    }

    public static void infect(ServerPlayer player, WerewolfData data) {
        infect(player, data, () -> WerewolfGuide.infection(player));
    }

    public static void infectFromBite(ServerPlayer player, WerewolfData data) {
        infect(player, data, () -> {
            WerewolfGuide.infection(player);
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0));
            ModSounds.notifyPlayer(player, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.0F);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.infected").withStyle(ChatFormatting.LIGHT_PURPLE));
        });
    }

    private static void infect(ServerPlayer player, WerewolfData data, Runnable feedback) {
        if (HunterApi.hasOath(player)) return;
        transition(player, data, () -> {
            data.setWerewolf(false);
            data.setTransformed(false);
            data.setMoonForced(false);
            data.setInfected(true);
            data.setAwakeningDayTime(calculateNextNight(player.level().getServer().overworld().getOverworldClockTime()));
        }, Presentation.VISUAL, feedback);
    }

    public static void awaken(ServerPlayer player, WerewolfData data) {
        awaken(player, data, false);
    }

    public static void awakenFromPotion(ServerPlayer player, WerewolfData data) {
        awaken(player, data, true);
    }

    private static void awaken(ServerPlayer player, WerewolfData data, boolean reset) {
        if (HunterApi.hasOath(player)) return;
        transition(player, data, () -> {
            if (reset) {
                WolfSpiritAbility.removeSpiritWolves(player, data);
                data.reset();
            }
            prepareWerewolf(data);
            data.setTransformed(true);
            data.setMoonForced(false);
        }, Presentation.AWAKEN, () -> WerewolfGuide.infection(player));
    }

    public static void resetAll(ServerPlayer player, WerewolfData data) {
        transition(player, data, () -> {
            WolfSpiritAbility.removeSpiritWolves(player, data);
            data.reset();
        }, Presentation.VISUAL, null);
    }

    public static void resetProgression(ServerPlayer player, WerewolfData data) {
        if (!data.canResetProgression()) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.reset_unavailable").withStyle(ChatFormatting.RED));
            return;
        }
        WerewolfForm previous = data.getForm();
        WolfSpiritAbility.removeSpiritWolves(player, data);
        if (!data.resetProgressionWithLevelCost()) return;
        completeTransition(player, data, previous, Presentation.VISUAL, null);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.reset_success",
                data.getLevel(), data.getAvailableSkillPoints(), data.getAvailableTreePoints()).withStyle(ChatFormatting.GREEN));
    }

    public static void setTransformed(ServerPlayer player, WerewolfData data, boolean transformed) {
        if (transformed && HunterApi.hasOath(player)) return;
        transition(player, data, () -> {
            if (transformed) prepareWerewolf(data);
            data.setTransformed(transformed);
            data.setMoonForced(false);
        }, Presentation.VISUAL, null);
    }

    public static void setMoonForced(ServerPlayer player, WerewolfData data, boolean forced) {
        if (forced && HunterApi.hasOath(player)) return;
        transition(player, data, () -> {
            if (forced) {
                prepareWerewolf(data);
                data.setTransformed(true);
            }
            data.setMoonForced(forced);
        }, Presentation.VISUAL, null);
    }

    public static void editProgression(ServerPlayer player, WerewolfData data, boolean grantBloodline,
                                       Consumer<WerewolfData> edit) {
        if (grantBloodline && HunterApi.hasOath(player)) return;
        transition(player, data, () -> {
            if (grantBloodline) prepareWerewolf(data);
            edit.accept(data);
        }, Presentation.VISUAL, null);
    }

    private static void prepareWerewolf(WerewolfData data) {
        data.setInfected(false);
        data.setAwakeningDayTime(-1L);
        data.setWerewolf(true);
    }

    public static void prepareAfterDeath(Player replacement, WerewolfData data) {
        data.prepareAfterDeath();
        if (replacement instanceof ServerPlayer player) {
            WerewolfSurvivalRules.clearTransientTracking(player);
            // PlayerRespawnEvent publishes the replacement's snapshot once the player is registered.
            refreshFormState(player, data, false);
        } else {
            data.getSpiritWolfIds().clear();
            data.setWolfSpiritExpireTime(0L);
            replacement.refreshDimensions();
        }
    }

    public static void restoreAndSync(ServerPlayer player, WerewolfData data) {
        WerewolfPersistence.recoverIfFresh(player, data);
        enforceBeastSetting(player, data);
        if (player.level().dimension() != Level.OVERWORLD) data.setMoonForced(false);
        refreshFormState(player, data, true);
        ModNetwork.sync(player, data);
    }

    public static void processFormRules(ServerPlayer player, WerewolfData data) {
        if (!data.isTransformed()) {
            clearAutomaticNightVision(player);
            WolfSpiritAbility.removeSpiritWolves(player, data);
            return;
        }
        if (player.tickCount % 50 == 0) {
            int regeneration = data.getTreeSkillRank(WerewolfTreeSkill.REGENERATION);
            float healing = regeneration * 0.5F;
            healing += FullMoonService.extraHealing(player, data);
            if (healing > 0 && player.getHealth() < player.getMaxHealth()) player.heal(healing);
        }
        if (player.tickCount % NIGHT_VISION_REFRESH_INTERVAL_TICKS == 0) {
            if (data.hasAbility(WerewolfAbility.NIGHT_VISION) && data.isNightVisionEnabled()) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
                        NIGHT_VISION_DURATION_TICKS, 0, true, false, false));
                AUTOMATIC_NIGHT_VISION.add(player.getUUID());
            } else {
                clearAutomaticNightVision(player);
            }
        }
        removeResistedEffects(player, data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE));
        if (data.hasAbility(WerewolfAbility.EMPTY_CLAW_SLOT)) WerewolfSurvivalRules.enforceEmptyClawSlot(player, data.getClawHotbarSlot());
        WerewolfSurvivalRules.enforceFormEquipmentRules(player, data);
    }

    private static boolean isFullMoon(ServerLevel level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.MOON_PHASE) == MoonPhase.FULL_MOON;
    }

    /**
     * Optional full-moon rule. Beds work from tick 12542 but the moon forces the change only at 13000,
     * so the whole bloodline is held from dusk; otherwise sleeping just before the change skips the night.
     */
    @SubscribeEvent
    public static void fullMoonSleep(CanPlayerSleepEvent event) {
        // Only when vanilla would let the player sleep; its own reasons (day, monsters) keep their messages.
        ServerPlayer player = event.getEntity();
        if (event.getProblem() != null || !FullMoonService.blocksSleep(player.level())) return;
        if (!WerewolfApi.get(player).map(WerewolfData::isWerewolf).orElse(false)) return;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.full_moon_no_sleep")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }

    @SubscribeEvent
    public static void formSize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player)) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (data.isTransformed() && data.isBeastMode()) {
                boolean crouching = event.getPose() == Pose.CROUCHING;
                // Keep a small clearance inside exact 1x3 (or crouched 1x2) block openings.
                // A hitbox equal to the opening leaves no tolerance for centering or collision math.
                event.setNewSize(EntityDimensions.scalable(0.95F, crouching ? 1.95F : 2.95F)
                        .withEyeHeight(data.getModelSet() == WerewolfModelSet.MODERN
                                ? WerewolfModelPose.eyeHeight(data.getForm(), event.getPose(),
                                WerewolfModelPose.isBeastSprint(player, data)) : crouching ? 1.8F : 2.7F));
            } else if (data.isTransformed() && data.isQuadrupedMode()) {
                event.setNewSize(EntityDimensions.scalable(0.6F, 0.85F).withEyeHeight(data.getModelSet() == WerewolfModelSet.MODERN
                                ? WerewolfModelPose.eyeHeight(data.getForm(), event.getPose(), false) : 0.68F));
            }
        });
    }

    static void clearAutomaticNightVision(ServerPlayer player) {
        if (!AUTOMATIC_NIGHT_VISION.remove(player.getUUID())) return;
        MobEffectInstance effect = player.getEffect(MobEffects.NIGHT_VISION);
        if (effect != null && effect.getAmplifier() == 0 && effect.getDuration() <= NIGHT_VISION_DURATION_TICKS
                && effect.isAmbient() && !effect.isVisible() && !effect.showIcon()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static long calculateNextNight(long dayTime) {
        long timeOfDay = Math.floorMod(dayTime, 24000L);
        return timeOfDay < 13000L ? dayTime + (13000L - timeOfDay)
                : dayTime + (24000L - timeOfDay) + 13000L;
    }

    public static void removeResistedEffects(LivingEntity player, int rank) {
        if (rank >= 1) player.removeEffect(MobEffects.WEAKNESS);
        if (rank >= 2) player.removeEffect(MobEffects.POISON);
        if (rank >= 3) player.removeEffect(MobEffects.SLOWNESS);
        if (rank >= 4) {
            player.removeEffect(MobEffects.MINING_FATIGUE);
            player.removeEffect(MobEffects.BLINDNESS);
        }
        if (rank >= 5) {
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.DARKNESS);
        }
    }

    private static void applyHumanWerewolfTransitionEffects(ServerPlayer player, WerewolfData data,
                                                             boolean enteringWerewolfForm) {
        if (enteringWerewolfForm) {
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH,
                    HUMAN_TO_WEREWOLF_STRENGTH_TICKS, 0));
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                WEREWOLF_TO_HUMAN_WEAKNESS_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,
                WEREWOLF_TO_HUMAN_SLOWNESS_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,
                WEREWOLF_TO_HUMAN_MINING_FATIGUE_TICKS, 0));
        int resistance = data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE);
        if (resistance >= 1) player.removeEffect(MobEffects.WEAKNESS);
        if (resistance >= 3) player.removeEffect(MobEffects.SLOWNESS);
        if (resistance >= 4) player.removeEffect(MobEffects.MINING_FATIGUE);
    }

    private static void playBeastTransformation(ServerPlayer player, boolean enteringBeastForm) {
        ServerLevel level = player.level();
        if (enteringBeastForm) {
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().growlSound().value(),
                    SoundSource.PLAYERS, 1.35F, 0.55F);
            level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR,
                    SoundSource.PLAYERS, 0.95F, 0.72F);
        } else {
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().whineSound().value(),
                    SoundSource.PLAYERS, 1.0F, 0.82F);
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().ambientSound().value(),
                    SoundSource.PLAYERS, 0.75F, 0.92F);
        }
    }

    private static void playQuadrupedTransformation(ServerPlayer player, boolean enteringQuadrupedForm) {
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), enteringQuadrupedForm
                        ? ModSounds.classicWolfSounds().growlSound().value() : ModSounds.classicWolfSounds().ambientSound().value(),
                SoundSource.PLAYERS, 1.0F, enteringQuadrupedForm ? 0.78F : 0.96F);
    }

    private static void showTransformation(ServerPlayer player, WerewolfForm previous, WerewolfData data) {
        ModNetwork.showSkill(player, new SkillVisualPacket.Transform(player.position(), previous, data.getForm(),
                previous == WerewolfForm.HUMAN && data.isMoonForced() ? SkillVisualPacket.TransformCause.FULL_MOON
                        : SkillVisualPacket.TransformCause.VOLUNTARY));
    }

    private static void playTransformation(ServerPlayer player, boolean transforming) {
        ServerLevel level = player.level();
        if (transforming) {
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().growlSound().value(),
                    SoundSource.PLAYERS, 1.25F, 0.72F);
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().ambientSound().value(),
                    SoundSource.PLAYERS, 1.0F, 0.58F);
        } else {
            level.playSound(null, player.blockPosition(), ModSounds.classicWolfSounds().whineSound().value(),
                    SoundSource.PLAYERS, 0.9F, 1.08F);
        }
    }

    private WerewolfFormService() {}
}

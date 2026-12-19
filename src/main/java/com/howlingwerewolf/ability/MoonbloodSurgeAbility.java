package com.howlingwerewolf.ability;

import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import com.howlingwerewolf.event.WerewolfGuide;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

public final class MoonbloodSurgeAbility {
    private static final int MOONBLOOD_REGENERATION_TICKS = 20 * 45;
    private static final int MOONBLOOD_ABSORPTION_TICKS = 20 * 60;
    private static final int MOONBLOOD_RESISTANCE_I_TICKS = 20 * 60;
    private static final int MOONBLOOD_RESISTANCE_II_TICKS = 20 * 25;
    public static final int MOONBLOOD_RESISTANCE_III_TICKS = 20 * 10;
    public static final int MOONBLOOD_SURGE_TICKS = 20 * 90;
    public static final int MOONBLOOD_CRASH_TICKS = 20 * 60;
    private static final int MOONBLOOD_COOLDOWN_TICKS = 20 * 60 * 4;
    private static final double MOONBLOOD_COMPANION_RADIUS = 16.0D;

    public static void cast(ServerPlayer player) {
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isTransformed() || !data.hasAbility(WerewolfAbility.MOONBLOOD_SURGE)) return;
            if (InstinctService.rejectSkill(player, data)) return;
            long gameTime = player.serverLevel().getGameTime();
            if (!data.isNoCooldown() && gameTime < data.getMoonbloodSurgeCooldownEnd()) {
                long seconds = (data.getMoonbloodSurgeCooldownEnd() - gameTime + 19L) / 20L;
                player.sendSystemMessage(Component.translatable(
                                "message.howlingwerewolf.moonblood_cooldown", seconds)
                        .withStyle(ChatFormatting.GRAY));
                return;
            }

            applySurge(player, 0);
            data.setMoonbloodCrashVisualEnd(0L);
            data.setMoonbloodCrashTime(gameTime + MOONBLOOD_SURGE_TICKS);
            data.setMoonbloodSurgeCooldownEnd(gameTime + FullMoonService.cooldown(player, data, MOONBLOOD_COOLDOWN_TICKS));
            ServerLevel level = player.serverLevel();
            ModNetwork.showSkill(player, new SkillVisualPacket.MoonbloodBurst(player.position()));
            // The surge also reaches the caster's own recruited companions nearby, crash included.
            // 月血沸腾同时作用于附近属于施放者的已招募随从，结束后的虚脱也一样。
            for (WerewolfCompanionEntity companion : level.getEntitiesOfClass(WerewolfCompanionEntity.class,
                    player.getBoundingBox().inflate(MOONBLOOD_COMPANION_RADIUS), companion -> companion.isAlive()
                            && companion.isRecruited() && companion.record() != null
                            && companion.record().belongsTo(player.getUUID())
                            && companion.distanceToSqr(player) <= MOONBLOOD_COMPANION_RADIUS * MOONBLOOD_COMPANION_RADIUS)) {
                if (companion.startMoonblood(gameTime)) {
                    ModNetwork.showSkill(player, companion, new SkillVisualPacket.MoonbloodResonance(
                            player.position().add(0, player.getBbHeight() * 0.56, 0),
                            companion.position().add(0, companion.getBbHeight() * 0.56, 0), companion.position()));
                }
            }
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.PLAYERS, 1.35F, 0.72F);
            // Keep the howl peak aligned with the fixed client animation and shatter cue.
            float howlPitch = 1.0F;
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.MOONBLOOD_HOWL.get(),
                    SoundSource.PLAYERS, 2.2F, howlPitch);
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moonblood_on")
                    .withStyle(ChatFormatting.DARK_RED));
            WerewolfGuide.howlingWerewolf(player);
            ModNetwork.sync(player, data);
        });
    }

    /** Apply the remaining part of the original surge, including the current resistance stage. */
    public static void applySurge(LivingEntity target, int elapsedTicks) {
        addRemainingEffect(target, MobEffects.REGENERATION, MOONBLOOD_REGENERATION_TICKS - elapsedTicks, 2);
        addRemainingEffect(target, MobEffects.ABSORPTION, MOONBLOOD_ABSORPTION_TICKS - elapsedTicks, 3);
        // Add the resistance stages from weakest/longest to strongest/shortest. Vanilla's
        // hidden-effect chain counts all durations down together, yielding 10s III, 15s II,
        // then 35s I without custom timers. / 从弱到强叠加隐藏效果，得到 10 秒 III、
        // 15 秒 II、35 秒 I 的连续递减抗性。
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_I_TICKS - elapsedTicks, 0);
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_II_TICKS - elapsedTicks, 1);
        addRemainingEffect(target, MobEffects.DAMAGE_RESISTANCE, MOONBLOOD_RESISTANCE_III_TICKS - elapsedTicks, 2);
        int remaining = MOONBLOOD_SURGE_TICKS - elapsedTicks;
        addRemainingEffect(target, MobEffects.DAMAGE_BOOST, remaining, 1);
        addRemainingEffect(target, MobEffects.MOVEMENT_SPEED, remaining, 1);
        addRemainingEffect(target, MobEffects.JUMP, remaining, 0);
        addRemainingEffect(target, MobEffects.FIRE_RESISTANCE, remaining, 0);
    }

    private static void addRemainingEffect(LivingEntity target, net.minecraft.core.Holder<MobEffect> effect, int duration, int amplifier) {
        if (duration > 0) target.addEffect(new MobEffectInstance(effect, duration, amplifier));
    }

    /** The crash after a surge; the caster's Resistance rank still clears the penalties it resists. */
    public static void applyCrash(LivingEntity target, int resistanceRank, int remainingTicks) {
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, remainingTicks, 1));
        target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, remainingTicks, 2));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, remainingTicks, 0));
        WerewolfFormService.removeResistedEffects(target, resistanceRank);
        if (remainingTicks == MOONBLOOD_CRASH_TICKS && target.level() instanceof ServerLevel) {
            ModNetwork.showSkill(target, new SkillVisualPacket.MoonbloodCrash(target.position(), target.getBbHeight()));
        }
    }

    public static void tick(ServerPlayer player, WerewolfData data) {
        long crashTime = data.getMoonbloodCrashTime();
        if (crashTime <= 0L || player.serverLevel().getGameTime() < crashTime) return;
        data.setMoonbloodCrashTime(0L);
        data.setMoonbloodCrashVisualEnd(player.serverLevel().getGameTime() + MOONBLOOD_CRASH_TICKS);
        applyCrash(player, data.getTreeSkillRank(WerewolfTreeSkill.RESISTANCE), MOONBLOOD_CRASH_TICKS);
        player.playNotifySound(SoundEvents.WOLF_WHINE, SoundSource.PLAYERS, 1.0F, 0.65F);
        player.sendSystemMessage(Component.translatable("message.howlingwerewolf.moonblood_crash")
                .withStyle(ChatFormatting.DARK_GRAY));
        ModNetwork.sync(player, data);
    }

    private MoonbloodSurgeAbility() {}
}

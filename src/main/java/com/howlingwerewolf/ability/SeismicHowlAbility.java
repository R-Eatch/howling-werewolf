/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.ability;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.form.FullMoonService;
import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.network.SkillVisualPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class SeismicHowlAbility {
    public static final int COOLDOWN = 20 * 20;

    public record Pulse(double radius, double strength) {}
    private static final Pulse WOLF = new Pulse(6, 1.15);
    private static final Pulse QUADRUPED = new Pulse(5, 0.85);
    private static final Pulse BEAST = new Pulse(8, 1.55);

    public static Pulse pulse(WerewolfForm form) {
        return switch (form) {
            case QUADRUPED -> QUADRUPED;
            case WEREWOLF -> WOLF;
            case BEAST -> BEAST;
            case HUMAN -> throw new IllegalArgumentException("Human form cannot howl");
        };
    }

    public static void cast(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        WerewolfApi.get(player).ifPresent(data -> {
            if (!data.isWerewolf() || !data.isTransformed() || !data.hasAbility(WerewolfAbility.SEISMIC_HOWL)
                    || InstinctService.rejectSkill(player, data)) return;
            var level = player.level();
            long now = level.getGameTime();
            long remaining = data.getSeismicHowlCooldownEnd() - now;
            if (!data.isNoCooldown() && remaining > 0) {
                player.sendOverlayMessage(Component.translatable("message.howlingwerewolf.howl_cooldown",
                        (remaining + 19L) / 20L));
                return;
            }
            WerewolfForm form = data.getForm();
            Pulse pulse = pulse(form);
            data.setSeismicHowlCooldownEnd(now + FullMoonService.cooldown(player, data, COOLDOWN));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.howl(form),
                    SoundSource.PLAYERS, 1.35F, 1.0F);
            ModNetwork.showSkill(player, new SkillVisualPacket.SeismicHowl(player.position(), form,
                    player.getEyeHeight(), (float) pulse.radius()));
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(pulse.radius()), t -> AreaSkillTargets.eligible(player, t))) {
                if (target.distanceToSqr(player) > pulse.radius() * pulse.radius()
                        || target instanceof Player && !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PVP)
                        || !player.hasLineOfSight(target)) continue;
                Vec3 away = target.position().subtract(player.position());
                if (away.horizontalDistanceSqr() < 1.0E-6) away = Vec3.directionFromRotation(0, player.getYRot());
                Vec3 before = target.getDeltaMovement();
                target.knockback(pulse.strength(), -away.x, -away.z, player.damageSources().playerAttack(player), 0.0F);
                // No damage event to synchronize player velocity. Respect knockback resistance and canceled hits.
                if (target instanceof ServerPlayer && !before.equals(target.getDeltaMovement())) target.syncVelocity = true;
            }
            ModNetwork.sync(player, data);
        });
    }

    private SeismicHowlAbility() {}
}

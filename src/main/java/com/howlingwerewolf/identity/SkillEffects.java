/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.identity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.EffectCure;

import java.util.List;

/** Mark the specific vanilla effect layer supplied by HW, including hidden resistance stages. */
public final class SkillEffects {
    public enum Path {
        WOLF("wolf"), HUNTER("hunter");
        private final EffectCure cure;
        Path(String id) { cure = EffectCure.get("howlingwerewolf:leave_" + id); }
    }

    public interface Chain {
        MobEffectInstance howlingwerewolf$without(EffectCure cure);
    }

    private SkillEffects() {}

    public static void add(LivingEntity target, Path path, MobEffectInstance effect) {
        if (target instanceof ServerPlayer) effect.getCures().add(path.cure);
        target.addEffect(effect);
    }

    public static void inheritOwner(MobEffectInstance active, MobEffectInstance incoming) {
        // Vanilla copies the previous layer before upgrading but does not copy its new cures on update.
        if (active == incoming || active.getAmplifier() != incoming.getAmplifier()
                || active.getDuration() != incoming.getDuration()) return;
        for (Path path : Path.values()) {
            if (incoming.getCures().contains(path.cure)) active.getCures().add(path.cure);
            else active.getCures().remove(path.cure);
        }
    }

    public static void clear(ServerPlayer player, Path path) {
        for (var active : List.copyOf(player.getActiveEffects())) {
            if (!(active instanceof Chain chain)) continue;
            var remaining = chain.howlingwerewolf$without(path.cure);
            if (remaining != active && player.removeEffect(active.getEffect()) && remaining != null) {
                player.addEffect(remaining);
            }
        }
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.identity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Mark the specific vanilla effect layer supplied by HW, including hidden resistance stages.
 * Uses a loader-agnostic mixin tag persisted with the effect instead of platform-specific cures.
 */
public final class SkillEffects {
    public static final byte NONE = 0;

    public enum Path {
        WOLF((byte) 1),
        HUNTER((byte) 2);

        private final byte code;

        Path(byte code) {
            this.code = code;
        }

        public byte code() {
            return code;
        }
    }

    public interface Chain {
        MobEffectInstance howlingwerewolf$hidden();
        byte howlingwerewolf$path();
        void howlingwerewolf$setPath(byte path);
        MobEffectInstance howlingwerewolf$without(byte path);
    }

    private SkillEffects() {}

    public static byte sanitizeCode(byte raw) {
        return raw == Path.WOLF.code || raw == Path.HUNTER.code ? raw : NONE;
    }

    public static void add(LivingEntity target, Path path, MobEffectInstance effect) {
        if (target instanceof ServerPlayer && effect instanceof Chain chain) {
            chain.howlingwerewolf$setPath(path.code);
        }
        target.addEffect(effect);
    }

    public static void inheritOwner(MobEffectInstance active, MobEffectInstance incoming) {
        // Vanilla copies the previous layer before upgrading; mirror the winning layer's path tag.
        if (active == incoming || active.getAmplifier() != incoming.getAmplifier()
                || active.getDuration() != incoming.getDuration()) return;
        if (active instanceof Chain activeChain && incoming instanceof Chain incomingChain) {
            activeChain.howlingwerewolf$setPath(incomingChain.howlingwerewolf$path());
        }
    }

    public static void clear(ServerPlayer player, Path path) {
        for (var active : List.copyOf(player.getActiveEffects())) {
            if (!(active instanceof Chain chain)) continue;
            var remaining = chain.howlingwerewolf$without(path.code);
            if (remaining != active && player.removeEffect(active.getEffect()) && remaining != null) {
                player.addEffect(remaining);
            }
        }
    }
}

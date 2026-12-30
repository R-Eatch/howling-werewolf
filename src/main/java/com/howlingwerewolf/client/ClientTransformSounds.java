/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.HWClientConfig;
import com.howlingwerewolf.content.ModSounds;
import com.howlingwerewolf.network.SkillVisualPacket.Transform;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import com.howlingwerewolf.network.SkillVisualPacket.ShiftSound;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Each listener chooses one mix for the same server-authorized transition. */
final class ClientTransformSounds {
    static void play(ClientLevel level, Transform change) {
        Vec3 pos = change.feet();
        if (HWClientConfig.classicTransformSounds()) {
            switch (change.sound()) {
                case WOLF_IN -> {
                    play(level, pos, ModSounds.classicWolfSounds().growlSound().value(), 1.25F, 0.72F);
                    play(level, pos, ModSounds.classicWolfSounds().ambientSound().value(), 1.0F, 0.58F);
                }
                case WOLF_OUT -> play(level, pos, ModSounds.classicWolfSounds().whineSound().value(), 0.9F, 1.08F);
                case QUAD_IN -> play(level, pos, ModSounds.classicWolfSounds().growlSound().value(), 1.0F, 0.78F);
                case QUAD_OUT -> play(level, pos, ModSounds.classicWolfSounds().ambientSound().value(), 1.0F, 0.96F);
                case BEAST_IN -> {
                    play(level, pos, ModSounds.classicWolfSounds().growlSound().value(), 1.35F, 0.55F);
                    play(level, pos, SoundEvents.RAVAGER_ROAR, 0.95F, 0.72F);
                }
                case BEAST_OUT -> {
                    play(level, pos, ModSounds.classicWolfSounds().whineSound().value(), 1.0F, 0.82F);
                    play(level, pos, ModSounds.classicWolfSounds().ambientSound().value(), 0.75F, 0.92F);
                }
                case SILENT -> {}
            }
            return;
        }
        var sound = switch (change.sound()) {
            case WOLF_IN -> ModSounds.WOLF_IN;
            case WOLF_OUT -> ModSounds.WOLF_OUT;
            case QUAD_IN -> ModSounds.QUAD_IN;
            case QUAD_OUT -> ModSounds.QUAD_OUT;
            case BEAST_IN -> ModSounds.BEAST_IN;
            case BEAST_OUT -> ModSounds.BEAST_OUT;
            case SILENT -> null;
        };
        if (sound != null) play(level, pos, sound.get(), 1.0F, 1.0F);
    }

    /** Quiet contact sounds fill the gap between the short entrance cue and the final breath. */
    static void cinematic(ClientLevel level, Entity body, Transform change, CinematicTransform movie, int age) {
        if (change.sound() == ShiftSound.SILENT || body.isSilent()) return;
        Vec3 feet = body.position();
        boolean stamp = !movie.rising() && (age == Math.round(movie.impact * 0.54F)
                || age == Math.round(movie.impact * 0.84F));
        if ((stamp || age == movie.impact) && body.onGround()) {
            BlockPos pos = body.getOnPos();
            var block = level.getBlockState(pos);
            if (!block.isAir()) {
                var sound = block.getSoundType(level, pos, body);
                play(level, feet, stamp ? sound.getStepSound() : sound.getFallSound(),
                        stamp ? 0.28F : 0.72F, movie.heavy() ? 0.64F : 0.83F);
            }
        }
        if (age == movie.handoff && !movie.shedding())
            play(level, feet, ModSounds.classicWolfSounds().pantSound().value(), 0.29F, movie.heavy() ? 0.59F : 0.81F);
        if (age == movie.release - 2 && !movie.shedding())
            play(level, feet, movie.low() ? ModSounds.classicWolfSounds().pantSound().value()
                    : ModSounds.classicWolfSounds().growlSound().value(),
                    movie.heavy() ? 0.64F : 0.43F, movie.heavy() ? 0.62F : 0.94F);
    }

    private static void play(ClientLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private ClientTransformSounds() {}
}

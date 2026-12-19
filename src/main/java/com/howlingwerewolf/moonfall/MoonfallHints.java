/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import com.howlingwerewolf.trial.RitualAltarLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Self-contained, loader-agnostic server discovery hints for the hidden Moonfall ritual.
 * Keeps all delayed first-clear notices and altar-offering visual/audio resonance inside
 * {@code com.howlingwerewolf.moonfall} so shared trial/altar classes stay decoupled for cross-porting.
 */
public final class MoonfallHints {
    public static final int FIRST_VICTORY_NOTICE_DELAY_TICKS = 55;
    private static final String GUIDE_UNLOCKED_KEY = "message.howlingwerewolf.moonfall.guide_unlocked";
    private static final int NOTICE_COLOR = 0xEED08B;
    private static final DustParticleOptions OUTER_GLINT = new DustParticleOptions(new Vector3f(0.73F, 0.59F, 1.0F), 0.78F);
    private static final DustParticleOptions STAR_HALO = new DustParticleOptions(new Vector3f(0.97F, 0.85F, 0.60F), 0.85F);

    private static final NoticeQueue NOTICES = new NoticeQueue();

    /** Schedule the delayed one-shot guide clue whisper after a player's first Alpha victory. */
    public static void onFirstAlphaVictory(ServerPlayer player) {
        if (!HWConfig.ENABLE_MOONFALL.get()) return;
        ServerLevel overworld = player.server.overworld();
        if (overworld == null) return;
        NOTICES.schedule(player.getUUID(), overworld.getGameTime(), FIRST_VICTORY_NOTICE_DELAY_TICKS);
    }

    /** Deliver any due delayed guide-unlocked whispers on the Overworld server tick. */
    public static void tickPendingNotices(ServerLevel overworld) {
        if (NOTICES.isEmpty()) return;
        List<UUID> due = NOTICES.pollDue(overworld.getGameTime());
        if (due.isEmpty() || !HWConfig.ENABLE_MOONFALL.get()) return;
        Component notice = Component.translatable(GUIDE_UNLOCKED_KEY)
                .withStyle(Style.EMPTY.withColor(NOTICE_COLOR));
        var players = overworld.getServer().getPlayerList();
        for (UUID playerId : due) {
            ServerPlayer player = players.getPlayer(playerId);
            if (player != null) player.sendSystemMessage(notice);
        }
    }

    public static void clearPlayer(UUID playerId) {
        NOTICES.remove(playerId);
    }

    public static void clearAll() {
        NOTICES.clear();
    }

    /**
     * Diegetic altar feedback when an offering relevant to Moonfall is placed:
     * - Placing a Nether Star on the central altar rings a low resonant bell and sends delicate
     *   starlight wisps toward the four cardinal outer pedestals (or converges inward if all four
     *   Moonbane Pearls are already waiting).
     * - Placing a Moonbane Pearl on an outer altar beside a waiting Nether Star acknowledges the
     *   star with a subtle spark thread, and converges all four streams once the circle is complete.
     */
    public static void onOfferingPlaced(ServerLevel level, BlockPos pos, boolean central, ItemStack stack) {
        if (!HWConfig.ENABLE_MOONFALL.get() || stack.isEmpty()) return;
        if (central) {
            if (!MoonfallRitual.accepts(stack, true)) return;
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.40F, 1.25F);
            if (level.dimension() != Level.OVERWORLD || !level.canSeeSky(pos.above())) return;
            boolean[] ready = outerReadiness(level, pos);
            if (allTrue(ready)) {
                emitReadyConvergence(level, pos);
            } else {
                emitOutwardCall(level, pos, ready);
            }
            return;
        }
        if (!MoonfallRitual.accepts(stack, false) || level.dimension() != Level.OVERWORLD) return;
        for (BlockPos offset : RitualAltarLayout.OUTER_OFFSETS) {
            BlockPos centerPos = pos.subtract(offset);
            if (!level.hasChunkAt(centerPos)
                    || !level.getBlockState(centerPos).is(ModBlocks.CENTRAL_RITUAL_ALTAR.get())
                    || !(level.getBlockEntity(centerPos) instanceof RitualAltarBlockEntity centerAltar)
                    || centerAltar.isTrialActive() || centerAltar.isCompanionRitualActive()
                    || !MoonfallRitual.accepts(centerAltar.getOffering(), true)
                    || !level.canSeeSky(centerPos.above())) {
                continue;
            }
            if (allTrue(outerReadiness(level, centerPos))) {
                level.playSound(null, centerPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.42F, 1.38F);
                emitReadyConvergence(level, centerPos);
            } else {
                emitStream(level, pos, centerPos, 5);
            }
            break;
        }
    }

    private static boolean[] outerReadiness(ServerLevel level, BlockPos center) {
        List<BlockPos> offsets = RitualAltarLayout.OUTER_OFFSETS;
        boolean[] ready = new boolean[offsets.size()];
        for (int i = 0; i < offsets.size(); i++) {
            BlockPos outerPos = center.offset(offsets.get(i));
            ready[i] = level.hasChunkAt(outerPos)
                    && level.getBlockState(outerPos).is(ModBlocks.RITUAL_ALTAR.get())
                    && level.getBlockEntity(outerPos) instanceof RitualAltarBlockEntity altar
                    && MoonfallRitual.accepts(altar.getOffering(), false);
        }
        return ready;
    }

    static boolean allTrue(boolean[] flags) {
        if (flags.length == 0) return false;
        for (boolean flag : flags) {
            if (!flag) return false;
        }
        return true;
    }

    private static void emitOutwardCall(ServerLevel level, BlockPos center, boolean[] ready) {
        List<BlockPos> offsets = RitualAltarLayout.OUTER_OFFSETS;
        for (int i = 0; i < offsets.size(); i++) {
            BlockPos outerPos = center.offset(offsets.get(i));
            emitStream(level, center, outerPos, 6);
            if (!ready[i]) {
                level.sendParticles(OUTER_GLINT,
                        outerPos.getX() + 0.5, outerPos.getY() + 1.05, outerPos.getZ() + 0.5,
                        6, 0.16, 0.14, 0.16, 0.01);
            }
        }
    }

    private static void emitReadyConvergence(ServerLevel level, BlockPos center) {
        for (BlockPos offset : RitualAltarLayout.OUTER_OFFSETS) {
            emitStream(level, center.offset(offset), center, 7);
        }
        level.sendParticles(STAR_HALO,
                center.getX() + 0.5, center.getY() + 1.18, center.getZ() + 0.5,
                10, 0.20, 0.16, 0.20, 0.015);
        level.sendParticles(ParticleTypes.END_ROD,
                center.getX() + 0.5, center.getY() + 1.24, center.getZ() + 0.5,
                6, 0.14, 0.18, 0.14, 0.025);
    }

    private static void emitStream(ServerLevel level, BlockPos from, BlockPos to, int steps) {
        double fx = from.getX() + 0.5, fy = from.getY() + 1.02, fz = from.getZ() + 0.5;
        double tx = to.getX() + 0.5, ty = to.getY() + 1.02, tz = to.getZ() + 0.5;
        double vx = (tx - fx) * 0.028, vz = (tz - fz) * 0.028;
        for (int s = 1; s <= steps; s++) {
            double t = s / (double) (steps + 1);
            double x = fx + (tx - fx) * t;
            double y = fy + (ty - fy) * t + Math.sin(Math.PI * t) * 0.36;
            double z = fz + (tz - fz) * t;
            level.sendParticles(ParticleTypes.END_ROD, x, y, z, 0, vx, 0.018, vz, 1.0);
        }
    }

    /** Pure tick-based queue for delayed player notices (unit-tested independently). */
    static final class NoticeQueue {
        private final Map<UUID, Long> pending = new HashMap<>();

        void schedule(UUID playerId, long nowTick, int delayTicks) {
            pending.put(playerId, nowTick + Math.max(0, delayTicks));
        }

        List<UUID> pollDue(long nowTick) {
            if (pending.isEmpty()) return List.of();
            List<UUID> due = new ArrayList<>();
            var it = pending.entrySet().iterator();
            while (it.hasNext()) {
                var entry = it.next();
                if (nowTick >= entry.getValue()) {
                    due.add(entry.getKey());
                    it.remove();
                }
            }
            return due;
        }

        boolean isEmpty() { return pending.isEmpty(); }
        void remove(UUID playerId) { pending.remove(playerId); }
        void clear() { pending.clear(); }
    }

    private MoonfallHints() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Self-contained, loader-agnostic client discovery hints for the hidden Moonfall ritual:
 * - Unread pulsing star-badge state for the K progression screen (persisted lazily only after read,
 *   so zero config/state file exists beforehand to spoil the secret).
 * - Subtle nocturnal starlight motes on idle central altars when an Alpha walks nearby holding a Nether Star.
 */
public final class MoonfallClientHints {
    public static final String GUIDE_CLUE_KEY = "screen.howlingwerewolf.guide.beast.moonfall";
    public static final int COLOR_ON_LIGHT = 0xFF583B91;
    public static final int COLOR_ON_DARK = 0xFFF8D899;

    private static final double IDLE_RESONANCE_RANGE_SQ = 6.0 * 6.0;
    private static final long IDLE_RESONANCE_PERIOD = 34L;
    private static final long NIGHT_START_TICK = 13_000L;
    private static final long NIGHT_END_TICK = 23_000L;
    private static final DustParticleOptions AMBIENT_STAR = new DustParticleOptions(new Vector3f(0.97F, 0.85F, 0.60F), 0.55F);

    private static final ReadTracker READ_STATE = new ReadTracker();
    private static boolean diskLoaded;

    /** True when the player has cleared Alpha and the server enables Moonfall. */
    public static boolean isHintAvailable(@Nullable WerewolfData data) {
        return data != null && data.hasDefeatedAlpha() && data.moonfallEnabled();
    }

    /** True when the player unlocked the hidden Beast-chapter clue and has not yet opened it in this world. */
    public static boolean hasUnreadBadge(@Nullable WerewolfData data) {
        if (!isHintAvailable(data)) return false;
        ensureDiskLoaded();
        String key = currentScopeKey();
        return key != null && !READ_STATE.isRead(key);
    }

    /** Records that the player viewed the Beast-chapter Moonfall clue and extinguishes the unread star. */
    public static void markRead(@Nullable WerewolfData data) {
        if (!isHintAvailable(data)) return;
        ensureDiskLoaded();
        String key = currentScopeKey();
        if (key == null || !READ_STATE.markRead(key)) return;
        saveToDisk();
    }

    public static float starPulse(long elapsedMs) {
        return 0.5F + 0.5F * Mth.sin(elapsedMs * 0.002F);
    }

    public static boolean isNightTick(long dayTime) {
        long tick = Math.floorMod(dayTime, 24_000L);
        return tick >= NIGHT_START_TICK && tick < NIGHT_END_TICK;
    }

    /**
     * Subtle ambient resonance on an idle central altar: at night in the Overworld, if an Alpha
     * carrying a Nether Star walks within 6 blocks, 1–2 restrained starlight motes rise softly from the slab.
     */
    public static void tickIdleAltar(Level level, BlockPos pos, RitualAltarBlockEntity altar) {
        if (!(level instanceof ClientLevel clientLevel) || clientLevel.dimension() != Level.OVERWORLD) return;
        if (altar.isTrialActive() || altar.isCompanionRitualActive() || !altar.getOffering().isEmpty()) return;
        if (ClientMoonfall.isRunning(clientLevel)) return;
        long now = clientLevel.getGameTime();
        if (Math.floorMod(now + (pos.asLong() & 31L), IDLE_RESONANCE_PERIOD) != 0L) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !player.isAlive()) return;
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        if (player.distanceToSqr(cx, cy, cz) > IDLE_RESONANCE_RANGE_SQ) return;
        if (!player.getMainHandItem().is(Items.NETHER_STAR) && !player.getOffhandItem().is(Items.NETHER_STAR)) return;
        if (!isNightTick(clientLevel.getDayTime()) || !clientLevel.canSeeSky(pos.above())) return;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (!isHintAvailable(data)) return;

        var rng = clientLevel.random;
        double ox = (rng.nextDouble() - 0.5) * 0.36;
        double oz = (rng.nextDouble() - 0.5) * 0.36;
        clientLevel.addParticle(ParticleTypes.END_ROD, cx + ox, pos.getY() + 0.86, cz + oz, 0.0, 0.030, 0.0);
        if (rng.nextBoolean()) {
            double mx = (rng.nextDouble() - 0.5) * 0.42;
            double mz = (rng.nextDouble() - 0.5) * 0.42;
            clientLevel.addParticle(AMBIENT_STAR, cx + mx, pos.getY() + 0.84, cz + mz, 0.0, 0.016, 0.0);
        }
    }

    private static @Nullable String currentScopeKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        String world = "local";
        var server = mc.getSingleplayerServer();
        if (server != null) {
            Path root = server.getWorldPath(LevelResource.ROOT).normalize();
            Path name = root.getFileName();
            if (name != null) world = "sp:" + name;
        } else if (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
            world = "mp:" + mc.getCurrentServer().ip;
        }
        return world + "|" + mc.player.getUUID();
    }

    private static @Nullable Path stateFile() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameDirectory == null) return null;
        return mc.gameDirectory.toPath().resolve("config").resolve(".howlingwerewolf_guide_state");
    }

    private static void ensureDiskLoaded() {
        if (diskLoaded) return;
        diskLoaded = true;
        Path path = stateFile();
        if (path == null || !Files.isRegularFile(path)) return;
        try {
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) READ_STATE.markRead(trimmed);
            }
        } catch (IOException ignored) {
            // Fall back cleanly to in-memory state on read-only filesystems.
        }
    }

    private static void saveToDisk() {
        Path path = stateFile();
        if (path == null) return;
        try {
            Files.createDirectories(path.getParent());
            Files.write(path, READ_STATE.entries(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // In-memory state still prevents nagging during the current session.
        }
    }

    /** Pure in-memory read-state tracker (unit-tested independently). */
    public static final class ReadTracker {
        private static final int MAX_ENTRIES = 64;
        private final Set<String> seen = new LinkedHashSet<>();

        public boolean isRead(String scopeKey) {
            return seen.contains(scopeKey);
        }

        public boolean markRead(String scopeKey) {
            if (scopeKey == null || scopeKey.isEmpty() || seen.contains(scopeKey)) return false;
            if (seen.size() >= MAX_ENTRIES) {
                var first = seen.iterator();
                if (first.hasNext()) { first.next(); first.remove(); }
            }
            seen.add(scopeKey);
            return true;
        }

        Set<String> entries() { return seen; }
    }

    private MoonfallClientHints() {}
}

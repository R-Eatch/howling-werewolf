/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.hunter.HunterApi;
import com.howlingwerewolf.hunter.network.HunterCuePacket;
import com.howlingwerewolf.hunter.network.SyncHunterDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Client-side receiver for Hunter snapshots and gesture cues; decoupled from werewolf handlers. */
public final class HunterClientPacketHandlers {
    private static final int MAX_PENDING = 64;
    private static final int PENDING_TICKS = 100;
    private static final Map<Integer, PendingSync> PENDING = new LinkedHashMap<>();
    private static int clientTick;

    private record PendingSync(CompoundTag data, int expires) {}

    public static void applySync(SyncHunterDataPacket packet) {
        int entityId = packet.entityId();
        PENDING.remove(entityId);
        if (tryApply(entityId, packet.data())) return;
        if (PENDING.size() >= MAX_PENDING) {
            PENDING.remove(PENDING.keySet().iterator().next());
        }
        PENDING.put(entityId, new PendingSync(packet.data().copy(), clientTick + PENDING_TICKS));
    }

    public static void clearPendingSyncs() {
        PENDING.clear();
    }

    public static void applyPendingSyncs() {
        clientTick++;
        Iterator<Map.Entry<Integer, PendingSync>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (clientTick - entry.getValue().expires() >= 0 || tryApply(entry.getKey(), entry.getValue().data())) {
                it.remove();
            }
        }
    }

    private static boolean tryApply(int entityId, CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        Entity entity = mc.player != null && mc.player.getId() == entityId
                ? mc.player : mc.level.getEntity(entityId);
        if (!(entity instanceof Player player)) return false;
        HunterApi.get(player).ifPresent(data -> {
            data.deserializeNBT(tag);
            if (tag.contains("NetworkHunterEnabled") && tag.contains("NetworkSiegeEnabled")) {
                data.setSyncedRules(tag.getBoolean("NetworkHunterEnabled"), tag.getBoolean("NetworkSiegeEnabled"));
            }
        });
        return true;
    }

    public static void applyCue(HunterCuePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.player != null && mc.player.getId() == packet.entityId()
                ? mc.player : mc.level.getEntity(packet.entityId());
        if (entity instanceof Player player) {
            com.howlingwerewolf.hunter.client.animation.HunterClientAnimator.triggerCue(player, packet.cue());
        }
    }

    private HunterClientPacketHandlers() {}
}

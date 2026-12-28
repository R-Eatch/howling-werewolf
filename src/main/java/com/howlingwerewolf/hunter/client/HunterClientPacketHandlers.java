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

    /** Clears only pending entity syncs on dimension changes without wiping active server tuning. */
    public static void clearPendingSyncs() {
        PENDING.clear();
    }

    /** Clears pending syncs and remote server tuning overrides when disconnecting from a world/server. */
    public static void onLogout() {
        PENDING.clear();
        HunterApi.clearClientSyncedToggles();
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
        if (tag.getBoolean("Public") == (player == mc.player)) return true;
        HunterApi.get(player).ifPresent(data -> {
            if (tag.getBoolean("Public")) {
                data.setVisibleJudgmentEnd(tag.getLong("Aura"));
                return;
            }
            data.deserializeNBT(tag);
            if (tag.contains("NetworkHunterEnabled") && tag.contains("NetworkSiegeEnabled")) {
                boolean hunterEnabled = tag.getBoolean("NetworkHunterEnabled");
                boolean siegeEnabled = tag.getBoolean("NetworkSiegeEnabled");
                boolean skillsEnabled = tag.contains("NetworkSkillsEnabled") ? tag.getBoolean("NetworkSkillsEnabled") : hunterEnabled;
                boolean forgingEnabled = tag.contains("NetworkForgingEnabled") ? tag.getBoolean("NetworkForgingEnabled") : hunterEnabled;
                boolean trialsEnabled = tag.contains("NetworkTrialsEnabled") ? tag.getBoolean("NetworkTrialsEnabled") : hunterEnabled;
                boolean tier4Enabled = tag.contains("NetworkTier4Enabled") ? tag.getBoolean("NetworkTier4Enabled") : hunterEnabled;
                boolean tier4Void = tag.contains("NetworkTier4VoidEnabled") ? tag.getBoolean("NetworkTier4VoidEnabled") : tier4Enabled;
                boolean tier4Block = tag.contains("NetworkTier4BlockEnabled") ? tag.getBoolean("NetworkTier4BlockEnabled") : tier4Enabled;
                int maxTier = tag.contains("NetworkMaxTier") ? tag.getInt("NetworkMaxTier") : 3;
                data.setSyncedRules(hunterEnabled, siegeEnabled, skillsEnabled, forgingEnabled, trialsEnabled,
                        tier4Enabled, tier4Void, tier4Block, maxTier);
                if (player == mc.player && mc.getSingleplayerServer() == null) {
                    HunterApi.setClientSyncedToggles(hunterEnabled, tier4Enabled && tier4Void, tier4Enabled && tier4Block);
                    if (tag.contains("NetworkTuning", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                        HunterApi.setClientSyncedTuning(readTuningTag(tag.getCompound("NetworkTuning")));
                    }
                }
            }
            if (mc.screen instanceof HunterHandbookScreen book) book.onHunterSync();
        });
        return true;
    }

    private static HunterApi.SyncedTuning readTuningTag(CompoundTag t) {
        var allAffixes = com.howlingwerewolf.hunter.gear.HunterAffix.values();
        double[] affixes = new double[allAffixes.length];
        CompoundTag affixTag = t.getCompound("Affixes");
        for (var a : allAffixes) {
            affixes[a.ordinal()] = affixTag.contains(a.id()) ? affixTag.getDouble(a.id()) : a.defaultPerRank();
        }
        int[] enhanceXp = t.getIntArray("EnhanceXp");
        if (enhanceXp.length < 5) enhanceXp = new int[]{2, 4, 6, 0, 0};
        int[] ascendXp = t.getIntArray("AscendXp");
        if (ascendXp.length < 5) ascendXp = new int[]{0, 10, 18, 28, 30};
        CompoundTag pTag = t.getCompound("Passives");
        float[] hostile = new float[]{
                0.0F,
                pTag.contains("Hostile1") ? pTag.getFloat("Hostile1") : 0.05F,
                pTag.contains("Hostile2") ? pTag.getFloat("Hostile2") : 0.10F,
                pTag.contains("Hostile3") ? pTag.getFloat("Hostile3") : 0.15F
        };
        double[] natDr = new double[]{
                0.0D,
                pTag.contains("Dr1") ? pTag.getDouble("Dr1") : 0.02D,
                pTag.contains("Dr2") ? pTag.getDouble("Dr2") : 0.04D,
                pTag.contains("Dr3") ? pTag.getDouble("Dr3") : 0.06D
        };
        return new HunterApi.SyncedTuning(affixes, enhanceXp, ascendXp, hostile, natDr);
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

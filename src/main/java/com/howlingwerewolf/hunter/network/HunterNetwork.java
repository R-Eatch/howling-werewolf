/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.network.ModNetwork;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import java.util.HashSet;

/** Decoupled network coordinator for the Silver-Oath Hunter system. */
public final class HunterNetwork {
    /** Visual / animation cues broadcast to tracking clients for hunter gestures and rituals. */
    public enum Cue {
        AWAKEN,
        HAWKEYE,
        SILVER_SNARE,
        MOON_JUDGMENT,
        FORGE_HAMMER,
        CONTRACT_IGNITE,
        VILLAGE_BELL,
        CROSSBOW_RECOIL,
        CROSSBOW_RECOIL_OFFHAND,
        FORGE_REROLL,
        FORGE_ASCEND,
        FORGE_REPAIR,
        SWORD_SLASH_1,
        SWORD_SLASH_2,
        SWORD_SLASH_3,
        SWORD_PARRY,
        SKILL_UPGRADE
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(SyncHunterDataPacket.TYPE, SyncHunterDataPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HunterCuePacket.TYPE, HunterCuePacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HunterSkillVisualPacket.TYPE, HunterSkillVisualPacket.STREAM_CODEC);

        PayloadTypeRegistry.serverboundPlay().register(RequestHunterSyncPacket.TYPE, RequestHunterSyncPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestHunterSyncPacket.TYPE,
                (packet, context) -> context.server().execute(() -> RequestHunterSyncPacket.handle(packet, context.player())));

        PayloadTypeRegistry.serverboundPlay().register(HunterForgeActionPacket.TYPE, HunterForgeActionPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HunterForgeActionPacket.TYPE,
                (packet, context) -> context.server().execute(() -> HunterForgeActionPacket.handle(packet, context.player())));

        PayloadTypeRegistry.serverboundPlay().register(UseHunterSkillPacket.TYPE, UseHunterSkillPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UseHunterSkillPacket.TYPE,
                (packet, context) -> context.server().execute(() -> UseHunterSkillPacket.handle(packet, context.player())));

        PayloadTypeRegistry.serverboundPlay().register(UpgradeHunterSkillPacket.TYPE, UpgradeHunterSkillPacket.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UpgradeHunterSkillPacket.TYPE,
                (packet, context) -> context.server().execute(() -> UpgradeHunterSkillPacket.handle(packet, context.player())));
    }

    public static SyncHunterDataPacket createSyncPacket(int entityId, HunterData data) {
        return createSyncPacket(entityId, data, currentTuning());
    }

    private static SyncHunterDataPacket createSyncPacket(int entityId, HunterData data, CompoundTag currentTuning) {
        CompoundTag tag = data.serializeNBT();
        if (data.isSuspended()) tag.putBoolean("NetworkConflict", true);
        tag.putBoolean("NetworkHunterEnabled", data.hunterPathEnabled());
        tag.putBoolean("NetworkSiegeEnabled", data.villageSiegeEnabled());
        tag.putBoolean("NetworkSkillsEnabled", data.skillsEnabled());
        tag.putBoolean("NetworkForgingEnabled", data.forgingEnabled());
        tag.putBoolean("NetworkTrialsEnabled", data.trialsEnabled());
        tag.putBoolean("NetworkTier4Enabled", data.tier4WeaponsEnabled());
        tag.putBoolean("NetworkTier4VoidEnabled", data.tier4SwordVoidEnabled());
        tag.putBoolean("NetworkTier4BlockEnabled", data.tier4SwordBlockEnabled());
        tag.putInt("NetworkMaxTier", data.maxHunterTier());
        tag.put("NetworkTuning", currentTuning.copy());
        return new SyncHunterDataPacket(entityId, tag);
    }

    private static final java.util.Map<ServerPlayer, CompoundTag> SENT_TUNING = new java.util.WeakHashMap<>();
    private static volatile CompoundTag tuning;
    public static void invalidateTuning() { tuning = null; }

    private static CompoundTag currentTuning() {
        CompoundTag current = tuning;
        if (current == null) {
            current = buildTuningTag();
            tuning = current;
        }
        return current;
    }

    private static CompoundTag buildTuningTag() {
        CompoundTag t = new CompoundTag();
        CompoundTag affixes = new CompoundTag();
        for (var affix : com.howlingwerewolf.hunter.gear.HunterAffix.values()) {
            affixes.putDouble(affix.id(), com.howlingwerewolf.HWConfig.hunterAffixPerRank(affix));
        }
        t.put("Affixes", affixes);
        t.putIntArray("EnhanceXp", new int[]{
                com.howlingwerewolf.HWConfig.hunterEnhanceXpLevels(0),
                com.howlingwerewolf.HWConfig.hunterEnhanceXpLevels(1),
                com.howlingwerewolf.HWConfig.hunterEnhanceXpLevels(2),
                0, 0
        });
        t.putIntArray("AscendXp", new int[]{
                0,
                com.howlingwerewolf.HWConfig.hunterAscendXpLevels(1),
                com.howlingwerewolf.HWConfig.hunterAscendXpLevels(2),
                com.howlingwerewolf.HWConfig.hunterAscendXpLevels(3),
                com.howlingwerewolf.HWConfig.hunterAscendXpLevels(4)
        });
        CompoundTag passives = new CompoundTag();
        for (int tier = 1; tier <= com.howlingwerewolf.hunter.HunterTier.MAX_TIER; tier++) {
            passives.putFloat("Hostile" + tier, com.howlingwerewolf.HWConfig.hunterTierHostileDamageBonus(tier));
            passives.putDouble("Dr" + tier, com.howlingwerewolf.HWConfig.hunterTierNaturalDamageReduction(tier));
        }
        t.put("Passives", passives);
        return t;
    }

    public static void syncToSelf(ServerPlayer player, HunterData data) {
        ModNetwork.sendToPlayer(player, createSyncPacket(player.getId(), data));
    }

    private static final java.util.Map<ServerPlayer, Long> LAST_AURA = new java.util.WeakHashMap<>();

    public static SyncHunterDataPacket publicPacket(int entityId, HunterData data) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Public", true);
        tag.putLong("Aura", data.hasSkill(com.howlingwerewolf.hunter.HunterSkill.MOON_JUDGMENT)
                ? data.getJudgmentExpireTime() : 0L);
        return new SyncHunterDataPacket(entityId, tag);
    }

    public static void sync(ServerPlayer player, HunterData data) {
        CompoundTag current = currentTuning();
        var personal = createSyncPacket(player.getId(), data, current);
        // Login, respawn, rule reload and explicit requests carry the complete tuning.
        if (SENT_TUNING.put(player, current) == current) personal.data().remove("NetworkTuning");
        ModNetwork.sendToPlayer(player, personal);
        var view = publicPacket(player.getId(), data);
        long end = view.data().getLongOr("Aura", 0L);
        Long previous = LAST_AURA.put(player, end);
        if (previous == null || previous != end) {
            for (ServerPlayer observer : PlayerLookup.tracking(player)) {
                ModNetwork.sendToPlayer(observer, view);
            }
        }
    }

    public static void sendCue(ServerPlayer player, Cue cue) {
        var packet = new HunterCuePacket(player.getId(), cue);
        ModNetwork.sendToPlayer(player, packet);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) {
            ModNetwork.sendToPlayer(observer, packet);
        }
    }

    public static void sendVisual(ServerPlayer player, HunterSkillVisualPacket visual) {
        ModNetwork.sendToPlayer(player, visual);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) {
            ModNetwork.sendToPlayer(observer, visual);
        }
    }

    /** Broadcasts world-anchored Hunter trial visuals to all players watching chunks near {@code center}. */
    public static void sendWorldVisual(ServerLevel level, BlockPos center, HunterSkillVisualPacket visual) {
        var chunks = level.getChunkSource().chunkMap;
        var viewers = new HashSet<ServerPlayer>(chunks.getPlayers(ChunkPos.containing(center), false));
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(center) <= 96.0D * 96.0D) viewers.add(p);
        }
        for (ServerPlayer viewer : viewers) {
            ModNetwork.sendToPlayer(viewer, visual);
        }
    }

    private HunterNetwork() {}
}

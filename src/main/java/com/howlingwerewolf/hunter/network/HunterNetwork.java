/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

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

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(SyncHunterDataPacket.TYPE, SyncHunterDataPacket.STREAM_CODEC, SyncHunterDataPacket::handle);
        registrar.playToServer(RequestHunterSyncPacket.TYPE, RequestHunterSyncPacket.STREAM_CODEC, RequestHunterSyncPacket::handle);
        registrar.playToClient(HunterCuePacket.TYPE, HunterCuePacket.STREAM_CODEC, HunterCuePacket::handle);
        registrar.playToServer(HunterForgeActionPacket.TYPE, HunterForgeActionPacket.STREAM_CODEC, HunterForgeActionPacket::handle);
        registrar.playToServer(UseHunterSkillPacket.TYPE, UseHunterSkillPacket.STREAM_CODEC, UseHunterSkillPacket::handle);
        registrar.playToServer(UpgradeHunterSkillPacket.TYPE, UpgradeHunterSkillPacket.STREAM_CODEC, UpgradeHunterSkillPacket::handle);
        registrar.playToClient(HunterSkillVisualPacket.TYPE, HunterSkillVisualPacket.STREAM_CODEC, HunterSkillVisualPacket::handle);
    }

    public static SyncHunterDataPacket createSyncPacket(int entityId, HunterData data) {
        CompoundTag tag = data.serializeNBT();
        tag.putBoolean("NetworkHunterEnabled", data.hunterPathEnabled());
        tag.putBoolean("NetworkSiegeEnabled", data.villageSiegeEnabled());
        tag.putBoolean("NetworkSkillsEnabled", data.skillsEnabled());
        tag.putBoolean("NetworkForgingEnabled", data.forgingEnabled());
        tag.putBoolean("NetworkTrialsEnabled", data.trialsEnabled());
        tag.putBoolean("NetworkTier4Enabled", data.tier4WeaponsEnabled());
        tag.putBoolean("NetworkTier4VoidEnabled", data.tier4SwordVoidEnabled());
        tag.putBoolean("NetworkTier4BlockEnabled", data.tier4SwordBlockEnabled());
        tag.putInt("NetworkMaxTier", data.maxHunterTier());
        tag.putInt("NetworkMaxDiscountCharges", data.maxDiscountCharges());
        tag.put("NetworkTuning", buildTuningTag());
        return new SyncHunterDataPacket(entityId, tag);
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
        PacketDistributor.sendToPlayer(player, createSyncPacket(player.getId(), data));
    }

    public static void sync(ServerPlayer player, HunterData data) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, createSyncPacket(player.getId(), data));
    }

    public static void sendCue(ServerPlayer player, Cue cue) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HunterCuePacket(player.getId(), cue));
    }

    public static void sendVisual(ServerPlayer player, HunterSkillVisualPacket visual) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, visual);
    }

    /** Broadcasts world-anchored Hunter trial visuals to all players watching chunks near {@code center}. */
    public static void sendWorldVisual(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos center,
                                       HunterSkillVisualPacket visual) {
        var chunks = level.getChunkSource().chunkMap;
        var viewers = new java.util.HashSet<ServerPlayer>(chunks.getPlayers(new net.minecraft.world.level.ChunkPos(center), false));
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(center) <= 96.0D * 96.0D) viewers.add(p);
        }
        for (ServerPlayer viewer : viewers) {
            PacketDistributor.sendToPlayer(viewer, visual);
        }
    }

    private HunterNetwork() {}
}

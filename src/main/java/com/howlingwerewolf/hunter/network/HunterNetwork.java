/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.network;

import com.howlingwerewolf.hunter.HunterData;
import com.howlingwerewolf.hunter.HunterPersistence;
import com.howlingwerewolf.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashSet;
import java.util.function.IntSupplier;

/** Decoupled network coordinator for the Silver-Oath Hunter system (Forge 1.20.1 SimpleChannel). */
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

    public static void register(SimpleChannel channel, IntSupplier nextId) {
        channel.messageBuilder(SyncHunterDataPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncHunterDataPacket::encode).decoder(SyncHunterDataPacket::decode)
                .consumerMainThread(SyncHunterDataPacket::handle).add();
        channel.messageBuilder(RequestHunterSyncPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(RequestHunterSyncPacket::encode).decoder(RequestHunterSyncPacket::decode)
                .consumerMainThread(RequestHunterSyncPacket::handle).add();
        channel.messageBuilder(HunterCuePacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HunterCuePacket::encode).decoder(HunterCuePacket::decode)
                .consumerMainThread(HunterCuePacket::handle).add();
        channel.messageBuilder(HunterForgeActionPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(HunterForgeActionPacket::encode).decoder(HunterForgeActionPacket::decode)
                .consumerMainThread(HunterForgeActionPacket::handle).add();
        channel.messageBuilder(UseHunterSkillPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(UseHunterSkillPacket::encode).decoder(UseHunterSkillPacket::decode)
                .consumerMainThread(UseHunterSkillPacket::handle).add();
        channel.messageBuilder(UpgradeHunterSkillPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpgradeHunterSkillPacket::encode).decoder(UpgradeHunterSkillPacket::decode)
                .consumerMainThread(UpgradeHunterSkillPacket::handle).add();
        channel.messageBuilder(HunterSkillVisualPacket.class, nextId.getAsInt(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HunterSkillVisualPacket::encode).decoder(HunterSkillVisualPacket::decode)
                .consumerMainThread(HunterSkillVisualPacket::handle).add();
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
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), createSyncPacket(player.getId(), data));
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
        HunterPersistence.save(player, data);
        CompoundTag current = currentTuning();
        var personal = createSyncPacket(player.getId(), data, current);
        // Login, respawn, rule reload and explicit requests carry the complete tuning.
        if (SENT_TUNING.put(player, current) == current) personal.data().remove("NetworkTuning");
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), personal);
        var view = publicPacket(player.getId(), data);
        long end = view.data().getLong("Aura");
        Long previous = LAST_AURA.put(player, end);
        if (previous == null || previous != end) {
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), view);
        }
    }

    public static void sendCue(ServerPlayer player, Cue cue) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new HunterCuePacket(player.getId(), cue));
    }

    public static void sendVisual(ServerPlayer player, HunterSkillVisualPacket visual) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), visual);
    }

    /** Broadcasts world-anchored Hunter trial visuals to all players watching chunks near {@code center}. */
    public static void sendWorldVisual(ServerLevel level, BlockPos center, HunterSkillVisualPacket visual) {
        var chunks = level.getChunkSource().chunkMap;
        var viewers = new HashSet<ServerPlayer>(chunks.getPlayers(new ChunkPos(center), false));
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(center) <= 96.0D * 96.0D) viewers.add(p);
        }
        for (ServerPlayer viewer : viewers) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), visual);
        }
    }

    private HunterNetwork() {}
}

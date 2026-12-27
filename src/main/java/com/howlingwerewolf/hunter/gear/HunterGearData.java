/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.hunter.HunterTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable item-attached progression state for Hunter weapons and Silverhide armor pieces.
 * Stores current gear tier (0..3 for armor, 0..4 for weapons), enhancement rank within the tier
 * (0..5 at T0, 0..7 at T1, 0..8 at T2, 0 at T3/T4), accumulated affix ranks, and the server-rolled
 * pending 3-choice offer for the next enhancement.
 */
public record HunterGearData(int tier, int level, Map<HunterAffix, Integer> affixes, List<HunterAffix> pendingChoices) {
    public static final HunterGearData EMPTY = new HunterGearData(0, 0, Map.of(), List.of());

    public HunterGearData {
        tier = Math.clamp(tier, 0, HunterTier.MAX_WEAPON_TIER);
        int maxInTier = HunterTier.maxEnhanceForTier(tier);
        level = Math.clamp(level, 0, maxInTier);
        Map<HunterAffix, Integer> clean = new EnumMap<>(HunterAffix.class);
        if (affixes != null) {
            for (var entry : affixes.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
                    clean.put(entry.getKey(), Math.min(entry.getKey().maxRanks(), entry.getValue()));
                }
            }
        }
        affixes = Collections.unmodifiableMap(clean);
        List<HunterAffix> cleanPending = new ArrayList<>(3);
        if (maxInTier > 0 && pendingChoices != null) {
            for (HunterAffix affix : pendingChoices) {
                if (affix != null && !cleanPending.contains(affix) && cleanPending.size() < 3) {
                    cleanPending.add(affix);
                }
            }
        }
        pendingChoices = Collections.unmodifiableList(cleanPending);
    }

    public static final Codec<HunterGearData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("tier", 0).forGetter(HunterGearData::tier),
            Codec.INT.optionalFieldOf("level", 0).forGetter(HunterGearData::level),
            Codec.unboundedMap(HunterAffix.CODEC, Codec.INT).optionalFieldOf("affixes", Map.of()).forGetter(HunterGearData::affixes),
            HunterAffix.CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(HunterGearData::pendingChoices)
    ).apply(instance, HunterGearData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, HunterGearData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                buf.writeVarInt(data.tier());
                buf.writeVarInt(data.level());
                buf.writeVarInt(data.affixes().size());
                for (var entry : data.affixes().entrySet()) {
                    buf.writeEnum(entry.getKey());
                    buf.writeVarInt(entry.getValue());
                }
                buf.writeVarInt(data.pendingChoices().size());
                for (HunterAffix choice : data.pendingChoices()) {
                    buf.writeEnum(choice);
                }
            },
            buf -> {
                int tier = buf.readVarInt();
                int level = buf.readVarInt();
                int affixCount = Math.clamp(buf.readVarInt(), 0, HunterAffix.values().length);
                Map<HunterAffix, Integer> map = new EnumMap<>(HunterAffix.class);
                for (int i = 0; i < affixCount; i++) {
                    HunterAffix key = buf.readEnum(HunterAffix.class);
                    int val = buf.readVarInt();
                    map.put(key, val);
                }
                int pendingCount = Math.clamp(buf.readVarInt(), 0, 3);
                List<HunterAffix> pending = new ArrayList<>(pendingCount);
                for (int i = 0; i < pendingCount; i++) {
                    pending.add(buf.readEnum(HunterAffix.class));
                }
                return new HunterGearData(tier, level, map, pending);
            });

    public HunterTier hunterTier() {
        return HunterTier.byGearTier(tier);
    }

    /** Max tempering rolls allowed inside the current tier (5 at T0, 7 at T1, 8 at T2, 0 at T3/T4). */
    public int maxLevelInTier() {
        return HunterTier.maxEnhanceForTier(tier);
    }

    public boolean isMaxLevelInTier() {
        return level >= maxLevelInTier();
    }

    public boolean canAscend(@Nullable HunterGearKind kind) {
        if (kind == null) return false;
        return isMaxLevelInTier() && tier < kind.maxTier();
    }

    public boolean isFullyMaxed(@Nullable HunterGearKind kind) {
        int cap = kind == null ? HunterTier.MAX_TIER : kind.maxTier();
        return tier >= cap && isMaxLevelInTier();
    }

    /** Total mastery steps completed for this piece (0..20 for armor; 0..21 for weapons including T4 ascension). */
    public int masterySteps(@Nullable HunterGearKind kind) {
        int steps = HunterTier.cumulativeEnhanceBefore(tier) + level;
        if (kind != null && kind.isWeapon() && tier >= HunterTier.MAX_WEAPON_TIER) {
            steps += 1;
        }
        return steps;
    }

    public int rank(HunterAffix affix) {
        return affixes.getOrDefault(affix, 0);
    }

    public double stat(HunterAffix affix) {
        return rank(affix) * affix.perRank();
    }

    public int totalEnhancements() {
        int sum = 0;
        for (int v : affixes.values()) sum += v;
        return sum;
    }

    public HunterGearData withPending(List<HunterAffix> nextPending) {
        return new HunterGearData(tier, level, affixes, nextPending);
    }

    public HunterGearData withEnhancement(HunterAffix chosen, List<HunterAffix> nextPending) {
        int maxInTier = maxLevelInTier();
        if (maxInTier <= 0) return this;
        Map<HunterAffix, Integer> next = new EnumMap<>(HunterAffix.class);
        next.putAll(affixes);
        int updated = Math.min(chosen.maxRanks(), next.getOrDefault(chosen, 0) + 1);
        next.put(chosen, updated);
        return new HunterGearData(tier, Math.min(maxInTier, level + 1), next, nextPending);
    }

    public HunterGearData ascended(List<HunterAffix> nextPending) {
        int nextTier = Math.min(HunterTier.MAX_WEAPON_TIER, tier + 1);
        List<HunterAffix> pending = HunterTier.maxEnhanceForTier(nextTier) > 0 ? nextPending : List.of();
        return new HunterGearData(nextTier, 0, affixes, pending);
    }
}

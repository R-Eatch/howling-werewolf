/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.gear;

import com.howlingwerewolf.hunter.HunterTier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable item-attached progression state for Hunter weapons and Silverhide armor pieces (stored in ItemStack NBT on 1.20.1).
 */
public record HunterGearData(int tier, int level, Map<HunterAffix, Integer> affixes, List<HunterAffix> pendingChoices) {
    public static final HunterGearData EMPTY = new HunterGearData(0, 0, Map.of(), List.of());

    public HunterGearData {
        tier = Mth.clamp(tier, 0, HunterTier.MAX_WEAPON_TIER);
        int maxInTier = HunterTier.maxEnhanceForTier(tier);
        level = Mth.clamp(level, 0, maxInTier);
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

    public boolean isEmpty() {
        return tier == 0 && level == 0 && affixes.isEmpty() && pendingChoices.isEmpty();
    }

    public CompoundTag saveNbt() {
        CompoundTag tag = new CompoundTag();
        if (tier > 0) tag.putInt("Tier", tier);
        if (level > 0) tag.putInt("Level", level);
        if (!affixes.isEmpty()) {
            CompoundTag affixTag = new CompoundTag();
            for (var entry : affixes.entrySet()) {
                affixTag.putInt(entry.getKey().id(), entry.getValue());
            }
            tag.put("Affixes", affixTag);
        }
        if (!pendingChoices.isEmpty()) {
            ListTag pendingTag = new ListTag();
            for (HunterAffix choice : pendingChoices) {
                pendingTag.add(StringTag.valueOf(choice.id()));
            }
            tag.put("Pending", pendingTag);
        }
        return tag;
    }

    public static HunterGearData loadNbt(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        int tier = tag.getInt("Tier");
        int level = tag.getInt("Level");
        Map<HunterAffix, Integer> map = new EnumMap<>(HunterAffix.class);
        if (tag.contains("Affixes", Tag.TAG_COMPOUND)) {
            CompoundTag affixTag = tag.getCompound("Affixes");
            for (String key : affixTag.getAllKeys()) {
                HunterAffix affix = HunterAffix.byId(key);
                int val = affixTag.getInt(key);
                if (affix != null && val > 0) {
                    map.put(affix, val);
                }
            }
        }
        List<HunterAffix> pending = new ArrayList<>(3);
        if (tag.contains("Pending", Tag.TAG_LIST)) {
            ListTag pendingTag = tag.getList("Pending", Tag.TAG_STRING);
            for (int i = 0; i < pendingTag.size() && pending.size() < 3; i++) {
                HunterAffix affix = HunterAffix.byId(pendingTag.getString(i));
                if (affix != null && !pending.contains(affix)) {
                    pending.add(affix);
                }
            }
        }
        return new HunterGearData(tier, level, map, pending);
    }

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

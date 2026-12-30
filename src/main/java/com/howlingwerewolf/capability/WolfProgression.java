/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.capability;

import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.trial.stage.StageTrialType;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

final class WolfProgression {
    boolean alphaDefeated;
    int trialStage;
    int level = 1;
    int experience;
    double experienceGainRemainder;
    int bonusSkillPoints;
    int bonusTreePoints;
    int totemExperienceTicks;
    final EnumMap<WerewolfTreeSkill, Integer> treeSkills = new EnumMap<>(WerewolfTreeSkill.class);
    final EnumSet<WerewolfAbility> abilities = EnumSet.noneOf(WerewolfAbility.class);
    /** Learned switchable abilities the player has turned off; everything else stays on. */
    final EnumSet<WerewolfAbility> disabledAbilities = EnumSet.noneOf(WerewolfAbility.class);

    int grant(int amount, int maxLevel) {
        if (level >= maxLevel || amount <= 0) return 0;
        int levelsGained = 0;
        experience = (int) Math.min(Integer.MAX_VALUE, (long) experience + amount);
        while (level < maxLevel) {
            int needed = WerewolfData.experienceForNextLevel(level, maxLevel);
            if (experience < needed) break;
            experience -= needed;
            level++;
            levelsGained++;
        }
        if (level >= maxLevel) experience = 0;
        return levelsGained;
    }

    /** Keep the existing shared fractional balance, but do decimal arithmetic before flooring. */
    int credit(BigDecimal award, int maxLevel) {
        if (level >= maxLevel || award.signum() <= 0) return 0;
        BigDecimal total = award.add(BigDecimal.valueOf(experienceGainRemainder));
        int wholePoints = total.min(BigDecimal.valueOf(Integer.MAX_VALUE)).intValue();
        experienceGainRemainder = wholePoints == Integer.MAX_VALUE ? 0.0D
                : total.subtract(BigDecimal.valueOf(wholePoints)).doubleValue();
        int levelsGained = grant(wholePoints, maxLevel);
        if (level >= maxLevel) experienceGainRemainder = 0.0D;
        return levelsGained;
    }

    void resetAllocations() {
        treeSkills.clear();
        abilities.clear();
        disabledAbilities.clear();
        bonusSkillPoints = bonusTreePoints = 0;
        trialStage = 0;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("AlphaDefeated", alphaDefeated);
        if (trialStage != 0) tag.putInt("TrialStage", trialStage);
        tag.putInt("Level", level);
        tag.putInt("Experience", experience);
        tag.putDouble("ExperienceGainRemainder", experienceGainRemainder);
        tag.putInt("BonusSkillPoints", bonusSkillPoints);
        tag.putInt("BonusTreePoints", bonusTreePoints);
        tag.putInt("TotemExperienceTicks", totemExperienceTicks);
        CompoundTag treeTag = new CompoundTag();
        for (Map.Entry<WerewolfTreeSkill, Integer> entry : treeSkills.entrySet()) {
            treeTag.putInt(entry.getKey().id(), entry.getValue());
        }
        tag.put("TreeSkills", treeTag);
        ListTag abilityTag = new ListTag();
        for (WerewolfAbility ability : abilities) abilityTag.add(StringTag.valueOf(ability.id()));
        tag.put("Abilities", abilityTag);
        ListTag disabledTag = new ListTag();
        for (WerewolfAbility ability : disabledAbilities) disabledTag.add(StringTag.valueOf(ability.id()));
        tag.put("DisabledAbilities", disabledTag);
    }

    void load(CompoundTag tag) {
        alphaDefeated = tag.getBoolean("AlphaDefeated");
        trialStage = net.minecraft.util.Mth.clamp(tag.getInt("TrialStage"), 0, StageTrialType.MAX_STAGE);
        level = Math.max(1, Math.min(WerewolfData.MAX_LEVEL_LIMIT, tag.getInt("Level")));
        experience = Math.max(0, tag.getInt("Experience"));
        double storedRemainder = tag.contains("ExperienceGainRemainder")
                ? tag.getDouble("ExperienceGainRemainder") : 0.0D;
        experienceGainRemainder = Double.isFinite(storedRemainder)
                && storedRemainder >= 0.0D && storedRemainder < 1.0D ? storedRemainder : 0.0D;
        bonusSkillPoints = tag.getInt("BonusSkillPoints");
        bonusTreePoints = tag.getInt("BonusTreePoints");
        totemExperienceTicks = Math.max(0, Math.min(WerewolfData.BADGE_XP_INTERVAL_TICKS, tag.getInt("TotemExperienceTicks")));
        treeSkills.clear();
        CompoundTag treeTag = tag.getCompound("TreeSkills");
        for (WerewolfTreeSkill skill : WerewolfTreeSkill.values()) setTreeSkillRank(skill, treeTag.getInt(skill.id()));
        abilities.clear();
        ListTag abilityTag = tag.getList("Abilities", Tag.TAG_STRING);
        for (int i = 0; i < abilityTag.size(); i++) {
            WerewolfAbility ability = WerewolfAbility.byName(abilityTag.getString(i));
            if (ability != null) abilities.add(ability);
        }
        // Optional since 1.3.1: older saves have no switched-off abilities.
        disabledAbilities.clear();
        ListTag disabledTag = tag.getList("DisabledAbilities", net.minecraft.nbt.Tag.TAG_STRING);
        for (int i = 0; i < disabledTag.size(); i++) {
            WerewolfAbility ability = WerewolfAbility.byName(disabledTag.getString(i));
            if (ability != null && ability.switchable() && abilities.contains(ability)) disabledAbilities.add(ability);
        }
    }

    void copyFrom(WolfProgression other) {
        alphaDefeated = other.alphaDefeated;
        trialStage = other.trialStage;
        level = other.level;
        experience = other.experience;
        experienceGainRemainder = other.experienceGainRemainder;
        bonusSkillPoints = other.bonusSkillPoints;
        bonusTreePoints = other.bonusTreePoints;
        totemExperienceTicks = other.totemExperienceTicks;
        treeSkills.clear(); treeSkills.putAll(other.treeSkills);
        abilities.clear(); abilities.addAll(other.abilities);
        disabledAbilities.clear(); disabledAbilities.addAll(other.disabledAbilities);
    }

    void setTreeSkillRank(WerewolfTreeSkill skill, int rank) {
        int clamped = Math.max(0, Math.min(skill.maxRank(), rank));
        if (clamped == 0) treeSkills.remove(skill);
        else treeSkills.put(skill, clamped);
    }

    boolean isDefault() {
        return !alphaDefeated && trialStage == 0 && level == 1 && experience == 0 && experienceGainRemainder == 0.0D
                && bonusSkillPoints == 0 && bonusTreePoints == 0 && totemExperienceTicks == 0
                && treeSkills.isEmpty() && abilities.isEmpty() && disabledAbilities.isEmpty();
    }
}

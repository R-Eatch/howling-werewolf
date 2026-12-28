package com.howlingwerewolf.capability;

import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.WerewolfSkinIds;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfTreeSkill;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.common.util.INBTSerializable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WerewolfData implements INBTSerializable<CompoundTag> {
    public static final int CURRENT_DATA_VERSION = 2;
    private static final int BADGE_XP_INTERVAL_TICKS = 20 * 60;
    public static final double BASE_EXPERIENCE_SCALE = 0.7D;
    public static final int DEFAULT_MAX_LEVEL = 20;
    public static final int MAX_LEVEL_LIMIT = 25;
    public static final int LEVEL_ONE_SKILL_POINTS = 2;
    public static final int LEVEL_ONE_TREE_POINTS = 5;

    private final InstinctState instinct = new InstinctState();
    private boolean werewolf;
    private boolean infected;
    private boolean moonForced;
    private WerewolfForm form = WerewolfForm.HUMAN;
    private String skinId = WerewolfModelSet.MODERN.defaultSkinId();
    private WerewolfModelSet modelSet = WerewolfModelSet.MODERN;
    private boolean modernPlayerModel;
    private boolean glowingEyes = true;
    private boolean alphaDefeated;
    private int trialStage;
    private boolean nightVisionEnabled = true;
    private int level = 1;
    private int experience;
    private double experienceGainRemainder;
    private int bonusSkillPoints;
    private int bonusTreePoints;
    private int clawHotbarSlot = 1;
    private long awakeningDayTime = -1L;
    private long wolfSpiritCooldownEnd;
    private long wolfSpiritExpireTime;
    private long bloodyBiteCooldownEnd;
    private long pounceCooldownEnd;
    private long seismicHowlCooldownEnd;
    private com.howlingwerewolf.ability.PounceAbility.Flight pounceFlight;
    private long scentTrackingCooldownEnd;
    private long scentTrackingExpireTime;
    private com.howlingwerewolf.ability.ScentTracking.Mode scentMode =
            com.howlingwerewolf.ability.ScentTracking.Mode.ALL_CREATURES;
    private String scentTrackedEntityId = "";
    private long moonbloodSurgeCooldownEnd;
    private long moonbloodCrashTime;
    private long moonbloodCrashVisualEnd;
    private int totemExperienceTicks;
    /** Server maximum carried only by S2C snapshots; zero means use this side's loaded config. */
    private int syncedMaxLevel;

    // Client-side only. Never write server settings to a save or to the client's common config.
    private Boolean syncedInstinct, syncedMoonBlessing, syncedMoonfall;

    public void setSyncedRules(boolean instinct, boolean moonBlessing, boolean moonfall) {
        syncedInstinct = instinct;
        syncedMoonBlessing = moonBlessing;
        syncedMoonfall = moonfall;
    }

    public boolean instinctEnabled() {
        return syncedInstinct != null ? syncedInstinct : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_INSTINCT.get();
    }

    public boolean moonfallEnabled() {
        return syncedMoonfall != null ? syncedMoonfall : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_MOONFALL.get();
    }

    public boolean moonBlessingEnabled() {
        return syncedMoonBlessing != null ? syncedMoonBlessing : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_FULL_MOON_BUFF.get();
    }
    private final EnumMap<WerewolfTreeSkill, Integer> treeSkills = new EnumMap<>(WerewolfTreeSkill.class);
    private final EnumSet<WerewolfAbility> abilities = EnumSet.noneOf(WerewolfAbility.class);
    /** Learned switchable abilities the player has turned off; everything else stays on. */
    private final EnumSet<WerewolfAbility> disabledAbilities = EnumSet.noneOf(WerewolfAbility.class);
    private boolean equipmentShown = true;
    private boolean noCooldown;
    private boolean spiritRegistryInitialized;
    private final List<UUID> spiritWolfIds = new ArrayList<>();

    public InstinctState instinct() { return instinct; }
    public boolean isWerewolf() { return werewolf; }
    public boolean isTransformed() { return form != WerewolfForm.HUMAN; }
    public boolean isInfected() { return infected; }
    public boolean isMoonForced() { return moonForced; }
    public WerewolfForm getForm() { return form; }
    public WerewolfSkin getSkin() { return WerewolfSkin.classicFor(skinId); }
    public String getSkinId() { return skinId; }
    public WerewolfModelSet getModelSet() { return modelSet; }
    public boolean prefersModernPlayerModel() { return modernPlayerModel; }
    public void setModernPlayerModel(boolean value) { modernPlayerModel = value; }
    /** Whether emissive eyes render on the transformed werewolf model; defaults to true. */
    public boolean glowsEyes() { return glowingEyes; }
    public void setGlowingEyes(boolean value) { glowingEyes = value; }
    /** Whether worn armour and elytra show on the transformed werewolf model; a cosmetic preference like the coat. */
    public boolean showsEquipment() { return equipmentShown; }
    public void setEquipmentShown(boolean value) { equipmentShown = value; }
    /** Debug mode toggled by /howlingwerewolf werewolf nocooldown (or /hw werewolf nocooldown): active abilities incur zero cooldown. */
    public boolean isNoCooldown() { return noCooldown; }
    public void setNoCooldown(boolean value) { noCooldown = value; }
    public void clearAbilityCooldowns() {
        wolfSpiritCooldownEnd = 0L;
        bloodyBiteCooldownEnd = 0L;
        pounceCooldownEnd = 0L;
        seismicHowlCooldownEnd = 0L;
        scentTrackingCooldownEnd = 0L;
        moonbloodSurgeCooldownEnd = 0L;
    }
    public boolean isBeastMode() { return form == WerewolfForm.BEAST; }
    public boolean isQuadrupedMode() { return form == WerewolfForm.QUADRUPED; }
    public boolean hasDefeatedAlpha() { return alphaDefeated; }
    public int getTrialStage() { return trialStage; }
    public void setTrialStage(int stage) { trialStage = Math.clamp(stage, 0, StageTrialType.MAX_STAGE); }
    public boolean hasClearedTrial(StageTrialType stage) { return trialStage >= stage.stageNumber(); }
    public boolean hasClearedAllStageTrials() { return trialStage >= StageTrialType.MAX_STAGE; }
    public WerewolfTitle getTitle() { return WerewolfTitle.resolve(trialStage, alphaDefeated); }
    public boolean isNightVisionEnabled() { return nightVisionEnabled; }
    public int getLevel() { return level; }
    public int getExperience() { return experience; }
    public double getExperienceGainRemainder() { return experienceGainRemainder; }
    public int getClawHotbarSlot() { return clawHotbarSlot; }
    public long getAwakeningDayTime() { return awakeningDayTime; }
    public long getWolfSpiritCooldownEnd() { return wolfSpiritCooldownEnd; }
    public long getWolfSpiritExpireTime() { return wolfSpiritExpireTime; }
    public long getBloodyBiteCooldownEnd() { return bloodyBiteCooldownEnd; }
    public long getPounceCooldownEnd() { return pounceCooldownEnd; }
    public long getSeismicHowlCooldownEnd() { return seismicHowlCooldownEnd; }
    public com.howlingwerewolf.ability.PounceAbility.Flight getPounceFlight() { return pounceFlight; }
    public long getScentTrackingCooldownEnd() { return scentTrackingCooldownEnd; }
    public long getScentTrackingExpireTime() { return scentTrackingExpireTime; }
    public com.howlingwerewolf.ability.ScentTracking.Mode getScentMode() { return scentMode; }
    public String getScentTrackedEntityId() { return scentTrackedEntityId; }
    public long getMoonbloodSurgeCooldownEnd() { return moonbloodSurgeCooldownEnd; }
    public long getMoonbloodCrashTime() { return moonbloodCrashTime; }
    public long getMoonbloodCrashVisualEnd() { return moonbloodCrashVisualEnd; }
    public int getTotemExperienceTicks() { return totemExperienceTicks; }
    public boolean isSpiritRegistryInitialized() { return spiritRegistryInitialized; }
    public void markSpiritRegistryInitialized() { spiritRegistryInitialized = true; }
    public List<UUID> getSpiritWolfIds() { return spiritWolfIds; }
    public static int getMaxLevel() { return HWConfig.MAX_WEREWOLF_LEVEL.get(); }
    public int getEffectiveMaxLevel() { return syncedMaxLevel > 0 ? syncedMaxLevel : getMaxLevel(); }

    public double clawDamageMultiplier() {
        return 1.0D + getTreeSkillRank(WerewolfTreeSkill.DAMAGE) * 0.30D;
    }

    public void setWerewolf(boolean value) {
        werewolf = value;
        if (!value) {
            form = WerewolfForm.HUMAN;
            scentTrackingExpireTime = 0L;
            instinct.clear();
        }
    }
    public void setTransformed(boolean value) {
        if (!value || !werewolf) { form = WerewolfForm.HUMAN; scentTrackingExpireTime = 0L; }
        else if (form == WerewolfForm.HUMAN) form = WerewolfForm.WEREWOLF;
    }
    public void setInfected(boolean value) { infected = value; }
    public void setMoonForced(boolean value) { moonForced = value; }
    public void setSkin(WerewolfSkin value) { setSkinId(value == null ? null : value.getId()); }
    public void setSkinId(String value) { setAppearance(WerewolfModelSet.CLASSIC, value); }
    public void setAppearance(WerewolfModelSet set, String value) {
        modelSet = set == null ? WerewolfModelSet.CLASSIC : set;
        skinId = WerewolfSkinIds.normalize(value, modelSet);
    }
    public void setForm(WerewolfForm value) {
        WerewolfForm requested = value == null ? WerewolfForm.HUMAN : value;
        if (!werewolf || requested == WerewolfForm.HUMAN) {
            form = WerewolfForm.HUMAN;
            scentTrackingExpireTime = 0L;
        } else if (requested == WerewolfForm.QUADRUPED && !hasAbility(WerewolfAbility.QUADRUPED_FORM)) {
            form = WerewolfForm.WEREWOLF;
        } else if (requested == WerewolfForm.BEAST && !alphaDefeated) {
            form = WerewolfForm.WEREWOLF;
        } else {
            form = requested;
        }
    }
    public void setBeastMode(boolean value) {
        if (value) setForm(WerewolfForm.BEAST);
        else if (form == WerewolfForm.BEAST) form = WerewolfForm.WEREWOLF;
    }
    public void setQuadrupedMode(boolean value) {
        if (value) setForm(WerewolfForm.QUADRUPED);
        else if (form == WerewolfForm.QUADRUPED) form = WerewolfForm.WEREWOLF;
    }
    public void setAlphaDefeated(boolean value) {
        alphaDefeated = value;
        if (!value && form == WerewolfForm.BEAST) form = WerewolfForm.WEREWOLF;
    }
    public void setNightVisionEnabled(boolean value) { nightVisionEnabled = value; }
    public void setExperience(int value) { experience = Math.max(0, value); }
    public void setAwakeningDayTime(long value) { awakeningDayTime = value; }
    public void setWolfSpiritCooldownEnd(long value) { wolfSpiritCooldownEnd = Math.max(0L, value); }
    public void setWolfSpiritExpireTime(long value) { wolfSpiritExpireTime = Math.max(0L, value); }
    public void setBloodyBiteCooldownEnd(long value) { bloodyBiteCooldownEnd = Math.max(0L, value); }
    public void setPounceCooldownEnd(long value) { pounceCooldownEnd = Math.max(0L, value); }
    public void setSeismicHowlCooldownEnd(long value) { seismicHowlCooldownEnd = Math.max(0L, value); }
    public void setPounceFlight(com.howlingwerewolf.ability.PounceAbility.Flight flight) { pounceFlight = flight; }
    public void setScentTrackingCooldownEnd(long value) { scentTrackingCooldownEnd = Math.max(0L, value); }
    public void setScentTrackingExpireTime(long value) { scentTrackingExpireTime = Math.max(0L, value); }
    public void setScentMode(com.howlingwerewolf.ability.ScentTracking.Mode mode) {
        scentMode = mode == null ? com.howlingwerewolf.ability.ScentTracking.Mode.ALL_CREATURES : mode;
    }
    public void setScentTrackedEntityId(String id) {
        scentTrackedEntityId = id == null ? "" : id.trim();
    }
    public void setMoonbloodSurgeCooldownEnd(long value) { moonbloodSurgeCooldownEnd = Math.max(0L, value); }
    public void setMoonbloodCrashTime(long value) { moonbloodCrashTime = Math.max(0L, value); }
    public void setMoonbloodCrashVisualEnd(long value) { moonbloodCrashVisualEnd = Math.max(0L, value); }
    public void setTotemExperienceTicks(int value) { totemExperienceTicks = Math.max(0, Math.min(BADGE_XP_INTERVAL_TICKS, value)); }
    public void setClawHotbarSlot(int value) { clawHotbarSlot = Math.max(0, Math.min(8, value)); }

    public void setLevel(int value) {
        level = Math.max(1, Math.min(getMaxLevel(), value));
        experience = 0;
        experienceGainRemainder = 0.0D;
    }

    public int getTreeSkillRank(WerewolfTreeSkill skill) { return treeSkills.getOrDefault(skill, 0); }
    public void setTreeSkillRank(WerewolfTreeSkill skill, int rank) {
        int clamped = Math.max(0, Math.min(skill.maxRank(), rank));
        if (clamped == 0) treeSkills.remove(skill);
        else treeSkills.put(skill, clamped);
    }
    public boolean hasAbility(WerewolfAbility ability) { return abilities.contains(ability); }
    /** Learned and switched on: what gameplay checks for a switchable ability. */
    public boolean usesAbility(WerewolfAbility ability) { return abilities.contains(ability) && !disabledAbilities.contains(ability); }
    public boolean isAbilityDisabled(WerewolfAbility ability) { return disabledAbilities.contains(ability); }
    /** Flips a learned switchable ability on or off; returns false when there is nothing to flip. */
    public boolean toggleAbility(WerewolfAbility ability) {
        if (ability == null || !ability.switchable() || !abilities.contains(ability)) return false;
        if (!disabledAbilities.remove(ability)) disabledAbilities.add(ability);
        return true;
    }
    public void setAbility(WerewolfAbility ability, boolean unlocked) {
        if (unlocked) abilities.add(ability); else abilities.remove(ability);
        if (!unlocked) disabledAbilities.remove(ability);
        if (!abilities.contains(WerewolfAbility.QUADRUPED_FORM) && form == WerewolfForm.QUADRUPED) {
            form = WerewolfForm.WEREWOLF;
        }
    }

    public int getSpentTreePoints() { return treeSkills.values().stream().mapToInt(Integer::intValue).sum(); }
    public int getSpentSkillPoints() { return abilities.stream().mapToInt(WerewolfAbility::cost).sum(); }
    public static int treePointsForLevel(int value) {
        return treePointsForLevel(value, getMaxLevel());
    }
    public static int treePointsForLevel(int value, int maxLevel) {
        int clamped = Math.max(1, Math.min(maxLevel, value));
        return LEVEL_ONE_TREE_POINTS + (clamped - 1) * 2;
    }
    public static int skillPointsForLevel(int value) {
        return skillPointsForLevel(value, getMaxLevel());
    }
    public static int skillPointsForLevel(int value, int maxLevel) {
        int clamped = Math.max(1, Math.min(maxLevel, value));
        return LEVEL_ONE_SKILL_POINTS + clamped - 1;
    }
    public int getEarnedTreePoints() { return treePointsForLevel(level, getEffectiveMaxLevel()); }
    public int getEarnedSkillPoints() { return skillPointsForLevel(level, getEffectiveMaxLevel()); }
    public int getAvailableTreePoints() {
        return Math.max(0, getEarnedTreePoints() + bonusTreePoints - getSpentTreePoints());
    }
    public int getAvailableSkillPoints() {
        return Math.max(0, getEarnedSkillPoints() + bonusSkillPoints - getSpentSkillPoints());
    }
    public void setAvailableTreePoints(int desired) {
        bonusTreePoints = Math.max(0, desired) - getEarnedTreePoints() + getSpentTreePoints();
    }
    public void setAvailableSkillPoints(int desired) {
        bonusSkillPoints = Math.max(0, desired) - getEarnedSkillPoints() + getSpentSkillPoints();
    }
    public void addBonusSkillPoints(int amount) { bonusSkillPoints = Math.max(0, bonusSkillPoints + amount); }
    public void addBonusTreePoints(int amount) { bonusTreePoints = Math.max(0, bonusTreePoints + amount); }

    public boolean upgradeTreeSkill(WerewolfTreeSkill skill) {
        int current = getTreeSkillRank(skill);
        if (!werewolf || getAvailableTreePoints() <= 0 || current >= skill.maxRank()) return false;
        treeSkills.put(skill, current + 1);
        return true;
    }

    public boolean unlockAbility(WerewolfAbility ability) {
        if (!werewolf || abilities.contains(ability) || getAvailableSkillPoints() < ability.cost()) return false;
        abilities.add(ability);
        disabledAbilities.remove(ability);
        return true;
    }

    public static int experienceForNextLevel(int currentLevel) {
        return experienceForNextLevel(currentLevel, getMaxLevel());
    }
    public static int experienceForNextLevel(int currentLevel, int maxLevel) {
        return currentLevel >= maxLevel ? 0 : 25 * (2 * currentLevel + 1);
    }
    public int getExperienceForNextLevel() { return experienceForNextLevel(level, getEffectiveMaxLevel()); }
    public static int cumulativeExperienceForLevel(int targetLevel) {
        int clamped = Math.max(1, Math.min(getMaxLevel(), targetLevel));
        return 25 * (clamped * clamped - 1);
    }
    public int addExperience(int amount) {
        int maxLevel = getMaxLevel();
        if (!werewolf || level >= maxLevel || amount <= 0) return 0;
        int levelsGained = 0;
        experience = (int) Math.min(Integer.MAX_VALUE, (long) experience + amount);
        while (level < maxLevel) {
            int needed = experienceForNextLevel(level);
            if (experience < needed) break;
            experience -= needed;
            level++;
            levelsGained++;
        }
        if (level >= maxLevel) experience = 0;
        return levelsGained;
    }

    /** Applies the server growth-rate setting while preserving fractional XP between awards. */
    public int addScaledExperience(int amount) {
        return addScaledExperience(amount, 1.0);
    }

    public int addScaledExperience(int amount, double bonus) {
        if (!werewolf || level >= getMaxLevel() || amount <= 0 || !Double.isFinite(bonus) || bonus <= 0) return 0;
        BigDecimal hunting = BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(BASE_EXPERIENCE_SCALE))
                .multiply(BigDecimal.valueOf(HWConfig.WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER.get()))
                .multiply(BigDecimal.valueOf(bonus));
        return creditExperience(hunting);
    }

    /** The badge timer belongs to the player, so additional badges never accelerate it. */
    public boolean advanceBadgeTimer(boolean equipped) {
        if (!werewolf || !equipped || level >= getMaxLevel() || HWConfig.ALPHA_BADGE_EXPERIENCE_PER_MINUTE.get() == 0
                || HWConfig.WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER.get() <= 0.0D) {
            totemExperienceTicks = 0;
            return false;
        }
        if (++totemExperienceTicks < BADGE_XP_INTERVAL_TICKS) return false;
        totemExperienceTicks = 0;
        return true;
    }

    public record BadgePayout(boolean receivedXp, int levelsGained) {}

    public BadgePayout awardBadgeExperience() {
        int before = experience;
        int levels = creditExperience(HWConfig.alphaBadgeXpRate());
        return new BadgePayout(levels > 0 || experience > before, levels);
    }

    /** Keep the existing shared fractional balance, but do decimal arithmetic before flooring. */
    private int creditExperience(BigDecimal award) {
        if (!werewolf || level >= getMaxLevel() || award.signum() <= 0) return 0;
        BigDecimal total = award.add(BigDecimal.valueOf(experienceGainRemainder));
        int wholePoints = total.min(BigDecimal.valueOf(Integer.MAX_VALUE)).intValue();
        experienceGainRemainder = wholePoints == Integer.MAX_VALUE ? 0.0D
                : total.subtract(BigDecimal.valueOf(wholePoints)).doubleValue();
        int levelsGained = addExperience(wholePoints);
        if (level >= getMaxLevel()) experienceGainRemainder = 0.0D;
        return levelsGained;
    }

    public void resetTreeSkills() { treeSkills.clear(); }
    public void resetAbilities() {
        abilities.clear();
        disabledAbilities.clear();
        if (form == WerewolfForm.QUADRUPED) form = WerewolfForm.WEREWOLF;
    }
    public boolean canResetProgression() { return werewolf && level > 5; }
    public boolean resetProgressionWithLevelCost() {
        if (!canResetProgression()) return false;
        instinct.clear();
        level -= 5;
        experience = 0;
        experienceGainRemainder = 0.0D;
        trialStage = 0;
        bonusSkillPoints = 0;
        bonusTreePoints = 0;
        treeSkills.clear();
        abilities.clear();
        disabledAbilities.clear();
        if (form != WerewolfForm.HUMAN) form = WerewolfForm.WEREWOLF;
        wolfSpiritCooldownEnd = 0L;
        wolfSpiritExpireTime = 0L;
        bloodyBiteCooldownEnd = 0L;
        pounceCooldownEnd = 0L;
        seismicHowlCooldownEnd = 0L;
        pounceFlight = null;
        scentTrackingCooldownEnd = 0L;
        scentTrackingExpireTime = 0L;
        scentTrackedEntityId = "";
        moonbloodSurgeCooldownEnd = 0L;
        moonbloodCrashTime = 0L;
        moonbloodCrashVisualEnd = 0L;
        return true;
    }
    public void prepareAfterDeath() {
        instinct.clear();
        form = WerewolfForm.HUMAN;
        moonForced = false;
        moonbloodCrashTime = 0L;
        moonbloodCrashVisualEnd = 0L;
        scentTrackingExpireTime = 0L;
    }

    /** Returns true only for a fully default state, including cosmetic preferences. */
    public boolean isDefaultState() {
        return instinct.empty() && !werewolf && form == WerewolfForm.HUMAN && !infected && !moonForced && !alphaDefeated && trialStage == 0
                && modelSet == WerewolfModelSet.MODERN && skinId.equals(WerewolfModelSet.MODERN.defaultSkinId()) && equipmentShown
                && !modernPlayerModel && glowingEyes
                && nightVisionEnabled && level == 1 && experience == 0
                && experienceGainRemainder == 0.0D
                && bonusSkillPoints == 0 && bonusTreePoints == 0 && clawHotbarSlot == 1
                && awakeningDayTime == -1L && wolfSpiritCooldownEnd == 0L
                && wolfSpiritExpireTime == 0L && bloodyBiteCooldownEnd == 0L
                && seismicHowlCooldownEnd == 0L
                && pounceCooldownEnd == 0L && scentTrackingCooldownEnd == 0L && scentTrackingExpireTime == 0L
                && scentMode == com.howlingwerewolf.ability.ScentTracking.Mode.ALL_CREATURES && scentTrackedEntityId.isEmpty()
                && moonbloodSurgeCooldownEnd == 0L && moonbloodCrashTime == 0L && moonbloodCrashVisualEnd == 0L
                && totemExperienceTicks == 0 && !noCooldown && getSpentTreePoints() == 0 && abilities.isEmpty()
                && disabledAbilities.isEmpty()
                && spiritWolfIds.isEmpty();
    }

    public void reset() {
        instinct.clear();
        // The chosen coat is a player preference; curing and reawakening preserve it.
        werewolf = false;
        infected = false;
        moonForced = false;
        form = WerewolfForm.HUMAN;
        alphaDefeated = false;
        trialStage = 0;
        nightVisionEnabled = true;
        level = 1;
        experience = 0;
        experienceGainRemainder = 0.0D;
        bonusSkillPoints = 0;
        bonusTreePoints = 0;
        clawHotbarSlot = 1;
        awakeningDayTime = -1L;
        wolfSpiritCooldownEnd = 0L;
        wolfSpiritExpireTime = 0L;
        bloodyBiteCooldownEnd = 0L;
        pounceCooldownEnd = 0L;
        seismicHowlCooldownEnd = 0L;
        pounceFlight = null;
        scentTrackingCooldownEnd = 0L;
        scentTrackingExpireTime = 0L;
        scentMode = com.howlingwerewolf.ability.ScentTracking.Mode.ALL_CREATURES;
        scentTrackedEntityId = "";
        moonbloodSurgeCooldownEnd = 0L;
        moonbloodCrashTime = 0L;
        moonbloodCrashVisualEnd = 0L;
        totemExperienceTicks = 0;
        noCooldown = false;
        treeSkills.clear();
        abilities.clear();
        disabledAbilities.clear();
        spiritWolfIds.clear();
        syncedMaxLevel = 0;
    }

    public void copyFrom(WerewolfData other) {
        instinct.copyFrom(other.instinct);
        werewolf = other.werewolf;
        infected = other.infected;
        moonForced = other.moonForced;
        form = other.form;
        skinId = other.skinId;
        modelSet = other.modelSet;
        modernPlayerModel = other.modernPlayerModel;
        glowingEyes = other.glowingEyes;
        equipmentShown = other.equipmentShown;
        alphaDefeated = other.alphaDefeated;
        trialStage = other.trialStage;
        nightVisionEnabled = other.nightVisionEnabled;
        level = other.level;
        experience = other.experience;
        experienceGainRemainder = other.experienceGainRemainder;
        bonusSkillPoints = other.bonusSkillPoints;
        bonusTreePoints = other.bonusTreePoints;
        clawHotbarSlot = other.clawHotbarSlot;
        awakeningDayTime = other.awakeningDayTime;
        wolfSpiritCooldownEnd = other.wolfSpiritCooldownEnd;
        wolfSpiritExpireTime = other.wolfSpiritExpireTime;
        bloodyBiteCooldownEnd = other.bloodyBiteCooldownEnd;
        pounceCooldownEnd = other.pounceCooldownEnd;
        seismicHowlCooldownEnd = other.seismicHowlCooldownEnd;
        pounceFlight = null;
        scentTrackingCooldownEnd = other.scentTrackingCooldownEnd;
        scentTrackingExpireTime = other.scentTrackingExpireTime;
        scentMode = other.scentMode;
        scentTrackedEntityId = other.scentTrackedEntityId;
        moonbloodSurgeCooldownEnd = other.moonbloodSurgeCooldownEnd;
        moonbloodCrashTime = other.moonbloodCrashTime;
        moonbloodCrashVisualEnd = other.moonbloodCrashVisualEnd;
        totemExperienceTicks = other.totemExperienceTicks;
        noCooldown = other.noCooldown;
        syncedMaxLevel = other.syncedMaxLevel;
        treeSkills.clear(); treeSkills.putAll(other.treeSkills);
        abilities.clear(); abilities.addAll(other.abilities);
        disabledAbilities.clear(); disabledAbilities.addAll(other.disabledAbilities);
        spiritRegistryInitialized = other.spiritRegistryInitialized;
        spiritWolfIds.clear(); spiritWolfIds.addAll(other.spiritWolfIds);
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", CURRENT_DATA_VERSION);
        tag.putBoolean("Werewolf", werewolf);
        if (!instinct.empty()) tag.put("Instinct", instinct.save());
        tag.putBoolean("Infected", infected);
        tag.putBoolean("MoonForced", moonForced);
        tag.putString("Form", form.id());
        tag.putString("Skin", skinId);
        tag.putString("ModelSet", modelSet.id());
        tag.putBoolean("ModernPlayerModel", modernPlayerModel);
        tag.putBoolean("GlowingEyes", glowingEyes);
        tag.putBoolean("ShowEquipment", equipmentShown);
        tag.putBoolean("AlphaDefeated", alphaDefeated);
        if (trialStage != 0) tag.putInt("TrialStage", trialStage);
        tag.putBoolean("NightVisionEnabled", nightVisionEnabled);
        tag.putInt("Level", level);
        tag.putInt("Experience", experience);
        tag.putDouble("ExperienceGainRemainder", experienceGainRemainder);
        tag.putInt("BonusSkillPoints", bonusSkillPoints);
        tag.putInt("BonusTreePoints", bonusTreePoints);
        tag.putInt("ClawHotbarSlot", clawHotbarSlot);
        tag.putLong("AwakeningDayTime", awakeningDayTime);
        tag.putLong("WolfSpiritCooldownEnd", wolfSpiritCooldownEnd);
        tag.putLong("WolfSpiritExpireTime", wolfSpiritExpireTime);
        if (spiritRegistryInitialized) tag.putBoolean("SpiritRegistryInitialized", true);
        tag.putLong("BloodyBiteCooldownEnd", bloodyBiteCooldownEnd);
        tag.putLong("PounceCooldownEnd", pounceCooldownEnd);
        tag.putLong("SeismicHowlCooldownEnd", seismicHowlCooldownEnd);
        tag.putLong("ScentTrackingCooldownEnd", scentTrackingCooldownEnd);
        tag.putLong("ScentTrackingExpireTime", scentTrackingExpireTime);
        tag.putString("ScentMode", scentMode.id());
        if (!scentTrackedEntityId.isEmpty()) tag.putString("ScentTrackedEntity", scentTrackedEntityId);
        tag.putLong("MoonbloodSurgeCooldownEnd", moonbloodSurgeCooldownEnd);
        tag.putLong("MoonbloodCrashTime", moonbloodCrashTime);
        if (moonbloodCrashVisualEnd != 0L) tag.putLong("MoonbloodCrashVisualEnd", moonbloodCrashVisualEnd);
        tag.putInt("TotemExperienceTicks", totemExperienceTicks);
        if (noCooldown) tag.putBoolean("NoCooldown", true);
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
        ListTag spiritTag = new ListTag();
        for (UUID id : spiritWolfIds) spiritTag.add(StringTag.valueOf(id.toString()));
        tag.put("SpiritWolves", spiritTag);
        return tag;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return serializeNBT();
    }

    public void deserializeNBT(CompoundTag tag) {
        boolean fresh = tag.isEmpty();
        tag = migrateData(tag);
        syncedMaxLevel = tag.contains("NetworkMaxLevel", Tag.TAG_INT)
                ? Math.max(1, Math.min(MAX_LEVEL_LIMIT, tag.getInt("NetworkMaxLevel"))) : 0;
        werewolf = tag.getBoolean("Werewolf");
        if (werewolf) instinct.load(tag.getCompound("Instinct"));
        else instinct.clear();
        infected = tag.getBoolean("Infected");
        moonForced = tag.getBoolean("MoonForced");
        form = WerewolfForm.byName(tag.getString("Form"));
        setAppearance(WerewolfModelSet.byId(tag.contains("ModelSet") ? tag.getString("ModelSet") : fresh ? "modern" : "classic"), tag.getString("Skin"));
        modernPlayerModel = tag.getBoolean("ModernPlayerModel");
        // Optional since 1.5.1: emissive werewolf eyes default to on.
        glowingEyes = !tag.contains("GlowingEyes") || tag.getBoolean("GlowingEyes");
        // Optional since 1.3.3: older saves show their equipment.
        equipmentShown = !tag.contains("ShowEquipment") || tag.getBoolean("ShowEquipment");
        alphaDefeated = tag.getBoolean("AlphaDefeated");
        setTrialStage(tag.getInt("TrialStage"));
        nightVisionEnabled = !tag.contains("NightVisionEnabled") || tag.getBoolean("NightVisionEnabled");
        level = Math.max(1, Math.min(getEffectiveMaxLevel(), tag.getInt("Level")));
        experience = Math.max(0, tag.getInt("Experience"));
        double storedRemainder = tag.contains("ExperienceGainRemainder")
                ? tag.getDouble("ExperienceGainRemainder") : 0.0D;
        experienceGainRemainder = Double.isFinite(storedRemainder)
                && storedRemainder >= 0.0D && storedRemainder < 1.0D ? storedRemainder : 0.0D;
        bonusSkillPoints = tag.getInt("BonusSkillPoints");
        bonusTreePoints = tag.getInt("BonusTreePoints");
        clawHotbarSlot = tag.contains("ClawHotbarSlot")
                ? Math.max(0, Math.min(8, tag.getInt("ClawHotbarSlot"))) : 1;
        awakeningDayTime = tag.contains("AwakeningDayTime") ? tag.getLong("AwakeningDayTime") : -1L;
        wolfSpiritCooldownEnd = Math.max(0L, tag.getLong("WolfSpiritCooldownEnd"));
        spiritRegistryInitialized = tag.getBoolean("SpiritRegistryInitialized");
        wolfSpiritExpireTime = Math.max(0L, tag.getLong("WolfSpiritExpireTime"));
        bloodyBiteCooldownEnd = Math.max(0L, tag.getLong("BloodyBiteCooldownEnd"));
        pounceCooldownEnd = Math.max(0L, tag.getLong("PounceCooldownEnd"));
        seismicHowlCooldownEnd = Math.max(0L, tag.getLong("SeismicHowlCooldownEnd"));
        pounceFlight = null;
        scentTrackingCooldownEnd = Math.max(0L, tag.getLong("ScentTrackingCooldownEnd"));
        scentTrackingExpireTime = Math.max(0L, tag.getLong("ScentTrackingExpireTime"));
        scentMode = com.howlingwerewolf.ability.ScentTracking.Mode.byId(tag.getString("ScentMode"));
        scentTrackedEntityId = tag.contains("ScentTrackedEntity", Tag.TAG_STRING)
                ? tag.getString("ScentTrackedEntity").trim() : "";
        moonbloodSurgeCooldownEnd = Math.max(0L, tag.getLong("MoonbloodSurgeCooldownEnd"));
        moonbloodCrashTime = Math.max(0L, tag.getLong("MoonbloodCrashTime"));
        moonbloodCrashVisualEnd = Math.max(0L, tag.getLong("MoonbloodCrashVisualEnd"));
        totemExperienceTicks = Math.max(0, Math.min(BADGE_XP_INTERVAL_TICKS, tag.getInt("TotemExperienceTicks")));
        noCooldown = tag.getBoolean("NoCooldown");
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
        spiritWolfIds.clear();
        ListTag spiritTag = tag.getList("SpiritWolves", Tag.TAG_STRING);
        for (int i = 0; i < spiritTag.size(); i++) {
            try { spiritWolfIds.add(UUID.fromString(spiritTag.getString(i))); }
            catch (IllegalArgumentException ignored) {}
        }
        if (!werewolf) {
            form = WerewolfForm.HUMAN;
            moonForced = false;
            experienceGainRemainder = 0.0D;
        }
        if (form == WerewolfForm.QUADRUPED && !abilities.contains(WerewolfAbility.QUADRUPED_FORM)) {
            form = WerewolfForm.WEREWOLF;
        }
        if (form == WerewolfForm.BEAST && !alphaDefeated) form = WerewolfForm.WEREWOLF;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        deserializeNBT(tag);
    }

    private static CompoundTag migrateData(CompoundTag source) {
        int version = source.contains("DataVersion", Tag.TAG_INT)
                ? Math.max(0, source.getInt("DataVersion")) : 0;
        if (version >= CURRENT_DATA_VERSION) return source;

        CompoundTag migrated = source.copy();
        if (version < 1) {
            // Version 0 is the unversioned 0.3.x schema. Its field names already match 0.4.0;
            // optional fields continue to use the backward-compatible defaults above.
            version = 1;
        }
        if (version < 2) {
            WerewolfForm legacyForm = migrated.getBoolean("BeastMode")
                    ? WerewolfForm.BEAST
                    : migrated.getBoolean("Transformed") ? WerewolfForm.WEREWOLF : WerewolfForm.HUMAN;
            migrated.putString("Form", legacyForm.id());
            migrated.putBoolean("AlphaDefeated", migrated.getBoolean("BeastMode"));
            migrated.remove("Transformed");
            migrated.remove("BeastMode");
            version = 2;
        }
        migrated.putInt("DataVersion", version);
        return migrated;
    }
}

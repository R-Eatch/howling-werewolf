package com.howlingwerewolf.capability;

import com.howlingwerewolf.trial.WerewolfTitle;
import com.howlingwerewolf.trial.stage.StageTrialType;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfSkin;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.WerewolfTreeSkill;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class WerewolfData {
    private static final MapCodec<CompoundTag> PERSISTENCE_CODEC = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
    public static final int CURRENT_DATA_VERSION = 2;
    static final int BADGE_XP_INTERVAL_TICKS = 20 * 60;
    public static final int DEFAULT_MAX_LEVEL = 20;
    public static final int MAX_LEVEL_LIMIT = 25;
    public static final int LEVEL_ONE_SKILL_POINTS = 2;
    public static final int LEVEL_ONE_TREE_POINTS = 5;

    private final InstinctState instinct = new InstinctState();
    private boolean werewolf;
    private boolean infected;
    private boolean moonForced;
    private WerewolfForm form = WerewolfForm.HUMAN;
    private final WolfAppearance appearance = new WolfAppearance();
    private WolfProgression growth = new WolfProgression();
    private WolfAbilityState effects = new WolfAbilityState();
    private transient boolean suspended;
    private transient boolean loadedIdentity;
    private boolean nightVisionEnabled = true;
    private int clawHotbarSlot = 1;
    private long awakeningDayTime = -1L;
    /** Server maximum carried only by S2C snapshots; zero means use this side's loaded config. */
    private int syncedMaxLevel;

    // Client-side only. Never write server settings to a save or to the client's common config.
    private record ClientRules(boolean instinct, boolean moonBlessing, boolean moonfall) {}
    private transient ClientRules clientRules;

    public void setSyncedRules(boolean instinct, boolean moonBlessing, boolean moonfall) {
        clientRules = new ClientRules(instinct, moonBlessing, moonfall);
    }

    public boolean instinctEnabled() {
        return clientRules != null ? clientRules.instinct() : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_INSTINCT.get();
    }

    public boolean moonfallEnabled() {
        return clientRules != null ? clientRules.moonfall() : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_MOONFALL.get();
    }

    public boolean moonBlessingEnabled() {
        return clientRules != null ? clientRules.moonBlessing() : HWConfig.SPEC.isLoaded() && HWConfig.ENABLE_FULL_MOON_BUFF.get();
    }
    private boolean noCooldown;

    public InstinctState instinct() { return instinct; }
    public boolean hasWolfBlood() { return werewolf || infected; }
    public boolean hasStoredIdentity() { return loadedIdentity; }
    public void suspendForConflict(boolean value) { suspended = value; }
    public boolean isSuspended() { return suspended; }
    public boolean isWerewolf() { return werewolf && !suspended; }
    public boolean isTransformed() { return getForm() != WerewolfForm.HUMAN; }
    public boolean isInfected() { return infected && !suspended; }
    public boolean isMoonForced() { return moonForced && !suspended; }
    public WerewolfForm getForm() { return suspended ? WerewolfForm.HUMAN : form; }
    public WerewolfSkin getSkin() { return WerewolfSkin.classicFor(appearance.skinId); }
    public String getSkinId() { return appearance.skinId; }
    public WerewolfModelSet getModelSet() { return appearance.modelSet; }
    public boolean prefersModernPlayerModel() { return appearance.modernPlayerModel; }
    public void setModernPlayerModel(boolean value) { appearance.modernPlayerModel = value; }
    /** Whether emissive eyes render on the transformed werewolf model; defaults to true. */
    public boolean glowsEyes() { return appearance.glowingEyes; }
    public void setGlowingEyes(boolean value) { appearance.glowingEyes = value; }
    /** Whether worn armour and elytra show on the transformed werewolf model; a cosmetic preference like the coat. */
    public boolean showsEquipment() { return appearance.equipmentShown; }
    public void setEquipmentShown(boolean value) { appearance.equipmentShown = value; }
    /** Debug mode toggled by /howlingwerewolf werewolf nocooldown (or /hw werewolf nocooldown): active abilities incur zero cooldown. */
    public boolean isNoCooldown() { return noCooldown; }
    public void setNoCooldown(boolean value) { noCooldown = value; }
    public void clearAbilityCooldowns() {
        effects.clearCooldowns();
    }
    public boolean isBeastMode() { return getForm() == WerewolfForm.BEAST; }
    public boolean isQuadrupedMode() { return getForm() == WerewolfForm.QUADRUPED; }
    public boolean hasDefeatedAlpha() { return growth.alphaDefeated; }
    public int getTrialStage() { return growth.trialStage; }
    public void setTrialStage(int stage) { growth.trialStage = Math.clamp(stage, 0, StageTrialType.MAX_STAGE); }
    public boolean hasClearedTrial(StageTrialType stage) { return growth.trialStage >= stage.stageNumber(); }
    public boolean hasClearedAllStageTrials() { return growth.trialStage >= StageTrialType.MAX_STAGE; }
    public WerewolfTitle getTitle() { return WerewolfTitle.resolve(growth.trialStage, growth.alphaDefeated); }
    public boolean isNightVisionEnabled() { return nightVisionEnabled; }
    public int getLevel() { return Math.min(growth.level, getEffectiveMaxLevel()); }
    public int getRawLevel() { return growth.level; }
    public int getExperience() { return growth.experience; }
    public double getExperienceGainRemainder() { return growth.experienceGainRemainder; }
    public int getClawHotbarSlot() { return clawHotbarSlot; }
    public long getAwakeningDayTime() { return awakeningDayTime; }
    public long getWolfSpiritCooldownEnd() { return effects.wolfSpiritCooldownEnd; }
    public long getWolfSpiritExpireTime() { return effects.wolfSpiritExpireTime; }
    public long getBloodyBiteCooldownEnd() { return effects.bloodyBiteCooldownEnd; }
    public long getPounceCooldownEnd() { return effects.pounceCooldownEnd; }
    public long getSeismicHowlCooldownEnd() { return effects.seismicHowlCooldownEnd; }
    public long getScentTrackingCooldownEnd() { return effects.scentTrackingCooldownEnd; }
    public long getScentTrackingExpireTime() { return effects.scentTrackingExpireTime; }
    public com.howlingwerewolf.ability.ScentTracking.Mode getScentMode() { return effects.scentMode; }
    public String getScentTrackedEntityId() { return effects.scentTrackedEntityId; }
    public long getMoonbloodSurgeCooldownEnd() { return effects.moonbloodSurgeCooldownEnd; }
    public long getMoonbloodCrashTime() { return effects.moonbloodCrashTime; }
    public long getMoonbloodCrashVisualEnd() { return effects.moonbloodCrashVisualEnd; }
    public int getTotemExperienceTicks() { return growth.totemExperienceTicks; }
    public boolean isSpiritRegistryInitialized() { return effects.spiritRegistryInitialized; }
    public void markSpiritRegistryInitialized() { effects.spiritRegistryInitialized = true; }
    public List<UUID> getSpiritWolfIds() { return effects.spiritWolfIds; }
    public static int getMaxLevel() { return HWConfig.SPEC.isLoaded() ? HWConfig.MAX_WEREWOLF_LEVEL.get() : DEFAULT_MAX_LEVEL; }
    public int getEffectiveMaxLevel() { return syncedMaxLevel > 0 ? syncedMaxLevel : getMaxLevel(); }

    public double clawDamageMultiplier() {
        return 1.0D + getTreeSkillRank(WerewolfTreeSkill.DAMAGE) * 0.30D;
    }

    public void setWerewolf(boolean value) {
        werewolf = value;
        if (!value) {
            form = WerewolfForm.HUMAN;
            effects.scentTrackingExpireTime = 0L;
            instinct.clear();
        }
    }
    public void setTransformed(boolean value) {
        if (!value || !werewolf) { form = WerewolfForm.HUMAN; effects.scentTrackingExpireTime = 0L; }
        else if (form == WerewolfForm.HUMAN) form = WerewolfForm.WEREWOLF;
    }
    public void setInfected(boolean value) { infected = value; }
    public void setMoonForced(boolean value) { moonForced = value; }
    public void setSkin(WerewolfSkin value) { setSkinId(value == null ? null : value.getId()); }
    public void setSkinId(String value) { setAppearance(WerewolfModelSet.CLASSIC, value); }
    public void setAppearance(WerewolfModelSet set, String value) {
        appearance.set(set, value);
    }
    public void setForm(WerewolfForm value) {
        WerewolfForm requested = value == null ? WerewolfForm.HUMAN : value;
        if (!werewolf || requested == WerewolfForm.HUMAN) {
            form = WerewolfForm.HUMAN;
            effects.scentTrackingExpireTime = 0L;
        } else if (requested == WerewolfForm.QUADRUPED && !hasAbility(WerewolfAbility.QUADRUPED_FORM)) {
            form = WerewolfForm.WEREWOLF;
        } else if (requested == WerewolfForm.BEAST && !growth.alphaDefeated) {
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
        growth.alphaDefeated = value;
        if (!value && form == WerewolfForm.BEAST) form = WerewolfForm.WEREWOLF;
    }
    public void setNightVisionEnabled(boolean value) { nightVisionEnabled = value; }
    public void setExperience(int value) { growth.experience = Math.max(0, value); }
    public void setAwakeningDayTime(long value) { awakeningDayTime = value; }
    public void setWolfSpiritCooldownEnd(long value) { effects.wolfSpiritCooldownEnd = Math.max(0L, value); }
    public void setWolfSpiritExpireTime(long value) { effects.wolfSpiritExpireTime = Math.max(0L, value); }
    public void setBloodyBiteCooldownEnd(long value) { effects.bloodyBiteCooldownEnd = Math.max(0L, value); }
    public void setPounceCooldownEnd(long value) { effects.pounceCooldownEnd = Math.max(0L, value); }
    public void setSeismicHowlCooldownEnd(long value) { effects.seismicHowlCooldownEnd = Math.max(0L, value); }
    public void setScentTrackingCooldownEnd(long value) { effects.scentTrackingCooldownEnd = Math.max(0L, value); }
    public void setScentTrackingExpireTime(long value) { effects.scentTrackingExpireTime = Math.max(0L, value); }
    public void setScentMode(com.howlingwerewolf.ability.ScentTracking.Mode mode) {
        effects.scentMode = mode == null ? com.howlingwerewolf.ability.ScentTracking.Mode.ALL_CREATURES : mode;
    }
    public void setScentTrackedEntityId(String id) {
        effects.scentTrackedEntityId = id == null ? "" : id.trim();
    }
    public void setMoonbloodSurgeCooldownEnd(long value) { effects.moonbloodSurgeCooldownEnd = Math.max(0L, value); }
    public void setMoonbloodCrashTime(long value) { effects.moonbloodCrashTime = Math.max(0L, value); }
    public void setMoonbloodCrashVisualEnd(long value) { effects.moonbloodCrashVisualEnd = Math.max(0L, value); }
    public void setTotemExperienceTicks(int value) { growth.totemExperienceTicks = Math.max(0, Math.min(BADGE_XP_INTERVAL_TICKS, value)); }
    public void setClawHotbarSlot(int value) { clawHotbarSlot = Math.max(0, Math.min(8, value)); }

    public void setLevel(int value) {
        growth.level = Math.max(1, Math.min(getMaxLevel(), value));
        growth.experience = 0;
        growth.experienceGainRemainder = 0.0D;
    }

    public int getTreeSkillRank(WerewolfTreeSkill skill) { return growth.treeSkills.getOrDefault(skill, 0); }
    public void setTreeSkillRank(WerewolfTreeSkill skill, int rank) {
        growth.setTreeSkillRank(skill, rank);
    }
    public boolean hasAbility(WerewolfAbility ability) { return !suspended && growth.abilities.contains(ability); }
    /** Learned and switched on: what gameplay checks for a switchable ability. */
    public boolean usesAbility(WerewolfAbility ability) { return !suspended && growth.abilities.contains(ability) && !growth.disabledAbilities.contains(ability); }
    public boolean isAbilityDisabled(WerewolfAbility ability) { return growth.disabledAbilities.contains(ability); }
    /** Flips a learned switchable ability on or off; returns false when there is nothing to flip. */
    public boolean toggleAbility(WerewolfAbility ability) {
        if (suspended || ability == null || !ability.switchable() || !growth.abilities.contains(ability)) return false;
        if (!growth.disabledAbilities.remove(ability)) growth.disabledAbilities.add(ability);
        return true;
    }
    public void setAbility(WerewolfAbility ability, boolean unlocked) {
        if (unlocked) growth.abilities.add(ability); else growth.abilities.remove(ability);
        if (!unlocked) growth.disabledAbilities.remove(ability);
        if (!growth.abilities.contains(WerewolfAbility.QUADRUPED_FORM) && form == WerewolfForm.QUADRUPED) {
            form = WerewolfForm.WEREWOLF;
        }
    }

    public int getSpentTreePoints() { return growth.treeSkills.values().stream().mapToInt(Integer::intValue).sum(); }
    public int getSpentSkillPoints() { return growth.abilities.stream().mapToInt(WerewolfAbility::cost).sum(); }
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
    public int getEarnedTreePoints() { return treePointsForLevel(growth.level, getEffectiveMaxLevel()); }
    public int getEarnedSkillPoints() { return skillPointsForLevel(growth.level, getEffectiveMaxLevel()); }
    public int getAvailableTreePoints() {
        return Math.max(0, getEarnedTreePoints() + growth.bonusTreePoints - getSpentTreePoints());
    }
    public int getAvailableSkillPoints() {
        return Math.max(0, getEarnedSkillPoints() + growth.bonusSkillPoints - getSpentSkillPoints());
    }
    public void setAvailableTreePoints(int desired) {
        growth.bonusTreePoints = Math.max(0, desired) - getEarnedTreePoints() + getSpentTreePoints();
    }
    public void setAvailableSkillPoints(int desired) {
        growth.bonusSkillPoints = Math.max(0, desired) - getEarnedSkillPoints() + getSpentSkillPoints();
    }
    public void addBonusSkillPoints(int amount) { growth.bonusSkillPoints = Math.max(0, growth.bonusSkillPoints + amount); }
    public void addBonusTreePoints(int amount) { growth.bonusTreePoints = Math.max(0, growth.bonusTreePoints + amount); }

    public boolean upgradeTreeSkill(WerewolfTreeSkill skill) {
        int current = getTreeSkillRank(skill);
        if (!isWerewolf() || getAvailableTreePoints() <= 0 || current >= skill.maxRank()) return false;
        growth.treeSkills.put(skill, current + 1);
        return true;
    }

    public boolean unlockAbility(WerewolfAbility ability) {
        if (!isWerewolf() || growth.abilities.contains(ability) || getAvailableSkillPoints() < ability.cost()) return false;
        growth.abilities.add(ability);
        growth.disabledAbilities.remove(ability);
        return true;
    }

    public static int experienceForNextLevel(int currentLevel) {
        return experienceForNextLevel(currentLevel, getMaxLevel());
    }
    public static int experienceForNextLevel(int currentLevel, int maxLevel) {
        return currentLevel >= maxLevel ? 0 : 25 * (2 * currentLevel + 1);
    }
    public int getExperienceForNextLevel() { return experienceForNextLevel(growth.level, getEffectiveMaxLevel()); }
    public static int cumulativeExperienceForLevel(int targetLevel) {
        int clamped = Math.max(1, Math.min(getMaxLevel(), targetLevel));
        return 25 * (clamped * clamped - 1);
    }
    public int addExperience(int amount) {
        return isWerewolf() ? growth.grant(amount, getEffectiveMaxLevel()) : 0;
    }

    /** Global baseline werewolf XP pacing factor introduced in v1.8.0 (0.7x relative to v1.7.0). */
    public static final double BASE_EXPERIENCE_SCALE = 0.7D;

    /** Applies the server growth-rate setting while preserving fractional XP between awards. */
    public int addScaledExperience(int amount) {
        return addScaledExperience(amount, 1.0);
    }

    public int addScaledExperience(int amount, double bonus) {
        if (!isWerewolf() || growth.level >= getMaxLevel() || amount <= 0 || !Double.isFinite(bonus) || bonus <= 0) return 0;
        BigDecimal hunting = BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(BASE_EXPERIENCE_SCALE))
                .multiply(BigDecimal.valueOf(HWConfig.WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER.get()))
                .multiply(BigDecimal.valueOf(bonus));
        return creditExperience(hunting);
    }

    /** The badge timer belongs to the player, so additional badges never accelerate it. */
    public boolean advanceBadgeTimer(boolean equipped) {
        if (!isWerewolf() || !equipped || growth.level >= getMaxLevel() || HWConfig.ALPHA_BADGE_EXPERIENCE_PER_MINUTE.get() == 0
                || HWConfig.WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER.get() <= 0.0D) {
            growth.totemExperienceTicks = 0;
            return false;
        }
        if (++growth.totemExperienceTicks < BADGE_XP_INTERVAL_TICKS) return false;
        growth.totemExperienceTicks = 0;
        return true;
    }

    public record BadgePayout(boolean receivedXp, int levelsGained) {}

    public BadgePayout awardBadgeExperience() {
        int before = growth.experience;
        int levels = creditExperience(HWConfig.alphaBadgeXpRate());
        return new BadgePayout(levels > 0 || growth.experience > before, levels);
    }

    private int creditExperience(BigDecimal award) {
        return isWerewolf() ? growth.credit(award, getEffectiveMaxLevel()) : 0;
    }

    public void resetTreeSkills() { growth.treeSkills.clear(); }
    public void resetAbilities() {
        growth.abilities.clear();
        growth.disabledAbilities.clear();
        if (form == WerewolfForm.QUADRUPED) form = WerewolfForm.WEREWOLF;
    }
    public boolean canResetProgression() { return isWerewolf() && getLevel() > 5; }
    public boolean resetProgressionWithLevelCost() {
        if (!canResetProgression()) return false;
        instinct.clear();
        growth.level -= 5;
        growth.experience = 0;
        growth.experienceGainRemainder = 0.0D;
        growth.resetAllocations();
        if (form != WerewolfForm.HUMAN) form = WerewolfForm.WEREWOLF;
        effects.clearCooldowns();
        effects.clearActive();
        effects.scentTrackedEntityId = "";
        return true;
    }
    public void prepareAfterDeath() {
        instinct.clear();
        form = WerewolfForm.HUMAN;
        moonForced = false;
        effects.clearActive();
    }

    /** Returns true only for a fully default state, including cosmetic preferences. */
    public boolean isDefaultState() {
        return instinct.empty() && !hasWolfBlood() && form == WerewolfForm.HUMAN && !moonForced
                && appearance.isDefault() && nightVisionEnabled && clawHotbarSlot == 1
                && awakeningDayTime == -1L && !noCooldown && growth.isDefault() && effects.isDefault();
    }

    public void reset() {
        instinct.clear();
        // The chosen coat is a player preference; curing and reawakening preserve it.
        werewolf = false;
        infected = false;
        moonForced = false;
        form = WerewolfForm.HUMAN;
        suspended = false;
        loadedIdentity = true;
        growth = new WolfProgression();
        effects = new WolfAbilityState();
        nightVisionEnabled = true;
        clawHotbarSlot = 1;
        awakeningDayTime = -1L;
        noCooldown = false;
        syncedMaxLevel = 0;
    }

    public void copyFrom(WerewolfData other) {
        if (other == this) return;
        instinct.copyFrom(other.instinct);
        werewolf = other.werewolf;
        infected = other.infected;
        moonForced = other.moonForced;
        form = other.form;
        appearance.copyFrom(other.appearance);
        growth.copyFrom(other.growth);
        effects.copyFrom(other.effects);
        loadedIdentity = other.loadedIdentity;
        suspended = other.suspended;
        nightVisionEnabled = other.nightVisionEnabled;
        clawHotbarSlot = other.clawHotbarSlot;
        awakeningDayTime = other.awakeningDayTime;
        noCooldown = other.noCooldown;
        syncedMaxLevel = other.syncedMaxLevel;
        clientRules = other.clientRules;
    }

    /** Whitelist visible state. Never serialize growth, pending infection or private targeting for observers. */
    public CompoundTag presentation() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Public", true);
        tag.putString("Form", getForm().id());
        if (isTransformed()) {
            appearance.save(tag);
            tag.putBoolean("Armor", hasAbility(WerewolfAbility.ARMORED_INSTINCT));
            tag.putBoolean("NightVisionEnabled", nightVisionEnabled);
            tag.putLong("Burst", effects.moonbloodCrashTime);
            tag.putLong("Crash", effects.moonbloodCrashVisualEnd);
        }
        return tag;
    }

    public void applyPresentation(CompoundTag tag) {
        // Remote entities have no skill tree. Trust the server's already validated visible form.
        form = WerewolfForm.byName(tag.getStringOr("Form", ""));
        werewolf = form != WerewolfForm.HUMAN;
        if (werewolf) appearance.load(tag, false);
        if (tag.getBooleanOr("Armor", false)) growth.abilities.add(WerewolfAbility.ARMORED_INSTINCT);
        else growth.abilities.remove(WerewolfAbility.ARMORED_INSTINCT);
        nightVisionEnabled = tag.getBooleanOr("NightVisionEnabled", false);
        effects.moonbloodCrashTime = tag.getLongOr("Burst", 0L);
        effects.moonbloodCrashVisualEnd = tag.getLongOr("Crash", 0L);
        if (!werewolf) instinct.clear();
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", CURRENT_DATA_VERSION);
        tag.putBoolean("Werewolf", werewolf);
        if (!instinct.empty()) tag.put("Instinct", instinct.save());
        tag.putBoolean("Infected", infected);
        tag.putBoolean("MoonForced", moonForced);
        tag.putString("Form", form.id());
        appearance.save(tag);
        growth.save(tag);
        effects.save(tag);
        tag.putBoolean("NightVisionEnabled", nightVisionEnabled);
        tag.putInt("ClawHotbarSlot", clawHotbarSlot);
        tag.putLong("AwakeningDayTime", awakeningDayTime);
        if (noCooldown) tag.putBoolean("NoCooldown", true);
        return tag;
    }

    public void serialize(ValueOutput output) {
        output.store(PERSISTENCE_CODEC, serializeNBT());
    }

    public void deserializeNBT(CompoundTag tag) {
        boolean fresh = tag.isEmpty();
        tag = migrateData(tag);
        syncedMaxLevel = tag.contains("NetworkMaxLevel")
                ? Math.max(1, Math.min(MAX_LEVEL_LIMIT, tag.getIntOr("NetworkMaxLevel", 0))) : 0;
        werewolf = tag.getBooleanOr("Werewolf", false);
        if (werewolf) instinct.load(tag.getCompoundOrEmpty("Instinct"));
        else instinct.clear();
        infected = tag.getBooleanOr("Infected", false);
        moonForced = tag.getBooleanOr("MoonForced", false);
        form = WerewolfForm.byName(tag.getStringOr("Form", ""));
        appearance.load(tag, fresh);
        growth.load(tag);
        effects.load(tag);
        loadedIdentity = tag.contains("Werewolf") || tag.contains("Infected");
        suspended = tag.getBooleanOr("NetworkConflict", false);
        nightVisionEnabled = !tag.contains("NightVisionEnabled") || tag.getBooleanOr("NightVisionEnabled", true);
        clawHotbarSlot = tag.contains("ClawHotbarSlot")
                ? Math.max(0, Math.min(8, tag.getIntOr("ClawHotbarSlot", 1))) : 1;
        awakeningDayTime = tag.contains("AwakeningDayTime") ? tag.getLongOr("AwakeningDayTime", -1L) : -1L;
        noCooldown = tag.getBooleanOr("NoCooldown", false);
        if (!werewolf) {
            form = WerewolfForm.HUMAN;
            moonForced = false;
            growth.experienceGainRemainder = 0.0D;
        }
        if (form == WerewolfForm.QUADRUPED && !growth.abilities.contains(WerewolfAbility.QUADRUPED_FORM)) {
            form = WerewolfForm.WEREWOLF;
        }
        if (form == WerewolfForm.BEAST && !growth.alphaDefeated) form = WerewolfForm.WEREWOLF;
    }

    public void deserialize(ValueInput input) {
        deserializeNBT(input.read(PERSISTENCE_CODEC).orElseGet(CompoundTag::new));
    }

    private static CompoundTag migrateData(CompoundTag source) {
        int version = source.contains("DataVersion")
                ? Math.max(0, source.getIntOr("DataVersion", 0)) : 0;
        if (version >= CURRENT_DATA_VERSION) return source;

        CompoundTag migrated = source.copy();
        if (version < 1) {
            // Version 0 is the unversioned 0.3.x schema. Its field names already match 0.4.0;
            // optional fields continue to use the backward-compatible defaults above.
            version = 1;
        }
        if (version < 2) {
            WerewolfForm legacyForm = migrated.getBooleanOr("BeastMode", false)
                    ? WerewolfForm.BEAST
                    : migrated.getBooleanOr("Transformed", false) ? WerewolfForm.WEREWOLF : WerewolfForm.HUMAN;
            migrated.putString("Form", legacyForm.id());
            migrated.putBoolean("AlphaDefeated", migrated.getBooleanOr("BeastMode", false));
            migrated.remove("Transformed");
            migrated.remove("BeastMode");
            version = 2;
        }
        migrated.putInt("DataVersion", version);
        return migrated;
    }
}

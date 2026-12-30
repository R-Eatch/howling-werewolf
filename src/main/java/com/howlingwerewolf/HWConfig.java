package com.howlingwerewolf;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;

public final class HWConfig {
    public static final int CURRENT_CONFIG_VERSION = 3;
    private static final int HUNTER_BASE_WEIGHT = 25;
    private static final int FERAL_WEREWOLF_BASE_WEIGHT = 200;
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue CONFIG_VERSION;
    public static final ForgeConfigSpec.DoubleValue WOLF_INFECTION_CHANCE;
    public static final ForgeConfigSpec.DoubleValue FERAL_WEREWOLF_INFECTION_CHANCE;
    public static final ForgeConfigSpec.DoubleValue WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue ALPHA_BADGE_EXPERIENCE_PER_MINUTE;
    public static final ForgeConfigSpec.DoubleValue WEREWOLF_CLAW_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue MAX_WEREWOLF_LEVEL;
    public static final ForgeConfigSpec.BooleanValue GENERATE_HUNTER_WATCHTOWERS;
    public static final ForgeConfigSpec.BooleanValue GENERATE_WEREWOLF_TRIBES;
    public static final ForgeConfigSpec.BooleanValue SPAWN_VILLAGE_HUNTER_PATROLS;
    public static final ForgeConfigSpec.BooleanValue GENERATE_SILVER;
    public static final ForgeConfigSpec.BooleanValue GENERATE_WOLFSBANE;
    public static final ForgeConfigSpec.DoubleValue HUNTER_SPAWN_WEIGHT_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FERAL_WEREWOLF_SPAWN_WEIGHT_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue WOLFSBANE_GENERATION_WEIGHT;
    public static final ForgeConfigSpec.BooleanValue BEAST_VOID_DAMAGE;
    public static final ForgeConfigSpec.IntValue ALPHA_TRIAL_DAMAGE_FREQUENCY_LIMIT_TICKS;
    public static final ForgeConfigSpec.BooleanValue PRESERVE_ALPHA_BADGE_ON_REVIVAL;
    public static final ForgeConfigSpec.BooleanValue SHOW_WEREWOLF_EQUIPMENT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WEREWOLF_AUTO_STEP;
    public static final ForgeConfigSpec.BooleanValue PREVENT_FULL_MOON_SLEEP;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MOONFALL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_COMPANIONS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_COMPANION_SORTING;
    public static final ForgeConfigSpec.IntValue COMPANION_SORTING_REACH;
    public static final ForgeConfigSpec.ConfigValue<String> NPC_MODEL_SET;
    public static final ForgeConfigSpec.BooleanValue NPC_GLOWING_EYES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ADDITIONAL_WEREWOLF_MEAT_ENTRIES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BEAST_FORM;
    public static final ForgeConfigSpec.BooleanValue ENABLE_INSTINCT;
    public static final ForgeConfigSpec.DoubleValue GAIN;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FULL_MOON_BUFF;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ALPHA_INTIMIDATION;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ALPHA_FEAR_IMMUNE_ENTITIES;
    private static volatile Set<ResourceLocation> alphaFearImmune = Set.of();
    public static final ForgeConfigSpec.DoubleValue ALPHA_INTIMIDATION_RADIUS;
    public static final ForgeConfigSpec.DoubleValue BEAST_ALPHA_INTIMIDATION_RADIUS;
    public static final ForgeConfigSpec.BooleanValue DISABLE_HUNTER_PATH;
    public static final ForgeConfigSpec.IntValue MAX_HUNTER_TIER;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TIER4_WEAPONS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HUNTER_GEAR_FORGING;
    public static final ForgeConfigSpec.DoubleValue SILVER_WEAPON_WEREWOLF_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue HUNTER_ARMOR_WEREWOLF_DR_CAP;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TIER4_SWORD_VOID_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TIER4_SWORD_BLOCK;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HUNTER_SKILLS;
    public static final ForgeConfigSpec.DoubleValue HUNTER_SKILL_COOLDOWN_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HUNTER_TRIALS;
    public static final ForgeConfigSpec.IntValue HUNTER_TRIAL_COOLDOWN_DAYS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_VILLAGE_WOLF_SIEGE;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_SIEGE_NATURAL_CHANCE;
    public static final ForgeConfigSpec.IntValue VILLAGE_SIEGE_COOLDOWN_DAYS;
    public static final ForgeConfigSpec.IntValue VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TRIBE_CHIEF_SIEGE_BAN;
    public static final Map<com.howlingwerewolf.hunter.gear.HunterAffix, ForgeConfigSpec.DoubleValue> HUNTER_AFFIX_PER_RANK;
    public static final ForgeConfigSpec.IntValue HUNTER_T0_ENHANCE_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_T1_ENHANCE_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_T2_ENHANCE_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_ASCEND_T1_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_ASCEND_T2_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_ASCEND_T3_XP_LEVELS;
    public static final ForgeConfigSpec.IntValue HUNTER_ASCEND_T4_XP_LEVELS;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T1_HOSTILE_DAMAGE_BONUS;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T2_HOSTILE_DAMAGE_BONUS;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T3_HOSTILE_DAMAGE_BONUS;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T1_NATURAL_DR;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T2_NATURAL_DR;
    public static final ForgeConfigSpec.DoubleValue HUNTER_T3_NATURAL_DR;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        CONFIG_VERSION = builder.comment(
                        "Internal config schema version used to migrate unchanged defaults across mod updates without overwriting custom edits.",
                        "Managed automatically by Howling Werewolf; do not lower manually.")
                .defineInRange("configVersion", 0, 0, Integer.MAX_VALUE);
        builder.push("gameplay");
        ENABLE_MOONFALL = builder.comment("Allow the experimental Moonfall ritual to advance the Overworld clock to the next full moon, even with daylight cycle paused.")
                .define("enableMoonfall", true);
        ENABLE_COMPANIONS = builder.comment(
                        "Enable werewolf merchants, recruitment and companion commands. Default is true.",
                        "The server controls this setting. Disabling parks existing companions without deleting belongings and pauses hunts/cooldowns until re-enabled.")
                .define("enableCompanions", true);
        ENABLE_COMPANION_SORTING = builder.comment(
                        "Allow companions to consolidate items in nearby vanilla chests and barrels. Default is true.",
                        "Server-controlled. Disabling stops sorting without moving belongings.")
                .define("enableCompanionSorting", true);
        COMPANION_SORTING_REACH = builder.comment(
                        "How far, in blocks, a sorting companion reaches into a container it cannot walk up to. Default is 32.",
                        "It still walks over whenever there is a way; 3 means it skips anything it cannot reach on foot.")
                .defineInRange("companionSortingReach", 32, 3, 64);
        NPC_MODEL_SET = builder.comment(
                        "Model set for wild werewolves, spawn-egg werewolves, the Alpha and its summoned pack: modern or classic. Default is modern.",
                        "Both families have nine paired coats. Wild werewolves and Alphas roll a saved coat. The pack inherits the Alpha's coat, and tribe members share their settlement coat.",
                        "The server (including the integrated single-player server) controls this setting. Existing entities update after the config reloads; player skin choices are independent.")
                .define("npcModelSet", "modern", value -> value instanceof String name
                        && (name.equals("classic") || name.equals("modern")));
        NPC_GLOWING_EYES = builder.comment(
                        "Render emissive glowing eyes on NPC werewolves (wild Feral Werewolves, Tribe Werewolves, Tribe Chiefs, Alpha, minions, and companions). Default is true.",
                        "Player glowing eyes are controlled individually on the Skins & Animations screen.")
                .define("npcGlowingEyes", true);
        ADDITIONAL_WEREWOLF_MEAT_ENTRIES = builder.comment(
                        "Additional item tag or item ID patterns treated as meat for transformed werewolves without Hard Life (applies only to edible food items; the #howlingwerewolf:werewolf_meat tag always remains active).",
                        "Supports '*' wildcards (case-insensitive). Prefix with '#' to match item tags only (e.g. '#c:foods/raw_fish'); entries without '#' match both item tag IDs and item registry IDs (e.g. '*meat*').")
                .defineListAllowEmpty("additionalWerewolfMeatEntries",
                        List.of("*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"),
                        value -> value instanceof String entry && !entry.isBlank() && entry.length() <= 160);
        WOLF_INFECTION_CHANCE = builder.comment(
                        "Chance that damage from an untamed vanilla wolf infects a human player. Default is 10%.")
                .defineInRange("wolfInfectionChance", 0.10D, 0.0D, 1.0D);
        FERAL_WEREWOLF_INFECTION_CHANCE = builder.comment(
                        "Chance that damage from a wild Feral Werewolf, Tribe Werewolf, or Tribe Chief infects a human player. Alpha-summoned werewolves do not use this chance. Default is 20%.")
                .defineInRange("feralWerewolfInfectionChance", 0.20D, 0.0D, 1.0D);
        WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER = builder.comment(
                        "Multiplier for hunting and Alpha Badge XP. Only hunting has the additional 0.7x base scale. Does not affect administrator XP commands. Default is 1.0.")
                .defineInRange("werewolfExperienceGainMultiplier", 1.0D, 0.0D, 100.0D);
        ALPHA_BADGE_EXPERIENCE_PER_MINUTE = builder.comment(
                        "Werewolf XP per 1200 ticks with at least one active Alpha Badge. Default is 5. Set to 0 to disable passive XP.",
                        "Scaled only by werewolfExperienceGainMultiplier. Does not affect revival.")
                .defineInRange("alphaBadgeExperiencePerMinute", 5, 0, 10000);
        WEREWOLF_CLAW_DAMAGE_MULTIPLIER = builder.comment(
                        "Multiplies empty-hand werewolf claw damage and damaging Feral Leap landings. Long Claws and Bloody Bite inherit the adjusted claw damage. Held weapons and Moon Rend's percentage are independent.")
                .defineInRange("werewolfClawDamageMultiplier", 1.0D, 0.1D, 10.0D);
        MAX_WEREWOLF_LEVEL = builder.comment(
                        "Maximum werewolf progression level. Higher saved levels are preserved while the effective level is capped. Default is 20; maximum is 25.")
                .defineInRange("maxWerewolfLevel", 20, 1, 25);
        BEAST_VOID_DAMAGE = builder.comment(
                        "Use out-of-world damage for Beast Mode melee attacks. When false, Beast Mode uses the same damage type as normal werewolf attacks. Default is false.")
                .define("beastModeVoidDamage", false);
        ALPHA_TRIAL_DAMAGE_FREQUENCY_LIMIT_TICKS = builder.comment(
                        "Minimum interval in ticks between successful damage events received by the Alpha Trial boss. Set to 0 to disable the extra limit. The Silver Etch burst counts as part of its triggering hit. Attackerless damage that bypasses invulnerability and player-caused Beast Mode void damage are unaffected. Default is 10 ticks.")
                .defineInRange("alphaTrialDamageFrequencyLimitTicks", 10, 0, Integer.MAX_VALUE);
        PRESERVE_ALPHA_BADGE_ON_REVIVAL = builder.comment(
                        "Keep the Alpha Werewolf Badge after it prevents fatal damage. When false, one badge is consumed and revival matches a Totem of Undying. When true, revival also works against /kill, the void and other damage that bypasses invulnerability, and a player revived after falling out of the world returns to their last safe ground, their respawn point or the world spawn. Default is false.")
                .define("preserveAlphaBadgeOnRevival", false);
        SHOW_WEREWOLF_EQUIPMENT = builder.comment(
                        "Render worn armor and elytra on the normal transformed werewolf model. Held items are always rendered. Default is true.")
                .define("showWerewolfEquipment", true);
        ENABLE_WEREWOLF_AUTO_STEP = builder.comment(
                        "Enable fixed Auto Step heights: Quadruped Wolf 1.0 block, Werewolf 1.5 blocks, Beast 2.0 blocks. Default is true; false restores normal stepping. Manual jumping is unchanged.")
                .define("enableWerewolfAutoStep", true);
        PREVENT_FULL_MOON_SLEEP = builder.comment(
                        "Werewolves cannot sleep through a full moon in the Overworld, from dusk until dawn, so the night cannot be skipped. Default is false: the choice stays with the player.")
                .define("preventWerewolfFullMoonSleep", false);
        ENABLE_ALPHA_INTIMIDATION = builder.comment(
                        "Allow transformed Alpha Werewolves to intimidate ordinary hostile mobs into fleeing. Controlled strictly via config. Default is true.")
                .define("enableAlphaIntimidation", true);
        ALPHA_FEAR_IMMUNE_ENTITIES = builder.comment(
                        "Additional entity type IDs immune to Alpha intimidation, e.g. [\"minecraft:zombie\", \"minecraft:creeper\"].",
                        "These mobs may still target the Alpha. An empty list keeps only built-in and data pack exemptions.")
                .defineListAllowEmpty("alphaFearImmuneEntities", List.<String>of(),
                        HWConfig::validFearImmuneId);
        ALPHA_INTIMIDATION_RADIUS = builder.comment(
                        "Radius in blocks within which ordinary hostile mobs flee from a transformed Alpha Werewolf in standard or quadruped form. Default is 10.0.")
                .defineInRange("alphaIntimidationRadius", 10.0D, 2.0D, 32.0D);
        BEAST_ALPHA_INTIMIDATION_RADIUS = builder.comment(
                        "Radius in blocks within which ordinary hostile mobs flee from a transformed Alpha Werewolf in Beast Form. Default is 16.0.")
                .defineInRange("beastAlphaIntimidationRadius", 16.0D, 2.0D, 48.0D);
        builder.pop();
        builder.push("worldGeneration");
        GENERATE_HUNTER_WATCHTOWERS = builder.comment(
                        "Generate new hunter watchtowers and spawn their wardens. Disabling this keeps existing towers and wardens but prevents initial and replacement spawns. Default is true. Restart the world after changing it.")
                .worldRestart().define("generateHunterWatchtowers", true);
        GENERATE_WEREWOLF_TRIBES = builder.comment(
                        "Generate new werewolf tribes and spawn their residents. Disabling this keeps existing tribes and residents but prevents initial and replacement spawns. Default is true. Restart the world after changing it.")
                .worldRestart().define("generateWerewolfTribes", true);
        SPAWN_VILLAGE_HUNTER_PATROLS = builder.comment(
                        "Spawn and replenish hunter patrols in villages. Disabling this keeps existing patrol members. Default is true. Restart the world after changing it.")
                .worldRestart().define("spawnVillageHunterPatrols", true);
        GENERATE_SILVER = builder.comment(
                        "Generate silver ore in newly generated chunks. Existing chunks are not changed. Default is true.")
                .define("generateSilverOre", true);
        GENERATE_WOLFSBANE = builder.comment(
                        "Generate wolfsbane flowers in newly generated chunks. Existing chunks are not changed. Default is true.")
                .define("generateWolfsbane", true);
        // ConfigSpec removes obsolete keys and their comments when loading the config.
        HUNTER_SPAWN_WEIGHT_MULTIPLIER = builder.comment(
                        "Multiplier for the current default Hunter spawn weight (" + HUNTER_BASE_WEIGHT + "). 1.0 follows the mod default; 0 disables natural spawns. This is a relative weight, not a spawn probability. Restart the world after changing it.")
                .worldRestart().defineInRange("hunterSpawnWeightMultiplier", 1.0D, 0.0D, 10.0D);
        FERAL_WEREWOLF_SPAWN_WEIGHT_MULTIPLIER = builder.comment(
                        "Multiplier for the current default Feral Werewolf spawn weight (" + FERAL_WEREWOLF_BASE_WEIGHT + "). 1.0 follows the mod default; 0 disables natural spawns. Full-moon, night and darkness rules still apply. This is a relative weight, not a spawn probability. Restart the world after changing it.")
                .worldRestart().defineInRange("feralWerewolfSpawnWeightMultiplier", 1.0D, 0.0D, 10.0D);
        WOLFSBANE_GENERATION_WEIGHT = builder.comment(
                        "Wolfsbane generation weight relative to the 1.0.5 rate. 0 disables generation, 100 preserves the old rate (1 attempt per 8 taiga chunks or 22 forest chunks), and 200 doubles those attempt rates. Default is 100.")
                .defineInRange("wolfsbaneGenerationWeight", 100, 0, 200);
        builder.pop();
        builder.push("forms");
        ENABLE_BEAST_FORM = builder.comment("Allow Beast Form after the Alpha Trial. Disabling returns active Beasts to Werewolf Form.")
                .define("enableBeastForm", true);
        builder.pop();
        builder.push("instinct");
        ENABLE_INSTINCT = builder.comment("Enable Instinct. Disabling clears accumulated Instinct and its timers.")
                .define("enableInstinct", true);
        GAIN = builder.comment("Scales all Instinct gains. Recovery and the 15-second duration stay fixed.")
                .defineInRange("gainMultiplier", 1.0, 0.0, 10.0);
        builder.pop();
        builder.push("fullMoon");
        ENABLE_FULL_MOON_BUFF = builder.define("enableFullMoonBuff", true);
        builder.pop();
        builder.push("hunter");
        DISABLE_HUNTER_PATH = builder.comment(
                        "When true, disables awakening as a Silver-Oath Hunter (via Wolfsbane Potion or commands) and suspends the entire Hunter path: skills, skill upgrades, Tempering Anvil forging, Hunting Contracts, Anvil Alpha Trial, Village Wolf Sieges, reputation discounts, Wolf Fang drops, and Tier 1-4 gear effects.",
                        "Existing saved Hunter progress is frozen without being deleted and resumes if set back to false. Does not affect Hunter NPC world generation or Werewolf trials. Default is false.")
                .define("disableHunterPath", false);
        MAX_HUNTER_TIER = builder.comment(
                        "Maximum effective Silver-Oath Hunter promotion tier (0-3). Lowering this caps active tier, skill unlocks, and ascended gear eligibility without deleting saved progress. Default is 3.")
                .defineInRange("maxHunterTier", 3, 0, 3);
        ENABLE_TIER4_WEAPONS = builder.comment(
                        "Allow the Tempering Anvil Alpha Trial offering and Tier 4 (Sovereign Eclipse) weapon ascension and usage. Disabling aborts active Hunter Alpha Trials without deleting saved victory flags. Default is true.")
                .define("enableTier4Weapons", true);
        ENABLE_HUNTER_GEAR_FORGING = builder.comment(
                        "Allow tempering, affix rerolling, repair-kit mending, and tier ascension at the Silver-Oath Tempering Anvil. Default is true.")
                .define("enableHunterGearForging", true);
        SILVER_WEAPON_WEREWOLF_MULTIPLIER = builder.comment(
                        "Base damage multiplier dealt by Silver Swords and Hunter Crossbows against Werewolf-faction targets (higher weapon tiers scale proportionally from this base). Default is 1.3.")
                .defineInRange("silverWeaponWerewolfMultiplier", 1.3D, 1.0D, 3.0D);
        HUNTER_ARMOR_WEREWOLF_DR_CAP = builder.comment(
                        "Maximum combined anti-werewolf damage reduction cap from Silverhide Hunter armor pieces and affixes (0.20 = 20%). Default is 0.20.")
                .defineInRange("hunterArmorWerewolfDrCap", 0.20D, 0.0D, 0.60D);
        ENABLE_TIER4_SWORD_VOID_DAMAGE = builder.comment(
                        "Allow Tier 4 (Sovereign Eclipse) Silver Swords to deal bonus Eclipse Void (out-of-world) damage on melee strikes, enabling Hunters to counter maxed Lv.20 Alpha/Beast immunity and heavily armored bosses. Default is true.")
                .define("enableTier4SwordVoidDamage", true);
        ENABLE_TIER4_SWORD_BLOCK = builder.comment(
                        "Allow Tier 4 (Sovereign Eclipse) Silver Swords to perform frontal shield-like Right-Click Guard Blocking. Default is true.")
                .define("enableTier4SwordBlock", true);
        ENABLE_HUNTER_SKILLS = builder.comment(
                        "Enable active Silver-Oath Hunter skills (Hawkeye, Silver Snare, Moon Judgment) and skill upgrades. Disabling clears active buffs and snare zones without deleting saved skill ranks. Default is true.")
                .define("enableHunterSkills", true);
        HUNTER_SKILL_COOLDOWN_MULTIPLIER = builder.comment(
                        "Multiplier applied to active Hunter skill cooldowns. Set to 0.0 for no skill cooldowns. Default is 1.0.")
                .defineInRange("hunterSkillCooldownMultiplier", 1.0D, 0.0D, 5.0D);
        ENABLE_HUNTER_TRIALS = builder.comment(
                        "Enable Hunting Contract promotion trials (Tier 1-3) and the Tempering Anvil Alpha Trial. Disabling cleanly aborts running Hunter trials. Default is true.")
                .define("enableHunterTrials", true);
        HUNTER_TRIAL_COOLDOWN_DAYS = builder.comment(
                        "Shared cooldown in Minecraft days after activating any Hunting Contract trial. Set to 0 to disable. Default is 1.")
                .defineInRange("trialContractCooldownDays", 1, 0, 30);
        ENABLE_VILLAGE_WOLF_SIEGE = builder.comment(
                        "Enable Village Wolf Sieges for Silver-Oath Hunters (both bell/warden-triggered and optional night encounters). Automatically suppressed when disableHunterPath is true. Default is true.")
                .define("enableVillageWolfSiege", true);
        VILLAGE_SIEGE_NATURAL_CHANCE = builder.comment(
                        "Chance per night check (every 2 minutes) for a wolf siege to begin naturally while a Hunter stays inside a village (1.5x on full moons). Set to 0 to keep sieges strictly player-triggered. Default is 0.03.")
                .defineInRange("villageSiegeNaturalChance", 0.03D, 0.0D, 1.0D);
        VILLAGE_SIEGE_COOLDOWN_DAYS = builder.comment(
                        "Minimum Minecraft days between natural wolf sieges in the same village (independent of manual siege cooldown). Default is 5.")
                .defineInRange("villageSiegeCooldownDays", 5, 0, 30);
        VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS = builder.comment(
                        "Cooldown in Minecraft days after manually starting a Village Wolf Siege via bell (pelt/silver) or Moonwarden coordination. Does not affect natural sieges. Set to 0 to disable. Default is 1.")
                .defineInRange("villageSiegeManualCooldownDays", 1, 0, 30);
        ENABLE_TRIBE_CHIEF_SIEGE_BAN = builder.comment(
                        "When true, Werewolf Tribe Chiefs refuse to trade with Silver-Oath Hunters who have won at least one Village Wolf Siege until they break their Hunter oath. Default is false (cold-truce trade remains open unless a server opts into strict faction lockout).")
                .define("enableTribeChiefSiegeBan", false);

        builder.push("affixes");
        EnumMap<com.howlingwerewolf.hunter.gear.HunterAffix, ForgeConfigSpec.DoubleValue> affixMap =
                new EnumMap<>(com.howlingwerewolf.hunter.gear.HunterAffix.class);
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.ARMOR, builder.comment("Armor points gained per rank on Silverhide Armor. Default is 0.25.")
                .defineInRange("armorPerRank", 0.25D, 0.0D, 5.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.TOUGHNESS, builder.comment("Armor toughness gained per rank on Silverhide Armor. Default is 0.25.")
                .defineInRange("toughnessPerRank", 0.25D, 0.0D, 5.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.WEREWOLF_DR, builder.comment("Anti-werewolf damage reduction fraction gained per rank on Silverhide Armor (0.005 = +0.5%). Default is 0.005.")
                .defineInRange("werewolfDrPerRank", 0.005D, 0.0D, 0.15D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.MAX_HEALTH, builder.comment("Max health points gained per rank on Silverhide Armor. Default is 0.50.")
                .defineInRange("maxHealthPerRank", 0.50D, 0.0D, 10.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.MOVE_SPEED, builder.comment("Movement speed fraction gained per rank on Silverhide Armor (0.015 = +1.5%). Default is 0.015.")
                .defineInRange("moveSpeedPerRank", 0.015D, 0.0D, 0.20D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.KNOCKBACK_RESIST, builder.comment("Knockback resistance gained per rank on Silverhide Armor (0.04 = +4%). Default is 0.04.")
                .defineInRange("knockbackResistPerRank", 0.04D, 0.0D, 0.25D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.ATTACK_DAMAGE, builder.comment("Attack damage gained per rank on Silver Swords. Default is 0.55.")
                .defineInRange("swordAttackDamagePerRank", 0.55D, 0.0D, 10.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.ATTACK_SPEED, builder.comment("Attack speed gained per rank on Silver Swords. Default is 0.06.")
                .defineInRange("swordAttackSpeedPerRank", 0.06D, 0.0D, 1.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.SWORD_LIFESTEAL, builder.comment("Lifesteal fraction gained per rank on Silver Swords (0.015 = +1.5%). Default is 0.015.")
                .defineInRange("swordLifestealPerRank", 0.015D, 0.0D, 0.15D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.SWORD_HELD_SPEED, builder.comment("Held movement speed fraction gained per rank on Silver Swords (0.02 = +2%). Default is 0.02.")
                .defineInRange("swordHeldSpeedPerRank", 0.02D, 0.0D, 0.20D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.SWORD_CRIT, builder.comment("Silver critical hit chance gained per rank on Silver Swords (0.04 = +4%). Default is 0.04.")
                .defineInRange("swordCritPerRank", 0.04D, 0.0D, 0.25D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.SWORD_WEREWOLF_DMG, builder.comment("Extra anti-werewolf damage multiplier gained per rank on Silver Swords (0.025 = +2.5%). Default is 0.025.")
                .defineInRange("swordWerewolfDmgPerRank", 0.025D, 0.0D, 0.50D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.BOLT_DAMAGE, builder.comment("Bolt damage fraction gained per rank on Hunter Crossbows (0.05 = +5%). Default is 0.05.")
                .defineInRange("crossbowBoltDamagePerRank", 0.05D, 0.0D, 0.50D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.RELOAD_SPEED, builder.comment("Reload time reduction in ticks gained per rank on Hunter Crossbows. Default is 1.0.")
                .defineInRange("crossbowReloadSpeedPerRank", 1.0D, 0.0D, 5.0D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.CROSSBOW_LIFESTEAL, builder.comment("Lifesteal fraction gained per rank on Hunter Crossbows (0.015 = +1.5%). Default is 0.015.")
                .defineInRange("crossbowLifestealPerRank", 0.015D, 0.0D, 0.15D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.CROSSBOW_HELD_SPEED, builder.comment("Held movement speed fraction gained per rank on Hunter Crossbows (0.025 = +2.5%). Default is 0.025.")
                .defineInRange("crossbowHeldSpeedPerRank", 0.025D, 0.0D, 0.20D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.CROSSBOW_CRIT, builder.comment("Silver critical hit chance gained per rank on Hunter Crossbows (0.04 = +4%). Default is 0.04.")
                .defineInRange("crossbowCritPerRank", 0.04D, 0.0D, 0.25D));
        affixMap.put(com.howlingwerewolf.hunter.gear.HunterAffix.CROSSBOW_WEREWOLF_DMG, builder.comment("Extra anti-werewolf damage multiplier gained per rank on Hunter Crossbows (0.03 = +3%). Default is 0.03.")
                .defineInRange("crossbowWerewolfDmgPerRank", 0.03D, 0.0D, 0.50D));
        HUNTER_AFFIX_PER_RANK = Collections.unmodifiableMap(affixMap);
        builder.pop();

        builder.push("forgeXp");
        HUNTER_T0_ENHANCE_XP_LEVELS = builder.comment("Vanilla XP levels consumed per tempering upgrade on Tier 0 Hunter gear. Default is 1.")
                .defineInRange("tier0EnhanceXpLevels", 1, 0, 100);
        HUNTER_T1_ENHANCE_XP_LEVELS = builder.comment("Vanilla XP levels consumed per tempering upgrade on Tier 1 Hunter gear. Default is 2.")
                .defineInRange("tier1EnhanceXpLevels", 2, 0, 100);
        HUNTER_T2_ENHANCE_XP_LEVELS = builder.comment("Vanilla XP levels consumed per tempering upgrade on Tier 2 Hunter gear. Default is 3.")
                .defineInRange("tier2EnhanceXpLevels", 3, 0, 100);
        HUNTER_ASCEND_T1_XP_LEVELS = builder.comment("Vanilla XP levels consumed to ascend Hunter gear from Tier 0 to Tier 1. Default is 6.")
                .defineInRange("ascendToTier1XpLevels", 6, 0, 100);
        HUNTER_ASCEND_T2_XP_LEVELS = builder.comment("Vanilla XP levels consumed to ascend Hunter gear from Tier 1 to Tier 2. Default is 12.")
                .defineInRange("ascendToTier2XpLevels", 12, 0, 100);
        HUNTER_ASCEND_T3_XP_LEVELS = builder.comment("Vanilla XP levels consumed to ascend Hunter gear from Tier 2 to Tier 3. Default is 18.")
                .defineInRange("ascendToTier3XpLevels", 18, 0, 100);
        HUNTER_ASCEND_T4_XP_LEVELS = builder.comment("Vanilla XP levels consumed to ascend Tier 3 Hunter weapons to Tier 4 (Sovereign Eclipse). Default is 30.")
                .defineInRange("ascendToTier4XpLevels", 30, 0, 100);
        builder.pop();

        builder.push("passives");
        HUNTER_T1_HOSTILE_DAMAGE_BONUS = builder.comment("Passive silver-weapon damage bonus vs hostile mobs & werewolves for Tier 1 Hunters (0.05 = +5%). Default is 0.05.")
                .defineInRange("tier1HostileDamageBonus", 0.05D, 0.0D, 1.0D);
        HUNTER_T2_HOSTILE_DAMAGE_BONUS = builder.comment("Passive silver-weapon damage bonus vs hostile mobs & werewolves for Tier 2 Hunters (0.10 = +10%). Default is 0.10.")
                .defineInRange("tier2HostileDamageBonus", 0.10D, 0.0D, 1.0D);
        HUNTER_T3_HOSTILE_DAMAGE_BONUS = builder.comment("Passive silver-weapon damage bonus vs hostile mobs & werewolves for Tier 3 Hunters (0.15 = +15%). Default is 0.15.")
                .defineInRange("tier3HostileDamageBonus", 0.15D, 0.0D, 1.0D);
        HUNTER_T1_NATURAL_DR = builder.comment("Passive innate natural damage reduction for Tier 1 Hunters (0.02 = 2%). Default is 0.02.")
                .defineInRange("tier1NaturalDamageReduction", 0.02D, 0.0D, 0.50D);
        HUNTER_T2_NATURAL_DR = builder.comment("Passive innate natural damage reduction for Tier 2 Hunters (0.04 = 4%). Default is 0.04.")
                .defineInRange("tier2NaturalDamageReduction", 0.04D, 0.0D, 0.50D);
        HUNTER_T3_NATURAL_DR = builder.comment("Passive innate natural damage reduction for Tier 3 Hunters (0.06 = 6%). Default is 0.06.")
                .defineInRange("tier3NaturalDamageReduction", 0.06D, 0.0D, 0.50D);
        builder.pop();

        builder.pop();
        SPEC = builder.build();
    }

    public static BigDecimal alphaBadgeXpRate() {
        return BigDecimal.valueOf(ALPHA_BADGE_EXPERIENCE_PER_MINUTE.get())
                .multiply(BigDecimal.valueOf(WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER.get()));
    }

    static boolean validFearImmuneId(Object value) {
        if (!(value instanceof String id)) return false;
        int separator = id.indexOf(':');
        return separator > 0 && separator < id.length() - 1 && ResourceLocation.tryParse(id) != null;
    }

    // Config reloads may run on a file watcher. Publish one immutable lookup for both AI hooks.
    static void refreshFearImmunity() {
        alphaFearImmune = ALPHA_FEAR_IMMUNE_ENTITIES.get().stream()
                .filter(HWConfig::validFearImmuneId).map(ResourceLocation::new).collect(Collectors.toUnmodifiableSet());
    }

    public static boolean isAlphaFearImmune(ResourceLocation type) {
        return alphaFearImmune.contains(type);
    }

    static void warnProgressionLimits() {
        if (MAX_WEREWOLF_LEVEL.get() < com.howlingwerewolf.trial.AlphaTrialManager.MIN_LEVEL) {
            HowlingWerewolf.LOGGER.warn("maxWerewolfLevel limits access to higher stage trials and Alpha. Saved levels are preserved.");
        }
        if (!isHunterPathEnabled()) return;
        if (maxHunterTier() > 0 && !isHunterTrialsEnabled()) {
            HowlingWerewolf.LOGGER.warn("Hunter trials are disabled. New hunters cannot earn promotions.");
        } else if (maxHunterTier() >= 2 && !isVillageWolfSiegeEnabled()) {
            HowlingWerewolf.LOGGER.warn("Village sieges are disabled. T2/T3 contracts still require previous siege victories.");
        }
    }

    public static boolean isHunterPathEnabled() {
        return !SPEC.isLoaded() || !DISABLE_HUNTER_PATH.get();
    }

    public static int maxHunterTier() {
        return SPEC.isLoaded() ? MAX_HUNTER_TIER.get() : 3;
    }

    public static boolean isTier4WeaponsEnabled() {
        return isHunterPathEnabled() && (!SPEC.isLoaded() || ENABLE_TIER4_WEAPONS.get());
    }

    public static boolean isHunterGearForgingEnabled() {
        return isHunterPathEnabled() && (!SPEC.isLoaded() || ENABLE_HUNTER_GEAR_FORGING.get());
    }

    public static float silverWeaponWerewolfMultiplier() {
        return SPEC.isLoaded() ? SILVER_WEAPON_WEREWOLF_MULTIPLIER.get().floatValue() : 1.3F;
    }

    public static float hunterArmorWerewolfDrCap() {
        return SPEC.isLoaded() ? HUNTER_ARMOR_WEREWOLF_DR_CAP.get().floatValue() : 0.20F;
    }

    public static boolean isTier4SwordVoidDamageEnabled() {
        return isTier4WeaponsEnabled() && (!SPEC.isLoaded() || ENABLE_TIER4_SWORD_VOID_DAMAGE.get());
    }

    public static boolean isTier4SwordBlockEnabled() {
        return isTier4WeaponsEnabled() && (!SPEC.isLoaded() || ENABLE_TIER4_SWORD_BLOCK.get());
    }

    public static boolean isHunterSkillsEnabled() {
        return isHunterPathEnabled() && (!SPEC.isLoaded() || ENABLE_HUNTER_SKILLS.get());
    }

    public static double hunterSkillCooldownMultiplier() {
        return SPEC.isLoaded() ? HUNTER_SKILL_COOLDOWN_MULTIPLIER.get() : 1.0D;
    }

    public static boolean isHunterTrialsEnabled() {
        return isHunterPathEnabled() && (!SPEC.isLoaded() || ENABLE_HUNTER_TRIALS.get());
    }

    public static boolean isVillageWolfSiegeEnabled() {
        return isHunterPathEnabled() && (!SPEC.isLoaded() || ENABLE_VILLAGE_WOLF_SIEGE.get());
    }

    public static boolean isTribeChiefSiegeBanEnabled() {
        return isHunterPathEnabled() && SPEC.isLoaded() && ENABLE_TRIBE_CHIEF_SIEGE_BAN.get();
    }

    public static double hunterAffixPerRank(com.howlingwerewolf.hunter.gear.HunterAffix affix) {
        if (affix == null) return 0.0D;
        if (!SPEC.isLoaded()) return affix.defaultPerRank();
        ForgeConfigSpec.DoubleValue val = HUNTER_AFFIX_PER_RANK.get(affix);
        return val != null ? val.get() : affix.defaultPerRank();
    }

    public static int hunterEnhanceXpLevels(int gearTier) {
        if (!SPEC.isLoaded()) return switch (gearTier) { case 0 -> 1; case 1 -> 2; case 2 -> 3; default -> 0; };
        return switch (gearTier) {
            case 0 -> HUNTER_T0_ENHANCE_XP_LEVELS.get();
            case 1 -> HUNTER_T1_ENHANCE_XP_LEVELS.get();
            case 2 -> HUNTER_T2_ENHANCE_XP_LEVELS.get();
            default -> 0;
        };
    }

    public static int hunterAscendXpLevels(int targetTier) {
        if (!SPEC.isLoaded()) return switch (targetTier) { case 1 -> 6; case 2 -> 12; case 3 -> 18; case 4 -> 30; default -> 0; };
        return switch (targetTier) {
            case 1 -> HUNTER_ASCEND_T1_XP_LEVELS.get();
            case 2 -> HUNTER_ASCEND_T2_XP_LEVELS.get();
            case 3 -> HUNTER_ASCEND_T3_XP_LEVELS.get();
            case 4 -> HUNTER_ASCEND_T4_XP_LEVELS.get();
            default -> 0;
        };
    }

    /**
     * Migrates untouched legacy defaults when loading an older howlingwerewolf-common.toml, preserving any
     * value manually customized by the player or server administrator.
     */
    public static boolean migrateIfNeeded() {
        if (!SPEC.isLoaded()) return false;
        int currentVersion = CONFIG_VERSION.get();
        if (currentVersion >= CURRENT_CONFIG_VERSION) return false;

        int[] enhance = new int[]{
                HUNTER_T0_ENHANCE_XP_LEVELS.get(),
                HUNTER_T1_ENHANCE_XP_LEVELS.get(),
                HUNTER_T2_ENHANCE_XP_LEVELS.get()
        };
        int[] ascend = new int[]{
                HUNTER_ASCEND_T1_XP_LEVELS.get(),
                HUNTER_ASCEND_T2_XP_LEVELS.get(),
                HUNTER_ASCEND_T3_XP_LEVELS.get(),
                HUNTER_ASCEND_T4_XP_LEVELS.get()
        };
        if (migrateForgeXpValues(currentVersion, enhance, ascend)) {
            HUNTER_T0_ENHANCE_XP_LEVELS.set(enhance[0]);
            HUNTER_T1_ENHANCE_XP_LEVELS.set(enhance[1]);
            HUNTER_T2_ENHANCE_XP_LEVELS.set(enhance[2]);
            HUNTER_ASCEND_T1_XP_LEVELS.set(ascend[0]);
            HUNTER_ASCEND_T2_XP_LEVELS.set(ascend[1]);
            HUNTER_ASCEND_T3_XP_LEVELS.set(ascend[2]);
            HUNTER_ASCEND_T4_XP_LEVELS.set(ascend[3]);
        }
        if (currentVersion < 3 && ENABLE_TRIBE_CHIEF_SIEGE_BAN.get()) {
            ENABLE_TRIBE_CHIEF_SIEGE_BAN.set(false);
        }
        CONFIG_VERSION.set(CURRENT_CONFIG_VERSION);
        SPEC.save();
        return true;
    }

    /** Pure migration helper for unit testing and cross-platform parity: replaces only unchanged v1.8.0/1.8.1 defaults. */
    public static boolean migrateForgeXpValues(int fromVersion, int[] enhanceXp, int[] ascendXp) {
        if (fromVersion >= CURRENT_CONFIG_VERSION) return false;
        boolean changed = false;
        if (fromVersion < 2) {
            if (enhanceXp[0] == 2) { enhanceXp[0] = 1; changed = true; }
            if (enhanceXp[1] == 4) { enhanceXp[1] = 2; changed = true; }
            if (enhanceXp[2] == 6) { enhanceXp[2] = 3; changed = true; }
            if (ascendXp[0] == 10) { ascendXp[0] = 6; changed = true; }
            if (ascendXp[1] == 18) { ascendXp[1] = 12; changed = true; }
            if (ascendXp[2] == 28) { ascendXp[2] = 18; changed = true; }
        }
        return changed;
    }

    public static float hunterTierHostileDamageBonus(int hunterTier) {
        int t = Mth.clamp(hunterTier, 0, com.howlingwerewolf.hunter.HunterTier.MAX_TIER);
        if (!SPEC.isLoaded()) return t * 0.05F;
        return switch (t) {
            case 1 -> HUNTER_T1_HOSTILE_DAMAGE_BONUS.get().floatValue();
            case 2 -> HUNTER_T2_HOSTILE_DAMAGE_BONUS.get().floatValue();
            case 3 -> HUNTER_T3_HOSTILE_DAMAGE_BONUS.get().floatValue();
            default -> 0.0F;
        };
    }

    public static double hunterTierNaturalDamageReduction(int hunterTier) {
        int t = Mth.clamp(hunterTier, 0, com.howlingwerewolf.hunter.HunterTier.MAX_TIER);
        if (!SPEC.isLoaded()) return t * 0.02D;
        return switch (t) {
            case 1 -> HUNTER_T1_NATURAL_DR.get();
            case 2 -> HUNTER_T2_NATURAL_DR.get();
            case 3 -> HUNTER_T3_NATURAL_DR.get();
            default -> 0.0D;
        };
    }

    public static int hunterSpawnWeight() {
        return scaledSpawnWeight(HUNTER_BASE_WEIGHT, HUNTER_SPAWN_WEIGHT_MULTIPLIER.get());
    }

    public static WerewolfModelSet npcModelSet() { return WerewolfModelSet.byId(NPC_MODEL_SET.get()); }

    public static int feralWerewolfSpawnWeight() {
        return scaledSpawnWeight(FERAL_WEREWOLF_BASE_WEIGHT, FERAL_WEREWOLF_SPAWN_WEIGHT_MULTIPLIER.get());
    }

    private static int scaledSpawnWeight(int baseWeight, double multiplier) {
        return multiplier == 0.0D ? 0 : Math.max(1, (int) Math.round(baseWeight * multiplier));
    }

    private HWConfig() {}
}

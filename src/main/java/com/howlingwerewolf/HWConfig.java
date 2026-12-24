package com.howlingwerewolf;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class HWConfig {
    private static final int HUNTER_BASE_WEIGHT = 25;
    private static final int FERAL_WEREWOLF_BASE_WEIGHT = 200;
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue WOLF_INFECTION_CHANCE;
    public static final ModConfigSpec.DoubleValue FERAL_WEREWOLF_INFECTION_CHANCE;
    public static final ModConfigSpec.DoubleValue WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue WEREWOLF_CLAW_DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.IntValue MAX_WEREWOLF_LEVEL;
    public static final ModConfigSpec.BooleanValue GENERATE_HUNTER_WATCHTOWERS;
    public static final ModConfigSpec.BooleanValue GENERATE_WEREWOLF_TRIBES;
    public static final ModConfigSpec.BooleanValue SPAWN_VILLAGE_HUNTER_PATROLS;
    public static final ModConfigSpec.BooleanValue GENERATE_SILVER;
    public static final ModConfigSpec.BooleanValue GENERATE_WOLFSBANE;
    public static final ModConfigSpec.DoubleValue HUNTER_SPAWN_WEIGHT_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue FERAL_WEREWOLF_SPAWN_WEIGHT_MULTIPLIER;
    public static final ModConfigSpec.IntValue WOLFSBANE_GENERATION_WEIGHT;
    public static final ModConfigSpec.BooleanValue BEAST_VOID_DAMAGE;
    public static final ModConfigSpec.IntValue ALPHA_TRIAL_DAMAGE_FREQUENCY_LIMIT_TICKS;
    public static final ModConfigSpec.BooleanValue PRESERVE_ALPHA_BADGE_ON_REVIVAL;
    public static final ModConfigSpec.BooleanValue SHOW_WEREWOLF_EQUIPMENT;
    public static final ModConfigSpec.BooleanValue ENABLE_WEREWOLF_AUTO_STEP;
    public static final ModConfigSpec.BooleanValue PREVENT_FULL_MOON_SLEEP;
    public static final ModConfigSpec.BooleanValue ENABLE_MOONFALL;
    public static final ModConfigSpec.BooleanValue ENABLE_COMPANIONS;
    public static final ModConfigSpec.BooleanValue ENABLE_COMPANION_SORTING;
    public static final ModConfigSpec.IntValue COMPANION_SORTING_REACH;
    public static final ModConfigSpec.ConfigValue<String> NPC_MODEL_SET;
    public static final ModConfigSpec.BooleanValue NPC_GLOWING_EYES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ADDITIONAL_WEREWOLF_MEAT_ENTRIES;
    public static final ModConfigSpec.BooleanValue ENABLE_BEAST_FORM;
    public static final ModConfigSpec.BooleanValue ENABLE_INSTINCT;
    public static final ModConfigSpec.DoubleValue GAIN;
    public static final ModConfigSpec.BooleanValue ENABLE_FULL_MOON_BUFF;
    public static final ModConfigSpec.BooleanValue ENABLE_ALPHA_INTIMIDATION;
    public static final ModConfigSpec.DoubleValue ALPHA_INTIMIDATION_RADIUS;
    public static final ModConfigSpec.DoubleValue BEAST_ALPHA_INTIMIDATION_RADIUS;
    public static final ModConfigSpec.BooleanValue ENABLE_HUNTER_PATH;
    public static final ModConfigSpec.BooleanValue ENABLE_VILLAGE_WOLF_SIEGE;
    public static final ModConfigSpec.DoubleValue VILLAGE_SIEGE_NATURAL_CHANCE;
    public static final ModConfigSpec.IntValue VILLAGE_SIEGE_COOLDOWN_DAYS;
    public static final ModConfigSpec.IntValue VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS;
    public static final ModConfigSpec.IntValue HUNTER_TRIAL_COOLDOWN_DAYS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("gameplay");
        ENABLE_MOONFALL = builder.comment("Allow the experimental Moonfall ritual to advance the Overworld clock to the next full moon, even with daylight cycle paused.")
                .define("enableMoonfall", true);
        ENABLE_COMPANIONS = builder.comment(
                        "Enable werewolf merchants, recruitment and companion commands. Default is true.",
                        "The server controls this setting. Disabling parks existing companions without deleting belongings and pauses hunts/cooldowns until re-enabled.")
                .define("enableCompanions", true);
        ENABLE_COMPANION_SORTING = builder.comment(
                        "Allow companions to consolidate items in owner-registered vanilla chests and barrels. Default is true.",
                        "Server-controlled. Disabling stops sorting without deleting registered containers or moving belongings.")
                .define("enableCompanionSorting", true);
        COMPANION_SORTING_REACH = builder.comment(
                        "How far, in blocks, a sorting companion reaches into a container it cannot walk up to. Default is 32.",
                        "It still walks over whenever there is a way; 3 means it skips anything it cannot reach on foot.")
                .defineInRange("companionSortingReach", 32, 3, 64);
        NPC_MODEL_SET = builder.comment(
                        "Model set for wild werewolves, spawn-egg werewolves, the Alpha and its summoned pack: modern or classic. Default is modern.",
                        "Modern uses Ashen for the Alpha/pack and a saved random coat for wild werewolves. Classic uses Adrian for all of them.",
                        "The server (including the integrated single-player server) controls this setting. Existing entities update after the config reloads; player skin choices are independent.")
                .define("npcModelSet", "modern", value -> value instanceof String name
                        && (name.equals("classic") || name.equals("modern")));
        NPC_GLOWING_EYES = builder.comment(
                        "Render emissive glowing eyes on NPC werewolves (wild Feral Werewolves, Tribe Werewolves, Tribe Chiefs, Alpha, minions, and companions). Default is true.",
                        "Player glowing eyes are controlled individually in the Skins screen.")
                .define("npcGlowingEyes", true);
        ADDITIONAL_WEREWOLF_MEAT_ENTRIES = builder.comment(
                        "Additional item tag or item ID patterns treated as meat for transformed werewolves without Hard Life (applies only to edible food items; the #howlingwerewolf:werewolf_meat tag always remains active).",
                        "Supports '*' wildcards (case-insensitive). Prefix with '#' to match item tags only (e.g. '#c:foods/raw_fish'); entries without '#' match both item tag IDs and item registry IDs (e.g. '*meat*').")
                .defineListAllowEmpty("additionalWerewolfMeatEntries",
                        List.of("*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"),
                        () -> "",
                        value -> value instanceof String entry && !entry.isBlank() && entry.length() <= 160);
        WOLF_INFECTION_CHANCE = builder.comment(
                        "Chance that damage from an untamed vanilla wolf infects a human player. Default is 10%.")
                .defineInRange("wolfInfectionChance", 0.10D, 0.0D, 1.0D);
        FERAL_WEREWOLF_INFECTION_CHANCE = builder.comment(
                        "Chance that damage from a wild Feral Werewolf, Tribe Werewolf, or Tribe Chief infects a human player. Alpha-summoned werewolves do not use this chance. Default is 20%.")
                .defineInRange("feralWerewolfInfectionChance", 0.20D, 0.0D, 1.0D);
        WEREWOLF_EXPERIENCE_GAIN_MULTIPLIER = builder.comment(
                        "Final multiplier applied to normal werewolf experience gains (base XP pace is scaled by 0.7x since v1.7.1; 1.0 represents the current standard rate). Does not affect administrator XP commands. Default is 1.0.")
                .defineInRange("werewolfExperienceGainMultiplier", 1.0D, 0.0D, 100.0D);
        WEREWOLF_CLAW_DAMAGE_MULTIPLIER = builder.comment(
                        "Multiplies empty-hand werewolf claw damage and damaging Feral Leap landings. Long Claws and Bloody Bite inherit the adjusted claw damage. Held weapons and Moon Rend's percentage are independent.")
                .defineInRange("werewolfClawDamageMultiplier", 1.0D, 0.1D, 10.0D);
        MAX_WEREWOLF_LEVEL = builder.comment(
                        "Maximum werewolf progression level. Existing data above a lowered limit is clamped when loaded. Default is 20; maximum is 25.")
                .defineInRange("maxWerewolfLevel", 20, 1, 25);
        BEAST_VOID_DAMAGE = builder.comment(
                        "Use out-of-world damage for Beast Mode melee attacks. When false, Beast Mode uses the same damage type as normal werewolf attacks. Default is false.")
                .define("beastModeVoidDamage", false);
        ALPHA_TRIAL_DAMAGE_FREQUENCY_LIMIT_TICKS = builder.comment(
                        "Minimum interval in ticks between successful damage events received by the Alpha Trial boss. Set to 0 to disable the extra limit. Attackerless damage that bypasses invulnerability and player-caused Beast Mode void damage are unaffected. Default is 10 ticks.")
                .defineInRange("alphaTrialDamageFrequencyLimitTicks", 10, 0, Integer.MAX_VALUE);
        PRESERVE_ALPHA_BADGE_ON_REVIVAL = builder.comment(
                        "Keep the Alpha Werewolf Badge after it prevents fatal damage. When false, one badge is consumed and revival matches a Totem of Undying. When true, revival also works against /kill, the void and other damage that bypasses invulnerability, and a player revived after falling out of the world returns to their last safe ground, their respawn point or the world spawn. Default is false.")
                .define("preserveAlphaBadgeOnRevival", false);
        SHOW_WEREWOLF_EQUIPMENT = builder.comment(
                        "Render worn armor and elytra on the normal transformed werewolf model. Held items are always rendered. Default is true.")
                .define("showWerewolfEquipment", true);
        ENABLE_WEREWOLF_AUTO_STEP = builder.comment(
                        "Automatically step up obstacles in transformed forms: Werewolf 1.5 blocks, Quadruped Wolf 1 block, Beast 2 blocks. Default is true; false disables the added step height.")
                .define("enableWerewolfAutoStep", true);
        PREVENT_FULL_MOON_SLEEP = builder.comment(
                        "Werewolves cannot sleep through a full moon in the Overworld, from dusk until dawn, so the night cannot be skipped. Default is false: the choice stays with the player.")
                .define("preventWerewolfFullMoonSleep", false);
        ENABLE_ALPHA_INTIMIDATION = builder.comment(
                        "Allow transformed Alpha Werewolves to intimidate ordinary hostile mobs into fleeing. Controlled strictly via config. Default is true.")
                .define("enableAlphaIntimidation", true);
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
        ENABLE_HUNTER_PATH = builder.comment(
                        "Allow pure humans who drink a Wolfsbane Potion to awaken as Silver-Oath Hunters (immune to werewolf infection) and progress through tiers, forging, skills, and village sieges. Default is true.")
                .define("enableHunterPath", true);
        ENABLE_VILLAGE_WOLF_SIEGE = builder.comment(
                        "Enable Village Wolf Sieges for Silver-Oath Hunters (both bell/warden-triggered and optional night encounters). Default is true.")
                .define("enableVillageWolfSiege", true);
        VILLAGE_SIEGE_NATURAL_CHANCE = builder.comment(
                        "Chance per night check (every 2 minutes) for a wolf siege to begin naturally while a Hunter stays inside a village (doubled on full moons). Set to 0 to keep sieges strictly player-triggered. Default is 0.03.")
                .defineInRange("villageSiegeNaturalChance", 0.03D, 0.0D, 1.0D);
        VILLAGE_SIEGE_COOLDOWN_DAYS = builder.comment(
                        "Minimum Minecraft days between natural wolf sieges in the same village (independent of manual siege cooldown). Default is 5.")
                .defineInRange("villageSiegeCooldownDays", 5, 0, 30);
        VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS = builder.comment(
                        "Cooldown in Minecraft days after manually starting a Village Wolf Siege via bell (pelt/silver) or Moonwarden coordination. Does not affect natural sieges. Set to 0 to disable. Default is 1.")
                .defineInRange("villageSiegeManualCooldownDays", 1, 0, 30);
        HUNTER_TRIAL_COOLDOWN_DAYS = builder.comment(
                        "Shared cooldown in Minecraft days after activating any Hunting Contract trial. Set to 0 to disable. Default is 1.")
                .defineInRange("trialContractCooldownDays", 1, 0, 30);
        builder.pop();
        SPEC = builder.build();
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

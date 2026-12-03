package com.howlingwerewolf.trial.stage;

import com.howlingwerewolf.trial.MoonOathRitual;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public enum StageTrialType {
    OVERWORLD("overworld", 1, 5, 1, 1, MoonOathRitual.OVERWORLD_TRIAL,
            "bone", "diamond", "iron_ingot", "dirt"),
    NETHER("nether", 2, 10, 2, 1, MoonOathRitual.NETHER_TRIAL,
            "netherrack", "blaze_rod", "glowstone_dust", "quartz"),
    END("end", 3, 15, 3, 2, MoonOathRitual.END_TRIAL,
            "ender_pearl", "end_rod", "chorus_fruit", "end_stone");

    public static final int MAX_STAGE = 3;
    public static final int IGNITION_TICKS = 40;
    private static final int[] WAVE_TICKS = {200, 600, 1200};
    public static final int WAVES = WAVE_TICKS.length;

    public static int waveTick(int wave) { return WAVE_TICKS[wave - 1]; }

    public double waveHealthMultiplier() {
        return switch (this) {
            case OVERWORLD -> 1.00;
            case NETHER -> 1.25;
            case END -> 1.50;
        };
    }

    public float bossDamageMultiplier() {
        return switch (this) {
            case OVERWORLD -> 0.85F;
            case NETHER -> 0.70F;
            case END -> 0.75F;
        };
    }

    public static float netherBossAttack(float baseDamage) { return baseDamage * 0.70F; }

    public static float bossScale(int stageNumber) {
        return switch (stageNumber) {
            case 1 -> 1.12F;
            case 2 -> 1.28F;
            case 3 -> 1.18F;
            default -> 1.0F;
        };
    }

    private final String id;
    private final int stageNumber;
    private final int requiredLevel;
    private final int skillReward;
    private final int treeReward;
    private final MoonOathRitual ritual;
    private final List<ResourceLocation> offerings;

    StageTrialType(String id, int stageNumber, int requiredLevel, int skillReward, int treeReward,
                   MoonOathRitual ritual, String... offerings) {
        this.id = id;
        this.stageNumber = stageNumber;
        this.requiredLevel = requiredLevel;
        this.skillReward = skillReward;
        this.treeReward = treeReward;
        this.ritual = ritual;
        this.offerings = java.util.Arrays.stream(offerings).map(ResourceLocation::new).toList();
    }

    public int stageNumber() { return stageNumber; }
    public int requiredLevel() { return requiredLevel; }
    public int requiredPreviousStage() { return stageNumber - 1; }
    public int skillReward() { return skillReward; }
    public int treeReward() { return treeReward; }
    public List<ResourceLocation> outerOfferings() { return offerings; }
    public MoonOathRitual ritual() { return ritual; }
    public String advancementPath() { return "guide/trial_" + id; }
    public Component displayName() { return Component.translatable("trial.howlingwerewolf." + id); }
    public String messageKey(String moment) { return "message.howlingwerewolf.trial." + id + "." + moment; }

    public static @Nullable StageTrialType byNumber(int number) {
        return switch (number) {
            case 1 -> OVERWORLD;
            case 2 -> NETHER;
            case 3 -> END;
            default -> null;
        };
    }

    public static @Nullable StageTrialType forRitual(MoonOathRitual ritual) {
        return switch (ritual) {
            case OVERWORLD_TRIAL -> OVERWORLD;
            case NETHER_TRIAL -> NETHER;
            case END_TRIAL -> END;
            default -> null;
        };
    }
}

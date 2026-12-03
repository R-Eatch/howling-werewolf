package com.howlingwerewolf.trial;

import net.minecraft.network.chat.Component;

public enum WerewolfTitle {
    OMEGA("omega"), GAMMA("gamma"), BETA("beta"), PRIME("prime"), ALPHA("alpha");

    private final String translationKey;

    WerewolfTitle(String id) {
        translationKey = "title.howlingwerewolf." + id;
    }

    public Component displayName() {
        return Component.translatable(translationKey);
    }

    public static WerewolfTitle resolve(int trialStage, boolean alphaDefeated) {
        if (alphaDefeated) return ALPHA;
        return switch (trialStage) {
            case 1 -> GAMMA;
            case 2 -> BETA;
            default -> trialStage >= 3 ? PRIME : OMEGA;
        };
    }
}

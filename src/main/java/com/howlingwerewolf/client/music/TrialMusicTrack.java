/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.music;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_ACTIVATION;
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_ALPHA;
import static com.howlingwerewolf.trial.RitualAltarBlockEntity.PHASE_HUNTERS;

/** Track metadata shared with sound registration. The resolver needs only the synced trial state. */
public enum TrialMusicTrack {
    ALPHA_ACTIVATION("alpha_activation", false),
    ALPHA_HUNTERS("alpha_hunters", true),
    ALPHA_PHASE1("alpha_phase1", true),
    ALPHA_PHASE2("alpha_phase2", true),
    STAGE_OVERWORLD("stage_overworld", true),
    STAGE_NETHER("stage_nether", true),
    STAGE_END("stage_end", true);

    private final String name;
    private final boolean looping;

    TrialMusicTrack(String name, boolean looping) {
        this.name = name;
        this.looping = looping;
    }

    public String soundEventPath() { return "music.trial." + name; }
    public String soundFilePath() { return "music/trial/" + name; }
    public boolean looping() { return looping; }

    public static boolean optional(ResourceLocation id) {
        if (!HowlingWerewolf.MOD_ID.equals(id.getNamespace())) return false;
        for (var track : values()) if (track.soundEventPath().equals(id.getPath())) return true;
        return false;
    }

    public static @Nullable TrialMusicTrack resolve(boolean trialActive, int trialKind, int trialPhase, boolean alphaRevived) {
        if (!trialActive || trialPhase < PHASE_ACTIVATION || trialPhase > PHASE_ALPHA) return null;
        return switch (trialKind) {
            case 0 -> switch (trialPhase) {
                case PHASE_ACTIVATION -> ALPHA_ACTIVATION;
                case PHASE_HUNTERS -> ALPHA_HUNTERS;
                case PHASE_ALPHA -> alphaRevived ? ALPHA_PHASE2 : ALPHA_PHASE1;
                default -> null;
            };
            case 1 -> STAGE_OVERWORLD;
            case 2 -> STAGE_NETHER;
            case 3 -> STAGE_END;
            default -> null;
        };
    }
}

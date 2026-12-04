/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import static com.howlingwerewolf.WerewolfForm.*;

/** The preparation and recovery poses for each directed third-person transformation. */
public enum FormTransitionRoute {
    HUMAN_TO_WEREWOLF(HUMAN, WEREWOLF, Pose.CURL, Pose.BRACE, 0.32F),
    HUMAN_TO_BEAST(HUMAN, BEAST, Pose.BRACE, Pose.CROUCH, 0.41F),
    HUMAN_TO_QUADRUPED(HUMAN, QUADRUPED, Pose.PLANT, Pose.CROUCH, 0.30F),
    WEREWOLF_TO_HUMAN(WEREWOLF, HUMAN, Pose.CURL, Pose.CURL, 0.38F),
    WEREWOLF_TO_BEAST(WEREWOLF, BEAST, Pose.BRACE, Pose.BRACE, 0.38F),
    WEREWOLF_TO_QUADRUPED(WEREWOLF, QUADRUPED, Pose.PLANT, Pose.CROUCH, 0.34F),
    BEAST_TO_HUMAN(BEAST, HUMAN, Pose.CROUCH, Pose.CURL, 0.44F),
    BEAST_TO_WEREWOLF(BEAST, WEREWOLF, Pose.BRACE, Pose.BRACE, 0.41F),
    BEAST_TO_QUADRUPED(BEAST, QUADRUPED, Pose.PLANT, Pose.CROUCH, 0.39F),
    QUADRUPED_TO_HUMAN(QUADRUPED, HUMAN, Pose.REAR, Pose.CROUCH, 0.35F),
    QUADRUPED_TO_WEREWOLF(QUADRUPED, WEREWOLF, Pose.REAR, Pose.BRACE, 0.39F),
    QUADRUPED_TO_BEAST(QUADRUPED, BEAST, Pose.REAR, Pose.CROUCH, 0.43F);

    public enum Pose { CURL, BRACE, CROUCH, PLANT, REAR }

    private static final WerewolfForm[] FORMS = WerewolfForm.values();
    private static final float PLANT_TICKS = 8.0F;
    private static final FormTransitionRoute[][] ROUTES = new FormTransitionRoute[FORMS.length][FORMS.length];

    static {
        for (FormTransitionRoute route : values()) ROUTES[route.from.ordinal()][route.to.ordinal()] = route;
    }

    private final WerewolfForm from;
    private final WerewolfForm to;
    private final Pose sourcePose;
    private final Pose targetPose;
    private final float preparation;

    FormTransitionRoute(WerewolfForm from, WerewolfForm to, Pose sourcePose, Pose targetPose, float preparation) {
        this.from = from;
        this.to = to;
        this.sourcePose = sourcePose;
        this.targetPose = targetPose;
        this.preparation = preparation;
    }

    public static @Nullable FormTransitionRoute between(WerewolfForm from, WerewolfForm to) {
        return ROUTES[from.ordinal()][to.ordinal()];
    }

    public WerewolfForm from() { return from; }
    public WerewolfForm to() { return to; }
    public Pose sourcePose() { return sourcePose; }
    public Pose targetPose() { return targetPose; }

    public float motionHandoffTick() {
        return switch (this) {
            case WEREWOLF_TO_BEAST -> 14.0F;
            case QUADRUPED_TO_BEAST -> 12.0F;
            case WEREWOLF_TO_QUADRUPED, BEAST_TO_QUADRUPED -> 10.0F;
            default -> 0;
        };
    }

    public boolean matchesStandingHeight() {
        return from != HUMAN && from != QUADRUPED && to != QUADRUPED;
    }

    public float handoffTick(float duration) { return preparation * duration; }

    public float fullClipStart() { return to == QUADRUPED ? PLANT_TICKS : 0; }

    public float prepare(float age, float duration, boolean authored) {
        float ready = handoffTick(duration);
        if (authored && to == QUADRUPED) ready = PLANT_TICKS;
        return smooth(age / ready);
    }

    public float recover(float age, float duration) {
        float start = Math.min(handoffTick(duration) + FormTransitionTiming.FADE_TICKS, 0.76F * duration);
        return 1 - smooth((age - start) / (duration - start));
    }

    public static float smooth(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.animation.CombatAnimationStyle;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player client preferences. */
public final class HWClientConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue NIGHTFALL;
    private static final ForgeConfigSpec.BooleanValue HUNTER_HUD_OVERLAY;
    private static final ForgeConfigSpec.ConfigValue<String> SKILL_WHEEL_MODE;
    private static final ForgeConfigSpec.BooleanValue SKILL_WHEEL_KEEP_MOVING;
    private static final ForgeConfigSpec.BooleanValue SKILL_WHEEL_SOUND;
    private static final ForgeConfigSpec.ConfigValue<String> VISUAL_STYLE;
    private static final ForgeConfigSpec.ConfigValue<String> TRANSFORM_ANIMATION_STYLE;
    private static final ForgeConfigSpec.ConfigValue<String> COMBAT_ANIMATION_STYLE;
    private static final ForgeConfigSpec.BooleanValue CINEMATIC_TRANSFORMATIONS;
    private static final ForgeConfigSpec.BooleanValue SKILL_SCREEN_EFFECTS;
    private static final ForgeConfigSpec.ConfigValue<String> TRANSFORM_SOUND_STYLE;
    private static final ForgeConfigSpec.BooleanValue MOONFALL_AUDIO;
    private static final ForgeConfigSpec.BooleanValue PLAY_TRIAL_MUSIC;
    private static final ForgeConfigSpec.BooleanValue INSTINCT_VISUALS, INSTINCT_AUDIO;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("interface");
        NIGHTFALL = builder.comment("Show the progression screen and Hunter screens on the dark Nightfall canvas instead of the white Moonlight one.")
                .define("progressionNightfall", false);
        HUNTER_HUD_OVERLAY = builder.comment("Show the active Silver-Oath Hunter skill timer HUD (Hawkeye / Moon Judgment) in the bottom-left corner. Default is true.")
                .define("hunterHudOverlay", true);
        SKILL_WHEEL_MODE = builder.comment("Skill Wheel activation mode (default key Left Alt): hold (hold to open, flick mouse, release to cast) or toggle (tap to open, click or tap again to cast). Default is hold.")
                .define("skillWheelMode", "hold", value -> value instanceof String s && ("hold".equalsIgnoreCase(s) || "toggle".equalsIgnoreCase(s)));
        SKILL_WHEEL_KEEP_MOVING = builder.comment("Allow WASD movement and jumping while the Skill Wheel overlay is open. Default is true.")
                .define("skillWheelKeepMoving", true);
        SKILL_WHEEL_SOUND = builder.comment("Play subtle acoustic feedback when hovering sectors or confirming/canceling on the Skill Wheel. Default is true.")
                .define("skillWheelSound", true);
        builder.pop();
        builder.push("effects");
        COMBAT_ANIMATION_STYLE = builder.comment(
                        "Combat and ability animation style for both Werewolves (third-person unarmed claw combos and active ability poses) and Silver-Oath Hunters (first/third-person 3-hit Silver Sword combos, guard stance, crossbow recoil, and skill casts): enhanced or classic. Default is enhanced.")
                .define("combatAnimationStyle", CombatAnimationStyle.ENHANCED.id(),
                        value -> value instanceof String name && CombatAnimationStyle.isValid(name));
        VISUAL_STYLE = builder.comment("Skill and ritual presentation: enhanced or classic. Default is enhanced.")
                .define("visualStyle", ClientEffectStyle.ENHANCED.id(),
                        value -> value instanceof String name && ClientEffectStyle.isValid(name));
        CINEMATIC_TRANSFORMATIONS = builder.comment(
                        "Automatically switch to third person for your selected transformation style. Use the perspective key to leave early.")
                .define("cinematicTransformations", true);
        TRANSFORM_ANIMATION_STYLE = builder.comment(
                        "Transformation animation series: cinematic (default, choreographed full-body changes), dynamic (Modern keyframes) or classic (short procedural transitions).")
                .define("transformAnimationStyle", TransformAnimationStyle.CINEMATIC.id(),
                        value -> value instanceof String name && TransformAnimationStyle.isValid(name));
        SKILL_SCREEN_EFFECTS = builder.comment("In enhanced style, show screen-edge effects, FOV pulses, camera motion and third-person framing. Form eye-height easing is always active.")
                .define("skillScreenEffects", true);
        INSTINCT_VISUALS = builder.comment("Show the Instinct claw, screen edges and stage warnings.")
                .define("instinctVisuals", true);
        builder.pop();
        builder.push("audio");
        TRANSFORM_SOUND_STYLE = builder.comment("Form changes only. moonlit uses the six bundled sounds. classic uses the original vanilla mixes.")
                .define("transformSoundStyle", "moonlit", value -> "moonlit".equals(value) || "classic".equals(value));
        INSTINCT_AUDIO = builder.comment("Play Instinct growls, breathing, heartbeat and entry howl.")
                .define("instinctAudio", true);
        MOONFALL_AUDIO = builder.comment("Play the built-in Moonfall soundscape and pack howl near the altar.")
                .define("moonfallAudio", true);
        PLAY_TRIAL_MUSIC = builder.comment("Play background music during the Alpha Trial and Realm Trials. Requires a trial music resource pack.")
                .define("playTrialMusic", true);
        builder.pop();
        SPEC = builder.build();
    }

    public static boolean classicTransformSounds() {
        return SPEC.isLoaded() && "classic".equals(TRANSFORM_SOUND_STYLE.get());
    }
    public static boolean nightfall() { return SPEC.isLoaded() && NIGHTFALL.get(); }
    public static boolean hunterHudOverlay() { return !SPEC.isLoaded() || HUNTER_HUD_OVERLAY.get(); }
    public static boolean skillWheelToggleMode() {
        return SPEC.isLoaded() && "toggle".equalsIgnoreCase(SKILL_WHEEL_MODE.get());
    }
    public static boolean skillWheelKeepMoving() { return !SPEC.isLoaded() || SKILL_WHEEL_KEEP_MOVING.get(); }
    public static boolean skillWheelSound() { return !SPEC.isLoaded() || SKILL_WHEEL_SOUND.get(); }
    public static ClientEffectStyle visualStyle() {
        return SPEC.isLoaded() ? ClientEffectStyle.byId(VISUAL_STYLE.get()) : ClientEffectStyle.ENHANCED;
    }
    public static boolean cinematicTransformations() {
        return !SPEC.isLoaded() || CINEMATIC_TRANSFORMATIONS.get();
    }

    public static TransformAnimationStyle transformAnimationStyle() {
        return SPEC.isLoaded() ? TransformAnimationStyle.byId(TRANSFORM_ANIMATION_STYLE.get()) : TransformAnimationStyle.CINEMATIC;
    }
    public static CombatAnimationStyle combatAnimationStyle() {
        return SPEC.isLoaded() ? CombatAnimationStyle.byId(COMBAT_ANIMATION_STYLE.get()) : CombatAnimationStyle.ENHANCED;
    }
    public static boolean enhancedCombatAnimation() {
        return combatAnimationStyle() == CombatAnimationStyle.ENHANCED;
    }
    public static boolean skillScreenEffects() { return !SPEC.isLoaded() || SKILL_SCREEN_EFFECTS.get(); }
    public static boolean instinctVisuals() { return !SPEC.isLoaded() || INSTINCT_VISUALS.get(); }
    public static boolean instinctAudio() { return !SPEC.isLoaded() || INSTINCT_AUDIO.get(); }
    public static boolean moonfallAudio() { return !SPEC.isLoaded() || MOONFALL_AUDIO.get(); }
    public static boolean playTrialMusic() { return !SPEC.isLoaded() || PLAY_TRIAL_MUSIC.get(); }
    public static void setNightfall(boolean value) {
        if (!SPEC.isLoaded()) return;
        NIGHTFALL.set(value);
        NIGHTFALL.save();
    }

    /** The fitting room changes only the local spec, independently of the skin request. */
    public record Presentation(TransformAnimationStyle animation, boolean camera, ClientEffectStyle effects,
                               boolean screen, CombatAnimationStyle combat, boolean classicSound) {
        public static Presentation current() {
            return new Presentation(transformAnimationStyle(), cinematicTransformations(), visualStyle(),
                    skillScreenEffects(), combatAnimationStyle(), classicTransformSounds());
        }

        public boolean save() {
            if (!SPEC.isLoaded()) return false;
            Presentation previous = current();
            try {
                apply();
                SPEC.save();
                return true;
            } catch (RuntimeException error) {
                previous.apply();
                HowlingWerewolf.LOGGER.warn("Failed to save presentation preferences", error);
                return false;
            }
        }

        void apply() {
            TRANSFORM_ANIMATION_STYLE.set(animation.id());
            CINEMATIC_TRANSFORMATIONS.set(camera);
            VISUAL_STYLE.set(effects.id());
            SKILL_SCREEN_EFFECTS.set(screen);
            COMBAT_ANIMATION_STYLE.set(combat.id());
            TRANSFORM_SOUND_STYLE.set(classicSound ? "classic" : "moonlit");
        }
    }

    private HWClientConfig() {}
}

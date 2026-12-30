/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.animation.CombatAnimationStyle;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Per-player interface preferences in config/howlingwerewolf-client.json; nothing here reaches the server. */
public final class HWClientConfig {
    private static boolean loaded;
    private static Path customPath;
    private static JsonObject config = new JsonObject();
    private static boolean nightfall;
    private static String skillWheelMode = "hold";
    private static boolean skillWheelKeepMoving = true;
    private static boolean skillWheelSound = true;
    private static boolean hunterHudOverlay = true;
    private static ClientEffectStyle visualStyle = ClientEffectStyle.ENHANCED;
    private static TransformAnimationStyle transformAnimationStyle = TransformAnimationStyle.CINEMATIC;
    private static boolean cinematicTransformations = true;
    private static boolean skillScreenEffects = true;
    private static boolean instinctVisuals = true;
    private static boolean instinctAudio = true;
    private static CombatAnimationStyle combatAnimationStyle = CombatAnimationStyle.ENHANCED;
    private static String transformSoundStyle = "moonlit";
    private static boolean moonfallAudio = true;
    private static boolean playTrialMusic = true;

    private static Path path() {
        return customPath != null ? customPath
                : FabricLoader.getInstance().getConfigDir().resolve(HowlingWerewolf.MOD_ID + "-client.json");
    }

    static void loadFrom(Path path) {
        customPath = path;
        loaded = false;
        resetDefaults();
        load();
    }

    static void resetForTest() {
        customPath = null;
        loaded = false;
        resetDefaults();
    }

    private static void resetDefaults() {
        config = new JsonObject();
        nightfall = false;
        skillWheelMode = "hold";
        skillWheelKeepMoving = true;
        skillWheelSound = true;
        hunterHudOverlay = true;
        visualStyle = ClientEffectStyle.ENHANCED;
        transformAnimationStyle = TransformAnimationStyle.CINEMATIC;
        cinematicTransformations = true;
        skillScreenEffects = true;
        instinctVisuals = true;
        instinctAudio = true;
        combatAnimationStyle = CombatAnimationStyle.ENHANCED;
        transformSoundStyle = "moonlit";
        moonfallAudio = true;
        playTrialMusic = true;
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path path = path();
            if (!Files.exists(path)) { save(); return; }
            config = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if (config.get("interface.progressionNightfall") instanceof JsonPrimitive value && value.isBoolean()) {
                nightfall = value.getAsBoolean();
            }
            if (config.get("interface.skillWheelMode") instanceof JsonPrimitive mode && mode.isString()
                    && "toggle".equalsIgnoreCase(mode.getAsString())) skillWheelMode = "toggle";
            if (config.get("interface.skillWheelKeepMoving") instanceof JsonPrimitive move && move.isBoolean()) {
                skillWheelKeepMoving = move.getAsBoolean();
            }
            if (config.get("interface.skillWheelSound") instanceof JsonPrimitive sound && sound.isBoolean()) {
                skillWheelSound = sound.getAsBoolean();
            }
            if (config.get("interface.hunterHudOverlay") instanceof JsonPrimitive value && value.isBoolean()) {
                hunterHudOverlay = value.getAsBoolean();
            }
            if (config.get("effects.visualStyle") instanceof JsonPrimitive value && value.isString()) {
                visualStyle = ClientEffectStyle.byId(value.getAsString());
            }
            if (config.get("effects.transformAnimationStyle") instanceof JsonPrimitive value && value.isString()) {
                transformAnimationStyle = TransformAnimationStyle.byId(value.getAsString());
            }
            if (config.get("effects.cinematicTransformations") instanceof JsonPrimitive value && value.isBoolean()) {
                cinematicTransformations = value.getAsBoolean();
            }
            if (config.get("effects.skillScreenEffects") instanceof JsonPrimitive value && value.isBoolean()) {
                skillScreenEffects = value.getAsBoolean();
            }
            if (config.get("effects.instinctVisuals") instanceof JsonPrimitive value && value.isBoolean()) {
                instinctVisuals = value.getAsBoolean();
            }
            if (config.get("audio.instinctAudio") instanceof JsonPrimitive value && value.isBoolean()) {
                instinctAudio = value.getAsBoolean();
            }
            if (config.get("effects.combatAnimationStyle") instanceof JsonPrimitive value && value.isString()) {
                combatAnimationStyle = CombatAnimationStyle.byId(value.getAsString());
            }
            if (config.get("audio.transformSoundStyle") instanceof JsonPrimitive style && style.isString()
                    && "classic".equals(style.getAsString())) transformSoundStyle = "classic";
            if (config.get("audio.moonfallAudio") instanceof JsonPrimitive value && value.isBoolean()) {
                moonfallAudio = value.getAsBoolean();
            }
            if (config.get("audio.playTrialMusic") instanceof JsonPrimitive value && value.isBoolean()) {
                playTrialMusic = value.getAsBoolean();
            }
            if (!config.has("interface.hunterHudOverlay") || !config.has("effects.visualStyle")
                    || !config.has("interface.skillWheelMode") || !config.has("interface.skillWheelKeepMoving")
                    || !config.has("interface.skillWheelSound") || !config.has("effects.transformAnimationStyle")
                    || !config.has("effects.cinematicTransformations")
                    || !config.has("effects.skillScreenEffects") || !config.has("effects.instinctVisuals")
                    || !config.has("audio.instinctAudio") || !config.has("audio.playTrialMusic")
                    || !config.has("effects.combatAnimationStyle") || !config.has("audio.transformSoundStyle")
                    || !config.has("audio.moonfallAudio")) save();
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to load {}. Using defaults.", path(), error);
        }
    }

    private static boolean save() {
        try {
            config.addProperty("interface.progressionNightfall", nightfall);
            config.addProperty("interface.skillWheelMode", skillWheelMode);
            config.addProperty("interface.skillWheelKeepMoving", skillWheelKeepMoving);
            config.addProperty("interface.skillWheelSound", skillWheelSound);
            config.addProperty("interface.hunterHudOverlay", hunterHudOverlay);
            config.addProperty("effects.visualStyle", visualStyle.id());
            config.addProperty("effects.transformAnimationStyle", transformAnimationStyle.id());
            config.addProperty("effects.cinematicTransformations", cinematicTransformations);
            config.addProperty("effects.skillScreenEffects", skillScreenEffects);
            config.addProperty("effects.instinctVisuals", instinctVisuals);
            config.addProperty("audio.instinctAudio", instinctAudio);
            config.addProperty("effects.combatAnimationStyle", combatAnimationStyle.id());
            config.addProperty("audio.transformSoundStyle", transformSoundStyle);
            config.addProperty("audio.moonfallAudio", moonfallAudio);
            config.addProperty("audio.playTrialMusic", playTrialMusic);
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            if (path().getParent() != null) Files.createDirectories(path().getParent());
            Files.writeString(path(), gson.toJson(config) + "\n");
            return true;
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to save {}.", path(), error);
            return false;
        }
    }

    /** Show the progression screen and Hunter screens on the dark Nightfall canvas instead of the white Moonlight one. */
    public static boolean nightfall() { load(); return nightfall; }
    public static void setNightfall(boolean value) { load(); nightfall = value; save(); }
    public static boolean skillWheelToggleMode() { load(); return "toggle".equals(skillWheelMode); }
    public static boolean skillWheelKeepMoving() { load(); return skillWheelKeepMoving; }
    public static boolean skillWheelSound() { load(); return skillWheelSound; }
    public static boolean hunterHudOverlay() { load(); return hunterHudOverlay; }

    public static ClientEffectStyle visualStyle() { load(); return visualStyle; }
    public static boolean cinematicTransformations() { load(); return cinematicTransformations; }

    /**
     * Cinematic uses choreographed full-body changes.
     * Dynamic uses Modern entrance clips, overlay reversal and rotation flourishes on Beast and Quadruped switches.
     * Classic uses procedural third-person transitions and instant first-person arm changes.
     */
    public static TransformAnimationStyle transformAnimationStyle() { load(); return transformAnimationStyle; }

    /** Controls optional screen and camera effects. Form eye-height easing is always active. */
    public static boolean skillScreenEffects() { load(); return skillScreenEffects; }

    public static boolean instinctVisuals() { load(); return instinctVisuals; }
    public static boolean instinctAudio() { load(); return instinctAudio; }
    public static boolean playTrialMusic() { load(); return playTrialMusic; }

    public static boolean classicTransformSounds() { load(); return "classic".equals(transformSoundStyle); }
    public static boolean moonfallAudio() { load(); return moonfallAudio; }
    public static CombatAnimationStyle combatAnimationStyle() { load(); return combatAnimationStyle; }
    public static boolean enhancedCombatAnimation() { return combatAnimationStyle() == CombatAnimationStyle.ENHANCED; }

    /** The fitting room changes only the local client JSON, independently of the skin request. */
    public record Presentation(TransformAnimationStyle animation, boolean camera, ClientEffectStyle effects,
                               boolean screen, CombatAnimationStyle combat, boolean classicSound) {
        public static Presentation current() {
            return new Presentation(transformAnimationStyle(), cinematicTransformations(), visualStyle(),
                    skillScreenEffects(), combatAnimationStyle(), classicTransformSounds());
        }

        public boolean save() {
            load();
            Presentation previous = current();
            apply();
            if (HWClientConfig.save()) return true;
            previous.apply();
            return false;
        }

        void apply() {
            transformAnimationStyle = animation;
            cinematicTransformations = camera;
            visualStyle = effects;
            skillScreenEffects = screen;
            combatAnimationStyle = combat;
            transformSoundStyle = classicSound ? "classic" : "moonlit";
        }
    }

    private HWClientConfig() {}
}

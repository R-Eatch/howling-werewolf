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
    private static JsonObject config = new JsonObject();
    private static boolean nightfall;
    private static ClientEffectStyle visualStyle = ClientEffectStyle.ENHANCED;
    private static TransformAnimationStyle transformAnimationStyle = TransformAnimationStyle.DYNAMIC;
    private static boolean skillScreenEffects = true;
    private static boolean instinctVisuals = true;
    private static boolean instinctAudio = true;
    private static CombatAnimationStyle combatAnimationStyle = CombatAnimationStyle.ENHANCED;
    private static boolean moonfallAudio = true;
    private static boolean playTrialMusic = true;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve(HowlingWerewolf.MOD_ID + "-client.json"); }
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
            if (config.get("effects.visualStyle") instanceof JsonPrimitive value && value.isString()) {
                visualStyle = ClientEffectStyle.byId(value.getAsString());
            }
            if (config.get("effects.transformAnimationStyle") instanceof JsonPrimitive value && value.isString()) {
                transformAnimationStyle = TransformAnimationStyle.byId(value.getAsString());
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
            if (config.get("audio.moonfallAudio") instanceof JsonPrimitive value && value.isBoolean()) {
                moonfallAudio = value.getAsBoolean();
            }
            if (config.get("audio.playTrialMusic") instanceof JsonPrimitive value && value.isBoolean()) {
                playTrialMusic = value.getAsBoolean();
            }
            if (!config.has("effects.visualStyle") || !config.has("effects.transformAnimationStyle")
                    || !config.has("effects.skillScreenEffects") || !config.has("effects.instinctVisuals")
                    || !config.has("audio.instinctAudio") || !config.has("audio.playTrialMusic")
                    || !config.has("effects.combatAnimationStyle") || !config.has("audio.moonfallAudio")) save();
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to load {}. Using defaults.", path(), error);
        }
    }
    private static void save() {
        try {
            config.addProperty("interface.progressionNightfall", nightfall);
            config.addProperty("effects.visualStyle", visualStyle.id());
            config.addProperty("effects.transformAnimationStyle", transformAnimationStyle.id());
            config.addProperty("effects.skillScreenEffects", skillScreenEffects);
            config.addProperty("effects.instinctVisuals", instinctVisuals);
            config.addProperty("audio.instinctAudio", instinctAudio);
            config.addProperty("effects.combatAnimationStyle", combatAnimationStyle.id());
            config.addProperty("audio.moonfallAudio", moonfallAudio);
            config.addProperty("audio.playTrialMusic", playTrialMusic);
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            Files.createDirectories(path().getParent());
            Files.writeString(path(), gson.toJson(config) + "\n");
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to save {}.", path(), error);
        }
    }

    /** Show the progression screen on its dark Nightfall canvas instead of the white Moonlight one. */
    public static boolean nightfall() { load(); return nightfall; }
    public static void setNightfall(boolean value) { load(); nightfall = value; save(); }

    public static ClientEffectStyle visualStyle() { load(); return visualStyle; }

    /**
     * Dynamic uses Modern entrance clips, overlay reversal and rotation flourishes on Beast and Quadruped switches.
     * Classic uses procedural third-person transitions and instant first-person arm changes.
     */
    public static TransformAnimationStyle transformAnimationStyle() { load(); return transformAnimationStyle; }

    /** Controls optional screen and camera effects. Form eye-height easing is always active. */
    public static boolean skillScreenEffects() { load(); return skillScreenEffects; }

    public static boolean instinctVisuals() { load(); return instinctVisuals; }
    public static boolean instinctAudio() { load(); return instinctAudio; }
    public static boolean playTrialMusic() { load(); return playTrialMusic; }

    public static boolean moonfallAudio() { load(); return moonfallAudio; }
    public static CombatAnimationStyle combatAnimationStyle() { load(); return combatAnimationStyle; }
    public static boolean enhancedCombatAnimation() { return combatAnimationStyle() == CombatAnimationStyle.ENHANCED; }

    private HWClientConfig() {}
}

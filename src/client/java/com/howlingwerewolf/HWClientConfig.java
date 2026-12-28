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
    private static boolean nightfall;
    private static String skillWheelMode = "hold";
    private static boolean skillWheelKeepMoving = true;
    private static boolean skillWheelSound = true;
    private static boolean hunterHudOverlay = true;
    private static ClientEffectStyle visualStyle = ClientEffectStyle.ENHANCED;
    private static boolean skillScreenEffects = true;
    private static boolean instinctVisuals = true;
    private static boolean instinctAudio = true;
    private static CombatAnimationStyle combatAnimationStyle = CombatAnimationStyle.ENHANCED;
    private static String transformSoundStyle = "moonlit";
    private static boolean moonfallAudio = true;
    private static boolean playTrialMusic = true;
    private static TransformAnimationStyle transformAnimationStyle = TransformAnimationStyle.DYNAMIC;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve(HowlingWerewolf.MOD_ID + "-client.json"); }
    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path path = path();
            if (!Files.exists(path)) { save(); return; }
            JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if (root.get("interface.progressionNightfall") instanceof JsonPrimitive value && value.isBoolean()) {
                nightfall = value.getAsBoolean();
            }
            if (root.get("interface.skillWheelMode") instanceof JsonPrimitive mode && mode.isString()
                    && "toggle".equalsIgnoreCase(mode.getAsString())) skillWheelMode = "toggle";
            if (root.get("interface.skillWheelKeepMoving") instanceof JsonPrimitive move && move.isBoolean()) {
                skillWheelKeepMoving = move.getAsBoolean();
            }
            if (root.get("interface.skillWheelSound") instanceof JsonPrimitive sound && sound.isBoolean()) {
                skillWheelSound = sound.getAsBoolean();
            }
            if (root.get("interface.hunterHudOverlay") instanceof JsonPrimitive value && value.isBoolean()) {
                hunterHudOverlay = value.getAsBoolean();
            }
            if (root.get("effects.visualStyle") instanceof JsonPrimitive value && value.isString()) {
                visualStyle = ClientEffectStyle.byId(value.getAsString());
            }
            if (root.get("effects.skillScreenEffects") instanceof JsonPrimitive value && value.isBoolean()) {
                skillScreenEffects = value.getAsBoolean();
            }
            if (root.get("effects.transformAnimationStyle") instanceof JsonPrimitive value && value.isString()) {
                transformAnimationStyle = TransformAnimationStyle.byId(value.getAsString());
            }
            if (root.get("effects.instinctVisuals") instanceof JsonPrimitive v && v.isBoolean()) instinctVisuals = v.getAsBoolean();
            if (root.get("audio.instinctAudio") instanceof JsonPrimitive v && v.isBoolean()) instinctAudio = v.getAsBoolean();
            if (root.get("effects.combatAnimationStyle") instanceof JsonPrimitive v && v.isString())
                combatAnimationStyle = CombatAnimationStyle.byId(v.getAsString());
            if (root.get("audio.transformSoundStyle") instanceof JsonPrimitive style && style.isString()
                    && "classic".equals(style.getAsString())) transformSoundStyle = "classic";
            if (root.get("audio.moonfallAudio") instanceof JsonPrimitive v && v.isBoolean()) moonfallAudio = v.getAsBoolean();
            if (root.get("audio.playTrialMusic") instanceof JsonPrimitive v && v.isBoolean()) playTrialMusic = v.getAsBoolean();
            if (!root.has("interface.hunterHudOverlay") || !root.has("effects.instinctVisuals") || !root.has("audio.instinctAudio") || !root.has("audio.playTrialMusic")
                    || !root.has("audio.transformSoundStyle") || !root.has("audio.moonfallAudio") || !root.has("effects.combatAnimationStyle")
                    || !root.has("effects.visualStyle") || !root.has("effects.skillScreenEffects")
                    || !root.has("interface.skillWheelMode") || !root.has("interface.skillWheelKeepMoving")
                    || !root.has("interface.skillWheelSound") || !root.has("effects.transformAnimationStyle")) save();
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to load {}. Using defaults.", path(), error);
        }
    }
    private static void save() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("interface.progressionNightfall", nightfall);
            root.addProperty("interface.skillWheelMode", skillWheelMode);
            root.addProperty("interface.skillWheelKeepMoving", skillWheelKeepMoving);
            root.addProperty("interface.skillWheelSound", skillWheelSound);
            root.addProperty("interface.hunterHudOverlay", hunterHudOverlay);
            root.addProperty("effects.visualStyle", visualStyle.id());
            root.addProperty("effects.skillScreenEffects", skillScreenEffects);
            root.addProperty("effects.instinctVisuals", instinctVisuals);
            root.addProperty("audio.instinctAudio", instinctAudio);
            root.addProperty("audio.playTrialMusic", playTrialMusic);
            root.addProperty("audio.transformSoundStyle", transformSoundStyle);
            root.addProperty("audio.moonfallAudio", moonfallAudio);
            root.addProperty("effects.combatAnimationStyle", combatAnimationStyle.id());
            root.addProperty("effects.transformAnimationStyle", transformAnimationStyle.id());
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            Files.createDirectories(path().getParent());
            Files.writeString(path(), gson.toJson(root) + "\n");
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to save {}.", path(), error);
        }
    }

    /** Show the progression screen on its dark Nightfall canvas instead of the white Moonlight one. */
    public static boolean nightfall() { load(); return nightfall; }
    public static void setNightfall(boolean value) { load(); nightfall = value; save(); }
    public static boolean skillWheelToggleMode() { load(); return "toggle".equals(skillWheelMode); }
    public static boolean skillWheelKeepMoving() { load(); return skillWheelKeepMoving; }
    public static boolean skillWheelSound() { load(); return skillWheelSound; }
    public static boolean hunterHudOverlay() { load(); return hunterHudOverlay; }
    public static void setHunterHudOverlay(boolean value) { load(); hunterHudOverlay = value; save(); }

    public static ClientEffectStyle visualStyle() { load(); return visualStyle; }
    public static boolean skillScreenEffects() { load(); return skillScreenEffects; }
    public static TransformAnimationStyle transformAnimationStyle() { load(); return transformAnimationStyle; }

    public static boolean instinctVisuals() { load(); return instinctVisuals; }
    public static boolean instinctAudio() { load(); return instinctAudio; }
    public static boolean playTrialMusic() { load(); return playTrialMusic; }

    public static boolean classicTransformSounds() { load(); return "classic".equals(transformSoundStyle); }
    public static boolean moonfallAudio() { load(); return moonfallAudio; }
    public static CombatAnimationStyle combatAnimationStyle() { load(); return combatAnimationStyle; }
    public static boolean enhancedCombatAnimation() { return combatAnimationStyle() == CombatAnimationStyle.ENHANCED; }

    private HWClientConfig() {}
}

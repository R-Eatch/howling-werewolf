/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import com.howlingwerewolf.client.ClientEffectStyle;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player interface preferences; nothing here reaches the server. */
public final class HWClientConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue NIGHTFALL;
    private static final ForgeConfigSpec.ConfigValue<String> VISUAL_STYLE;
    private static final ForgeConfigSpec.ConfigValue<String> TRANSFORM_ANIMATION_STYLE;
    private static final ForgeConfigSpec.BooleanValue SKILL_SCREEN_EFFECTS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("interface");
        NIGHTFALL = builder.comment("Show the progression screen on its dark Nightfall canvas instead of the white Moonlight one.")
                .define("progressionNightfall", false);
        builder.pop();
        builder.push("effects");
        VISUAL_STYLE = builder.comment("Skill and ritual presentation: enhanced or classic. Default is enhanced.")
                .define("visualStyle", ClientEffectStyle.ENHANCED.id(),
                        value -> value instanceof String name && ClientEffectStyle.isValid(name));
        TRANSFORM_ANIMATION_STYLE = builder.comment(
                        "Transformation animation style: dynamic (Modern human entrances, overlay reversal, and rotation flourishes on Beast and Quadruped form switches) or classic (procedural transitions and instant first-person arm changes). Default is dynamic.")
                .define("transformAnimationStyle", TransformAnimationStyle.DYNAMIC.id(),
                        value -> value instanceof String name && TransformAnimationStyle.isValid(name));
        SKILL_SCREEN_EFFECTS = builder.comment("In enhanced style, show screen-edge effects, FOV pulses, camera motion and third-person framing. Form eye-height easing is always active.")
                .define("skillScreenEffects", true);
        builder.pop();
        SPEC = builder.build();
    }

    public static boolean nightfall() { return SPEC.isLoaded() && NIGHTFALL.get(); }
    public static ClientEffectStyle visualStyle() {
        return SPEC.isLoaded() ? ClientEffectStyle.byId(VISUAL_STYLE.get()) : ClientEffectStyle.ENHANCED;
    }
    public static TransformAnimationStyle transformAnimationStyle() {
        return SPEC.isLoaded() ? TransformAnimationStyle.byId(TRANSFORM_ANIMATION_STYLE.get()) : TransformAnimationStyle.DYNAMIC;
    }
    public static boolean skillScreenEffects() { return !SPEC.isLoaded() || SKILL_SCREEN_EFFECTS.get(); }
    public static void setNightfall(boolean value) {
        if (!SPEC.isLoaded()) return;
        NIGHTFALL.set(value);
        NIGHTFALL.save();
    }

    private HWClientConfig() {}
}

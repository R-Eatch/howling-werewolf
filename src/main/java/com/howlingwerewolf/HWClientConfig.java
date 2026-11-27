/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-player interface preferences; nothing here reaches the server. */
public final class HWClientConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue NIGHTFALL;
    private static final ModConfigSpec.BooleanValue SKILL_VISUAL_EFFECTS;
    private static final ModConfigSpec.BooleanValue SKILL_SCREEN_EFFECTS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("interface");
        NIGHTFALL = builder.comment("Show the progression screen on its dark Nightfall canvas instead of the white Moonlight one.")
                .define("progressionNightfall", false);
        builder.pop();
        builder.push("effects");
        SKILL_VISUAL_EFFECTS = builder.comment("Show enhanced skill and ritual geometry, transformation scaling and crimson eyes. Disable for lighter vanilla particles.")
                .define("skillVisualEffects", true);
        SKILL_SCREEN_EFFECTS = builder.comment("Show skill and ritual screen-edge effects, FOV pulses, camera motion and third-person framing. Form eye-height easing is always active.")
                .define("skillScreenEffects", true);
        builder.pop();
        SPEC = builder.build();
    }

    public static boolean nightfall() { return SPEC.isLoaded() && NIGHTFALL.get(); }
    public static boolean skillVisualEffects() { return !SPEC.isLoaded() || SKILL_VISUAL_EFFECTS.get(); }
    public static boolean skillScreenEffects() { return !SPEC.isLoaded() || SKILL_SCREEN_EFFECTS.get(); }
    public static void setNightfall(boolean value) {
        if (!SPEC.isLoaded()) return;
        NIGHTFALL.set(value);
        NIGHTFALL.save();
    }

    private HWClientConfig() {}
}

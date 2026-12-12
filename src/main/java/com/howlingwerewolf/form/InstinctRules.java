/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.form;

import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfData;
import net.minecraft.world.entity.player.Player;

/** Side-effect-free queries shared by gameplay, input and rendering. */
public final class InstinctRules {
    public static Stage stage(Player player, WerewolfData data) {
        if (!HWServerConfig.SPEC.isLoaded() || !HWServerConfig.ENABLE_INSTINCT.get()) return Stage.COMPOSED;
        return data.instinct().stageAt(player.level().getGameTime());
    }

    public static boolean blocksSkills(Player player, WerewolfData data) {
        return stage(player, data).blocksSkills(data.hasDefeatedAlpha());
    }

    private InstinctRules() {}
}

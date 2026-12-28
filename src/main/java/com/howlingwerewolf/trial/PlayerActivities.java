/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.trial;

import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.siege.VillageSiegeManager;
import net.minecraft.server.level.ServerPlayer;

/** Checks the existing owners on the server thread. No second registry to keep in sync. */
public final class PlayerActivities {
    private PlayerActivities() {}

    public static boolean busy(ServerPlayer player) {
        var id = player.getUUID();
        return AlphaTrialManager.hasActiveTrial(id) || HunterTrialManager.hasActiveTrial(id)
                || HunterAlphaTrialManager.hasActiveTrial(id) || VillageSiegeManager.hasActiveSiege(id);
    }

    public static void endHunterActivities(ServerPlayer player) {
        HunterTrialManager.cancelFor(player);
        HunterAlphaTrialManager.cancelFor(player);
        VillageSiegeManager.cancelFor(player);
    }
}

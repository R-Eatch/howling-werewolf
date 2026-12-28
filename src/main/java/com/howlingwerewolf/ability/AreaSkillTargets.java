/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.ability;

import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

final class AreaSkillTargets {
    static boolean eligible(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && !player.isAlliedTo(target)
                && !(target instanceof Player other && (other.isCreative() || !player.canHarmPlayer(other)))
                && !(target instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID()))
                && !(target instanceof WerewolfCompanionEntity companion && companion.isRecruited())
                && !(target instanceof TribeWerewolfEntity resident && resident.getTarget() != player)
                && !(target instanceof SettlementLeaderEntity leader && !leader.isWarden() && leader.getTarget() != player);
    }

    private AreaSkillTargets() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.identity;

import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.howlingwerewolf.entity.TribeWerewolfEntity;
import com.howlingwerewolf.entity.WerewolfCompanionEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import static com.howlingwerewolf.identity.Identity.Attitude;

/** Default faction policy. Trial scripts and retaliation have their own targets. */
public final class Relations {
    private Relations() {}

    public static boolean protectedTarget(LivingEntity actor, LivingEntity target) {
        if (target == null || actor == target || !target.isAlive() || target.isSpectator()
                || target instanceof Player player && player.isCreative() || actor.isAlliedTo(target)) return true;
        if (target instanceof OwnableEntity owned && actor.getUUID().equals(owned.getOwnerUUID())) return true;
        if (target instanceof WerewolfCompanionEntity companion && companion.record() != null
                && companion.record().belongsTo(actor.getUUID())) return true;
        return actor instanceof ServerPlayer player && target instanceof Player other && !player.canHarmPlayer(other);
    }

    public static boolean hunterTarget(LivingEntity observer, LivingEntity target) {
        if (protectedTarget(observer, target) || target instanceof WerewolfCompanionEntity) return false;
        var decision = Identity.override(observer, target);
        if (decision != Attitude.DEFAULT) return decision == Attitude.HOSTILE;
        return visibleThreat(target);
    }

    public static boolean visibleThreat(LivingEntity target) {
        if (target == null || target instanceof WerewolfCompanionEntity
                || target instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        Identity id = Identity.of(target);
        return (id.transformed() || id.vampire()) && !id.hunter();
    }

    public static boolean tribeTarget(LivingEntity observer, LivingEntity target) {
        if (protectedTarget(observer, target)) return false;
        var decision = Identity.override(observer, target);
        if (decision != Attitude.DEFAULT) return decision == Attitude.HOSTILE;
        if (target instanceof Player) return false;
        var id = Identity.of(target);
        return id.hunter() && !id.wolfBlood() && !id.vampire();
    }

    public static boolean mayIntervene(LivingEntity defender, LivingEntity attacker) {
        var decision = Identity.override(defender, attacker);
        if (decision != Attitude.DEFAULT) return decision == Attitude.HOSTILE;
        var threat = Identity.of(attacker);
        if (defender instanceof SettlementLeaderEntity leader && leader.isWarden()) return !threat.hunter();
        return !(attacker instanceof TribeWerewolfEntity
                || attacker instanceof SettlementLeaderEntity leader && !leader.isWarden());
    }

    public static boolean wildTarget(Mob observer, Player player) {
        if (protectedTarget(observer, player)) return false;
        var decision = Identity.override(observer, player);
        if (decision != Attitude.DEFAULT) return decision == Attitude.HOSTILE;
        var id = Identity.of(player);
        return !id.wolfBlood() && !id.vampire();
    }
}

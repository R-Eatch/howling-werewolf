package com.howlingwerewolf.entity;

import com.howlingwerewolf.identity.Identity;
import com.howlingwerewolf.identity.Relations;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class SettlementCombat {
    /** NPC predicate retained for feral targeting. */
    public static boolean isHunter(LivingEntity entity) {
        return !(entity instanceof net.minecraft.world.entity.player.Player) && Identity.of(entity).hunter();
    }

    /** Silver vulnerability, not ancestry or hostility. */
    public static boolean isWerewolf(Entity entity) {
        return Identity.exposedWolf(entity);
    }

    public static void defendPlayer(ServerPlayer player, Entity source) {
        if (!(source instanceof LivingEntity attacker) || Relations.protectedTarget(player, attacker)
                || player.isSpectator() || attacker instanceof WerewolfCompanionEntity) return;
        Identity victim = Identity.of(player);
        if (!victim.wolfBlood() && !victim.hunter()) return;
        boolean wolves = victim.wolfBlood() && !victim.hunter();
        boolean hunters = victim.hunter() && !victim.transformed() && !victim.vampire();
        if (!hunters && !wolves) return;
        var nearby = player.getBoundingBox().inflate(28, 8, 28);
        for (SettlementLeaderEntity leader : player.level().getEntitiesOfClass(SettlementLeaderEntity.class, nearby,
                ally -> ally.isAlive() && (ally.isWarden() ? hunters : wolves && ally.hasSettlement())
                        && canDefend(ally, attacker))) {
            leader.defend(attacker, player);
        }
        if (wolves) {
            for (TribeWerewolfEntity resident : player.level().getEntitiesOfClass(TribeWerewolfEntity.class, nearby,
                    ally -> ally.isAlive() && ally.hasSettlement() && canDefend(ally, attacker))) {
                resident.protectChief(attacker);
            }
        }
    }

    private static boolean canDefend(LivingEntity defender, LivingEntity attacker) {
        return !Relations.protectedTarget(defender, attacker) && defender.canAttack(attacker)
                && Relations.mayIntervene(defender, attacker);
    }

    private SettlementCombat() {}
}

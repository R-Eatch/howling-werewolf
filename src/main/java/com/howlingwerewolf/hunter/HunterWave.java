/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.combat.AlphaIntimidationService;
import com.howlingwerewolf.content.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.Set;
import java.util.UUID;

/** Shared spawn contract for tagged encounter mobs. Each event keeps its own formation and stats. */
public enum HunterWave {
    CONTRACT(7, 12, 6, 12, false, 600, com.howlingwerewolf.hunter.trial.HunterTrialManager.TRIAL_MOB_TAG),
    SIEGE(14, 24, 10, 16, true, 400, com.howlingwerewolf.hunter.siege.VillageSiegeManager.SIEGE_MOB_TAG);

    private final int minRadius, maxRadius, surfaceTolerance, relaxedTolerance, glowSeconds;
    private final boolean village;
    private final String mobTag;

    HunterWave(int minRadius, int maxRadius, int surfaceTolerance, int relaxedTolerance, boolean village, int glowSeconds, String mobTag) {
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.surfaceTolerance = surfaceTolerance;
        this.relaxedTolerance = relaxedTolerance;
        this.village = village;
        this.glowSeconds = glowSeconds;
        this.mobTag = mobTag;
    }

    public Mob spawn(ServerLevel level, BlockPos center, Set<UUID> roster, ServerPlayer owner, boolean tribe,
                     double health, double damage, double scale, Component name, double angle, int slot, int count) {
        Mob mob = tribe ? ModEntities.TRIBE_WEREWOLF.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT) : ModEntities.WEREWOLF.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (mob == null) return null;
        setAttr(mob, Attributes.SCALE, scale);
        mob.refreshDimensions();
        if (!HunterSpawnPlacer.placeMob(level, center, mob, minRadius, maxRadius, surfaceTolerance, relaxedTolerance, angle, slot, count, village)) {
            return null;
        }
        mob.setPersistenceRequired();
        mob.addTag(mobTag);
        mob.addTag(AlphaIntimidationService.EXEMPT_TAG);
        setAttr(mob, Attributes.MAX_HEALTH, health);
        mob.setHealth((float)health);
        setAttr(mob, Attributes.ATTACK_DAMAGE, damage);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * glowSeconds, 0, false, false));
        if (name != null) {
            mob.setCustomName(name);
            mob.setCustomNameVisible(true);
        }
        mob.setTarget(owner);
        if (!level.addFreshEntity(mob)) return null;
        roster.add(mob.getUUID());
        return mob;
    }

    public static void setAttr(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double val) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }
}

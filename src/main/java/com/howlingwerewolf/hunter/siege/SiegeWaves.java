/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.siege;

import com.howlingwerewolf.content.ModEntities;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.entity.HunterEntity;
import com.howlingwerewolf.hunter.HunterSpawnPlacer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import java.util.UUID;

import com.howlingwerewolf.hunter.HunterWave;
import com.howlingwerewolf.hunter.siege.VillageSiegeManager.ActiveSiege;
import static com.howlingwerewolf.hunter.HunterWave.setAttr;
import static com.howlingwerewolf.hunter.siege.VillageSiegeManager.SIEGE_ALLY_TAG;

final class SiegeWaves {
    private SiegeWaves() {}

    static boolean spawnWave(ActiveSiege siege, ServerPlayer player, int wave) {
        siege.wave = wave;
        siege.activeMobIds.clear();
        Difficulty diff = siege.level.getDifficulty();
        double diffScale = diff == Difficulty.HARD ? 1.25D : (diff == Difficulty.EASY ? 0.80D : 1.0D);
        double tierHpScale = 1.0D + siege.hunterTier * 0.36D;
        double tierDmgScale = 1.0D + siege.hunterTier * 0.26D;
        double raiderArmor = siege.hunterTier * 2.5D;

        int count = 4 + wave + siege.hunterTier * 2;
        boolean finalWave = (wave == siege.totalWaves);
        int totalSlots = count + (finalWave ? 1 + siege.hunterTier : 0);
        double waveAngle = siege.level.getRandom().nextDouble() * Mth.TWO_PI;

        for (int i = 0; i < count; i++) {
            boolean tribe = (siege.hunterTier >= 2 && i % 3 != 0)
                    || (siege.hunterTier == 1 && i % 2 == 0)
                    || (wave >= 2 && i % 2 == 0);
            boolean elite = (siege.hunterTier >= 2 && i == 0 && !finalWave);
            double raiderScale = elite ? 1.18D : (1.0D + (tribe && siege.hunterTier >= 2 ? 0.05D : 0.0D));
            double raiderHp = elite ? (68.0D + siege.hunterTier * 26.0D) * diffScale : (34.0D * diffScale * tierHpScale);
            Mob raider = spawnRaider(siege, player, tribe,
                    raiderHp,
                    6.2D * diffScale * tierDmgScale,
                    raiderScale,
                    null, waveAngle, i, totalSlots);
            if (raider == null) return false;
            if (raiderArmor > 0.0D) {
                setAttr(raider, Attributes.ARMOR, raiderArmor);
            }
            if (elite) {
                raider.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, 0));
                raider.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            }
        }
        if (finalWave) {
            if (countAliveAllies(siege) == 0) {
                spawnAlliedReinforcements(siege, player, 1, false);
            }
            Mob boss = spawnRaider(siege, player, true,
                    (115.0D + siege.hunterTier * 52.0D) * diffScale,
                    (8.5D + siege.hunterTier * 2.5D) * diffScale,
                    1.32D + siege.hunterTier * 0.04D,
                    Component.translatable("entity.howlingwerewolf.siege_packleader").withStyle(ChatFormatting.RED),
                    waveAngle, count, totalSlots);
            if (boss == null) return false;
            siege.bossId = boss.getUUID();
            setAttr(boss, Attributes.ARMOR, 5.0D + siege.hunterTier * 2.5D);
            boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 300, siege.hunterTier >= 2 ? 1 : 0));
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            if (siege.hunterTier >= 3) {
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 300, 0));
            }
            for (int b = 0; b < siege.hunterTier; b++) {
                Mob guard = spawnRaider(siege, player, true,
                        (62.0D + siege.hunterTier * 20.0D) * diffScale,
                        (7.2D + siege.hunterTier * 1.4D) * diffScale,
                        1.14D,
                        null, waveAngle, count + 1 + b, totalSlots);
                if (guard == null) return false;
                setAttr(guard, Attributes.ARMOR, 4.0D + siege.hunterTier * 2.0D);
                guard.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 300, 0));
            }
        }
        siege.waveInitialCount = siege.activeMobIds.size();
        return siege.waveInitialCount > 0 && (!finalWave || siege.bossId != null);
    }

    static void spawnAlliedReinforcements(ActiveSiege siege, ServerPlayer player, int count, boolean announce) {
        int spawned = 0;
        double allyBaseAngle = siege.level.getRandom().nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < count; i++) {
            HunterEntity ally = ModEntities.HUNTER.get().create(siege.level);
            if (ally == null) continue;
            if (!HunterSpawnPlacer.placeMob(siege.level, siege.center, ally,
                    7.0D, 12.0D, 8, 14, allyBaseAngle, i, count, true)) continue;
            ally.setPersistenceRequired();
            ally.addTag(SIEGE_ALLY_TAG);
            ally.setCustomName(Component.translatable("entity.howlingwerewolf.siege_hunter_ally")
                    .withStyle(ChatFormatting.AQUA));
            ally.setCustomNameVisible(true);
            double allyHp = 38.0D + siege.hunterTier * 10.0D;
            setAttr(ally, Attributes.MAX_HEALTH, allyHp);
            ally.setHealth((float) allyHp);
            setAttr(ally, Attributes.ARMOR, 6.0D + siege.hunterTier * 2.0D);
            setAttr(ally, Attributes.ATTACK_DAMAGE, 4.5D + siege.hunterTier * 1.2D);
            boolean ranged = (i % 2 == 1);
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new ItemStack(ranged ? ModItems.HUNTER_CROSSBOW.get() : ModItems.SILVER_SWORD.get()));
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.SILVERHIDE_CHESTPLATE.get()));
            ally.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(ModItems.SILVERHIDE_BOOTS.get()));
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                ally.setDropChance(slot, 0.0F);
            }
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 400, 0, false, false));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 400, 0, false, false));
            if (siege.level.addFreshEntity(ally)) {
                siege.alliedHunterIds.add(ally.getUUID());
                siege.level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.1D, ally.getZ(),
                        16, 0.4D, 0.7D, 0.4D, 0.05D);
                spawned++;
            }
        }
        if (announce && spawned > 0) {
            player.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.siege.allies_arrived", spawned)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static int countAliveAllies(ActiveSiege siege) {
        int alive = 0;
        for (UUID id : siege.alliedHunterIds) {
            Entity e = siege.level.getEntity(id);
            if (e != null && e.isAlive()) alive++;
        }
        return alive;
    }

    static void dismissAllies(ActiveSiege siege, boolean particles) {
        for (UUID id : siege.alliedHunterIds) {
            Entity e = siege.level.getEntity(id);
            if (e != null) {
                if (particles) {
                    siege.level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1.0D, e.getZ(),
                            14, 0.35D, 0.65D, 0.35D, 0.04D);
                }
                e.discard();
            }
        }
        siege.alliedHunterIds.clear();
    }

    private static Mob spawnRaider(ActiveSiege siege, ServerPlayer player, boolean tribe,
                                   double hp, double dmg, double scale, Component name,
                                   double waveBaseAngle, int slotIndex, int slotCount) {
        return HunterWave.SIEGE.spawn(siege.level, siege.center, siege.activeMobIds, player, tribe,
                hp, dmg, scale, name, waveBaseAngle, slotIndex, slotCount);
    }
}

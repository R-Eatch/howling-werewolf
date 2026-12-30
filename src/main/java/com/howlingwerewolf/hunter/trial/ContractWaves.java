/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.trial;

import com.howlingwerewolf.hunter.HunterTrialType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.howlingwerewolf.hunter.HunterWave;
import com.howlingwerewolf.hunter.trial.HunterTrialManager.ActiveTrial;
import static com.howlingwerewolf.hunter.HunterWave.setAttr;
import static com.howlingwerewolf.hunter.trial.HunterTrialManager.CONTRACT_BOSS_DR_TAG;
import static com.howlingwerewolf.hunter.trial.HunterTrialManager.contractBossNaturalDr;

final class ContractWaves {
    private ContractWaves() {}

    static boolean spawnWave(ActiveTrial trial, ServerPlayer owner, int wave) {
        trial.wave = wave;
        trial.activeMobIds.clear();
        Difficulty diff = trial.level.getDifficulty();
        double diffScale = diff == Difficulty.HARD ? 1.25D : (diff == Difficulty.EASY ? 0.80D : 1.0D);
        double waveAngle = trial.level.getRandom().nextDouble() * Mth.TWO_PI;

        switch (trial.type) {
            case FOREST_PURGE -> {
                if (wave == 1) {
                    for (int i = 0; i < 4; i++) {
                        if (spawnTrialWolf(trial, owner, false, 30.0D * diffScale, 5.5D * diffScale, 1.0D, null, waveAngle, i, 4) == null) return false;
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, false, 32.0D * diffScale, 6.0D * diffScale, 1.0D, null, waveAngle, i, 3) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, false, 120.0D * diffScale, 8.5D * diffScale, 1.22D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.forest_purge").withStyle(ChatFormatting.AQUA), waveAngle, 2, 3);
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 5.0D);
                        setAttr(boss, Attributes.MOVEMENT_SPEED, 0.34D);
                        trial.bossId = boss.getUUID();
                    }
                }
            }
            case TRIBE_CRACKDOWN -> {
                if (wave == 1) {
                    for (int i = 0; i < 4; i++) {
                        Mob m = spawnTrialWolf(trial, owner, true, 42.0D * diffScale, 7.5D * diffScale, 1.05D, null, waveAngle, i, 4);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 44.0D * diffScale, 7.8D * diffScale, 1.05D, null, waveAngle, i, 3) == null) return false;
                    }
                    Mob boss = spawnTrialWolf(trial, owner, true, 200.0D * diffScale, 11.5D * diffScale, 1.35D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.tribe_crackdown").withStyle(ChatFormatting.RED), waveAngle, 2, 3);
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 9.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.50D);
                        boss.getPersistentData().putFloat(CONTRACT_BOSS_DR_TAG, contractBossNaturalDr(HunterTrialType.TRIBE_CRACKDOWN));
                        boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 300, 0));
                        trial.bossId = boss.getUUID();
                    }
                }
            }
            case MOON_RECKONING -> {
                if (wave == 1) {
                    for (int i = 0; i < 5; i++) {
                        Mob m = spawnTrialWolf(trial, owner, i % 2 == 0, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null, waveAngle, i, 5);
                        if (m == null) return false;
                        m.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 120, 0));
                    }
                } else {
                    for (int i = 0; i < 2; i++) {
                        if (spawnTrialWolf(trial, owner, true, 48.0D * diffScale, 8.5D * diffScale, 1.08D, null, waveAngle, i, 3) == null) return false;
                    }
                    // Tier 3 promotion boss: Eclipse Pack Archon (balanced for Tier 2 hunters; true Alpha is summoned on the Anvil).
                    Mob boss = spawnTrialWolf(trial, owner, true, 255.0D * diffScale, 13.0D * diffScale, 1.42D,
                            Component.translatable("entity.howlingwerewolf.hunter_boss.moon_reckoning").withStyle(ChatFormatting.LIGHT_PURPLE), waveAngle, 2, 3);
                    if (boss != null) {
                        setAttr(boss, Attributes.ARMOR, 11.0D);
                        setAttr(boss, Attributes.KNOCKBACK_RESISTANCE, 0.60D);
                        setAttr(boss, Attributes.MOVEMENT_SPEED, 0.34D);
                        boss.getPersistentData().putFloat(CONTRACT_BOSS_DR_TAG, contractBossNaturalDr(HunterTrialType.MOON_RECKONING));
                        boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 300, 0));
                        boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 300, 0));
                        trial.level.playSound(null, boss.blockPosition(), com.howlingwerewolf.content.ModSounds.classicWolfHowl(trial.level), SoundSource.HOSTILE, 1.6F, 0.72F);
                        trial.bossId = boss.getUUID();
                    }
                }
            }
        }
        trial.waveInitialCount = trial.activeMobIds.size();
        return trial.waveInitialCount > 0 && (wave < trial.type.waveCount() || trial.bossId != null);
    }

    private static Mob spawnTrialWolf(ActiveTrial trial, ServerPlayer owner, boolean tribeVariant,
                                      double maxHealth, double attackDamage, double scale, Component customName,
                                      double waveBaseAngle, int slotIndex, int slotCount) {
        Mob mob = HunterWave.CONTRACT.spawn(trial.level, trial.center, trial.activeMobIds, owner, tribeVariant,
                maxHealth, attackDamage, scale, customName, waveBaseAngle, slotIndex, slotCount);
        if (mob == null) return null;
        trial.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0, mob.getZ(),
                14, 0.4, 0.7, 0.4, 0.05);
        return mob;
    }

    static void tickBossSpecials(ActiveTrial trial, ServerPlayer owner, Mob boss, long now) {
        if (trial.type == HunterTrialType.TRIBE_CRACKDOWN && now >= trial.nextSpecialAt) {
            trial.nextSpecialAt = now + 20 * 14;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 5, 1));
            trial.level.playSound(null, boss.blockPosition(), com.howlingwerewolf.content.ModSounds.classicWolfHowl(trial.level), SoundSource.HOSTILE, 1.3F, 0.8F);
            trial.level.sendParticles(ParticleTypes.CRIMSON_SPORE, boss.getX(), boss.getY() + 1.2, boss.getZ(),
                    20, 0.9, 0.6, 0.9, 0.05);
        } else if (trial.type == HunterTrialType.MOON_RECKONING) {
            if (!trial.phaseTwoTriggered && boss.getHealth() <= boss.getMaxHealth() * 0.5F) {
                trial.phaseTwoTriggered = true;
                boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 60, 1));
                boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 60, 1));
                boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 10, 0));
                trial.level.playSound(null, boss.blockPosition(), com.howlingwerewolf.content.ModSounds.classicWolfHowl(trial.level), SoundSource.HOSTILE, 1.8F, 0.68F);
                trial.level.sendParticles(ParticleTypes.WITCH, boss.getX(), boss.getY() + 1.4, boss.getZ(),
                        36, 1.2, 1.0, 1.2, 0.08);
                owner.sendSystemMessage(Component.translatable("message.howlingwerewolf.hunter.trial.moon_boss_enrage",
                        boss.getDisplayName()).withStyle(ChatFormatting.DARK_PURPLE));
                double reinforceAngle = trial.level.getRandom().nextDouble() * Mth.TWO_PI;
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null, reinforceAngle, 0, 2);
                spawnTrialWolf(trial, owner, false, 36.0D, 7.5D, 1.0D, null, reinforceAngle, 1, 2);
            }
            if (now >= trial.nextSpecialAt) {
                trial.nextSpecialAt = now + (trial.phaseTwoTriggered ? 20 * 11 : 20 * 14);
                safeBossBlinkOrLunge(trial.level, boss, owner);
            }
        }
    }

    /** Probes collision-free supported offsets around the player so the boss never suffocates in walls. */
    private static void safeBossBlinkOrLunge(ServerLevel level, Mob boss, ServerPlayer owner) {
        Vec3 look = new Vec3(owner.getLookAngle().x, 0, owner.getLookAngle().z);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        look = look.normalize();
        Vec3 right = new Vec3(-look.z, 0, look.x);

        Vec3[] candidates = {
                owner.position().subtract(look.scale(2.5D)),
                owner.position().subtract(look.scale(2.0D)).add(right.scale(1.6D)),
                owner.position().subtract(look.scale(2.0D)).subtract(right.scale(1.6D)),
                owner.position().add(right.scale(2.4D)),
                owner.position().subtract(right.scale(2.4D)),
                owner.position().add(look.scale(2.2D))
        };

        for (Vec3 candidate : candidates) {
            double y = owner.getY();
            BlockPos below = BlockPos.containing(candidate.x, y - 0.5D, candidate.z);
            if (!level.getBlockState(below).isSolidRender()) continue;
            AABB moved = boss.getBoundingBox().move(candidate.x - boss.getX(), y - boss.getY(), candidate.z - boss.getZ());
            if (level.noCollision(boss, moved)) {
                boss.teleportTo(candidate.x, y, candidate.z);
                level.playSound(null, boss.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.85F);
                level.sendParticles(ParticleTypes.PORTAL, boss.getX(), boss.getY() + 1.0, boss.getZ(),
                        24, 0.5, 0.8, 0.5, 0.12);
                return;
            }
        }
        // Fallback when surrounded by walls: fierce forward lunge instead of wall-clipping.
        Vec3 lunge = owner.position().subtract(boss.position()).normalize().scale(0.85D);
        boss.setDeltaMovement(lunge.x, 0.35D, lunge.z);
        boss.hurtMarked = true;
    }

}

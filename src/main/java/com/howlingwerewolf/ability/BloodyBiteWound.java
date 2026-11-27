/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.ability;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.capability.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

import java.util.List;

/** Visual marker for the effects successfully applied by a bite. */
@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class BloodyBiteWound {
    public static final Codec<BloodyBiteWound> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("remainingTicks").forGetter(wound -> wound.remainingTicks),
            Codec.INT.fieldOf("effects").forGetter(wound -> wound.effects)
    ).apply(instance, BloodyBiteWound::new));

    public static final BlockParticleOption BLOOD_DROP =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());
    private static final DustParticleOptions POISON_WISP =
            new DustParticleOptions(new Vector3f(0.298F, 0.478F, 0.204F), 0.48F);
    private record Debuff(Holder<MobEffect> effect, int amplifier) {}
    private static final List<Debuff> DEBUFFS = List.of(new Debuff(MobEffects.WEAKNESS, 1),
            new Debuff(MobEffects.MOVEMENT_SLOWDOWN, 2), new Debuff(MobEffects.HUNGER, 0),
            new Debuff(MobEffects.POISON, 0));
    private static final int POISON_BIT = 1 << 3;

    private int remainingTicks;
    private int effects;

    public BloodyBiteWound(int remainingTicks, int effects) {
        this.remainingTicks = remainingTicks;
        this.effects = effects;
    }

    public static void apply(LivingEntity target, LivingEntity attacker, int duration) {
        int applied = 0;
        for (int i = 0; i < DEBUFFS.size(); i++) {
            Debuff debuff = DEBUFFS.get(i);
            if (target.addEffect(new MobEffectInstance(debuff.effect(), duration, debuff.amplifier()), attacker)) {
                applied |= 1 << i;
            }
        }
        if (applied != 0 && target.isAlive()) {
            target.setData(ModAttachments.BLOODY_BITE_WOUND, new BloodyBiteWound(duration, applied));
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity target) || !(target.level() instanceof ServerLevel level)) return;
        BloodyBiteWound wound = target.getExistingDataOrNull(ModAttachments.BLOODY_BITE_WOUND);
        if (wound == null) return;
        long now = level.getGameTime();
        // Mob effects pause with unloaded entities. The wound uses that same tick lifetime.
        int active = target.isAlive() && wound.remainingTicks-- > 0 ? wound.activeEffects(target) : 0;
        if (active == 0) {
            target.removeData(ModAttachments.BLOODY_BITE_WOUND);
            return;
        }
        wound.effects = active;
        if (Math.floorMod(now + target.getId(), 7L) != 0L) return;
        RandomSource random = target.getRandom();
        double x = target.getX() + (random.nextDouble() - 0.5) * target.getBbWidth() * 0.75;
        double y = target.getY() + target.getBbHeight() * (0.46 + random.nextDouble() * 0.16);
        double z = target.getZ() + (random.nextDouble() - 0.5) * target.getBbWidth() * 0.75;
        level.sendParticles(BLOOD_DROP, x, y, z, 1 + random.nextInt(2), 0.10, 0.05, 0.10, 0.018);
        if ((active & POISON_BIT) != 0 && random.nextInt(5) == 0) {
            level.sendParticles(POISON_WISP, x, y + 0.14, z, 1, 0.05, 0.08, 0.05, 0.018);
        }
    }

    private int activeEffects(LivingEntity target) {
        int active = 0;
        for (int i = 0; i < DEBUFFS.size(); i++) {
            if ((effects & (1 << i)) == 0) continue;
            Debuff debuff = DEBUFFS.get(i);
            MobEffectInstance instance = target.getEffect(debuff.effect());
            if (instance != null && instance.getDuration() != 0 && instance.getAmplifier() == debuff.amplifier()) {
                active |= 1 << i;
            }
        }
        return active;
    }
}

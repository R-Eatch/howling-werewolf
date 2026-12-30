package com.howlingwerewolf.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wolfsbane is an irritant to lycanthropes. Contact causes short poisoning and
 * mining fatigue, with a stronger reaction while transformed.
 */
public final class WolfsbaneFlowerBlock extends FlowerBlock {
    public WolfsbaneFlowerBlock(Holder<MobEffect> effect, float seconds, Properties properties) {
        super(effect, seconds, properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                             net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean isInside) {
        if (!level.isClientSide() && entity instanceof Player player && player.tickCount % 20 == 0) {
            if (com.howlingwerewolf.identity.Identity.of(player).transformed()) {
                player.hurt(level.damageSources().magic(), 1.0F);
                player.addEffect(new MobEffectInstance(MobEffects.POISON,
                        80, 0, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,
                        100, 0, false, true, true));
            }
        }
        super.entityInside(state, level, pos, entity, effects, isInside);
    }
}

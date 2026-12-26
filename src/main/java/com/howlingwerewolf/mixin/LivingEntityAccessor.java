/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes protected LivingEntity#lastHurt so secondary damage pulses never weaken vanilla i-frame protection. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("lastHurt")
    float howlingwerewolf$getLastHurt();

    @Accessor("lastHurt")
    void howlingwerewolf$setLastHurt(float value);
}

package com.howlingwerewolf.mixin;

import com.howlingwerewolf.ability.WolfSpiritRegistry;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Wolf.class)
abstract class WolfSpiritMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void howling$expireSpirit(CallbackInfo callback) {
        if (WolfSpiritRegistry.expire((Wolf) (Object) this)) callback.cancel();
    }
}

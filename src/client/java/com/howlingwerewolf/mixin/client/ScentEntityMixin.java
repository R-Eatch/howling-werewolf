package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientScentTracking;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies client-only disposition/target RGB tint to entities highlighted by Scent Tracking. */
@Mixin(Entity.class)
public abstract class ScentEntityMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void howlingwerewolf$scentColor(CallbackInfoReturnable<Integer> cir) {
        int color = ClientScentTracking.glowColor((Entity) (Object) this);
        if (color >= 0) {
            cir.setReturnValue(color);
        }
    }
}

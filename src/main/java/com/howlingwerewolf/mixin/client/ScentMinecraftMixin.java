package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.client.ClientScentTracking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enables client-only glowing outlines for entities detected by the local player's Scent Tracking. */
@Mixin(Minecraft.class)
public abstract class ScentMinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void howlingwerewolf$scentGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (ClientScentTracking.glowColor(entity) >= 0) {
            cir.setReturnValue(true);
        }
    }
}

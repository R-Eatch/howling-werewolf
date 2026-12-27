/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.hunter.siege.HunterReputationService;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class HunterMerchantSessionMixin {
    @Inject(method = "sendMerchantOffers", at = @At("HEAD"))
    private void howling$discountMerchantOffers(CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        HunterReputationService.onMerchantMenuOpen(player, player.containerMenu);
    }

    @Inject(method = "doCloseContainer", at = @At("TAIL"))
    private void howling$forgetMerchantSession(CallbackInfo ci) {
        HunterReputationService.onMerchantMenuClose((ServerPlayer) (Object) this);
    }
}

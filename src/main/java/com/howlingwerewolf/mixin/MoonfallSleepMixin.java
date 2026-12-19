/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.moonfall.MoonfallRitual;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerLevel.class)
abstract class MoonfallSleepMixin {
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"), index = 0)
    private long howling$preserveMoonfall(long proposed) {
        var level = (ServerLevel) (Object) this;
        return MoonfallRitual.blocksSleepSkip(level) ? level.getDayTime() : proposed;
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin;

import com.howlingwerewolf.identity.SkillEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.x serializes effects through a codec. Keep ownership on the player alongside
 * active_effects, without changing the vanilla codec used by potions and packets.
 */
@Mixin(Player.class)
abstract class PlayerSkillEffectsMixin {
    @Unique private static final String HOWLINGWEREWOLF_PATHS = "howlingwerewolf_skill_paths";

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void howlingwerewolf$savePaths(ValueOutput output, CallbackInfo ci) {
        ValueOutput paths = null;
        for (var effect : ((Player) (Object) this).getActiveEffects()) {
            int length = 0;
            int depth = 0;
            for (var layer = effect; layer instanceof SkillEffects.Chain chain; layer = chain.howlingwerewolf$hidden()) {
                depth++;
                if (chain.howlingwerewolf$path() != SkillEffects.NONE) length = depth;
            }
            if (length == 0) continue;
            // Keep unowned gaps so a hidden HW layer never claims a vanilla effect above it.
            int[] owners = new int[length];
            var layer = effect;
            for (int i = 0; i < length; i++) {
                var chain = (SkillEffects.Chain) layer;
                owners[i] = chain.howlingwerewolf$path();
                layer = chain.howlingwerewolf$hidden();
            }
            if (paths == null) paths = output.child(HOWLINGWEREWOLF_PATHS);
            paths.putIntArray(effect.getEffect().getRegisteredName(), owners);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void howlingwerewolf$loadPaths(ValueInput input, CallbackInfo ci) {
        var paths = input.child(HOWLINGWEREWOLF_PATHS).orElse(null);
        if (paths == null) return;
        for (var effect : ((Player) (Object) this).getActiveEffects()) {
            int[] owners = paths.getIntArray(effect.getEffect().getRegisteredName()).orElse(null);
            if (owners == null) continue;
            var layer = effect;
            for (int owner : owners) {
                if (!(layer instanceof SkillEffects.Chain chain)) break;
                if (owner == (byte) owner) chain.howlingwerewolf$setPath((byte) owner);
                layer = chain.howlingwerewolf$hidden();
            }
        }
    }
}

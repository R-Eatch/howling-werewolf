/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.HowlingWerewolf;
import net.minecraft.client.KeyMapping;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.Category.class)
abstract class KeyCategoryMixin {
    @Shadow public abstract Identifier id();

    @Inject(method = "label", at = @At("HEAD"), cancellable = true)
    private void howling$translateCategory(CallbackInfoReturnable<Component> result) {
        if (HowlingWerewolf.MOD_ID.equals(id().getNamespace()) && HowlingWerewolf.MOD_ID.equals(id().getPath())
                && !Language.getInstance().has(id().toLanguageKey("key.category"))) {
            result.setReturnValue(Component.translatable("key.categories.howlingwerewolf"));
        }
    }
}

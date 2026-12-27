/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.mixin.client;

import com.howlingwerewolf.content.ModRegistry;
import com.howlingwerewolf.hunter.gear.HunterForgeRules;
import com.howlingwerewolf.hunter.gear.HunterGearKind;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HumanoidArmorLayer.class)
abstract class HunterArmorTextureMixin {
    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ArmorMaterial$Layer;texture(Z)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation howling$hunterArmorTexture(ArmorMaterial.Layer layer, boolean inner,
                                                       Operation<ResourceLocation> original, @Local ItemStack stack) {
        if (HunterGearKind.of(stack) == HunterGearKind.ARMOR) {
            int tier = Math.min(HunterForgeRules.getTier(stack), 3);
            if (tier > 0) {
                return ModRegistry.id("textures/models/armor/silverhide_t" + tier + "_layer_" + (inner ? 2 : 1) + ".png");
            }
        }
        return original.call(layer, inner);
    }
}

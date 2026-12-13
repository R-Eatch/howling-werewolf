package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

final class ModernPlayerRenderer extends LivingEntityRenderer<AbstractClientPlayer, ModernPlayerModel<AbstractClientPlayer>> {
    private final WerewolfForm form;

    ModernPlayerRenderer(EntityRendererProvider.Context context, WerewolfForm form) {
        super(context, new ModernPlayerModel<>(form), form == WerewolfForm.BEAST ? 0.85F : 0.5F);
        this.form = form;
        if (form == WerewolfForm.QUADRUPED) {
            addLayer(new WerewolfHeldItemLayer<>(this, context.getItemInHandRenderer(), ModernPlayerModel::translateToMouth));
        } else {
            addLayer(WerewolfHeldItemLayer.hands(this, context.getItemInHandRenderer(), ModernPlayerModel::showsHeldItem));
            if (form == WerewolfForm.WEREWOLF) {
                addLayer(new ModernEquipmentLayer(this, context));
                addLayer(new ModernWingsLayer(this, context));
            }
        }
        addLayer(new WerewolfEyeGlowLayer<>(this, WerewolfSkinRenderContext::glowsEyes,
                player -> WerewolfEyeTextures.resolve(WerewolfSkinRenderContext.getSkinId(player), WerewolfModelSet.MODERN, form)));
    }

    @Override protected void setupRotations(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partial, float scale) {
        super.setupRotations(player, pose, age, yaw, partial, scale);
        if (form == WerewolfForm.QUADRUPED) WerewolfRenderTransforms.applyQuadrupedTravelPose(player, pose, partial);
        else WerewolfRenderTransforms.applyPlayerTravelPose(player, pose, partial);
    }

    @Override public ResourceLocation getTextureLocation(AbstractClientPlayer player) {
        return WerewolfSkinCatalog.texture(WerewolfSkinRenderContext.getSkinId(player), WerewolfModelSet.MODERN, form);
    }

    @Override protected RenderType getRenderType(AbstractClientPlayer player, boolean visible, boolean translucent, boolean glowing) {
        return WerewolfBodyRenderType.of(model, getTextureLocation(player), visible, translucent, glowing);
    }

    @Override protected boolean shouldShowName(AbstractClientPlayer player) {
        return !WerewolfSkinRenderContext.isPreview(player) && super.shouldShowName(player);
    }
}

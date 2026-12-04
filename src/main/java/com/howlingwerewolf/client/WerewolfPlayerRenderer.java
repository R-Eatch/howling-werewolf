package com.howlingwerewolf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.howlingwerewolf.WerewolfForm;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/** Standalone renderer for the original Howling Werewolf model. */
public final class WerewolfPlayerRenderer
        extends LivingEntityRenderer<AbstractClientPlayer, WerewolfPlayerModel<AbstractClientPlayer>> {
    public WerewolfPlayerRenderer(EntityRendererProvider.Context context) {
        super(context, new WerewolfPlayerModel<>(WerewolfPlayerModel.createBodyLayer().bakeRoot()), 0.55F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new WerewolfEyeGlowLayer<>(this, WerewolfSkinRenderContext::glowsEyes,
                player -> WerewolfEyeTextures.resolve(WerewolfSkinRenderContext.getSkinId(player),
                        com.howlingwerewolf.WerewolfModelSet.CLASSIC, WerewolfForm.WEREWOLF)));
    }

    void addTransitionEquipment(WerewolfEquipmentRenderer equipment) {
        addLayer(equipment.transitionLayer(this));
    }

    @Override
    protected void setupRotations(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
                                  float rotationYaw, float partialTick, float scale) {
        super.setupRotations(player, poseStack, ageInTicks, rotationYaw, partialTick, scale);
        WerewolfRenderTransforms.applyPlayerTravelPose(player, poseStack, partialTick);
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractClientPlayer player) {
        return WerewolfSkinTextures.get(WerewolfSkinRenderContext.getSkinId(player), WerewolfForm.WEREWOLF);
    }

    @Override
    protected RenderType getRenderType(AbstractClientPlayer player, boolean visible, boolean translucent, boolean glowing) {
        return WerewolfBodyRenderType.of(model, getTextureLocation(player), visible, translucent, glowing);
    }

    @Override
    protected boolean shouldShowName(AbstractClientPlayer player) {
        return !WerewolfSkinRenderContext.isPreview(player) && super.shouldShowName(player);
    }
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Player-only renderers; Alpha and feral entities continue using their Classic renderers. */
final class ModernPlayerRenderer extends WerewolfLivingRenderer<AbstractClientPlayer, AvatarRenderState, ModernPlayerModel<AvatarRenderState>> {
    private final WerewolfForm form;

    ModernPlayerRenderer(EntityRendererProvider.Context context, WerewolfForm form) {
        super(context, new ModernPlayerModel<>(form), form == WerewolfForm.BEAST ? 0.85F : 0.5F, AvatarRenderState::new);
        this.form = form;
        if (form == WerewolfForm.QUADRUPED) {
            addLayer(new WerewolfHeldItemLayer<>(this, (model, pose) -> {
                if (!model.rig.drawable("muzzle")) return false;
                model.translateToMouth(pose);
                return true;
            }));
        } else {
            addLayer(WerewolfHeldItemLayer.hands(this, (model, arm) ->
                    model.rig.drawable(arm == HumanoidArm.RIGHT ? "right_paw" : "left_paw")));
            if (form == WerewolfForm.WEREWOLF) {
                addLayer(new ModernEquipmentLayer<>(this, context));
                addLayer(new ModernWingsLayer(this, context));
            }
        }
        addLayer(new WerewolfEyeGlowLayer<>(this, form));
    }

    @Override protected void setupRotations(AvatarRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        if (form == WerewolfForm.QUADRUPED) WerewolfRenderTransforms.applyQuadrupedTravelPose(state, pose);
        else WerewolfRenderTransforms.applyPlayerTravelPose(state, pose);
    }

    @Override public Identifier getTextureLocation(AvatarRenderState state) {
        return WerewolfSkinCatalog.texture(WerewolfRenderData.get(state).skinId(), WerewolfModelSet.MODERN, form);
    }

    @Override
    protected RenderType getRenderType(AvatarRenderState state, boolean visible, boolean translucent, boolean glowing) {
        return WerewolfBodyRenderType.of(model, getTextureLocation(state), visible, translucent, glowing);
    }

    @Override protected boolean shouldShowName(AbstractClientPlayer player, double distance) {
        return !WerewolfSkinRenderContext.isPreview(player) && super.shouldShowName(player, distance);
    }
}

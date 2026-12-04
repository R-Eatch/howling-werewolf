package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/** Submits the emissive eyes using the appearance captured with the entity's render state. */
final class WerewolfEyeGlowLayer<S extends HumanoidRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
    private final WerewolfForm form;

    WerewolfEyeGlowLayer(RenderLayerParent<S, M> parent, WerewolfForm form) {
        super(parent);
        this.form = form;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        WerewolfRenderData appearance = WerewolfRenderData.get(state);
        if (state.isInvisible || !appearance.glowingEyes()) return;
        var texture = WerewolfEyeTextures.resolve(appearance.skinId(), appearance.modelSet(), form);
        if (texture != null) {
            int color = appearance.moonbloodEyes() ? 0xFFFF2B43 : -1;
            var type = RenderTypes.eyes(texture);
            var eyes = collector.order(1);
            if (FormTransitionRender.isTransitionPass(state)) {
                BlockbenchModel.submitPosedPart(getParentModel().root(), pose, eyes, type,
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
            } else {
                eyes.submitModel(getParentModel(), state, pose, type, LightCoordsUtil.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, color, null, 0);
            }
        }
    }
}

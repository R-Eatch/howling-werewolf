package com.howlingwerewolf.client;

import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class QuadrupedHeldItemLayer extends WerewolfHeldItemLayer<QuadrupedWerewolfModel<AvatarRenderState>> {
    public QuadrupedHeldItemLayer(RenderLayerParent<AvatarRenderState, QuadrupedWerewolfModel<AvatarRenderState>> parent) {
        super(parent, (model, pose) -> {
            model.translateToMouth(pose);
            pose.translate(0, 0.02, -0.38);
            return true;
        });
    }
}

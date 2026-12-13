/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;

/** Preserve the Classic layer constructor and its jaw offset. */
public final class QuadrupedHeldItemLayer
        extends WerewolfHeldItemLayer<QuadrupedWerewolfModel<AbstractClientPlayer>> {
    public QuadrupedHeldItemLayer(
            RenderLayerParent<AbstractClientPlayer, QuadrupedWerewolfModel<AbstractClientPlayer>> parent,
            ItemInHandRenderer items) {
        super(parent, items, (model, pose) -> {
            model.translateToMouth(pose);
            pose.translate(0, 0.02, -0.38);
        });
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.effects.SpearAnimations;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.SwingAnimationType;
import java.util.function.BiPredicate;

/** Submit extracted items directly. No vanilla player-only layer is involved. */
class WerewolfHeldItemLayer<M extends EntityModel<AvatarRenderState>> extends RenderLayer<AvatarRenderState, M> {
    private final BiPredicate<M, PoseStack> mouth;

    WerewolfHeldItemLayer(RenderLayerParent<AvatarRenderState, M> parent, BiPredicate<M, PoseStack> mouth) {
        super(parent);
        this.mouth = mouth;
    }

    static <M extends EntityModel<AvatarRenderState> & ArmedModel<AvatarRenderState>> WerewolfHeldItemLayer<M> hands(
            RenderLayerParent<AvatarRenderState, M> parent, BiPredicate<M, HumanoidArm> visible) {
        return new WerewolfHeldItemLayer<M>(parent, null) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                         AvatarRenderState state, float yaw, float pitch) {
                hand(state, HumanoidArm.RIGHT, pose, collector, light);
                hand(state, HumanoidArm.LEFT, pose, collector, light);
            }

            private void hand(AvatarRenderState state, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light) {
                boolean left = arm == HumanoidArm.LEFT;
                var item = left ? state.leftHandItemState : state.rightHandItemState;
                if (item.isEmpty() || !visible.test(getParentModel(), arm)) return;
                pose.pushPose();
                try {
                    getParentModel().translateToHand(state, arm, pose);
                    pose.rotateDegrees(Axis.XP, -90);
                    pose.rotateDegrees(Axis.YP, 180);
                    if (state.isBaby) pose.translate(0, 1F / 16, -4.5F / 16);
                    else pose.translate(left ? -0.0625F : 0.0625F, 0.125F, -0.625F);
                    if (state.currentSwing != null && (state.currentSwing.hand() == net.minecraft.world.InteractionHand.MAIN_HAND
                    ? state.mainArm : state.mainArm.getOpposite()) == arm
                    && state.currentSwing.animation().type() == SwingAnimationType.STAB)
                        SpearAnimations.thirdPersonAttackItem(state, pose);
                    float ticks = state.ticksUsingItem(arm);
                    if (ticks != 0) (left ? state.leftArmPose : state.rightArmPose).animateUseItem(
                            state, pose, ticks, arm, left ? state.leftHandItemStack : state.rightHandItemStack);
                    item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                } finally {
                    pose.popPose();
                }
            }
        };
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        var item = WerewolfRenderData.get(state).mouthItem();
        if (item.isEmpty()) return;
        pose.pushPose();
        try {
            if (!mouth.test(getParentModel(), pose)) return;
            pose.rotateDegrees(Axis.XP, 90);
            pose.scale(0.72F, 0.72F, 0.72F);
            item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        } finally {
            pose.popPose();
        }
    }
}

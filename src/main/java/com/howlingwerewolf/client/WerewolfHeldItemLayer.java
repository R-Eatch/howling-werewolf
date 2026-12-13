/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** Draw custom rigs without entering player-only hooks on vanilla ItemInHandLayer. */
class WerewolfHeldItemLayer<M extends EntityModel<AbstractClientPlayer>>
        extends RenderLayer<AbstractClientPlayer, M> {
    private final ItemInHandRenderer items;
    private final BiConsumer<M, PoseStack> mouth;
    private final BiPredicate<M, HumanoidArm> visible;
    private final HandAnchor<M> hand;

    @FunctionalInterface
    private interface HandAnchor<M> {
        void place(M model, HumanoidArm arm, PoseStack pose);
    }

    static <M extends EntityModel<AbstractClientPlayer> & ArmedModel> WerewolfHeldItemLayer<M> hands(
            RenderLayerParent<AbstractClientPlayer, M> parent, ItemInHandRenderer items,
            BiPredicate<M, HumanoidArm> visible) {
        return new WerewolfHeldItemLayer<>(parent, items, visible, ArmedModel::translateToHand);
    }

    private WerewolfHeldItemLayer(RenderLayerParent<AbstractClientPlayer, M> parent, ItemInHandRenderer items,
                                  BiPredicate<M, HumanoidArm> visible, HandAnchor<M> hand) {
        super(parent);
        this.items = items;
        this.visible = visible;
        this.hand = hand;
        this.mouth = null;
    }

    WerewolfHeldItemLayer(RenderLayerParent<AbstractClientPlayer, M> parent, ItemInHandRenderer items,
                          BiConsumer<M, PoseStack> mouth) {
        super(parent);
        this.items = items;
        this.mouth = mouth;
        this.visible = null;
        this.hand = null;
    }

    @Override public final void render(PoseStack pose, MultiBufferSource buffers, int light,
                                       AbstractClientPlayer player, float limb, float speed,
                                       float partial, float age, float yaw, float pitch) {
        if (mouth != null) {
            ItemStack stack = player.getMainHandItem();
            if (stack.isEmpty()) return;
            pose.pushPose();
            try {
                mouth.accept(getParentModel(), pose);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.72F, 0.72F, 0.72F);
                items.renderItem(player, stack, ItemDisplayContext.GROUND, false, pose, buffers, light);
            } finally {
                pose.popPose();
            }
            return;
        }
        renderHand(player, HumanoidArm.RIGHT, pose, buffers, light);
        renderHand(player, HumanoidArm.LEFT, pose, buffers, light);
    }

    private void renderHand(AbstractClientPlayer player, HumanoidArm arm, PoseStack pose,
                            MultiBufferSource buffers, int light) {
        ItemStack stack = player.getMainArm() == arm ? player.getMainHandItem() : player.getOffhandItem();
        M model = getParentModel();
        if (stack.isEmpty() || !visible.test(model, arm)) return;
        boolean left = arm == HumanoidArm.LEFT;
        pose.pushPose();
        try {
            if (model.young) {
                pose.translate(0, 0.75F, 0);
                pose.scale(0.5F, 0.5F, 0.5F);
            }
            hand.place(model, arm, pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(left ? -0.0625F : 0.0625F, 0.125F, -0.625F);
            items.renderItem(player, stack, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, pose, buffers, light);
        } finally {
            pose.popPose();
        }
    }
}

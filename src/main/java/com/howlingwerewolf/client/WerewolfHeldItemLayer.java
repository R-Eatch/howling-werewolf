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
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Keep the normal hand layer and its other mod integrations except for SCG's player-only hook. */
final class WerewolfHeldItemLayer<M extends EntityModel<AbstractClientPlayer> & ArmedModel>
        extends ItemInHandLayer<AbstractClientPlayer, M> {
    private final ItemInHandRenderer items;

    // Match the same base class as SCG, including add-ons, without loading an optional dependency.
    private static final ClassValue<Boolean> SCG_ITEM = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> parent = type; parent != null; parent = parent.getSuperclass()) {
                if (parent.getName().equals("top.ribs.scguns.item.GunItem")) return true;
            }
            return false;
        }
    };

    WerewolfHeldItemLayer(RenderLayerParent<AbstractClientPlayer, M> parent, ItemInHandRenderer items) {
        super(parent, items);
        this.items = items;
    }

    @Override protected void renderArmWithItem(LivingEntity player, ItemStack stack, ItemDisplayContext display,
                                                HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        if (stack.isEmpty()) return;
        boolean left = arm == HumanoidArm.LEFT;
        if (getParentModel() instanceof ModernPlayerModel<?> modern
                && !modern.rig.drawable(left ? "left_paw" : "right_paw")) return;
        if (!SCG_ITEM.get(stack.getItem().getClass())) {
            super.renderArmWithItem(player, stack, display, arm, pose, buffers, light);
            return;
        }

        // The SCG injection casts this layer to PlayerItemInHandLayer. Draw directly at the
        // model's hand anchor so the actual item renderer still receives its usual display context.
        pose.pushPose();
        try {
            getParentModel().translateToHand(arm, pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            pose.translate(left ? -0.0625F : 0.0625F, 0.125F, -0.625F);
            items.renderItem(player, stack, display, left, pose, buffers, light);
        } finally {
            pose.popPose();
        }
    }
}

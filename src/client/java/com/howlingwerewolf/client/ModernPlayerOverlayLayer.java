/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;

/** Additional geometry aligned to the pose already calculated by the player renderer. */
public final class ModernPlayerOverlayLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    ModernPlayerOverlayLayer(PlayerRenderer renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbAmount, float partialTick, float age, float yaw, float pitch) {
        if (player.isInvisible()) return;
        float head = FormTransitionRender.overlayOpacity(player, Part.HEAD);
        float tail = FormTransitionRender.overlayOpacity(player, Part.TAIL);
        float right = FormTransitionRender.overlayOpacity(player, Part.RIGHT_ARM);
        float left = FormTransitionRender.overlayOpacity(player, Part.LEFT_ARM);
        if (Math.max(Math.max(head, tail), Math.max(right, left)) <= 0) return;
        var parts = ModernModelResources.playerParts();
        if (parts == null) return;
        var model = getParentModel();
        var frame = FormTransitionRender.frame(player);
        if (frame != null && frame.plan().cinematic() != null) {
            parts.resetPose();
            var out = coatBuffer(player, buffers);
            int lightOverlay = LivingEntityRenderer.getOverlayCoords(player, 0);
            grow(model.head, parts.head(), pose, out, light, lightOverlay, head);
            grow(model.body, parts.tail(), pose, out, light, lightOverlay, tail);
            grow(model.rightArm, parts.rightArm(), pose, out, light, lightOverlay, right);
            grow(model.leftArm, parts.leftArm(), pose, out, light, lightOverlay, left);
            return;
        }
        boolean translucent = isPartial(head) || isPartial(tail) || isPartial(right) || isPartial(left);
        VertexConsumer coat = translucent ? buffers.getBuffer(RenderType.entityTranslucent(WerewolfSkinCatalog.texture(
                WerewolfSkinRenderContext.getSkinId(player), WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF)))
                : coatBuffer(player, buffers);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);
        parts.resetPose();
        float tailStrength = player.isCrouching() ? 0.55F : 1.0F;
        ModernPlayerModel.swayTail(parts.tail(), 1, age, limbSwing, limbAmount, tailStrength);
        ModernPlayerModel.swayTail(parts.tailTip(), 2, age, limbSwing, limbAmount, tailStrength);
        if (frame == null && WerewolfSkinRenderContext.usesModernPlayerModel(player))
            WerewolfCombatRig.overlayDetails(player, parts, partialTick);
        if (frame != null && frame.authoredOverlay()) {
            frame.clip().apply(parts.bones(), frame.clipTime());
        }
        draw(model.head, parts.head(), pose, coat, light, overlay, head);
        draw(model.body, parts.tail(), pose, coat, light, overlay, tail);
        draw(model.rightArm, parts.rightArm(), pose, coat, light, overlay, right);
        draw(model.leftArm, parts.leftArm(), pose, coat, light, overlay, left);
    }

    public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                 ModelPart arm, HumanoidArm side) {
        if (player.isInvisible() || !WerewolfSkinRenderContext.usesModernPlayerModel(player)) return;
        renderArm(pose, buffers, light, player, arm, side, 1, 0);
    }

    static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                          ModelPart arm, HumanoidArm side, float growth, float flex) {
        if (!FirstPersonTransformAnimator.validScale(growth) || !FirstPersonTransformAnimator.validScale(arm)) return;
        var parts = ModernModelResources.playerParts();
        if (parts == null) return;
        parts.resetPose();
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart armPart = parts.arm(side);
        ModelPart claw = parts.bones().getOrDefault(right ? "bone" : "bone2", armPart);
        claw.xScale = claw.yScale = claw.zScale = growth;
        claw.xRot += 0.21F * flex;
        claw.zRot += (right ? 0.14F : -0.14F) * flex;
        draw(arm, armPart, pose, coatBuffer(player, buffers), light, OverlayTexture.NO_OVERLAY, 1);
    }

    private static VertexConsumer coatBuffer(AbstractClientPlayer player, MultiBufferSource buffers) {
        var texture = WerewolfSkinCatalog.texture(WerewolfSkinRenderContext.getSkinId(player),
                WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF);
        return buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
    }

    private static boolean isPartial(float opacity) { return opacity > 0 && opacity < 1; }

    private static void grow(ModelPart parent, ModelPart part, PoseStack pose, VertexConsumer buffer,
                             int light, int overlay, float amount) {
        if (amount <= 0.001F) return;
        pose.pushPose();
        try {
            parent.translateAndRotate(pose);
            pose.scale(amount, amount, amount);
            BlockbenchModel.render(part, pose, buffer, light, overlay, -1);
        } finally {
            pose.popPose();
        }
    }

    private static void draw(ModelPart parent, ModelPart part, PoseStack pose, VertexConsumer coat,
                             int light, int overlay, float opacity) {
        if (opacity <= 0 || !parent.visible || !BlockbenchModel.hasRenderScale(parent)) return;
        pose.pushPose();
        try {
            parent.translateAndRotate(pose);
            BlockbenchModel.render(part, pose, coat, light, overlay, FormTransitionRender.withOpacity(-1, opacity));
        } finally {
            pose.popPose();
        }
    }
}

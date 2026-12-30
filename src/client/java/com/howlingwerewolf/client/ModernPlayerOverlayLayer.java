/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Draws accessories using the poses already supplied by the player's renderer. */
public final class ModernPlayerOverlayLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public ModernPlayerOverlayLayer(AvatarRenderer<?> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
        var data = WerewolfRenderData.get(state);
        if (state.isInvisible) return;
        var frame = FormTransitionRender.overlayFrame(state);
        boolean usesOverlay = data.modernPlayerModel();
        float head = FormTransitionRender.overlayOpacity(frame, usesOverlay, Part.HEAD);
        float tail = FormTransitionRender.overlayOpacity(frame, usesOverlay, Part.TAIL);
        float right = FormTransitionRender.overlayOpacity(frame, usesOverlay, Part.RIGHT_ARM);
        float left = FormTransitionRender.overlayOpacity(frame, usesOverlay, Part.LEFT_ARM);
        if (Math.max(Math.max(head, tail), Math.max(right, left)) <= 0) return;
        var parts = ModernModelResources.playerParts();
        if (parts == null) return;
        var model = getParentModel();
        Identifier texture = WerewolfSkinCatalog.texture(data.skinId(), WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        if (frame != null && frame.plan().cinematic() != null) {
            parts.resetPose();
            RenderType cutout = RenderTypes.entityCutout(texture);
            grow(model.head, parts.head(), pose, collector, cutout, light, overlay, head);
            grow(model.body, parts.tail(), pose, collector, cutout, light, overlay, tail);
            grow(model.rightArm, parts.rightArm(), pose, collector, cutout, light, overlay, right);
            grow(model.leftArm, parts.leftArm(), pose, collector, cutout, light, overlay, left);
            return;
        }
        RenderType type = isPartial(head) || isPartial(tail) || isPartial(right) || isPartial(left)
                ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture);
        float strength = state.isCrouching ? 0.55F : 1.0F;
        parts.resetPose();
        try {
            ModernPlayerModel.swayTail(parts.tail(), 1, state.ageInTicks, state.walkAnimationPos, state.walkAnimationSpeed, strength);
            ModernPlayerModel.swayTail(parts.tailTip(), 2, state.ageInTicks, state.walkAnimationPos, state.walkAnimationSpeed, strength);
            if (frame != null && frame.authoredOverlay()) frame.clip().apply(parts.bones(), frame.clipTime());
            if (frame == null) WerewolfCombatRig.overlayDetails(data.combat(), parts);
            draw(model.head, parts.head(), pose, collector, texture, light, overlay, head);
            draw(model.body, parts.tail(), pose, collector, texture, light, overlay, tail);
            draw(model.rightArm, parts.rightArm(), pose, collector, texture, light, overlay, right);
            draw(model.leftArm, parts.leftArm(), pose, collector, texture, light, overlay, left);
        } finally {
            parts.resetPose();
        }
    }

    public static void renderArm(PoseStack pose, SubmitNodeCollector collector, int light, AbstractClientPlayer player,
                                 ModelPart arm, HumanoidArm side) {
        if (player == null || player.isInvisible() || !WerewolfSkinRenderContext.usesModernPlayerModel(player)) return;
        renderArm(pose, collector, light, arm, side, WerewolfSkinRenderContext.getSkinId(player), 1, 0);
    }

    static void renderArm(PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, HumanoidArm side,
                          String skinId, float growth, float flex) {
        if (!FirstPersonTransformAnimator.validScale(growth) || !FirstPersonTransformAnimator.validScale(arm)) return;
        var parts = ModernModelResources.playerParts();
        if (parts == null) return;
        parts.resetPose();
        try {
            boolean right = side == HumanoidArm.RIGHT;
            ModelPart armPart = parts.arm(side);
            ModelPart claw = parts.bones().getOrDefault(right ? "bone" : "bone2", armPart);
            claw.xScale = claw.yScale = claw.zScale = growth;
            claw.xRot += 0.21F * flex;
            claw.zRot += (right ? 0.14F : -0.14F) * flex;
            Identifier texture = WerewolfSkinCatalog.texture(skinId, WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF);
            draw(arm, armPart, pose, collector, texture, light, OverlayTexture.NO_OVERLAY, 1);
        } finally {
            parts.resetPose();
        }
    }

    private static boolean isPartial(float opacity) { return opacity > 0 && opacity < 1; }

    private static void grow(ModelPart parent, ModelPart part, PoseStack pose, SubmitNodeCollector collector,
                             RenderType type, int light, int overlay, float amount) {
        if (amount <= 0.001F || !parent.visible || !BlockbenchModel.hasRenderScale(parent)) return;
        pose.pushPose();
        try {
            parent.translateAndRotate(pose);
            pose.scale(amount, amount, amount);
            FormTransitionRender.submitPart(part, pose, collector, type, light, overlay, -1);
        } finally {
            pose.popPose();
        }
    }

    private static void draw(ModelPart parent, ModelPart part, PoseStack pose, SubmitNodeCollector collector,
                             Identifier texture, int light, int overlay, float opacity) {
        if (opacity <= 0 || !parent.visible || !BlockbenchModel.hasRenderScale(parent)) return;
        pose.pushPose();
        try {
            parent.translateAndRotate(pose);
            var type = opacity < 1 ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture);
            BlockbenchModel.submitPosedPart(part, pose, collector, type, light, overlay,
                    FormTransitionRender.withOpacity(-1, opacity));
        } finally {
            pose.popPose();
        }
    }
}

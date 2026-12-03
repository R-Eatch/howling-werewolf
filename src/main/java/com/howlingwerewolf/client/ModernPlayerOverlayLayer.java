/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
        if (state.isInvisible || !data.modernPlayerModel()) return;
        var parts = ModernModelResources.playerParts();
        if (parts == null) return;
        var model = getParentModel();
        Identifier texture = WerewolfSkinCatalog.texture(data.skinId(), WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        float strength = state.isCrouching ? 0.55F : 1.0F;
        parts.resetPose();
        ModernPlayerModel.swayTail(parts.tail(), 1, state.ageInTicks, state.walkAnimationPos, state.walkAnimationSpeed, strength);
        ModernPlayerModel.swayTail(parts.tailTip(), 2, state.ageInTicks, state.walkAnimationPos, state.walkAnimationSpeed, strength);
        var animation = data.dynamicAnimation();
        if (animation != null && animation.matches(WerewolfForm.WEREWOLF, true)) animation.apply(parts.bones());
        draw(model.head, parts.head(), pose, collector, texture, light, overlay);
        draw(model.body, parts.tail(), pose, collector, texture, light, overlay);
        draw(model.rightArm, parts.rightArm(), pose, collector, texture, light, overlay);
        draw(model.leftArm, parts.leftArm(), pose, collector, texture, light, overlay);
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
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart armPart = parts.arm(side);
        ModelPart claw = parts.bones().getOrDefault(right ? "bone" : "bone2", armPart);
        claw.xScale = claw.yScale = claw.zScale = growth;
        claw.xRot += 0.21F * flex;
        claw.zRot += (right ? 0.14F : -0.14F) * flex;
        Identifier texture = WerewolfSkinCatalog.texture(skinId, WerewolfModelSet.MODERN, WerewolfForm.WEREWOLF);
        draw(arm, armPart, pose, collector, texture, light, OverlayTexture.NO_OVERLAY);
    }

    private static void draw(ModelPart parent, ModelPart part, PoseStack pose, SubmitNodeCollector collector,
                             Identifier texture, int light, int overlay) {
        if (!parent.visible || !BlockbenchModel.hasRenderScale(parent)) return;
        ModelPart posedPart = BlockbenchModel.snapshot(part);
        if (posedPart == null) return;
        pose.pushPose();
        try {
            parent.translateAndRotate(pose);
            collector.submitModelPart(posedPart, pose, RenderTypes.entityCutout(texture), light, overlay, null);
        } finally {
            pose.popPose();
        }
    }
}

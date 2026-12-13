package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.client.event.RenderArmEvent;

import java.util.EnumMap;
import java.util.Map;

/** Uses the actual imported arm and paw geometry with the selected Modern palette. */
final class ModernFirstPersonClawRenderer {
    private static final Map<WerewolfForm, ModernPlayerModel<net.minecraft.client.renderer.entity.state.AvatarRenderState>> ARMS = new EnumMap<>(WerewolfForm.class);
    private static int revision = -1;

    static void render(RenderArmEvent event, WerewolfRenderData data) {
        render(event, data.form(), data.skinId(), 1, 0, null);
    }

    static void render(RenderArmEvent event, WerewolfForm form, String skinId, float growth, float flex, @Nullable ModelPart anchor) {
        event.setCanceled(true);
        if (!FirstPersonTransformAnimator.validScale(growth)) return;
        if (revision != ModernModelResources.revision()) {
            ARMS.clear();
            revision = ModernModelResources.revision();
        }
        ModernPlayerModel<net.minecraft.client.renderer.entity.state.AvatarRenderState> model = ARMS.computeIfAbsent(form, ModernPlayerModel::new);
        model.resetRigPose();
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        ModelPart arm = model.rig.bone(right ? "rightArmRotation" : "leftArmRotation");
        float x = right ? -5 : 5;
        arm.setPos(x, 2, 0);
        arm.setRotation(0, 0, 0);
        if (anchor != null && form == WerewolfForm.WEREWOLF) {
            float blend = 1 - Math.clamp(growth, 0F, 1F);
            arm.setPos(Mth.lerp(blend, x, anchor.x), Mth.lerp(blend, 2, anchor.y), anchor.z * blend);
            arm.setRotation(anchor.xRot * blend, anchor.yRot * blend, anchor.zRot * blend);
        }
        float scale = growth * (form == WerewolfForm.BEAST ? 0.65F : 0.9F);
        if (!FirstPersonTransformAnimator.validScale(scale)) return;
        arm.xScale = arm.yScale = arm.zScale = scale;
        String side = right ? "right" : "left";
        float sign = right ? 1 : -1;
        if (flex != 0) {
            ModelPart forearm = model.rig.bone(side + "_forearn");
            ModelPart paw = model.rig.bone(side + "_paw");
            forearm.xRot -= 0.16F * flex;
            forearm.yRot += sign * 0.19F * flex;
            paw.xRot += 0.27F * flex;
            paw.zRot -= sign * 0.12F * flex;
        }
        ModelPart posedArm = BlockbenchModel.snapshot(arm);
        if (posedArm != null) {
            var texture = WerewolfSkinCatalog.texture(skinId, WerewolfModelSet.MODERN, form);
            event.getSubmitNodeCollector().submitModelPart(posedArm, event.getPoseStack(), RenderTypes.entityCutout(texture),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY, null);
        }
    }

    private ModernFirstPersonClawRenderer() {}
}

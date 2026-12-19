package com.howlingwerewolf.client;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.capability.WerewolfApi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Renders vanilla armor and elytra layers over the transformed werewolf body while keeping the
 * vanilla player body itself invisible. The hidden parent model is manually aligned to the custom
 * werewolf torso/legs so armor and elytra follow the custom model more closely, especially in
 * crouch and fall-flying poses.
 */
public final class WerewolfEquipmentRenderer
        extends LivingEntityRenderer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> {
    private final HumanoidArmorLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>,
            HumanoidArmorModel<AbstractClientPlayer>> armor;
    private final ElytraLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> wings;

    public WerewolfEquipmentRenderer(EntityRendererProvider.Context context) {
        super(context, new HiddenEquipmentModel(context), 0.0F);
        armor = new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager());
        wings = new ElytraLayer<>(this, context.getModelSet());
        addLayer(armor);
        addLayer(wings);
    }

    static boolean showsEquipment(AbstractClientPlayer player) {
        return HWConfig.SHOW_WEREWOLF_EQUIPMENT.get() && (WerewolfSkinRenderContext.isPreview(player)
                || WerewolfApi.get(player)
                .map(data -> data.hasAbility(WerewolfAbility.ARMORED_INSTINCT) && data.showsEquipment()).orElse(false));
    }

    RenderLayer<AbstractClientPlayer, WerewolfPlayerModel<AbstractClientPlayer>> transitionLayer(WerewolfPlayerRenderer renderer) {
        return new RenderLayer<>(renderer) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                               float limb, float amount, float partialTick, float age, float yaw, float pitch) {
                var wolf = getParentModel();
                // Use the same joint matrices for combat and form transitions. The separate
                // vanilla carrier cannot reconstruct a shoulder turn or an interrupted cut.
                if (!(wolf.posedForCombat || FormTransitionRender.isTransitionPass(renderer, player))
                        || !showsEquipment(player)) return;
                Runnable restore = alignTransition(model, wolf);
                float attackTime = model.attackTime;
                boolean riding = model.riding, young = model.young, crouching = model.crouching;
                wolf.copyPropertiesTo(model);
                model.crouching = player.isCrouching();
                try {
                    armor.render(pose, buffers, light, player, limb, amount, partialTick, age, yaw, pitch);
                    pose.pushPose();
                    try {
                        model.body.translateAndRotate(pose);
                        wings.render(pose, buffers, light, player, limb, amount, partialTick, age, yaw, pitch);
                    } finally {
                        pose.popPose();
                    }
                } finally {
                    model.attackTime = attackTime;
                    model.riding = riding;
                    model.young = young;
                    model.crouching = crouching;
                    restore.run();
                }
            }
        };
    }

    static Runnable alignTransition(HumanoidModel<?> carrier, WerewolfPlayerModel<?> wolf) {
        ModelPart[] parts = { carrier.body, carrier.head, carrier.hat, carrier.rightArm, carrier.leftArm,
                carrier.rightLeg, carrier.leftLeg };
        PartPose[] original = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) original[i] = parts[i].storePose();

        // The flat armor rig needs each joint with all of the wolf's parent transforms applied.
        var root = wolf.root();
        var torso = root.getChild("torso");
        var chest = torso.getChild("chest");
        PoseStack joints = new PoseStack();
        root.translateAndRotate(joints);
        alignJoint(joints, root.getChild("right_leg"), carrier.rightLeg);
        alignJoint(joints, root.getChild("left_leg"), carrier.leftLeg);
        torso.translateAndRotate(joints);
        chest.translateAndRotate(joints);
        alignJoint(joints, chest.getChild("right_arm"), carrier.rightArm);
        alignJoint(joints, chest.getChild("left_arm"), carrier.leftArm);
        alignJoint(joints, chest.getChild("head"), carrier.head);
        carrier.hat.setPos(carrier.head.x, carrier.head.y, carrier.head.z);
        carrier.hat.setRotation(carrier.head.xRot, carrier.head.yRot, carrier.head.zRot);
        // The armor body starts at the torso origin, three pixels above the chest pivot.
        joints.translate(0, -chest.getInitialPose().y / 16.0F, 0);
        copyJoint(joints.last().pose(), carrier.body);

        return () -> {
            for (int i = 0; i < parts.length; i++) {
                PartPose pose = original[i];
                parts[i].setPos(pose.x, pose.y, pose.z);
                parts[i].setRotation(pose.xRot, pose.yRot, pose.zRot);
            }
        };
    }

    private static void alignJoint(PoseStack pose, ModelPart source, ModelPart target) {
        pose.pushPose();
        source.translateAndRotate(pose);
        copyJoint(pose.last().pose(), target);
        pose.popPose();
    }

    private static void copyJoint(Matrix4f transform, ModelPart target) {
        var rotation = transform.getEulerAnglesZYX(new Vector3f());
        target.setPos(transform.m30() * 16, transform.m31() * 16, transform.m32() * 16);
        target.setRotation(rotation.x, rotation.y, rotation.z);
    }

    @Override
    protected void setupRotations(AbstractClientPlayer player, PoseStack poseStack, float ageInTicks,
                                  float rotationYaw, float partialTick) {
        super.setupRotations(player, poseStack, ageInTicks, rotationYaw, partialTick);
        WerewolfRenderTransforms.applyPlayerTravelPose(player, poseStack, partialTick);
    }

    public void prepare(AbstractClientPlayer player, PlayerRenderer vanillaRenderer, float partialTick) {
        PlayerModel<AbstractClientPlayer> vanilla = vanillaRenderer.getModel();
        vanilla.copyPropertiesTo(model);
        model.leftArmPose = vanilla.leftArmPose;
        model.rightArmPose = vanilla.rightArmPose;
        model.crouching = player.isCrouching();
        model.swimAmount = player.getSwimAmount(partialTick);
        model.attackTime = vanilla.attackTime;
        model.riding = vanilla.riding;
        model.young = vanilla.young;

        // Default vanilla player baseline.
        model.head.y = 0.0F;
        model.hat.y = 0.0F;
        model.body.y = 0.0F;
        model.rightArm.y = 2.0F;
        model.leftArm.y = 2.0F;
        model.rightLeg.y = 12.0F;
        model.leftLeg.y = 12.0F;
        model.rightLeg.z = 0.0F;
        model.leftLeg.z = 0.0F;

        // Werewolf custom model torso is one pixel lower and visually broader. Align the armor and
        // elytra carrier body to that lower torso anchor.
        model.body.y = 1.0F;
        model.rightArm.y = 3.0F;
        model.leftArm.y = 3.0F;
        model.head.y = 1.0F;
        model.hat.y = 1.0F;

        if (player.isCrouching()) {
            // Mirror vanilla Steve crouch, but keep the equipment anchored slightly lower to the
            // werewolf torso. This greatly reduces armor/elytra separation in sneak pose.
            model.body.xRot = 0.5F;
            model.body.y = 4.2F;
            model.head.y = 5.2F;
            model.hat.y = 5.2F;
            model.rightArm.y = 6.2F;
            model.leftArm.y = 6.2F;
            model.rightLeg.z = 4.0F;
            model.leftLeg.z = 4.0F;
            model.rightLeg.y = 12.2F;
            model.leftLeg.y = 12.2F;
        }

        if (player.getFallFlyingTicks() > 4) {
            // Elytra layer is driven from the hidden model's body transform. Pull that transform
            // into the same travel lane as the custom renderer.
            model.body.y = 1.0F;
            model.head.y = 1.0F;
            model.hat.y = 1.0F;
            model.rightArm.y = 3.0F;
            model.leftArm.y = 3.0F;
            model.body.xRot = 0.08F;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractClientPlayer player) {
        return player.getSkinTextureLocation();
    }

    @Override
    protected boolean shouldShowName(AbstractClientPlayer player) {
        return false;
    }

    // Skip PlayerModel animation hooks, which would pose the armor separately from the werewolf body.
    private static final class HiddenEquipmentModel extends HumanoidModel<AbstractClientPlayer> {
        private HiddenEquipmentModel(EntityRendererProvider.Context context) {
            super(context.bakeLayer(ModelLayers.PLAYER), RenderType::entityTranslucent);
        }

        @Override
        public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                                   int packedOverlay, float red, float green, float blue, float alpha) {
            // The custom werewolf renderer draws the body. Only this renderer's layers are visible.
        }
    }
}

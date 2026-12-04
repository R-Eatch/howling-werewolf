package com.howlingwerewolf.client;

import com.howlingwerewolf.HWConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Vanilla equipment layers, aligned to the original werewolf body without a second player body. */
public final class WerewolfEquipmentRenderer
        extends WerewolfLivingRenderer<AbstractClientPlayer, AvatarRenderState, HumanoidModel<AvatarRenderState>> {
    private final HumanoidArmorLayer<AvatarRenderState, HumanoidModel<AvatarRenderState>, TransitionArmorModel> transitionArmor;
    private final WingsLayer<AvatarRenderState, HumanoidModel<AvatarRenderState>> wings;

    public WerewolfEquipmentRenderer(EntityRendererProvider.Context context) {
        // Keep PlayerModel animation hooks out of the equipment renderer.
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.0F, AvatarRenderState::new);
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), WerewolfArmorModel::new),
                context.getEquipmentRenderer()));
        wings = new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer());
        addLayer(wings);
        transitionArmor = new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), TransitionArmorModel::new),
                context.getEquipmentRenderer());
    }

    static boolean showsEquipment(AvatarRenderState state) {
        return WerewolfRenderData.get(state).armoredInstinct() && HWConfig.SHOW_WEREWOLF_EQUIPMENT.get();
    }

    RenderLayer<AvatarRenderState, WerewolfPlayerModel<AvatarRenderState>> transitionLayer(WerewolfPlayerRenderer renderer) {
        return new RenderLayer<>(renderer) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                         AvatarRenderState state, float yaw, float pitch) {
                if (!FormTransitionRender.isTransitionPass(renderer, state) || !showsEquipment(state)) return;
                ArmorPose joints = alignTransition(getParentModel());
                transitionArmor.submit(pose, collector, light, new TransitionArmorState(state, joints), yaw, pitch);
                pose.pushPose();
                try {
                    PartPose body = joints.body();
                    pose.translate(body.x() / 16, body.y() / 16, body.z() / 16);
                    pose.mulPose(new Quaternionf().rotationZYX(body.zRot(), body.yRot(), body.xRot()));
                    wings.submit(pose, collector, light, state, yaw, pitch);
                } finally {
                    pose.popPose();
                }
            }
        };
    }

    static ArmorPose alignTransition(WerewolfPlayerModel<?> wolf) {
        // Vanilla armor has flat joints. Flatten the posed wolf hierarchy in model coordinates.
        var root = wolf.root();
        var torso = root.getChild("torso");
        var chest = torso.getChild("chest");
        PoseStack joints = new PoseStack();
        root.translateAndRotate(joints);
        PartPose rightLeg = alignJoint(joints, root.getChild("right_leg"));
        PartPose leftLeg = alignJoint(joints, root.getChild("left_leg"));
        torso.translateAndRotate(joints);
        chest.translateAndRotate(joints);
        PartPose rightArm = alignJoint(joints, chest.getChild("right_arm"));
        PartPose leftArm = alignJoint(joints, chest.getChild("left_arm"));
        PartPose head = alignJoint(joints, chest.getChild("head"));
        // The armor body starts at the torso origin, three pixels above the chest pivot.
        joints.translate(0, -chest.getInitialPose().y() / 16, 0);
        return new ArmorPose(jointPose(joints.last().pose()), head, rightArm, leftArm, rightLeg, leftLeg);
    }

    private static PartPose alignJoint(PoseStack pose, ModelPart source) {
        pose.pushPose();
        try {
            source.translateAndRotate(pose);
            return jointPose(pose.last().pose());
        } finally {
            pose.popPose();
        }
    }

    private static PartPose jointPose(Matrix4f transform) {
        var rotation = transform.getEulerAnglesZYX(new Vector3f());
        return PartPose.offsetAndRotation(transform.m30() * 16, transform.m31() * 16, transform.m32() * 16,
                rotation.x, rotation.y, rotation.z);
    }

    record ArmorPose(PartPose body, PartPose head, PartPose rightArm, PartPose leftArm, PartPose rightLeg, PartPose leftLeg) {
        void apply(HumanoidModel<?> model) {
            model.body.loadPose(body);
            model.head.loadPose(head);
            model.rightArm.loadPose(rightArm);
            model.leftArm.loadPose(leftArm);
            model.rightLeg.loadPose(rightLeg);
            model.leftLeg.loadPose(leftLeg);
        }
    }

    private static final class TransitionArmorState extends AvatarRenderState {
        private final ArmorPose joints;

        TransitionArmorState(AvatarRenderState source, ArmorPose joints) {
            this.joints = joints;
            headEquipment = source.headEquipment;
            chestEquipment = source.chestEquipment;
            legsEquipment = source.legsEquipment;
            feetEquipment = source.feetEquipment;
            entityType = source.entityType;
            isBaby = source.isBaby;
            outlineColor = source.outlineColor;
        }
    }

    private static final class TransitionArmorModel extends HumanoidModel<AvatarRenderState> {
        TransitionArmorModel(ModelPart root) { super(root); }

        @Override public void setupAnim(AvatarRenderState state) {
            // EquipmentLayerRenderer calls setupAnim when its deferred armor nodes are consumed.
            ((TransitionArmorState) state).joints.apply(this);
        }
    }
    @Override protected RenderType getRenderType(AvatarRenderState state, boolean body, boolean translucent, boolean glowing) {
        return null;
    }
    @Override protected void setupRotations(AvatarRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        WerewolfRenderTransforms.applyPlayerTravelPose(state, pose);
    }
    @Override public Identifier getTextureLocation(AvatarRenderState state) { return state.skin.body().texturePath(); }
    @Override protected boolean shouldShowName(AbstractClientPlayer player, double distance) { return false; }
    @Override protected void submitNameDisplay(AvatarRenderState state, PoseStack pose,
                                               SubmitNodeCollector collector, CameraRenderState camera) {}
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.HWConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Vanilla equipment layers, aligned to the original werewolf body without a second player body. */
public final class WerewolfEquipmentRenderer
        extends WerewolfLivingRenderer<AbstractClientPlayer, AvatarRenderState, HumanoidModel<AvatarRenderState>> {
    private final EquipmentLayerRenderer equipment;
    private final ArmorModelSet<WerewolfArmorModel> armor;
    private final WingsLayer<AvatarRenderState, HumanoidModel<AvatarRenderState>> wings;

    public WerewolfEquipmentRenderer(EntityRendererProvider.Context context) {
        // Keep PlayerModel animation hooks out of the equipment renderer.
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.0F, AvatarRenderState::new);
        equipment = context.getEquipmentRenderer();
        armor = ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), WerewolfArmorModel::new);
        wings = new WingsLayer<>(this, context.getModelSet(), equipment);
        addLayer(new HumanoidArmorLayer<>(this, armor, equipment));
        addLayer(wings);
    }

    RenderLayer<AvatarRenderState, WerewolfPlayerModel<AvatarRenderState>> transitionLayer(WerewolfPlayerRenderer renderer) {
        return new RenderLayer<>(renderer) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                               float yaw, float pitch) {
                if (!FormTransitionRender.isTransitionPass(state) || !WerewolfRenderData.get(state).armoredInstinct()
                        || !HWConfig.SHOW_WEREWOLF_EQUIPMENT.get()) return;
                var wolf = getParentModel();
                submitArmor(wolf, state, state.chestEquipment, EquipmentSlot.CHEST, pose, collector, light);
                submitArmor(wolf, state, state.legsEquipment, EquipmentSlot.LEGS, pose, collector, light);
                submitArmor(wolf, state, state.feetEquipment, EquipmentSlot.FEET, pose, collector, light);
                submitArmor(wolf, state, state.headEquipment, EquipmentSlot.HEAD, pose, collector, light);
                Runnable restore = alignTransition(model, wolf);
                pose.pushPose();
                try {
                    model.body.translateAndRotate(pose);
                    wings.submit(pose, collector, light, state, yaw, pitch);
                } finally {
                    pose.popPose();
                    restore.run();
                }
            }
        };
    }

    private void submitArmor(WerewolfPlayerModel<?> wolf, AvatarRenderState state, ItemStack stack, EquipmentSlot slot,
                             PoseStack pose, SubmitNodeCollector collector, int light) {
        if (!HumanoidArmorLayer.shouldRender(stack, slot)) return;
        var template = armor.get(slot);
        Runnable restore = alignTransition(template, wolf);
        ModelPart posed;
        try {
            posed = BlockbenchModel.snapshot(template.root());
        } finally {
            restore.run();
        }
        if (posed == null) return;
        Model<AvatarRenderState> submitted = new Model<>(posed, template.renderType()) {
            // EquipmentLayerRenderer animates its model at draw time. Keep the captured wolf alignment.
            @Override public void setupAnim(AvatarRenderState state) {}
        };
        LayerType type = state.isBaby ? LayerType.HUMANOID_BABY
                : slot == EquipmentSlot.LEGS ? LayerType.HUMANOID_LEGGINGS : LayerType.HUMANOID;
        equipment.renderLayers(type, stack.get(DataComponents.EQUIPPABLE).assetId().orElseThrow(), submitted, state,
                stack, pose, collector, light, state.outlineColor);
    }

    static Runnable alignTransition(HumanoidModel<?> carrier, WerewolfPlayerModel<?> wolf) {
        ModelPart[] parts = {carrier.body, carrier.head, carrier.rightArm, carrier.leftArm, carrier.rightLeg, carrier.leftLeg};
        PartPose[] original = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) original[i] = parts[i].storePose();

        // The flat equipment rig needs each joint with the wolf's parent transforms applied.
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
        // The 26.3 hat is a child of the head, so it inherits the same alignment.
        alignJoint(joints, chest.getChild("head"), carrier.head);
        joints.translate(0, -chest.getInitialPose().y() / 16.0F, 0);
        copyJoint(joints.last().pose(), carrier.body);

        return () -> {
            for (int i = 0; i < parts.length; i++) parts[i].loadPose(original[i]);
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
            net.minecraft.client.renderer.SubmitNodeCollector collector,
            net.minecraft.client.renderer.state.level.CameraRenderState camera) {}
}

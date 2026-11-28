package com.howlingwerewolf.client;

import com.howlingwerewolf.entity.HunterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A long-coated monster hunter on the vanilla humanoid skeleton, so poses, held items and armor work
 * as usual. The upper 64x32 holds the body; the lower half holds the hat, the high collar and the coat tails.
 */
public final class HunterModel<T extends LivingEntity> extends HumanoidModel<T> {
    private static final LayerDefinition FALLBACK_LAYER =
            LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 64);
    private static final ModelPart VANILLA_ROOT = FALLBACK_LAYER.bakeRoot();
    private static final List<String> HUMANOID_PARTS =
            List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    private final ModelPart frontTail;
    private final ModelPart backTail;
    private final List<ModelPart> bodyParts;
    private final List<RestPose> customPoses;
    private float animatedHeadPitch;

    public HunterModel(ModelPart root) {
        super(root);
        frontTail = body.hasChild("front_tail") ? body.getChild("front_tail") : null;
        backTail = body.hasChild("back_tail") ? body.getChild("back_tail") : null;

        List<ModelPart> parts = new ArrayList<>();
        super.bodyParts().forEach(parts::add);
        if (!root.cubes.isEmpty()) parts.add(new ModelPart(root.cubes, Map.of()));
        root.children.forEach((name, part) -> {
            if (!HUMANOID_PARTS.contains(name)) parts.add(part);
        });
        bodyParts = List.copyOf(parts);

        List<RestPose> poses = new ArrayList<>();
        for (String name : HUMANOID_PARTS) {
            ModelPart part = root.getChild(name);
            PartPose vanilla = VANILLA_ROOT.getChild(name).getInitialPose();
            PartPose authored = part.getInitialPose();
            if (authored.x != vanilla.x || authored.y != vanilla.y || authored.z != vanilla.z
                    || authored.xRot != 0.0F || authored.yRot != 0.0F || authored.zRot != 0.0F) {
                poses.add(new RestPose(part, vanilla, authored));
            }
        }
        customPoses = List.copyOf(poses);
    }

    static LayerDefinition fallbackLayer() { return FALLBACK_LAYER; }

    @Override
    protected Iterable<ModelPart> bodyParts() { return bodyParts; }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay,
                               float red, float green, float blue, float alpha) {
        // Match HumanoidModel's baby poses while submitting the imported polygon UVs directly.
        pose.pushPose();
        try {
            if (young) {
                pose.scale(0.75F, 0.75F, 0.75F);
                pose.translate(0.0F, 1.0F, 0.0F);
            }
            for (ModelPart part : headParts()) {
                BlockbenchModel.render(part, pose, buffer, light, overlay, red, green, blue, alpha);
            }
        } finally {
            pose.popPose();
        }
        pose.pushPose();
        try {
            if (young) {
                pose.scale(0.5F, 0.5F, 0.5F);
                pose.translate(0.0F, 1.5F, 0.0F);
            }
            for (ModelPart part : bodyParts()) {
                BlockbenchModel.render(part, pose, buffer, light, overlay, red, green, blue, alpha);
            }
        } finally {
            pose.popPose();
        }
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        rightArmPose = ArmPose.EMPTY;
        leftArmPose = ArmPose.EMPTY;
        if (entity instanceof HunterEntity hunter && hunter.holdsHunterCrossbow()) {
            ArmPose pose = entity.isUsingItem() ? ArmPose.CROSSBOW_CHARGE : ArmPose.CROSSBOW_HOLD;
            if (entity.getMainArm() == HumanoidArm.RIGHT) rightArmPose = pose;
            else leftArmPose = pose;
        }
        for (RestPose pose : customPoses) pose.part().loadPose(pose.vanilla());
        head.xRot = animatedHeadPitch;
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        animatedHeadPitch = head.xRot;
        // The tails follow whichever leg pushes into them: forward swings lift the front, backward the back.
        if (frontTail != null) frontTail.xRot = frontTail.getInitialPose().xRot
                + Math.min(0.0F, Math.min(rightLeg.xRot, leftLeg.xRot));
        if (backTail != null) backTail.xRot = backTail.getInitialPose().xRot
                + Math.max(0.0F, Math.max(rightLeg.xRot, leftLeg.xRot));
        for (RestPose pose : customPoses) pose.apply();
    }

    @Override
    public void copyPropertiesTo(HumanoidModel<T> target) {
        super.copyPropertiesTo(target);
        if (target instanceof HumanoidArmorModel<?>) target.hat.copyFrom(head);
    }

    private record RestPose(ModelPart part, PartPose vanilla, PartPose authored) {
        void apply() {
            part.x += authored.x - vanilla.x;
            part.y += authored.y - vanilla.y;
            part.z += authored.z - vanilla.z;
            if (authored.xRot == 0.0F && authored.yRot == 0.0F && authored.zRot == 0.0F) return;
            // Compose the animated rotation with the Blockbench rest rotation in bone space.
            Matrix3f rotation = new Matrix3f().rotationZYX(part.zRot, part.yRot, part.xRot)
                    .rotateZYX(authored.zRot, authored.yRot, authored.xRot);
            double cosY = Math.hypot(rotation.m00(), rotation.m01());
            part.yRot = (float) Math.atan2(-rotation.m02(), cosY);
            if (cosY > 1.0E-6D) {
                part.xRot = (float) Math.atan2(rotation.m12(), rotation.m22());
                part.zRot = (float) Math.atan2(rotation.m01(), rotation.m00());
            } else {
                part.xRot = 0.0F;
                part.zRot = (float) Math.atan2(-rotation.m10(), rotation.m11());
            }
        }
    }
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.animation.FormTransitionRoute.Pose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Calibrates the transition poses on each baked rig's geometry, then blends from its live pose. */
final class FormTransitionPose {
    private static final float FLOOR = 24 / 16F;
    private static final Map<EntityModel<?>, Rig> RIGS = new WeakHashMap<>();

    static @Nullable Runnable apply(EntityModel<?> model, Pose pose, float weight) {
        if (weight <= 0) return null;
        Rig rig = RIGS.computeIfAbsent(model, FormTransitionPose::rig);
        return rig == null ? null : rig.blend(pose, weight);
    }

    private static @Nullable Rig rig(EntityModel<?> model) {
        return switch (model) {
            case ModernPlayerModel<?> modern -> modern(modern.rig);
            case WerewolfPlayerModel<?> wolf -> {
                ModelPart root = wolf.root(), torso = root.getChild("torso"), chest = torso.getChild("chest");
                yield new Rig(List.of(torso), chest.getChild("head"),
                        straight(root, torso, chest, chest.getChild("right_arm")),
                        straight(root, torso, chest, chest.getChild("left_arm")),
                        straight(root, root.getChild("right_leg")), straight(root, root.getChild("left_leg")), List.of(), false);
            }
            case BeastPlayerModel<?> beast -> {
                ModelPart root = beast.root(), torso = root.getChild("torso");
                yield new Rig(List.of(torso), torso.getChild("head"),
                        hinged(List.of(root, torso), torso.getChild("right_upper_arm"), "right_forearm"),
                        hinged(List.of(root, torso), torso.getChild("left_upper_arm"), "left_forearm"),
                        hinged(List.of(root), root.getChild("right_thigh"), "right_shin"),
                        hinged(List.of(root), root.getChild("left_thigh"), "left_shin"), List.of(), false);
            }
            case QuadrupedWerewolfModel<?> wolf -> {
                ModelPart root = wolf.root(), head = root.getChild("head");
                Limb rightFront = straight(root, root.getChild("right_front_leg"));
                Limb leftFront = straight(root, root.getChild("left_front_leg"));
                yield new Rig(List.of(root.getChild("body"), root.getChild("upper_body"), head, rightFront.joint(), leftFront.joint()),
                        head, rightFront, leftFront, straight(root, root.getChild("right_hind_leg")),
                        straight(root, root.getChild("left_hind_leg")), List.of(), true);
            }
            case HumanoidModel<?> humanoid -> humanoid(humanoid);
            default -> null;
        };
    }

    private static Rig humanoid(HumanoidModel<?> model) {
        List<Copy> clothing = new ArrayList<>();
        clothing.add(new Copy(model.head, model.hat));
        if (model instanceof PlayerModel<?> player) {
            clothing.add(new Copy(player.body, player.jacket));
            clothing.add(new Copy(player.rightArm, player.rightSleeve));
            clothing.add(new Copy(player.leftArm, player.leftSleeve));
            clothing.add(new Copy(player.rightLeg, player.rightPants));
            clothing.add(new Copy(player.leftLeg, player.leftPants));
        }
        return new Rig(List.of(model.body, model.head, model.rightArm, model.leftArm), model.head,
                straight(model.rightArm), straight(model.leftArm), straight(model.rightLeg), straight(model.leftLeg), clothing, false);
    }

    private static Rig modern(BlockbenchModel.Baked model) {
        boolean quadruped = model.bones().containsKey("front_RightLeg");
        Limb rightFront = quadruped ? imported(model, "front_RightLeg", null, "right_foot_lower2")
                : imported(model, "rightArm", "right_forearn", "right_paw");
        Limb leftFront = quadruped ? imported(model, "front_LeftLeg", null, "left_foot_lower2")
                : imported(model, "leftArm", "left_forearn", "left_paw");
        var torso = model.bones().getOrDefault("waist", model.bone("body"));
        return new Rig(List.of(torso), model.bone("head"), rightFront, leftFront,
                imported(model, "rightLeg", "right_leg_lower", "right_foot_lower"),
                imported(model, "leftLeg", "left_leg_lower", "left_foot_lower"), List.of(), quadruped);
    }

    private static Limb imported(BlockbenchModel.Baked model, String joint, @Nullable String hinge, String contact) {
        var jointPath = model.paths().get(joint);
        return new Limb(jointPath, hinge == null ? null : model.bones().get(hinge), model.paths().getOrDefault(contact, jointPath));
    }

    private static Limb straight(ModelPart... path) {
        var parts = List.of(path);
        return new Limb(parts, null, parts);
    }

    private static Limb hinged(List<ModelPart> parents, ModelPart joint, String hingeName) {
        var path = new ArrayList<>(parents);
        path.add(joint);
        ModelPart hinge = joint.getChild(hingeName);
        var contact = new ArrayList<>(path);
        contact.add(hinge);
        return new Limb(path, hinge, contact);
    }

    private record Copy(ModelPart body, ModelPart clothing) {}

    private record Limb(List<ModelPart> path, @Nullable ModelPart hinge, List<ModelPart> contact) {
        ModelPart joint() { return path.getLast(); }
        void bend(float angle) { if (hinge != null) hinge.xRot += angle; }

        Matrix4f parentMatrix() {
            return atParent(path).last().pose();
        }

        Bounds bounds() {
            var bounds = new Bounds();
            contact.getLast().visit(atParent(contact), (matrix, name, index, cube) -> {
                for (var face : cube.polygons) for (var vertex : face.vertices) {
                    bounds.add(matrix.pose().transformPosition(vertex.pos.x / 16, vertex.pos.y / 16, vertex.pos.z / 16, new Vector3f()));
                }
            });
            return bounds;
        }

        void ground(float bottom) {
            if (!Float.isFinite(bottom)) return;
            float drop = FLOOR - bottom;
            Vector3f shift = new Matrix4f(parentMatrix()).invert().transformDirection(0, drop, 0, new Vector3f());
            ModelPart joint = joint();
            joint.setPos(joint.x + shift.x * 16, joint.y + shift.y * 16, joint.z + shift.z * 16);
        }

        void aim(float forwardAngle) {
            ModelPart joint = joint();
            Vector3f jointPosition = parentMatrix().transformPosition(joint.x / 16, joint.y / 16, joint.z / 16, new Vector3f());
            Bounds contact = bounds();
            if (!Float.isFinite(contact.bottom)) return;
            float angle = (float) Math.atan2(contact.centerZ() - jointPosition.z, contact.centerY() - jointPosition.y);
            joint.xRot += Mth.wrapDegrees((forwardAngle - angle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        }
    }

    private static PoseStack atParent(List<ModelPart> path) {
        PoseStack pose = new PoseStack();
        for (int i = 0; i < path.size() - 1; i++) path.get(i).translateAndRotate(pose);
        return pose;
    }

    private static final class Bounds {
        private float top = Float.POSITIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
        private float front = Float.POSITIVE_INFINITY, back = Float.NEGATIVE_INFINITY;

        void add(Vector3f point) {
            top = Math.min(top, point.y);
            bottom = Math.max(bottom, point.y);
            front = Math.min(front, point.z);
            back = Math.max(back, point.z);
        }

        float centerY() { return (top + bottom) * 0.5F; }
        float centerZ() { return (front + back) * 0.5F; }
    }

    private record JointPose(ModelPart part, PartPose pose) {
        JointPose(ModelPart part) { this(part, part.storePose()); }

        void blend(float weight) {
            part.setPos(Mth.lerp(weight, part.x, pose.x), Mth.lerp(weight, part.y, pose.y), Mth.lerp(weight, part.z, pose.z));
            part.setRotation(blendAngle(weight, part.xRot, pose.xRot), blendAngle(weight, part.yRot, pose.yRot),
                    blendAngle(weight, part.zRot, pose.zRot));
        }

        void restore() {
            part.setPos(pose.x, pose.y, pose.z);
            part.setRotation(pose.xRot, pose.yRot, pose.zRot);
        }

        private static float blendAngle(float weight, float start, float end) {
            return start + weight * Mth.wrapDegrees((end - start) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        }
    }

    private static final class Rig {
        private final List<ModelPart> upper;
        private final ModelPart head;
        private final List<Limb> fore;
        private final List<Limb> hind;
        private final List<Copy> clothing;
        private final List<ModelPart> joints;
        private final boolean quadruped;
        private final Map<Pose, List<JointPose>> poses = new EnumMap<>(Pose.class);

        Rig(List<ModelPart> upper, ModelPart head, Limb rightArm, Limb leftArm, Limb rightLeg, Limb leftLeg,
            List<Copy> clothing, boolean quadruped) {
            this.upper = upper;
            this.head = head;
            fore = List.of(rightArm, leftArm);
            hind = List.of(rightLeg, leftLeg);
            this.clothing = clothing;
            this.quadruped = quadruped;
            var affected = new LinkedHashSet<>(upper);
            affected.add(head);
            for (Limb limb : List.of(rightArm, leftArm, rightLeg, leftLeg)) affected.addAll(limb.contact());
            for (Copy copy : clothing) affected.add(copy.clothing());
            joints = List.copyOf(affected);
        }

        @Nullable Runnable blend(Pose pose, float weight) {
            if (quadruped && pose != Pose.REAR) return null;
            List<JointPose> target = poses.computeIfAbsent(pose, this::calibrate);
            var previous = joints.stream().map(JointPose::new).toList();
            for (JointPose joint : target) joint.blend(weight);
            return () -> previous.forEach(JointPose::restore);
        }

        private List<JointPose> calibrate(Pose pose) {
            var previous = joints.stream().map(JointPose::new).toList();
            try {
                // Do not reset ModelPart scale. The baked Modern root carries the model-to-block ratio.
                for (ModelPart joint : joints) new JointPose(joint, joint.getInitialPose()).restore();
                if (pose == Pose.REAR) rear();
                else crouch(pose);
                for (Copy copy : clothing) new JointPose(copy.clothing(), copy.body().storePose()).restore();
                return joints.stream().map(JointPose::new).toList();
            } finally {
                previous.forEach(JointPose::restore);
            }
        }

        private void crouch(Pose pose) {
            float hipY = hipY(), hipZ = hipZ();
            var stance = switch (pose) {
                case CURL -> new Stance(0.30F, 0.38F, -0.53F, 0.38F, 0.04F);
                case BRACE -> new Stance(0.20F, 0.23F, -0.30F, 0.28F, 0.16F);
                case CROUCH -> new Stance(0.52F, 0.60F, -0.38F, 0.40F, 0.10F);
                case PLANT -> new Stance(0.76F, 1.45F, -0.10F, 0.12F, 0.12F);
                case REAR -> throw new IllegalArgumentException("Rearing needs a quadruped");
            };
            if (pose == Pose.PLANT) plant(stance, hipY, hipZ);
            else {
                poseHind(stance.knee());
                poseUpper(stance, hipY, hipZ, stance.lean(), hipY() - hipY);
            }
        }

        private void poseHind(float knee) {
            for (Limb leg : hind) {
                leg.joint().xRot -= knee;
                leg.bend(knee * 1.55F);
                leg.ground(leg.bounds().bottom);
            }
        }

        private void poseUpper(Stance stance, float hipY, float hipZ, float lean, float hipDrop) {
            rotateUpper(hipY, hipZ, lean, hipDrop);
            head.xRot -= lean * 0.79F;
            for (int i = 0; i < fore.size(); i++) {
                Limb arm = fore.get(i);
                arm.bend(stance.elbow());
                arm.joint().zRot += (i == 0 ? 1 : -1) * stance.spread();
                arm.aim(stance.arm());
            }
        }

        private void plant(Stance stance, float hipY, float hipZ) {
            var rest = joints.stream().map(JointPose::new).toList();
            poseHind(stance.knee());
            var grounded = joints.stream().map(JointPose::new).toList();
            float hipDrop = hipY() - hipY;
            float low = 0.35F, high = stance.lean();
            poseUpper(stance, hipY, hipZ, high, hipDrop);
            if (handLevel() < FLOOR - 0.002F) {
                // Short arms can reach the floor with a slightly deeper crouch.
                rest.forEach(JointPose::restore);
                poseHind(stance.knee() + 0.16F);
                grounded = joints.stream().map(JointPose::new).toList();
                hipDrop = hipY() - hipY;
            }
            // Trial poses share the grounded hip position. Only the lean changes the upper body's reach.
            for (int i = 0; i < 14; i++) {
                float lean = (low + high) * 0.5F;
                grounded.forEach(JointPose::restore);
                poseUpper(stance, hipY, hipZ, lean, hipDrop);
                if (handLevel() < FLOOR) low = lean;
                else high = lean;
            }
            grounded.forEach(JointPose::restore);
            poseUpper(stance, hipY, hipZ, (low + high) * 0.5F, hipDrop);
            for (Limb arm : fore) {
                float bottom = arm.bounds().bottom;
                if (Math.abs(FLOOR - bottom) > 0.002F) arm.ground(bottom);
            }
        }

        private float handLevel() {
            return (fore.get(0).bounds().bottom + fore.get(1).bounds().bottom) * 0.5F;
        }

        private void rear() {
            rotateUpper(hipY(), hipZ(), -0.79F, 0);
            head.xRot += 0.49F;
            for (Limb arm : fore) arm.joint().xRot -= 0.30F;
        }

        private void rotateUpper(float hipY, float hipZ, float angle, float drop) {
            float sin = Mth.sin(angle), cos = Mth.cos(angle);
            for (ModelPart joint : upper) {
                float y = joint.y - hipY, z = joint.z - hipZ;
                joint.y = hipY + y * cos - z * sin + drop;
                joint.z = hipZ + y * sin + z * cos;
                joint.xRot += angle;
            }
        }

        private float hipY() { return (hind.get(0).joint().y + hind.get(1).joint().y) * 0.5F; }
        private float hipZ() { return (hind.get(0).joint().z + hind.get(1).joint().z) * 0.5F; }
    }

    private record Stance(float knee, float lean, float arm, float elbow, float spread) {}

    private FormTransitionPose() {}
}

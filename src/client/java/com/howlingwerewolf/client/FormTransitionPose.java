/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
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

    static @Nullable Runnable cinematic(EntityModel<?> model, CinematicTransform movie, float age) {
        Rig rig = RIGS.computeIfAbsent(model, FormTransitionPose::rig);
        return rig == null ? null : rig.perform(movie, age);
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
            var point = new Vector3f();
            contact.getLast().visit(atParent(contact), (matrix, name, index, cube) -> {
                for (var face : cube.polygons) for (var vertex : face.vertices) {
                    bounds.add(matrix.pose().transformPosition(vertex.pos.x / 16, vertex.pos.y / 16, vertex.pos.z / 16, point));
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

        private record Saved(JointPose pose, float x, float y, float z) {
            Saved(ModelPart part) { this(new JointPose(part), part.xScale, part.yScale, part.zScale); }

            void restore() {
                pose.restore();
                ModelPart part = pose.part();
                part.xScale = x;
                part.yScale = y;
                part.zScale = z;
            }
        }

        /** Bend each knee and hock independently, then anchor the loaded foot to the actual baked sole. */
        private void shiftWeight(CinematicTransform movie, float age, float plant) {
            var step = movie.step(age);
            float contact = CinematicTransform.ramp(age, 0, 9) * (1 - CinematicTransform.ramp(age, movie.duration - 9, movie.duration));
            if (contact <= 0) return;
            float before = hipY();
            for (int i = 0; i < hind.size(); i++) {
                var leg = hind.get(i);
                float sign = i == 0 ? 1 : -1;
                float lift = i == 0 ? step.right() : step.left();
                float strain = 0.21F * step.load() + 0.17F * step.recoil();
                float bend = (quadruped ? 0.54F : 1) * (0.49F * lift + strain);
                var thigh = leg.joint();
                thigh.xRot -= bend;
                thigh.zRot += sign * (0.12F * step.stance() + 0.09F * lift) * (1 - 0.57F * plant);
                thigh.yRot += sign * (0.14F * step.stance() + 0.13F * lift);
                leg.bend(bend * 1.63F);
                var toe = leg.contact().getLast();
                if (toe != thigh && toe != leg.hinge()) toe.xRot -= bend * 0.67F;
                thigh.xScale *= 1 + 0.15F * strain + 0.09F * step.stance();
                thigh.zScale *= 1 + 0.17F * step.stance();
                float bottom = leg.bounds().bottom;
                float clearance = (quadruped ? 0.045F : 0.076F) * lift;
                leg.ground(FLOOR + contact * (bottom - FLOOR + clearance));
            }
            float drop = (hipY() - before) * (1 - plant);
            for (ModelPart joint : upper) joint.y += drop;
        }

        private Runnable perform(CinematicTransform movie, float age) {
            var m = movie.motion(age);
            var saved = new ArrayList<Saved>();
            for (ModelPart joint : joints) saved.add(new Saved(joint));
            if (quadruped) {
                float rear = movie.rising() ? CinematicTransform.peak(age, 1, movie.impact * 0.62F, movie.impact)
                        : CinematicTransform.peak(age, movie.handoff + 4, movie.release, movie.duration);
                for (JointPose pose : poses.computeIfAbsent(Pose.REAR, this::calibrate)) pose.blend(rear * 0.64F);
                for (int i = 0; i < 2; i++) {
                    var paw = fore.get(i).joint();
                    paw.xRot += (i == 0 ? 0.44F : -0.28F) * rear;
                }
            } else {
                for (JointPose pose : poses.computeIfAbsent(Pose.CROUCH, this::calibrate)) pose.blend(m.crouch());
                for (JointPose pose : poses.computeIfAbsent(Pose.PLANT, this::calibrate)) pose.blend(m.plant());
            }
            shiftWeight(movie, age, m.plant());

            // Vanilla has separate shoulder/head pivots. Move them around the spine with the jacket.
            float twist = m.twist() * (1 - m.plant()) * (quadruped ? 0.22F : 1);
            for (ModelPart joint : upper) {
                float x = joint.x, z = joint.z;
                joint.x = x * Mth.cos(twist) + z * Mth.sin(twist);
                joint.z = z * Mth.cos(twist) - x * Mth.sin(twist);
                joint.yRot += twist;
            }
            var face = movie.head(age);
            // A vanilla head is a sibling of the jacket. Bind its pivot to the shoulder line
            // even during crouch/attack animations that offset the head and body independently.
            float bind = CinematicTransform.ramp(age, 0, 10)
                    * (1 - CinematicTransform.ramp(age, movie.duration - 10, movie.duration));
            if (!clothing.isEmpty()) {
                var body = upper.getFirst();
                head.setPos(Mth.lerp(bind, head.x, body.x), Mth.lerp(bind, head.y, body.y + 0.42F),
                        Mth.lerp(bind, head.z, body.z - 0.56F * m.plant()));
            } else if (quadruped && upper.size() == 1) {
                // The imported wolf's chest pitches 88 degrees. Its local Y points along the spine.
                head.y += 0.92F * bind;
            }
            head.yRot += face.yaw() - twist * 0.65F;
            head.zRot += face.roll() + twist * 0.69F;
            head.xRot += face.nod() + (quadruped ? 0.47F : 1) * m.pitch();
            head.zScale *= 1 + 0.16F * m.jaw();
            for (int i = 0; !quadruped && i < fore.size(); i++) {
                float sign = i == 0 ? 1 : -1;
                var limb = fore.get(i);
                ModelPart arm = limb.joint();
                float lead = movie.route.from() == WerewolfForm.HUMAN && i == 1 ? 0.38F : 1;
                float free = 1 - m.plant();
                var shoulder = movie.shoulder(age, i == 0);
                arm.y -= shoulder.shrug() * free;
                arm.xRot -= (m.reach() * lead + sign * twist + shoulder.fold()) * free;
                arm.zRot += sign * (m.spread() + shoulder.sweep()) * free;
                arm.yRot += sign * m.reach() * 0.24F * free;
                limb.bend((-m.reach() * 0.34F - shoulder.shrug() * .55F) * free);
                arm.yScale *= 1 + m.stretch() * lead * free;
                arm.xScale *= 1 + (0.66F * m.bulk() + shoulder.flex()) * free;
                arm.zScale *= 1 + 0.48F * m.bulk() * free;
            }
            float emergence = face.muzzle();
            for (String name : List.of("right_ear", "left_ear", "jaw", "snout", "muzzle", "right_head_fur", "left_head_fur")) {
                ModelPart detail = head.children.get(name);
                // The imported rigs hinge the jaw below the muzzle, Classic Beast below the skull.
                if (detail == null && name.equals("jaw") && head.hasChild("muzzle"))
                    detail = head.getChild("muzzle").children.get("jaw");
                if (detail == null) continue;
                saved.add(new Saved(detail));
                if (name.equals("jaw")) detail.xRot += 0.49F * m.jaw() + 0.24F * face.bite();
                else if (name.endsWith("_fur")) {
                    float side = name.startsWith("right") ? 1 : -1;
                    float bristle = face.bristle() + side * 0.25F * face.ear();
                    detail.zRot += side * 0.34F * bristle;
                    detail.yScale *= 1 + bristle * 0.31F;
                    detail.xScale *= 1 + bristle * 0.22F;
                } else if (name.endsWith("_ear")) {
                    detail.xRot += 0.56F * m.plant() - 0.18F * m.jaw();
                    detail.zRot += name.startsWith("right") ? face.ear() : -face.ear();
                    detail.yScale *= 0.38F + 0.62F * emergence;
                } else detail.zScale *= 0.48F + 0.52F * emergence + 0.08F * face.bite();
            }
            ModelPart mane = upper.getFirst().children.get("chest_mane");
            if (mane != null) {
                saved.add(new Saved(mane));
                mane.xScale *= 1 + 0.19F * m.jaw();
                mane.zScale *= 1 + 0.25F * m.jaw();
            }
            for (Copy copy : clothing) copy.clothing().copyFrom(copy.body());
            return () -> saved.forEach(Saved::restore);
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

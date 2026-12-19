/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientCombatAnimator.SampledPose;
import com.howlingwerewolf.client.animation.WerewolfCombatMotion.Pose;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.minecraft.util.Mth.DEG_TO_RAD;

/** Retargets one sampled third-person pose after locomotion, before equipment, eyes and held items. */
final class WerewolfCombatRig {
    private final Pose p;
    private final boolean right;
    private final float side;
    private final float lock;

    static void apply(AbstractClientPlayer player, EntityModel<?> model, SampledPose sampled, float age) {
        var rig = new WerewolfCombatRig(sampled.pose(), sampled.rightPaw());
        if (model instanceof ModernPlayerModel<?> modern) {
            rig.modern(modern);
        } else if (model instanceof BeastPlayerModel<?> beast) {
            rig.beast(beast.root());
        } else if (model instanceof WerewolfPlayerModel<?> wolf) {
            rig.werewolf(wolf.root().getChild("torso"));
            wolf.posedForCombat = true;
        } else if (model instanceof QuadrupedWerewolfModel<?> wolf) {
            rig.wolf(wolf.root());
        } else if (model instanceof PlayerModel<?> skin) {
            if (ClientPouncePose.active(player)) {
                ClientPouncePose.apply(player, age, WerewolfForm.WEREWOLF, skin.body, skin.head,
                        skin.rightArm, skin.leftArm, skin.rightLeg, skin.leftLeg);
                skin.rightPants.copyFrom(skin.rightLeg);
                skin.leftPants.copyFrom(skin.leftLeg);
            }
            rig.overlay(skin);
        }
    }

    private WerewolfCombatRig(Pose pose, boolean right) {
        p = pose;
        this.right = right;
        side = right ? 1 : -1;
        // Remove stride from the striking limb at full extension. Short motions leave
        // locomotion visible, and the recovery gradually hands the limb back to the gait.
        lock = Math.max(p.strike(), Math.min(1, Math.abs(p.reach()) / 55F) * .83F);
    }

    private void werewolf(ModelPart torso) {
        ModelPart chest = torso.getChild("chest");
        torso.yRot -= p.twist() * side * .28F * DEG_TO_RAD;
        spine(chest, 1, .72F, 1);
        ModelPart head = chest.getChild("head");
        gaze(head, null, 1, 1);
        ears(head.getChild("right_ear"), head.getChild("left_ear"));
        arms(chest.getChild("right_arm"), chest.getChild("left_arm"), null, null, 1);
        ModelPart tail = torso.getChild("tail_base");
        tail(tail, tail.getChild("tail_tip"));
    }

    private void beast(ModelPart root) {
        ModelPart chest = root.getChild("torso");
        spine(chest, 1, 1, .45F);
        ModelPart head = chest.getChild("head");
        gaze(head, head.getChild("jaw"), 1, 1);
        ears(head.getChild("right_ear"), head.getChild("left_ear"));
        ModelPart r = chest.getChild("right_upper_arm");
        ModelPart l = chest.getChild("left_upper_arm");
        arms(r, l, r.getChild("right_forearm"), l.getChild("left_forearm"), 1);
        ModelPart tail = root.getChild("tail_base");
        tail(tail, tail.getChild("tail_mid"));
    }

    private void wolf(ModelPart root) {
        // On the classic wolf the neck and legs are siblings of the shoulders.
        ModelPart chest = root.getChild("upper_body");
        spine(chest, .48F, .64F, .55F);
        ModelPart head = root.getChild("head");
        head.z -= p.drive() * .85F;
        head.y += p.pitch() * .065F;
        gaze(head, null, 0, 0);
        ModelPart lead = root.getChild(right ? "right_front_leg" : "left_front_leg");
        lead.z -= p.drive() * .64F * p.strike();
        forepaw(lead, null, null);
        ModelPart tail = root.getChild("tail");
        tail(tail, tail.getChild("real_tail"));
    }

    private void modern(ModernPlayerModel<?> model) {
        var bones = model.rig.bones();
        ModelPart chest = bones.get("body_upper");
        boolean four = bones.containsKey("front_RightLeg");
        float low = model.beastCarriage();
        float pitch = four ? .38F : 1 - .78F * low;
        float turn = four ? .55F : 1 - .76F * low;
        // The imported spines have different bind pitches. Preserve the support leg's
        // world pose when the shoulders move, including the Beast's solved gallop.
        ModelPart support = four ? bones.get(right ? "front_LeftLeg" : "front_RightLeg")
                : bones.get(right ? "leftArm" : "rightArm");
        float plant = four ? 1 : low;
        var before = plant > 0 ? local(chest) : null;
        spine(chest, pitch, turn, (four ? .37F : .55F - .45F * low) / model.rig.scale());
        if (before != null) {
            var compensation = local(chest).invert().mul(before);
            plant(support, compensation, plant);
            ModelPart lead = four ? bones.get(right ? "front_RightLeg" : "front_LeftLeg")
                    : bones.get(right ? "rightArm" : "leftArm");
            plant(lead, compensation, plant * (1 - p.strike()));
        }
        gaze(bones.get("head"), bones.get("jaw"), pitch, turn);
        ears(bones.get("right_ear"), bones.get("left_ear"));
        tail(bones.get("tail"), bones.get("tail_main12"));
        String name = right ? "right" : "left";
        if (four) {
            forepaw(bones.get(right ? "front_RightLeg" : "front_LeftLeg"),
                    bones.get(name + "_foot_upper2"), bones.get(name + "_foot_lower2"));
            return;
        }

        var lead = bones.get(name + "Arm");
        var shoulder = bones.get(name + "ArmRotation");
        var elbow = bones.get(name + "_forearn");
        var paw = bones.get(name + "_paw");
        // The run solver flexes the inner shoulder and levels the wrist. Unwind just
        // the attacking chain as the paw leaves the ground, keeping the other three contacts.
        float lift = low * p.strike();
        if (lift > 0) {
            relax(shoulder, lift);
            relax(paw, lift);
        }
        arms(bones.get("rightArm"), bones.get("leftArm"), bones.get("right_forearn"),
                bones.get("left_forearn"), 1 - low);
        float lean = bones.get("waist").xRot + chest.getInitialPose().xRot + lead.getInitialPose().xRot;
        // Undo forward carriage before the lateral cut, so yaw remains a horizontal
        // sweep even when the Beast's back is almost parallel to the ground.
        if (p.strike() > 0) rotate(lead, new Quaternionf().rotationX(-lean * p.strike()).mul(rotation(lead)));
        elbow.xRot -= elbow.getInitialPose().xRot * p.strike() * .75F;
        float wrist = 1 - low + lift;
        paw.xRot += (.36F * p.elbow() - .18F * p.reach()) * wrist * DEG_TO_RAD;
        paw.zRot += side * (p.roll() * .38F - p.cross() * .17F) * wrist * DEG_TO_RAD;
        model.layElbowFur();
    }

    static void overlayDetails(AbstractClientPlayer player, ModernModelResources.PlayerParts parts, float partial) {
        var sampled = ClientCombatAnimator.sample(player, WerewolfForm.WEREWOLF, partial);
        if (sampled == null) return;
        var rig = new WerewolfCombatRig(sampled.pose(), sampled.rightPaw());
        rig.ears(parts.bones().get("right_ear"), parts.bones().get("left_ear"));
        rig.tail(parts.tail(), parts.tailTip());
    }

    private void overlay(PlayerModel<?> skin) {
        // PlayerModel is flat. Orbit the shoulders about the spine as on the nested rigs.
        float turn = -p.twist() * side * DEG_TO_RAD;
        skin.body.yRot += turn;
        skin.body.xRot += p.pitch() * .46F * DEG_TO_RAD;
        skin.rightArm.x = -5 * Mth.cos(turn);
        skin.leftArm.x = -skin.rightArm.x;
        skin.rightArm.z = 5 * Mth.sin(turn);
        skin.leftArm.z = -skin.rightArm.z;
        skin.head.xRot += p.look() * DEG_TO_RAD;
        skin.head.yRot += p.scan() * side * DEG_TO_RAD;
        arms(skin.rightArm, skin.leftArm, null, null, 1);
        skin.leftArm.yRot += turn;
        skin.rightArm.yRot += turn;
        skin.jacket.copyFrom(skin.body);
        skin.hat.copyFrom(skin.head);
        skin.rightSleeve.copyFrom(skin.rightArm);
        skin.leftSleeve.copyFrom(skin.leftArm);
    }

    private void spine(ModelPart chest, float pitch, float turn, float travel) {
        chest.xRot += p.pitch() * pitch * DEG_TO_RAD;
        chest.yRot -= p.twist() * side * turn * DEG_TO_RAD;
        chest.zRot += p.bank() * side * turn * DEG_TO_RAD;
        chest.z -= p.drive() * travel;
    }

    private void gaze(ModelPart head, @Nullable ModelPart jaw, float pitch, float turn) {
        head.xRot += (p.look() - p.pitch() * pitch * .72F) * DEG_TO_RAD;
        head.yRot += (p.scan() + p.twist() * turn * .74F) * side * DEG_TO_RAD;
        head.zRot -= p.bank() * side * turn * .62F * DEG_TO_RAD;
        if (jaw != null) jaw.xRot += p.jaw() * DEG_TO_RAD;
    }

    private void ears(@Nullable ModelPart r, @Nullable ModelPart l) {
        if (r == null || l == null) return;
        float fold = (.36F * p.jaw() + 12 * p.strike()) * DEG_TO_RAD;
        r.xRot -= fold;
        l.xRot -= fold;
        r.zRot -= Math.max(0, p.scan() * side) * DEG_TO_RAD;
        l.zRot += Math.max(0, -p.scan() * side) * DEG_TO_RAD;
    }

    private void tail(ModelPart base, ModelPart tip) {
        base.yRot += side * (.37F * p.twist() + .43F * p.tail()) * DEG_TO_RAD;
        base.xRot -= p.pitch() * .34F * DEG_TO_RAD;
        tip.yRot += side * p.tail() * .72F * DEG_TO_RAD;
    }

    private void arms(ModelPart r, ModelPart l, @Nullable ModelPart re, @Nullable ModelPart le, float upright) {
        ModelPart lead = right ? r : l, guard = right ? l : r;
        ModelPart elbow = right ? re : le, other = right ? le : re;
        float weight = upright + (1 - upright) * p.strike();
        damp(lead, lock * weight);
        damp(guard, lock * upright * .68F);
        lead.xRot += (p.reach() + (elbow == null ? p.elbow() * .30F : 0)) * weight * DEG_TO_RAD;
        lead.yRot -= p.cross() * side * weight * DEG_TO_RAD;
        lead.zRot += p.roll() * side * weight * DEG_TO_RAD;
        guard.xRot += p.guard() * upright * DEG_TO_RAD;
        guard.zRot -= (Math.abs(p.guard()) * .37F + Math.max(0, p.roll()) * (1 - p.strike()) * .65F)
                * side * upright * DEG_TO_RAD;
        if (elbow != null) {
            damp(elbow, lock * weight);
            elbow.xRot += p.elbow() * weight * DEG_TO_RAD;
        }
        if (other != null) {
            damp(other, lock * upright * .65F);
            other.xRot += Math.min(0, p.guard()) * .45F * upright * DEG_TO_RAD;
        }
    }

    private void forepaw(ModelPart lead, @Nullable ModelPart wrist, @Nullable ModelPart paw) {
        // Keep both front feet grounded during a howl or scent scan.
        float w = p.strike();
        damp(lead, w);
        lead.xRot += p.reach() * w * DEG_TO_RAD;
        lead.yRot -= p.cross() * side * w * DEG_TO_RAD;
        lead.zRot += p.roll() * side * w * DEG_TO_RAD;
        if (wrist != null) wrist.xRot += p.elbow() * w * DEG_TO_RAD;
        if (paw != null) paw.xRot -= p.elbow() * .65F * w * DEG_TO_RAD;
    }

    private static void damp(ModelPart part, float weight) {
        part.xRot = Mth.lerp(weight, part.xRot, part.getInitialPose().xRot);
    }

    private static void plant(ModelPart leg, Matrix4f compensation, float amount) {
        if (amount <= 0) return;
        var target = compensation.mul(local(leg), new Matrix4f());
        var rot = target.getUnnormalizedRotation(new Quaternionf()).normalize();
        leg.setPos(Mth.lerp(amount, leg.x, target.m30()), Mth.lerp(amount, leg.y, target.m31()),
                Mth.lerp(amount, leg.z, target.m32()));
        rotate(leg, rotation(leg).slerp(rot, amount));
    }

    private static Matrix4f local(ModelPart part) {
        return new Matrix4f().translation(part.x, part.y, part.z).rotate(rotation(part));
    }

    private static Quaternionf rotation(ModelPart part) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
    }

    private static void rotate(ModelPart part, Quaternionf q) {
        Vector3f e = q.getEulerAnglesZYX(new Vector3f());
        part.setRotation(e.x, e.y, e.z);
    }

    private static void relax(ModelPart part, float weight) {
        var rest = part.getInitialPose();
        rotate(part, rotation(part).slerp(new Quaternionf().rotationZYX(rest.zRot, rest.yRot, rest.xRot), weight));
    }
}

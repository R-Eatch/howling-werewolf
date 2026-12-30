/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.google.gson.JsonParser;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.client.animation.DynamicAnimationClip;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FormTransitionRoute.Pose;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.howlingwerewolf.client.animation.TransformAnimationStyle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FormTransitionPoseTests {
    public static void run() throws Exception {
        var wide = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        plant("Vanilla wide", wide, wide.body, List.of(wide.rightArm), List.of(wide.leftArm), List.of(wide.rightLeg), List.of(wide.leftLeg));
        var slim = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
        plant("Vanilla slim / Player Overlay", slim, slim.body, List.of(slim.rightArm), List.of(slim.leftArm), List.of(slim.rightLeg), List.of(slim.leftLeg));

        ModelPart wolf = WerewolfPlayerModel.createBodyLayer().bakeRoot();
        var classic = new WerewolfPlayerModel<>(wolf);
        plant("Classic werewolf", classic, wolf.getChild("torso"), path(wolf, "torso", "chest", "right_arm"),
                path(wolf, "torso", "chest", "left_arm"), path(wolf, "right_leg"), path(wolf, "left_leg"));
        classicEquipment(classic, wide);
        ModelPart beast = BeastPlayerModel.createBodyLayer().bakeRoot();
        plant("Classic Beast", new BeastPlayerModel<>(beast), beast.getChild("torso"), path(beast, "torso", "right_upper_arm", "right_forearm"),
                path(beast, "torso", "left_upper_arm", "left_forearm"), path(beast, "right_thigh", "right_shin"),
                path(beast, "left_thigh", "left_shin"));

        for (var form : List.of(WerewolfForm.WEREWOLF, WerewolfForm.BEAST)) {
            var rig = baked(form);
            var model = new ModernPlayerModel<>(form, rig);
            var movie = form == WerewolfForm.BEAST ? CinematicTransform.BREAKOUT : CinematicTransform.AWAKENING;
            var jaw = rig.bone("jaw");
            var fur = rig.bone("right_head_fur");
            float jawPitch = jaw.xRot, furWidth = fur.xScale;
            var undo = Objects.requireNonNull(FormTransitionPose.cinematic(model, movie, movie.release));
            if (jaw.xRot < jawPitch + 0.4F || fur.xScale <= furWidth)
                throw new AssertionError("Muzzle and cheek fur must follow the release on " + form);
            undo.run();
            close(jawPitch, jaw.xRot, "Jaw restored");
            close(furWidth, fur.xScale, "Fur restored");
            plant("Modern " + form, model, rig.bone("waist"), rig.paths().get("right_paw"), rig.paths().get("left_paw"),
                    rig.paths().get("right_foot_lower"), rig.paths().get("left_foot_lower"));
        }
        beastStride();
        shoulderSpread(WerewolfForm.BEAST, List.of(FormTransitionRoute.HUMAN_TO_BEAST, FormTransitionRoute.WEREWOLF_TO_BEAST));
        shoulderSpread(WerewolfForm.WEREWOLF, List.of(FormTransitionRoute.HUMAN_TO_WEREWOLF));
        overlayClawPivots();
        deferredGeometry();

        ModelPart quadruped = QuadrupedWerewolfModel.createBodyLayer().bakeRoot();
        rear("Classic quadruped", new QuadrupedWerewolfModel<>(quadruped),
                path(quadruped, "right_front_leg"), path(quadruped, "right_hind_leg"));
        var rig = baked(WerewolfForm.QUADRUPED);
        rear("Modern quadruped", new ModernPlayerModel<>(WerewolfForm.QUADRUPED, rig),
                rig.paths().get("right_foot_lower2"), rig.paths().get("right_foot_lower"));
    }

    private static void checkHandAndCoat(CinematicTransform movie) {
        var plan = ClientFormPresentation.plan(movie.route, WerewolfModelSet.MODERN, false,
                TransformAnimationStyle.CINEMATIC, (form, overlay) -> null);
        var handoff = plan.createHandoff();
        for (boolean right : new boolean[]{false, true}) {
            float last = 0;
            for (float t = 0; t <= movie.duration; t += .25F) {
                var hand = movie.handFrame(t, right);
                if (!(hand.progress() >= last && hand.progress() <= 1)) throw new AssertionError("Hand reversed " + movie);
                if (movie.changesCoat() && hand.coat() != movie.coat(right ? Part.RIGHT_ARM : Part.LEFT_ARM, t))
                    throw new AssertionError("Hand coat out of sync " + movie);
                if (!movie.low() && !movie.rising() && !hand.switching()
                        && Math.max(hand.humanScale(false), hand.bodyArmScale(false)) < .80F)
                    throw new AssertionError("Missing wrist " + movie + " at " + t);
                last = hand.progress();
            }
            if (Math.abs(1 - last) > 1e-5F) throw new AssertionError("Unfinished hand gesture " + movie);
        }
        if (!movie.changesCoat()) return;
        boolean returning = movie.route.to() == WerewolfForm.HUMAN;
        for (Part part : Part.values()) {
            float last = returning ? 1 : 0;
            for (float t = 0; t <= movie.duration; t += .25F) {
                float coat = movie.coat(part, t);
                if (!(coat >= 0 && coat <= 1) || (returning ? coat > last : coat < last))
                    throw new AssertionError("Fur reversed " + movie + " " + part + " at " + t);
                var frame = new ClientFormPresentation.Frame(plan, true, t, handoff);
                if (coat > 0 && !frame.drawsCustom(returning)) throw new AssertionError("Missing fur pass " + movie);
                if (coat > 0 && coat < 1 && !frame.morphing()) throw new AssertionError("Unbound coat " + movie);
                last = coat;
            }
            if (last != (returning ? 0 : 1)) throw new AssertionError("Unfinished coat " + movie);
        }
    }

    public static void cinematicTimeline() {
        for (var current : net.minecraft.client.CameraType.values()) {
            for (var saved : net.minecraft.client.CameraType.values()) {
                var expected = current == net.minecraft.client.CameraType.THIRD_PERSON_FRONT ? saved : current;
                if (ClientFormPresentation.restoredView(current, saved) != expected)
                    throw new AssertionError("Camera restoration " + current + " " + saved);
            }
        }
        for (var route : FormTransitionRoute.values()) {
            var movie = CinematicTransform.forRoute(route);
            if (movie.route != route || movie.impact >= movie.handoff || movie.handoff >= movie.release
                    || movie.release >= movie.duration) throw new AssertionError("Bad cinematic beats " + route);
            checkHandAndCoat(movie);
            float stride = 0, turn = 0;
            for (float t = 0; t <= movie.duration; t += 0.5F) {
                var feet = movie.step(t);
                if (feet.left() * feet.right() > 0) throw new AssertionError("Both feet off floor " + route);
                stride = Math.max(stride, Math.abs(feet.left() - feet.right()));
                turn = Math.max(turn, Math.abs(movie.head(t).yaw()));
                float scale = movie.match(t, 2, 3, true);
                if (!(scale >= 0.75F && scale <= 1.55F)) throw new AssertionError("Scale " + route);
            }
            if (stride < 0.9F || turn < 0.3F) throw new AssertionError("Static gait or head " + route);
            for (var part : com.howlingwerewolf.client.animation.FormTransitionTiming.Part.values()) {
                float last = 1;
                for (float t = 0; t <= movie.duration; t += 0.25F) {
                    float old = movie.outgoing(part, t);
                    if (!(old >= 0 && old <= last)) throw new AssertionError("Non-monotone handoff");
                    if (t <= movie.impact && old != 1 || t >= movie.release && old != 0)
                        throw new AssertionError("Exchange outside the plant");
                    last = old;
                    var shot = movie.shot(t, true);
                    if (!(shot.focus() > 0.25F && shot.distance() > 1.6F && Math.abs(shot.roll()) <= 4
                            && Math.abs(shot.lens()) <= .14F && Math.abs(shot.forward()) <= .75F
                            && shot.focus() + shot.distance() * Math.sin(Math.toRadians(shot.pitch())) > .13F))
                        throw new AssertionError("Invalid framing " + shot);
                    if (!movie.shot(t, false).equals(movie.shot(0, false))) throw new AssertionError("Reduced motion");
                }
            }
            for (int tick : new int[]{0, movie.duration}) {
                var m = movie.motion(tick);
                if (m.plant() != 0 || m.twist() != 0 || m.stretch() != 0 || m.pitch() != 0 || m.lift() != 0
                        || m.crouch() != 0 || m.reach() != 0 || m.spread() != 0 || m.bulk() != 0 || m.jaw() != 0)
                    throw new AssertionError("Return to live pose " + m);
            }
        }
        for (int reach : new int[]{5, 6, 8}) {
            double previous = 0;
            for (int age = 0; age <= 44; age++) {
                double radius = com.howlingwerewolf.client.vfx.VfxTuning.howlRadius(reach, age);
                if (radius < previous || radius > reach || age >= 14 && radius != reach)
                    throw new AssertionError("Pressure front escaped its hit radius");
                previous = radius;
            }
        }
    }

    private static void classicEquipment(WerewolfPlayerModel<?> wolf, PlayerModel carrier) {
        var root = wolf.root();
        var chest = root.getChild("torso").getChild("chest");
        chest.xRot = 0.08F;
        chest.yRot = -0.17F;
        carrier.body.y = 4.2F;
        carrier.body.xRot = 0.5F;
        carrier.rightLeg.z = 4.0F;
        for (var action : List.of(Pose.CURL, Pose.BRACE, Pose.CROUCH, Pose.PLANT)) {
            Runnable resetWolf = Objects.requireNonNull(FormTransitionPose.apply(wolf, action, 0.8F));
            WerewolfEquipmentRenderer.ArmorPose joints;
            try {
                joints = WerewolfEquipmentRenderer.alignTransition(wolf);
                close(4.2F, carrier.body.y, "Capture leaves the armor torso height alone");
                close(0.5F, carrier.body.xRot, "Capture leaves the armor torso lean alone");
                close(4.0F, carrier.rightLeg.z, "Capture leaves the armor leg offset alone");
                joints.apply(carrier);
                verifyArmorJoint(List.of(carrier.body), path(root, "torso", "chest"), -chest.getInitialPose().y());
                verifyArmorJoint(List.of(carrier.head), path(root, "torso", "chest", "head"), 0);
                verifyArmorJoint(List.of(carrier.head, carrier.hat), path(root, "torso", "chest", "head"), 0);
                verifyArmorJoint(List.of(carrier.rightArm), path(root, "torso", "chest", "right_arm"), 0);
                verifyArmorJoint(List.of(carrier.leftArm), path(root, "torso", "chest", "left_arm"), 0);
                verifyArmorJoint(List.of(carrier.rightLeg), path(root, "right_leg"), 0);
                verifyArmorJoint(List.of(carrier.leftLeg), path(root, "left_leg"), 0);
            } finally {
                resetWolf.run();
            }
            carrier.resetPose();
            joints.apply(carrier);
            close(joints.body().xRot(), carrier.body.xRot, "Deferred armor retains the captured torso tilt");
            close(joints.rightArm().y(), carrier.rightArm.y, "Deferred armor retains the captured shoulder height");
            carrier.body.y = 4.2F;
            carrier.body.xRot = 0.5F;
            carrier.rightLeg.z = 4.0F;
        }
        carrier.resetPose();
    }

    private static void verifyArmorJoint(List<ModelPart> armor, List<ModelPart> bones, float yOffset) {
        PoseStack expected = new PoseStack();
        for (ModelPart bone : bones) bone.translateAndRotate(expected);
        expected.translate(0, yOffset / 16.0F, 0);
        PoseStack actual = new PoseStack();
        for (ModelPart bone : armor) bone.translateAndRotate(actual);
        if (!expected.last().pose().equals(actual.last().pose(), 1e-5F)) {
            throw new AssertionError("Classic armor must use the posed wolf bone's full transform");
        }
    }

    static BlockbenchModel.Baked baked(WerewolfForm form) throws Exception {
        String asset = "/assets/howlingwerewolf/models/entity/modern/" + form.id() + ".bbmodel";
        try (var reader = new InputStreamReader(Objects.requireNonNull(FormTransitionPoseTests.class.getResourceAsStream(asset)),
                StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            return new BlockbenchModel(json).bake(ModernPlayerModel.height(form));
        }
    }

    private static List<ModelPart> path(ModelPart root, String... names) {
        var result = new ArrayList<ModelPart>();
        result.add(root);
        for (String name : names) result.add(result.getLast().getChild(name));
        return result;
    }

    private static void plant(String name, EntityModel<?> model, ModelPart torso, List<ModelPart> rightPalm,
                              List<ModelPart> leftPalm, List<ModelPart> rightFoot, List<ModelPart> leftFoot) {
        var probe = rightPalm.getLast();
        probe.xRot += 0.32F;
        float initialAngle = probe.xRot, initialScale = rightPalm.getFirst().yScale;
        float initialLean = torso.xRot;
        var rig = model instanceof ModernPlayerModel<?> modern ? modern.rig : null;
        float restHipDistance = rig == null ? 0 : waistHipDistance(rig);
        Runnable restore = Objects.requireNonNull(FormTransitionPose.apply(model, Pose.PLANT, 1));
        try {
            float maxFloorError = 0;
            for (var contact : List.of(rightPalm, leftPalm, rightFoot, leftFoot)) {
                float bottom = bounds(contact).max().y;
                close(1.5F, bottom, name + " four contacts share the floor");
                maxFloorError = Math.max(maxFloorError, Math.abs(bottom - 1.5F));
            }
            float palmLead = bounds(rightFoot).min().z - bounds(rightPalm).min().z;
            if (palmLead <= 0.10F) {
                throw new AssertionError(name + " hands must reach in front of the feet");
            }
            System.out.printf("%s PLANT lean %.6f rad, max floor error %.6f blocks, palm lead %.6f blocks%n",
                    name, torso.xRot - initialLean, maxFloorError, palmLead);
            if (rig != null) {
                float hipDistance = waistHipDistance(rig);
                close(restHipDistance, hipDistance, 0.01F, name + " waist stays attached to the hips");
                Bounds waist = bounds(rig.paths().get("body_lower_bone"), false);
                Bounds thigh = bounds(rig.paths().get("right_leg_upper"), false);
                float overlap = Math.min(waist.max().y, thigh.max().y) - Math.max(waist.min().y, thigh.min().y);
                if (!(overlap >= 0.10F)) {
                    throw new AssertionError(name + " waist must overlap the thigh by at least 0.10 blocks, got " + overlap);
                }
                float shoulderShift = Math.max(shoulderShift(rig, "rightArm"), shoulderShift(rig, "leftArm"));
                if (shoulderShift > rig.scale() / 16) {
                    throw new AssertionError(name + " palm correction shifted a shoulder by more than one model pixel");
                }
                System.out.printf("%s waist-to-hip distance %.6f -> %.6f blocks, waist-thigh overlap %.6f blocks,"
                                + " shoulder correction %.6f blocks%n",
                        name, restHipDistance, hipDistance, overlap, shoulderShift);
            }
        } finally {
            restore.run();
        }
        close(initialAngle, probe.xRot, name + " live joint restored");
        close(initialScale, rightPalm.getFirst().yScale, name + " root scale preserved");
        probe.xRot -= 0.32F;
        List<ModelPart> head = switch (model) {
            case ModernPlayerModel<?> modern -> modern.rig.paths().get("head");
            case WerewolfPlayerModel<?> wolf -> path(wolf.root(), "torso", "chest", "head");
            case BeastPlayerModel<?> beast -> path(beast.root(), "torso", "head");
            case PlayerModel human -> List.of(human.head);
            default -> throw new AssertionError(name);
        };
        float maxFace = 0;
        float worstSink = 0, worstAt = 0;
        String worstMovie = "";
        for (var movie : CinematicTransform.values()) {
            var shoulder = rightPalm.getFirst();
            float scale = shoulder.xScale, live = probe.xRot;
            float width = torso.xScale, length = torso.yScale;
            for (float age = 0; age <= movie.duration; age += 0.5F) {
                var undo = Objects.requireNonNull(FormTransitionPose.cinematic(model, movie, age));
                try {
                    maxFace = Math.max(maxFace, bounds(head).max().y);
                    for (var contact : List.of(rightPalm, leftPalm, rightFoot, leftFoot)) {
                        float y = bounds(contact).max().y;
                        if (!Float.isFinite(y)) throw new AssertionError("Non-finite cinematic pose");
                        if ((contact == rightPalm || contact == leftPalm) && y - 1.5F > worstSink) {
                            worstSink = y - 1.5F;
                            worstAt = age;
                            worstMovie = movie.name();
                        }
                        if (age >= 9 && age <= movie.duration - 9 && (contact == rightFoot || contact == leftFoot)) {
                            var step = movie.step(age);
                            float lift = contact == rightFoot ? step.right() : step.left();
                            close(1.5F - 0.076F * lift, y, name + " " + movie + " supporting foot at " + age);
                        }
                        if (age == movie.impact && Math.abs(y - 1.5F) > 0.018F)
                            throw new AssertionError(name + " " + movie + " ground contact " + y);
                    }
                } finally {
                    undo.run();
                }
                close(scale, shoulder.xScale, name + " scale restored");
                close(live, probe.xRot, name + " angle restored");
                close(initialLean, torso.xRot, name + " lean restored");
                close(width, torso.xScale, name + " width restored");
                close(length, torso.yScale, name + " length restored");
            }
        }
        System.out.printf("%s cinematic maximum palm penetration %.5f at %s %.1f, muzzle clearance %.4f%n",
                name, worstSink, worstMovie, worstAt, 1.5F - maxFace);
        if (!(maxFace < 1.5F)) throw new AssertionError("Head clipped the floor " + name);
        if (worstSink > 0.003F) throw new AssertionError("Palm sank below ground " + name);
    }

    private static float waistHipDistance(BlockbenchModel.Baked rig) {
        Vector3f midpoint = pivot(rig, "rightLeg").add(pivot(rig, "leftLeg")).mul(0.5F);
        return pivot(rig, "waist").distance(midpoint);
    }

    private static float shoulderShift(BlockbenchModel.Baked rig, String name) {
        ModelPart shoulder = rig.bone(name);
        var rest = shoulder.getInitialPose();
        return new Vector3f(shoulder.x - rest.x(), shoulder.y - rest.y(), shoulder.z - rest.z()).length() * rig.scale() / 16;
    }

    private static Vector3f pivot(BlockbenchModel.Baked rig, String bone) {
        PoseStack pose = new PoseStack();
        rig.transform(bone, pose);
        return pose.last().pose().getTranslation(new Vector3f());
    }

    private static void beastStride() throws Exception {
        var rig = baked(WerewolfForm.BEAST);
        var rest = bounds(rig.paths().get("right_leg_upper"), false);
        var model = new ModernPlayerModel<>(WerewolfForm.BEAST, rig);
        close(0, rest.min().distance(bounds(rig.paths().get("right_leg_upper"), false).min()),
                "Hip rebase preserves the authored rest geometry");
        float minOverlap = Float.POSITIVE_INFINITY;
        int samples = 0;
        for (int phase = 0; phase < 16; phase++) {
            for (int mode = 0; mode < 4; mode++) {
                for (int step = 0; step <= 5; step++) {
                    model.resetPose();
                    var state = new net.minecraft.client.renderer.entity.state.HumanoidRenderState();
                    state.walkAnimationPos = Mth.TWO_PI * phase / (16 * BeastGait.GALLOP_RATE);
                    state.walkAnimationSpeed = 1;
                    float run = mode < 2 ? step / 5F : 0;
                    float leap = mode == 1 ? 1 : 0;
                    state.isCrouching = mode == 2;
                    float prowl = mode == 2 ? step / 5F : 0;
                    rig.bone("body").xRot = 18 * Mth.DEG_TO_RAD;
                    rig.bone("body").yRot = 0.1F;
                    float swing = Mth.cos(state.walkAnimationPos * 0.58F) * 1.2075F;
                    rig.bone("rightLeg").xRot = swing;
                    rig.bone("leftLeg").xRot = -swing;
                    model.poseBeast(state, mode == 3, run, leap, prowl);
                    close(0, waistHipDistance(rig), "Pelvis stays centered throughout a stride");
                    Bounds pelvis = bounds(rig.paths().get("body_lower_bone"), false);
                    for (String side : List.of("right", "left")) {
                        PoseStack pose = new PoseStack();
                        rig.transform("body", pose);
                        String leg = side + "Leg";
                        float x = rig.bone(leg).getInitialPose().x() - rig.bone("waist").getInitialPose().x();
                        Vector3f socket = pose.last().pose().transformPosition(x / 16, 0, 0, new Vector3f());
                        close(0, pivot(rig, leg).distance(socket), "Thigh follows the rolled hip socket");
                        Bounds thigh = bounds(rig.paths().get(side + "_leg_upper"), false);
                        for (int axis = 0; axis < 3; axis++) {
                            float overlap = Math.min(pelvis.max().get(axis), thigh.max().get(axis))
                                    - Math.max(pelvis.min().get(axis), thigh.min().get(axis));
                            if (!(overlap > 0.01F)) throw new AssertionError(side + " thigh detached at phase " + phase);
                            minOverlap = Math.min(minOverlap, overlap);
                        }
                    }
                    samples++;
                }
            }
        }
        System.out.printf("Beast stride: %d poses, minimum thigh/pelvis bounds overlap %.6f blocks%n", samples, minOverlap);
    }

    private static void shoulderSpread(WerewolfForm form, List<FormTransitionRoute> routes) throws Exception {
        String asset = "/assets/howlingwerewolf/werewolf_animations/dynamic/" + form.id() + ".json";
        DynamicAnimationClip clip;
        try (var reader = new InputStreamReader(Objects.requireNonNull(FormTransitionPoseTests.class.getResourceAsStream(asset)),
                StandardCharsets.UTF_8)) {
            clip = DynamicAnimationClip.parse(JsonParser.parseReader(reader).getAsJsonObject());
        }
        var rig = baked(form);
        var model = new ModernPlayerModel<>(form, rig);
        for (var route : routes) {
            var plan = ClientFormPresentation.plan(route, WerewolfModelSet.MODERN, false,
                    TransformAnimationStyle.DYNAMIC, (target, overlay) -> clip);
            float phase = (1 - plan.motionStartSeconds()) / (clip.lengthSeconds() - plan.motionStartSeconds());
            float age = Mth.lerp(phase, plan.clipStart(), plan.duration());
            if (form == WerewolfForm.WEREWOLF) {
                armHandoff(plan, model);
                legHandoff(plan, model);
            }
            var frame = new ClientFormPresentation.Frame(plan, true, age, plan.createHandoff());
            var restores = new ArrayList<Runnable>();
            FormTransitionRender.applyClip(frame, model, restores);
            try {
                close(1, frame.clipTime(), "Sample the peak arm spread");
                float scale = form == WerewolfForm.BEAST && plan.mode() == ClientFormPresentation.ClipMode.FULL ? 0.5F : 1;
                verifySpreadArm(rig, "rightArm", 1, scale);
                verifySpreadArm(rig, "leftArm", -1, scale);
                Bounds ribs = bounds(rig.paths().get("ribs"), false);
                float ribsMid = (ribs.min().y + ribs.max().y) * 0.5F;
                for (String bone : List.of("rightArmRotation", "leftArmRotation")) {
                    Bounds arm = bounds(rig.paths().get(bone), false);
                    float overlap = Math.min(arm.max().x, ribs.max().x) - Math.max(arm.min().x, ribs.min().x);
                    String label = "Modern " + form + " " + plan.mode() + " " + bone;
                    System.out.printf("%s spread at %.3f s: arm-ribs lateral overlap %.6f blocks,"
                                    + " arm top/bottom %.6f / %.6f, ribs top/mid/bottom %.6f / %.6f / %.6f blocks%n",
                            label, frame.clipTime(), overlap, arm.min().y, arm.max().y, ribs.min().y, ribsMid, ribs.max().y);
                    if (form == WerewolfForm.WEREWOLF) {
                        if (!(overlap >= 0.15F && arm.min().y >= ribs.min().y && arm.max().y <= ribs.max().y)) {
                            throw new AssertionError(label + " upper arm must overlap the ribs and stay within their height");
                        }
                    } else if (!(overlap > 0 && arm.min().y >= ribs.min().y && arm.min().y <= ribsMid)) {
                        throw new AssertionError(label + " shoulder cap must overlap the upper ribs");
                    }
                }
            } finally {
                restores.reversed().forEach(Runnable::run);
            }
            verifySpreadArm(rig, "rightArm", 0, 1);
            verifySpreadArm(rig, "leftArm", 0, 1);
        }
    }

    private static void legHandoff(ClientFormPresentation.TransitionPlan plan, ModernPlayerModel<?> model) {
        var rig = model.rig;
        var handoff = plan.createHandoff();
        float minOverlap = Float.POSITIVE_INFINITY;
        for (float age = 19.5F; age <= plan.duration(); age += 0.5F) {
            var frame = new ClientFormPresentation.Frame(plan, true, age, handoff);
            var restores = new ArrayList<Runnable>();
            FormTransitionRender.applyClip(frame, model, restores);
            try {
                Bounds waist = bounds(rig.paths().get("body_lower_bone"), false);
                for (String side : List.of("right", "left")) {
                    Bounds thigh = bounds(rig.paths().get(side + "_leg_upper"), false);
                    float overlap = Math.min(waist.max().y, thigh.max().y) - Math.max(waist.min().y, thigh.min().y);
                    if (overlap <= 0 || rig.bone(side + "Leg").yScale < 0.649F) {
                        throw new AssertionError(side + " thigh disconnected at tick " + age + ", overlap=" + overlap);
                    }
                    minOverlap = Math.min(minOverlap, overlap);
                }
            } finally {
                restores.reversed().forEach(Runnable::run);
            }
        }
        System.out.printf("Werewolf transformation: minimum waist-thigh overlap %.6f blocks%n", minOverlap);
    }

    private static void armHandoff(ClientFormPresentation.TransitionPlan plan, ModernPlayerModel<?> model) {
        var rig = model.rig;
        for (boolean slim : new boolean[]{false, true}) {
            var human = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim),
                    64, 64).bakeRoot(), slim);
            for (float age = 19.5F; age <= 24.5F; age += 0.5F) {
                var frame = new ClientFormPresentation.Frame(plan, true, age, plan.createHandoff());
                var restores = new ArrayList<Runnable>();
                var wolfPose = new PoseStack();
                wolfPose.translate(0.5, 0.4, -1.3);
                var humanPose = new PoseStack();
                humanPose.translate(0.5, 0.4, -1.3);
                humanPose.scale(0.9375F, 0.9375F, 0.9375F);
                var arms = new FormTransitionRender.ArmHandoff();
                FormTransitionRender.applyClip(frame, model, restores);
                Runnable restore = Objects.requireNonNull(FormTransitionPose.apply(human, Pose.CURL, frame.prepare()));
                try {
                    arms.capture(rig, wolfPose);
                    arms.align(human, humanPose);
                    for (boolean right : new boolean[]{true, false}) {
                        String name = right ? "rightArm" : "leftArm";
                        var arm = right ? human.rightArm : human.leftArm;
                        var sleeve = right ? human.rightSleeve : human.leftSleeve;
                        float scale = rig.bone(name).yScale;
                        if (scale < 0.649F) throw new AssertionError("Human arm faded before the fur covered it");
                        humanPose.pushPose();
                        wolfPose.pushPose();
                        arm.translateAndRotate(humanPose);
                        rig.transform(name + "Rotation", wolfPose);
                        var out = humanPose.last().pose();
                        var in = wolfPose.last().pose();
                        close(0, out.getTranslation(new Vector3f()).distance(in.getTranslation(new Vector3f())),
                                "Shoulders share a pivot through the crossfade");
                        close(0, out.transformDirection(new Vector3f(0, 1, 0)).normalize()
                                .distance(in.transformDirection(new Vector3f(0, 1, 0)).normalize()), "Upper arms agree");
                        // In 26.x the sleeve is a child and inherits the arm transform once.
                        if (arm.getChild(right ? "right_sleeve" : "left_sleeve") != sleeve)
                            throw new AssertionError("Sleeve detached from arm");
                        close(sleeve.getInitialPose().zRot(), sleeve.zRot, "Local sleeve roll");
                        close(sleeve.getInitialPose().z(), sleeve.z, "Local sleeve offset");
                        humanPose.popPose();
                        wolfPose.popPose();
                    }
                } finally {
                    restore.run();
                    restores.reversed().forEach(Runnable::run);
                }
            }
        }
    }

    private static void verifySpreadArm(BlockbenchModel.Baked rig, String name, int side, float scale) {
        ModelPart shoulder = rig.bone(name), arm = rig.bone(name + "Rotation");
        close(shoulder.getInitialPose().yRot() + side * 35 * Mth.DEG_TO_RAD, shoulder.yRot, name + " shoulder yaw");
        close(shoulder.getInitialPose().zRot() + side * 67.5F * Mth.DEG_TO_RAD, shoulder.zRot, name + " shoulder roll");
        close(arm.getInitialPose().yRot(), arm.yRot, name + " outer bone yaw");
        close(arm.getInitialPose().zRot(), arm.zRot, name + " outer bone roll");
        close(scale, shoulder.xScale, name + " shoulder scale");
        close(1, arm.xScale, name + " outer bone scale");
    }

    private static void rear(String name, EntityModel<?> model, List<ModelPart> fore, List<ModelPart> hind) {
        float beforeFore = bounds(fore).max().y, beforeHind = bounds(hind).max().y;
        Runnable restore = Objects.requireNonNull(FormTransitionPose.apply(model, Pose.REAR, 1));
        try {
            close(beforeHind, bounds(hind).max().y, name + " hind paw supports the rise");
            if (bounds(fore).max().y >= beforeFore - 0.10F) throw new AssertionError(name + " forepaw did not lift");
        } finally {
            restore.run();
        }
        close(beforeFore, bounds(fore).max().y, name + " forepaw restored");
        for (var movie : CinematicTransform.values()) {
            if (!movie.low() && !movie.rising()) continue;
            for (int tick = 0; tick <= movie.duration; tick++) {
                var undo = Objects.requireNonNull(FormTransitionPose.cinematic(model, movie, tick));
                try {
                    float y = bounds(hind).max().y;
                    if (tick >= 9 && tick <= movie.duration - 9)
                        close(1.5F - 0.045F * movie.step(tick).right(), y, name + " rear contact at " + tick);
                } finally {
                    undo.run();
                }
                close(beforeFore, bounds(fore).max().y, name + " forepaw after cinematic");
                close(beforeHind, bounds(hind).max().y, name + " hind paw after cinematic");
            }
        }
    }

    private static void overlayClawPivots() throws Exception {
        String asset = "/assets/howlingwerewolf/models/entity/modern/werewolf_player.bbmodel";
        com.google.gson.JsonObject json;
        try (var reader = new InputStreamReader(Objects.requireNonNull(FormTransitionPoseTests.class.getResourceAsStream(asset)),
                StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        var raw = new BlockbenchModel(json).bake(ModernPlayerModel.height(WerewolfForm.WEREWOLF));
        for (String arm : List.of("rightArm", "leftArm")) {
            ModelPart part = raw.bone(arm);
            part.setInitialPose(net.minecraft.client.model.geom.PartPose.ZERO);
            part.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
        }
        var prepared = ModernModelResources.preparePlayerParts(new BlockbenchModel(json));
        for (var entry : List.of(java.util.Map.entry("rightArm", "bone"), java.util.Map.entry("leftArm", "bone2"))) {
            String armName = entry.getKey(), clawName = entry.getValue();
            Bounds original = bounds(List.of(raw.bone(armName), raw.bone(clawName)), false);
            ModelPart arm = armName.equals("rightArm") ? prepared.rightArm() : prepared.leftArm();
            ModelPart claw = prepared.bones().get(clawName);
            Bounds rest = bounds(List.of(arm, claw), false);
            close(original.min().x, rest.min().x, 1e-4F, clawName + " rest minX preserved");
            close(original.min().y, rest.min().y, 1e-4F, clawName + " rest minY preserved");
            close(original.max().y, rest.max().y, 1e-4F, clawName + " rest maxY preserved");
            close(original.min().z, rest.min().z, 1e-4F, clawName + " rest minZ preserved");

            float restTopY = rest.min().y;
            float restCenterX = (rest.min().x + rest.max().x) * 0.5F;
            float restCenterZ = (rest.min().z + rest.max().z) * 0.5F;
            claw.xScale = claw.yScale = claw.zScale = 0.25F;
            Bounds scaled = bounds(List.of(arm, claw), false);
            close(restTopY, scaled.min().y, 0.002F, clawName + " knuckle stays anchored while scaling");
            close(restCenterX, (scaled.min().x + scaled.max().x) * 0.5F, 0.002F, clawName + " X stays anchored while scaling");
            close(restCenterZ, (scaled.min().z + scaled.max().z) * 0.5F, 0.002F, clawName + " Z stays anchored while scaling");

            claw.xScale = claw.yScale = claw.zScale = 1.0F;
            claw.zRot = 30.0F * Mth.DEG_TO_RAD;
            Bounds rotated = bounds(List.of(arm, claw), false);
            float drift = Math.abs(rotated.min().y - restTopY);
            if (drift > 0.05F) {
                throw new AssertionError(clawName + " rotated away from hand by " + drift + " blocks");
            }
            prepared.resetPose();
        }
    }

    private static void deferredGeometry() throws Exception {
        var rig = baked(WerewolfForm.WEREWOLF);
        var cube = rig.bone("ribs").children.values().stream().flatMap(part -> part.cubes.stream()).findFirst().orElseThrow();
        ModelPart drawn = new ModelPart(List.of(cube), Map.of());
        ModelPart hidden = new ModelPart(List.of(cube), Map.of());
        ModelPart root = new ModelPart(List.of(), Map.of("right_arm", drawn, "left_arm", hidden));
        root.x = 3.0F;
        root.yRot = 0.6F;
        root.zScale = 0.8F;
        drawn.y = 2.0F;
        drawn.xScale = 0.45F;
        hidden.yScale = 0;
        int color = FormTransitionRender.withOpacity(-1, 0.5F);
        var geometry = Objects.requireNonNull(FormTransitionRender.capturePart(root, 0, 0, color));
        PoseStack submitted = new PoseStack();
        submitted.translate(0.25F, 0.5F, -0.2F);
        PoseStack expected = new PoseStack();
        expected.last().set(submitted.last());
        root.translateAndRotate(expected);
        drawn.translateAndRotate(expected);
        var vertex = cube.polygons[0].vertices()[0];
        Vector3f position = expected.last().pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), new Vector3f());

        // Simulate restoring the rig and setting it up for another pass before the collector draws.
        root.resetPose();
        drawn.resetPose();
        drawn.visible = false;
        hidden.yScale = 1;
        var output = new CapturedVertex();
        geometry.render(submitted.last(), output);
        if (output.count != cube.polygons.length * 4) {
            throw new AssertionError("Deferred geometry must omit the part with zero scale at submission");
        }
        close(0, position.distance(output.first), "Deferred geometry retains submitted transforms");
        close(vertex.u(), output.u, "Deferred geometry retains authored U");
        close(vertex.v(), output.v, "Deferred geometry retains authored V");
        if (output.color != color) throw new AssertionError("Deferred geometry must retain part opacity");
        System.out.println("Deferred model snapshot retained pose, authored UVs, alpha, and zero-scale filtering");
    }

    private static final class CapturedVertex implements VertexConsumer {
        private Vector3f first;
        private float u, v;
        private int color, count;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (++count == 1) first = new Vector3f(x, y, z);
            return this;
        }

        @Override public VertexConsumer setColor(int color) {
            if (count == 1) this.color = color;
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) {
            if (count == 1) {
                this.u = u;
                this.v = v;
            }
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float value) { return this; }
    }

    private record Bounds(Vector3f min, Vector3f max) {}

    private static Bounds bounds(List<ModelPart> path) {
        return bounds(path, true);
    }

    private static Bounds bounds(List<ModelPart> path, boolean includeChildBones) {
        PoseStack pose = new PoseStack();
        for (int i = 0; i < path.size() - 1; i++) path.get(i).translateAndRotate(pose);
        var min = new Vector3f(Float.POSITIVE_INFINITY);
        var max = new Vector3f(Float.NEGATIVE_INFINITY);
        path.getLast().visit(pose, (transform, name, index, cube) -> {
            // The importer represents rotated meshes as individual cube children.
            if (!includeChildBones && !name.isEmpty() && (!name.startsWith("/cube_") || name.indexOf('/', 1) >= 0)) return;
            for (var face : cube.polygons) for (var vertex : face.vertices()) {
                Vector3f point = transform.pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), new Vector3f());
                min.min(point);
                max.max(point);
            }
        });
        return new Bounds(min, max);
    }

    private static void close(float expected, float actual, String label) {
        close(expected, actual, 0.003F, label);
    }

    private static void close(float expected, float actual, float tolerance, String label) {
        if (!Float.isFinite(expected) || !Float.isFinite(actual) || Math.abs(expected - actual) > tolerance) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
    }

    private FormTransitionPoseTests() {}
}

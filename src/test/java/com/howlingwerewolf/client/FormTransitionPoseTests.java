/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.google.gson.JsonParser;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FormTransitionRoute.Pose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class FormTransitionPoseTests {
    public static void run() throws Exception {
        var wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        plant("Vanilla wide", wide, List.of(wide.rightArm), List.of(wide.leftArm), List.of(wide.rightLeg), List.of(wide.leftLeg));
        var slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
        plant("Vanilla slim / Player Overlay", slim, List.of(slim.rightArm), List.of(slim.leftArm), List.of(slim.rightLeg), List.of(slim.leftLeg));

        ModelPart wolf = WerewolfPlayerModel.createBodyLayer().bakeRoot();
        plant("Classic werewolf", new WerewolfPlayerModel<>(wolf), path(wolf, "torso", "chest", "right_arm"),
                path(wolf, "torso", "chest", "left_arm"), path(wolf, "right_leg"), path(wolf, "left_leg"));
        ModelPart beast = BeastPlayerModel.createBodyLayer().bakeRoot();
        plant("Classic Beast", new BeastPlayerModel<>(beast), path(beast, "torso", "right_upper_arm", "right_forearm"),
                path(beast, "torso", "left_upper_arm", "left_forearm"), path(beast, "right_thigh", "right_shin"),
                path(beast, "left_thigh", "left_shin"));

        for (var form : List.of(WerewolfForm.WEREWOLF, WerewolfForm.BEAST)) {
            var rig = baked(form);
            var model = new ModernPlayerModel<>(form, rig);
            plant("Modern " + form, model, rig.paths().get("right_paw"), rig.paths().get("left_paw"),
                    rig.paths().get("right_foot_lower"), rig.paths().get("left_foot_lower"));
        }

        ModelPart quadruped = QuadrupedWerewolfModel.createBodyLayer().bakeRoot();
        rear("Classic quadruped", new QuadrupedWerewolfModel<>(quadruped),
                path(quadruped, "right_front_leg"), path(quadruped, "right_hind_leg"));
        var rig = baked(WerewolfForm.QUADRUPED);
        rear("Modern quadruped", new ModernPlayerModel<>(WerewolfForm.QUADRUPED, rig),
                rig.paths().get("right_foot_lower2"), rig.paths().get("right_foot_lower"));
    }

    private static BlockbenchModel.Baked baked(WerewolfForm form) throws Exception {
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

    private static void plant(String name, EntityModel<?> model, List<ModelPart> rightPalm, List<ModelPart> leftPalm,
                              List<ModelPart> rightFoot, List<ModelPart> leftFoot) {
        var probe = rightPalm.getLast();
        probe.xRot += 0.32F;
        float initialAngle = probe.xRot, initialScale = rightPalm.getFirst().yScale;
        Runnable restore = Objects.requireNonNull(FormTransitionPose.apply(model, Pose.PLANT, 1));
        try {
            for (var contact : List.of(rightPalm, leftPalm, rightFoot, leftFoot)) {
                close(1.5F, bounds(contact)[0], name + " four contacts share the floor");
            }
            if (bounds(rightPalm)[1] >= bounds(rightFoot)[1] - 0.10F) {
                throw new AssertionError(name + " hands must reach in front of the feet");
            }
        } finally {
            restore.run();
        }
        close(initialAngle, probe.xRot, name + " live joint restored");
        close(initialScale, rightPalm.getFirst().yScale, name + " root scale preserved");
        probe.xRot -= 0.32F;
    }

    private static void rear(String name, EntityModel<?> model, List<ModelPart> fore, List<ModelPart> hind) {
        float beforeFore = bounds(fore)[0], beforeHind = bounds(hind)[0];
        Runnable restore = Objects.requireNonNull(FormTransitionPose.apply(model, Pose.REAR, 1));
        try {
            close(beforeHind, bounds(hind)[0], name + " hind paw supports the rise");
            if (bounds(fore)[0] >= beforeFore - 0.10F) throw new AssertionError(name + " forepaw did not lift");
        } finally {
            restore.run();
        }
        close(beforeFore, bounds(fore)[0], name + " forepaw restored");
    }

    private static float[] bounds(List<ModelPart> path) {
        PoseStack pose = new PoseStack();
        for (int i = 0; i < path.size() - 1; i++) path.get(i).translateAndRotate(pose);
        float[] extent = {Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY};
        path.getLast().visit(pose, (transform, name, index, cube) -> {
            for (var face : cube.polygons) for (var vertex : face.vertices) {
                Vector3f point = transform.pose().transformPosition(vertex.pos.x / 16, vertex.pos.y / 16, vertex.pos.z / 16, new Vector3f());
                extent[0] = Math.max(extent[0], point.y);
                extent[1] = Math.min(extent[1], point.z);
            }
        });
        return extent;
    }

    private static void close(float expected, float actual, String label) {
        if (!Float.isFinite(actual) || Math.abs(expected - actual) > 0.003F) {
            throw new AssertionError(label + " expected " + expected + " but got " + actual);
        }
    }

    private FormTransitionPoseTests() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Temporary fur and curved claws mapped to the arm and claw regions of the selected coat atlas. */
public final class FirstPersonFurMesh {
    private static final int BAND_COUNT = 3;
    private static final int TUFT_COUNT = 7;
    private static final int CLAW_COUNT = 4;
    private static final Map<Shape, FirstPersonFurMesh> MESHES = new HashMap<>();

    private record Shape(WerewolfModelSet model, WerewolfForm form, boolean slim, boolean right) {}

    private record Atlas(int size, int coatU, int coatV, int clawU, int clawV) {
        static Atlas forShape(Shape shape) {
            if (shape.model() == WerewolfModelSet.MODERN) {
                return switch (shape.form()) {
                    case BEAST -> new Atlas(256, 0, 112, 76, 97);
                    case QUADRUPED -> new Atlas(128, 24, 50, 64, 12);
                    default -> new Atlas(128, 0, 76, 37, 113);
                };
            }
            return switch (shape.form()) {
                case BEAST -> new Atlas(128, shape.right() ? 0 : 46, 60, shape.right() ? 27 : 73, 67);
                case QUADRUPED -> new Atlas(128, 0, 16, 4, 20);
                default -> new Atlas(128, shape.right() ? 0 : 18, 48, shape.right() ? 4 : 22, 56);
            };
        }
    }

    private final ModelPart[] bands = new ModelPart[BAND_COUNT];
    private final ModelPart[] tufts = new ModelPart[TUFT_COUNT];
    private final ModelPart[] claws = new ModelPart[CLAW_COUNT];

    private FirstPersonFurMesh(Shape shape) {
        Atlas atlas = Atlas.forShape(shape);
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        float width = shape.slim() ? 3 : 4;
        float side = shape.right() ? -1 : 1;
        float center = side * (shape.slim() ? 0.5F : 1);
        for (int index = 0; index < BAND_COUNT; index++) {
            float inflation = 0.35F + 0.15F * index;
            root.addOrReplaceChild("band" + index, CubeListBuilder.create().texOffs(atlas.coatU(), atlas.coatV() + 3 * index)
                            .addBox(-width / 2, 0, -2, width, 4, 4, new CubeDeformation(inflation, 0, inflation)),
                    PartPose.offset(center, -2 + 4 * index, 0));
        }
        for (int index = 0; index < TUFT_COUNT; index++) {
            float along = -0.15F + 1.58F * index;
            float across = index % 2 == 0 ? side * (width * 0.42F) : -side * width * 0.27F;
            float length = index < 3 ? 1.5F : 2.0F;
            root.addOrReplaceChild("tuft" + index, CubeListBuilder.create().texOffs(atlas.coatU() + 4, atlas.coatV() + 5)
                            .addBox(-0.36F, -0.15F, -length, 0.72F, 0.94F, length)
                            .addBox(-0.17F, 0.15F, -length - 0.55F, 0.34F, 0.45F, 0.65F),
                    PartPose.offsetAndRotation(center + across, along, -2.21F,
                            0.46F + 0.06F * (index % 3), -across * 0.28F, side * 0.12F));
        }
        for (int index = 0; index < CLAW_COUNT; index++) {
            float spread = index - 1.5F;
            float length = 2.7F - 0.3F * Math.abs(spread);
            var blade = root.addOrReplaceChild("claw" + index,
                    CubeListBuilder.create().texOffs(atlas.clawU(), atlas.clawV())
                            .addBox(-0.29F, 0, -0.23F, 0.58F, length, 0.46F),
                    PartPose.offsetAndRotation(center + spread * width * 0.22F, 9.5F, -1.62F,
                            -0.14F, 0, -spread * 0.11F));
            blade.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(atlas.clawU(), atlas.clawV())
                            .addBox(-0.18F, -0.2F, -0.14F, 0.36F, 1.2F, 0.28F),
                    PartPose.offsetAndRotation(0, length, 0, 0.59F, 0, 0));
        }
        ModelPart baked = LayerDefinition.create(mesh, atlas.size(), atlas.size()).bakeRoot();
        for (int i = 0; i < bands.length; i++) bands[i] = baked.getChild("band" + i);
        for (int i = 0; i < tufts.length; i++) tufts[i] = baked.getChild("tuft" + i);
        for (int i = 0; i < claws.length; i++) claws[i] = baked.getChild("claw" + i);
    }

    /** Third-person growth advances from the leading wrist up the arm, independent of Dynamic playback. */
    public static void grow(PoseStack pose, VertexConsumer coat, int light, WerewolfModelSet model,
                            boolean slim, boolean right, float age, PlayerModel<?> human, float plant, float arm, float leg) {
        if (arm > 0) {
            pose.pushPose();
            try {
                (right ? human.rightArm : human.leftArm).translateAndRotate(pose);
                growLimb(pose, coat, light, model, slim, right, age, arm, false, plant);
            } finally {
                pose.popPose();
            }
        }
        if (leg > 0 && age > 12) {
            pose.pushPose();
            try {
                (right ? human.rightLeg : human.leftLeg).translateAndRotate(pose);
                // Move the wide arm mesh's offset shoulder to the center of the calf.
                pose.translate((right ? 1 : -1) / 16F, 2 / 16F, 0);
                growLimb(pose, coat, light, model, false, right, age - 3, leg, true, 0);
            } finally {
                pose.popPose();
            }
        }
    }

    private static void growLimb(PoseStack pose, VertexConsumer coat, int light, WerewolfModelSet model,
                                 boolean slim, boolean right, float age, float opacity, boolean calf, float plant) {
        var shape = new Shape(model, WerewolfForm.WEREWOLF, slim, right);
        var mesh = MESHES.computeIfAbsent(shape, FirstPersonFurMesh::new);
        float tick = right ? age : age - 7;
        for (int i = 0; i < BAND_COUNT; i++) {
            float length = FormTransitionRoute.smooth((tick - 9 - (2 - i) * 6) / 9);
            if (length <= 0) continue;
            pose.pushPose();
            pose.translate(0, (1 - length) * 0.25F, 0);
            drawPart(mesh.bands[i], pose, coat, light, 1, length, 1, 0, opacity);
            pose.popPose();
        }
        for (int i = 0; i < TUFT_COUNT; i++) {
            float bristle = FormTransitionRoute.smooth((tick - 27 + 2 * i) / 7);
            drawPart(mesh.tufts[i], pose, coat, light, bristle, bristle, bristle * 1.3F, 0, opacity);
        }
        if (calf) return;
        for (int i = 0; i < CLAW_COUNT; i++) {
            float blade = FormTransitionRoute.smooth((tick - 12 - i) / 10);
            // Splay the fingertips forward as the palms bear weight instead of driving them into the floor.
            drawPart(mesh.claws[i], pose, coat, light, blade, blade * (1.16F - 0.44F * plant), blade,
                    0.44F * blade - 1.86F * plant, opacity);
        }
    }

    static void draw(PoseStack pose, VertexConsumer coat, int light, FirstPersonTransformAnimator.Frame frame,
                     WerewolfModelSet model, boolean slim, boolean right) {
        var shape = new Shape(model, frame.coatForm(), slim, right);
        var mesh = MESHES.computeIfAbsent(shape, FirstPersonFurMesh::new);
        float fur = frame.furHandoff();
        for (int i = 0; i < mesh.bands.length; i++) {
            float growth = frame.band(i);
            float volume = Mth.lerp(growth, 0.86F, 1) + 0.04F * frame.bandBounce(i);
            drawPart(mesh.bands[i], pose, coat, light, volume * fur, growth * fur, volume * fur, 0);
        }
        for (int i = 0; i < mesh.tufts.length; i++) {
            int band = i * BAND_COUNT / TUFT_COUNT;
            float volume = (frame.band(band) + 0.15F * frame.bandBounce(band)) * fur;
            drawPart(mesh.tufts[i], pose, coat, light, volume, volume, volume, 0);
        }
        float length = frame.clawLength();
        float width = Math.min(length * 2, 1);
        float curl = 0.47F * FirstPersonTransformAnimator.smooth(0.45F, 0.87F, frame.growth());
        for (var claw : mesh.claws) drawPart(claw, pose, coat, light, width, length, width, curl);
    }

    private static void drawPart(ModelPart part, PoseStack pose, VertexConsumer coat, int light,
                                 float x, float y, float z, float pitch) {
        drawPart(part, pose, coat, light, x, y, z, pitch, 1);
    }

    private static void drawPart(ModelPart part, PoseStack pose, VertexConsumer coat, int light,
                                 float x, float y, float z, float pitch, float opacity) {
        part.resetPose();
        part.xScale = x;
        part.yScale = y;
        part.zScale = z;
        part.xRot += pitch;
        if (FirstPersonTransformAnimator.validScale(part)) part.render(pose, coat, light,
                OverlayTexture.NO_OVERLAY, 0xFFFFFF | (Math.round(255 * opacity) << 24));
    }
}

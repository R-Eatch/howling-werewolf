/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientFormPresentation.ClipMode;
import com.howlingwerewolf.client.ClientFormPresentation.Frame;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Coordinates the two submissions for one extracted avatar and restores their temporary model poses. */
public final class FormTransitionRender {
    private static final ThreadLocal<Pass> CURRENT = new ThreadLocal<>();
    private static final Part[] PARTS = Part.values();
    private static final float FEET_ORIGIN = 1.501F;

    private static final class Pass {
        final Object renderer;
        final AvatarRenderState state;
        final Frame frame;
        final boolean outgoing;
        final List<Runnable> restores = new ArrayList<>();
        boolean posed;

        Pass(Object renderer, AvatarRenderState state, Frame frame, boolean outgoing) {
            this.renderer = renderer;
            this.state = state;
            this.frame = frame;
            this.outgoing = outgoing;
        }

        boolean ownsEquipment() { return frame.sharedBody() || outgoing != frame.targetEquipment(); }
        boolean ownsHands() { return frame.sharedBody() || outgoing != frame.targetHands(); }
        boolean ownsHead() { return frame.sharedBody() || outgoing == (frame.outgoing(Part.HEAD) > 0.5F); }

        float opacity(Part part) {
            if (frame.sharedBody()) return 1;
            if (!outgoing && frame.authoredBody()) return frame.clipStarted() ? 1 : 0;
            float old = frame.outgoing(part);
            return outgoing ? old : 1 - old;
        }
    }

    static @Nullable Frame frame(AvatarRenderState state) {
        return WerewolfRenderData.get(state).transition();
    }

    static void withPass(Object renderer, AvatarRenderState state, Frame frame, boolean outgoing, Runnable submit) {
        Pass previous = CURRENT.get();
        Pass pass = new Pass(renderer, state, frame, outgoing);
        CURRENT.set(pass);
        try {
            submit.run();
        } finally {
            try {
                pass.restores.reversed().forEach(Runnable::run);
            } finally {
                if (previous == null) CURRENT.remove();
                else CURRENT.set(previous);
            }
        }
    }

    private static @Nullable Pass pass(Object renderer, Object state) {
        Pass pass = CURRENT.get();
        return pass != null && pass.renderer == renderer && pass.state == state ? pass : null;
    }

    static boolean isTransitionPass(EntityRenderState state) {
        Pass pass = CURRENT.get();
        return pass != null && pass.state == state;
    }

    public static boolean drawsName(Object renderer, EntityRenderState state) {
        Pass pass = pass(renderer, state);
        return pass == null || pass.ownsHead();
    }

    public static boolean drawsLayer(Object renderer, EntityRenderState state, RenderLayer<?, ?> layer) {
        Pass pass = pass(renderer, state);
        if (pass == null) return true;
        // The old eyes, armour and held items follow only one skeleton and would float off the blended body.
        if (pass.frame.blendingSkeletons()) return false;
        if (layer instanceof ModernPlayerOverlayLayer) return true;
        if (layer instanceof ItemInHandLayer<?, ?> || layer instanceof WerewolfHeldItemLayer<?>) return pass.ownsHands();
        return layer instanceof WerewolfEyeGlowLayer<?, ?> ? pass.ownsHead() : pass.ownsEquipment();
    }

    public static void poseLayers(Object renderer, EntityRenderState state, EntityModel<?> model,
                                  PoseStack pose, Runnable setup) {
        Pass pass = pass(renderer, state);
        if (pass == null) setup.run();
        else prepareModel(pass, model, pose, setup);
    }

    private static void prepareModel(Pass pass, EntityModel<?> model, PoseStack pose, Runnable setup) {
        if (pass.posed) return;
        setup.run();
        pass.posed = true;
        Frame frame = pass.frame;
        var movie = frame.plan().cinematic();
        if (movie != null) {
            var restore = FormTransitionPose.cinematic(model, movie, frame.age());
            if (restore != null) pass.restores.add(restore);
            var motion = movie.motion(frame.age());
            float match = movie.match(frame.age(), height(frame, frame.from()), height(frame, frame.to()), pass.outgoing);
            scaleAtFeet(pose, match * (1 + motion.bulk()), match * (1 + motion.lift()));
            return;
        }
        if (!pass.outgoing && frame.authoredBody() && model instanceof ModernPlayerModel<?> modern) {
            if (frame.clipStarted()) {
                applyClip(frame, modern, pass.restores);
                if (frame.route() == FormTransitionRoute.HUMAN_TO_WEREWOLF)
                    WerewolfRenderData.get(pass.state).arms().capture(modern.rig, pose);
            }
            return;
        }

        boolean source = pass.outgoing || frame.sharedBody();
        float weight = source ? frame.prepare() : frame.recover();
        if (frame.sharedBody()) weight *= frame.recover();
        var action = source ? frame.route().sourcePose() : frame.route().targetPose();
        Runnable restorePose = FormTransitionPose.apply(model, action, weight);
        if (restorePose != null) {
            pass.restores.add(restorePose);
            if (pass.outgoing && frame.route() == FormTransitionRoute.HUMAN_TO_WEREWOLF
                    && frame.authoredBody() && model instanceof HumanoidModel<?> human) {
                WerewolfRenderData.get(pass.state).arms().align(human, pose);
            }
        }
        if (!source && frame.plan().mode() == ClipMode.MOTION && model instanceof ModernPlayerModel<?> modern) {
            applyClip(frame, modern, pass.restores);
        }

        if (pass.outgoing && frame.route().matchesStandingHeight()) {
            float scale = Mth.lerp(weight, 1F, height(frame, frame.to()) / height(frame, frame.from()));
            scaleAtFeet(pose, scale, scale);
        } else if (!source && frame.to() == WerewolfForm.QUADRUPED) {
            scaleAtFeet(pose, 1 + 0.035F * weight, 1 - 0.07F * weight);
        } else if (!source && frame.clip() == null) {
            float spring = 0.12F * weight * (1 - weight);
            scaleAtFeet(pose, 1 - spring * 0.5F, 1 + spring);
        }
    }

    static final class ArmHandoff {
        private record Target(Matrix4f transform, float weight) {}
        private Target right, left;

        void capture(BlockbenchModel.Baked rig, PoseStack pose) {
            right = target(rig, pose, "rightArm");
            left = target(rig, pose, "leftArm");
        }

        private static @Nullable Target target(BlockbenchModel.Baked rig, PoseStack pose, String shoulder) {
            String upper = shoulder + "Rotation";
            if (!rig.drawable(upper)) return null;
            float scale = rig.bone(shoulder).yScale;
            pose.pushPose();
            try {
                rig.transform(upper, pose);
                return new Target(new Matrix4f(pose.last().pose()), FormTransitionRoute.smooth(scale / 0.65F));
            } finally {
                pose.popPose();
            }
        }

        void align(HumanoidModel<?> human, PoseStack pose) {
            if (right == null && left == null) return;
            Matrix4f inverse = new Matrix4f(pose.last().pose()).invert();
            align(human.rightArm, right, inverse);
            align(human.leftArm, left, inverse);
        }

        private static void align(ModelPart arm, @Nullable Target target, Matrix4f inverse) {
            if (target == null) return;
            var local = inverse.mul(target.transform(), new Matrix4f());
            var position = local.getTranslation(new Vector3f()).mul(16);
            var rotation = local.getUnnormalizedRotation(new Quaternionf()).normalize();
            var blended = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot)
                    .slerp(rotation, target.weight()).normalize();
            var euler = new Matrix3f().rotation(blended).getEulerAnglesZYX(new Vector3f());
            arm.setPos(Mth.lerp(target.weight(), arm.x, position.x), Mth.lerp(target.weight(), arm.y, position.y),
                    Mth.lerp(target.weight(), arm.z, position.z));
            arm.setRotation(euler.x, euler.y, euler.z);
        }
    }

    static void applyClip(Frame frame, ModernPlayerModel<?> model, List<Runnable> restores) {
        boolean motion = frame.plan().mode() == ClipMode.MOTION;
        float weight = motion ? frame.motionWeight() : 1;
        if (weight <= 0) return;
        var clip = frame.clip();
        var bones = model.rig.bones();
        boolean shoulderRotation = frame.to() == WerewolfForm.BEAST
                || (frame.to() == WerewolfForm.WEREWOLF && !frame.vanilla(frame.to()));
        Function<String, @Nullable ModelPart> rotationTarget = shoulderRotation
                ? bone -> shoulderRotationTarget(bones, bone) : bones::get;
        for (var entry : clip.bones().entrySet()) {
            String bone = entry.getKey();
            var track = entry.getValue();
            ModelPart rotationPart = rotationTarget.apply(bone);
            if (rotationPart != null && !track.rotation().isEmpty()) {
                float x = rotationPart.xRot, y = rotationPart.yRot, z = rotationPart.zRot;
                restores.add(() -> rotationPart.setRotation(x, y, z));
            }
            if (motion || track.position().isEmpty() && track.scale().isEmpty()) continue;
            ModelPart part = bones.get(bone);
            if (part != null) {
                float x = part.x, y = part.y, z = part.z;
                float xScale = part.xScale, yScale = part.yScale, zScale = part.zScale;
                restores.add(() -> {
                    part.setPos(x, y, z);
                    part.xScale = xScale;
                    part.yScale = yScale;
                    part.zScale = zScale;
                });
            }
        }
        if (motion) clip.applyMotion(rotationTarget, frame.clipTime(), weight);
        else clip.apply(bones, rotationTarget, frame.clipTime());
    }

    private static @Nullable ModelPart shoulderRotationTarget(Map<String, ModelPart> bones, String bone) {
        return switch (bone) {
            case "rightArmRotation" -> bones.getOrDefault("rightArm", bones.get(bone));
            case "leftArmRotation" -> bones.getOrDefault("leftArm", bones.get(bone));
            default -> bones.get(bone);
        };
    }

    private static float height(Frame frame, WerewolfForm form) {
        if (frame.vanilla(form)) return 1.875F;
        if (frame.modern()) return ModernPlayerModel.height(form);
        if (form == WerewolfForm.QUADRUPED) return 0.85F;
        return form == WerewolfForm.BEAST ? 2.64F : 2.10F;
    }

    private static void scaleAtFeet(PoseStack pose, float width, float height) {
        pose.translate(0, FEET_ORIGIN, 0);
        pose.scale(width, height, width);
        pose.translate(0, -FEET_ORIGIN, 0);
    }

    @SuppressWarnings("unchecked")
    public static boolean submitBody(Object renderer, LivingEntityRenderState state, Model<?> model, PoseStack pose,
                                     SubmitNodeCollector collector, RenderType type, int light, int overlay,
                                     int color, @Nullable UvMapping sprite, int outlineColor, Runnable setup) {
        Pass pass = pass(renderer, state);
        if (pass == null || !(model instanceof EntityModel<?> entityModel)) return false;
        prepareModel(pass, entityModel, pose, setup);
        // Vanilla runs setupAnim again when it draws queued models. Snapshot the posed player
        // below so the body stays attached to the ears, claws and tail submitted by the overlay.
        if (!pass.frame.sharedBody() && pass.frame.plan().cinematic() != null) {
            var livingRenderer = (LivingEntityRenderer<?, LivingEntityRenderState, ?>) renderer;
            var texture = livingRenderer.getTextureLocation(state);
            var exchange = WerewolfRenderData.get(pass.state).exchange();
            if (exchange == null) {
                if (!pass.frame.drawsCustom(pass.outgoing)) return true;
                var frame = pass.frame;
                if (frame.age() < 1 || frame.age() >= frame.plan().duration() - 1) return false;
                var body = new CinematicMesh.Body(entityModel, pose, texture, light, overlay, color);
                body.submitFlex(collector, frame.plan().cinematic(), frame.age());
                return true;
            }
            exchange.capture(pass.outgoing, new CinematicMesh.Body(entityModel, pose, texture, light, overlay, color), collector);
            return true;
        }
        if (!pass.outgoing && pass.frame.authoredBody() && !pass.frame.clipStarted()) return true;

        int[] solid = new int[PARTS.length];
        int[] translucent = new int[PARTS.length];
        boolean hasSolid = false, hasTranslucent = false;
        for (Part part : PARTS) {
            float alpha = pass.opacity(part);
            if (alpha >= 1) {
                solid[part.ordinal()] = color;
                hasSolid = true;
            } else if (alpha > 0) {
                translucent[part.ordinal()] = withOpacity(color, alpha);
                hasTranslucent = true;
            }
        }
        if (!hasSolid && !hasTranslucent) return true;
        ModelPart snapshot = BlockbenchModel.snapshot(model.root());
        if (snapshot == null) return true;
        if (!type.isOutline()) {
            if (hasSolid) {
                submitParts(collector, pose, type, snapshot, solid, light, overlay, sprite);
            }
            if (hasTranslucent) {
                var livingRenderer = (LivingEntityRenderer<?, LivingEntityRenderState, ?>) renderer;
                var texture = livingRenderer.getTextureLocation(state);
                submitParts(collector, pose, RenderTypes.entityTranslucent(texture), snapshot, translucent, light, overlay, sprite);
            }
        }
        RenderType outline = type.isOutline() ? type : type.outline().orElse(null);
        if (outlineColor != 0 && outline != null) {
            int[] colors = new int[PARTS.length];
            for (Part part : PARTS) {
                if (pass.opacity(part) > 0) colors[part.ordinal()] = outlineColor;
            }
            submitParts(collector, pose, outline, snapshot, colors, light, overlay, sprite);
        }
        return true;
    }

    static void submitPart(ModelPart part, PoseStack pose, SubmitNodeCollector collector,
                           RenderType type, int light, int overlay, int color) {
        ModelPart snapshot = BlockbenchModel.snapshot(part);
        if (snapshot == null) return;
        collector.submitCustomGeometry(pose, type, (transform, consumer) -> {
            PoseStack draw = new PoseStack();
            draw.last().set(transform);
            snapshot.render(draw, consumer, light, overlay, color);
        });
    }

    private static void submitParts(SubmitNodeCollector collector, PoseStack pose, RenderType type, ModelPart snapshot,
                                    int[] colors, int light, int overlay, @Nullable UvMapping sprite) {
        collector.submitCustomGeometry(pose, type, (transform, consumer) -> {
            PoseStack draw = new PoseStack();
            draw.last().set(transform);
            drawParts(snapshot, Part.BODY, colors, draw, sprite == null ? consumer : sprite.wrap(consumer), light, overlay);
        });
    }

    private static void drawParts(ModelPart part, Part group, int[] colors, PoseStack pose,
                                  VertexConsumer output, int light, int overlay) {
        pose.pushPose();
        try {
            part.translateAndRotate(pose);
            int color = colors[group.ordinal()];
            if (!part.skipDraw && (color >>> 24) != 0) {
                for (var cube : part.cubes) cube.compile(pose.last(), output, light, overlay, color);
            }
            for (var child : part.children.entrySet()) {
                drawParts(child.getValue(), region(child.getKey(), group), colors, pose, output, light, overlay);
            }
        } finally {
            pose.popPose();
        }
    }

    static @Nullable ModelPart root(EntityModel<?> model) {
        return switch (model) {
            case ModernPlayerModel<?> modern -> modern.rig.root();
            case WerewolfPlayerModel<?> wolf -> wolf.root();
            case BeastPlayerModel<?> beast -> beast.root();
            case QuadrupedWerewolfModel<?> quadruped -> quadruped.root();
            default -> null;
        };
    }

    static Part region(String bone, Part parent) {
        return switch (bone) {
            case "head", "hat" -> Part.HEAD;
            case "rightArm", "right_arm", "right_sleeve", "right_upper_arm", "front_RightLeg", "right_front_leg" -> Part.RIGHT_ARM;
            case "leftArm", "left_arm", "left_sleeve", "left_upper_arm", "front_LeftLeg", "left_front_leg" -> Part.LEFT_ARM;
            case "rightLeg", "right_leg", "right_pants", "right_thigh", "right_hind_leg" -> Part.RIGHT_LEG;
            case "leftLeg", "left_leg", "left_pants", "left_thigh", "left_hind_leg" -> Part.LEFT_LEG;
            case "tail", "tail_base" -> Part.TAIL;
            default -> parent;
        };
    }

    static @Nullable Frame overlayFrame(AvatarRenderState state) {
        Pass pass = CURRENT.get();
        return pass != null && pass.state == state && pass.renderer instanceof AvatarRenderer<?> ? pass.frame : null;
    }

    static float overlayOpacity(@Nullable Frame frame, boolean usesOverlay, Part part) {
        if (frame == null) return usesOverlay ? 1 : 0;
        if (frame.overlay(frame.to())) return frame.sharedBody() && frame.plan().cinematic() == null ? 1 : 1 - frame.outgoing(part);
        return frame.overlay(frame.from()) ? (frame.authoredOverlay() ? 1 : frame.outgoing(part)) : 0;
    }

    static int withOpacity(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round((color >>> 24) * alpha) << 24);
    }

    private FormTransitionRender() {}
}

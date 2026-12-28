/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.ClientFormPresentation.ClipMode;
import com.howlingwerewolf.client.ClientFormPresentation.Frame;
import com.howlingwerewolf.client.animation.FormTransitionRoute;
import com.howlingwerewolf.client.animation.FirstPersonFurMesh;
import net.minecraft.client.resources.PlayerSkin;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The two render passes of one player morph and the lifetime of their temporary poses. */
public final class FormTransitionRender {
    private static final Part[] PARTS = Part.values();
    private static final float FEET_ORIGIN = 1.501F;

    private record Pass(Frame frame, boolean outgoing) {
        boolean ownsLayers() { return frame.sharedBody() || outgoing != frame.targetEquipment(); }
        boolean ownsHands() { return frame.sharedBody() || outgoing != frame.targetHands(); }
        boolean ownsHead() { return frame.sharedBody() || outgoing == (frame.outgoing(Part.HEAD) > 0.5F); }

        float opacity(Part part) {
            float old = frame.outgoing(part);
            return outgoing ? old : 1 - old;
        }
    }

    private record Scope(AbstractClientPlayer player, PlayerRenderer vanilla, Frame frame,
                         @Nullable EntityRenderer<?> custom, boolean outgoing, List<Runnable> restores,
                         ArmHandoff arms, @Nullable CinematicMesh.Exchange exchange) {

        void restorePoses() { restores.reversed().forEach(Runnable::run); }
    }
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    public static void withPlayerFrame(PlayerRenderer vanilla, AbstractClientPlayer player, float partialTick, Runnable render) {
        var previous = CURRENT.get();
        var frame = ClientFormPresentation.frame(player, partialTick);
        if (previous == null && frame == null) {
            render.run();
            return;
        }
        var exchange = frame != null && frame.morphing() ? new CinematicMesh.Exchange() : null;
        Scope scope = frame == null ? null : new Scope(player, vanilla, frame, null, false, new ArrayList<>(),
                new ArmHandoff(), exchange);
        withScope(scope, previous, render);
        if (exchange != null) exchange.finish(frame);
    }

    static void withCustomPass(AbstractClientPlayer player, EntityRenderer<?> renderer, boolean outgoing, Runnable render) {
        var scope = CURRENT.get();
        if (scope == null || scope.player() != player) {
            render.run();
            return;
        }
        withScope(new Scope(player, scope.vanilla(), scope.frame(), renderer, outgoing, new ArrayList<>(), scope.arms(), scope.exchange()), scope, render);
    }

    private static void withScope(@Nullable Scope scope, @Nullable Scope previous, Runnable render) {
        restore(scope);
        try {
            render.run();
        } finally {
            try {
                if (scope != null) scope.restorePoses();
            } finally {
                restore(previous);
            }
        }
    }

    private static void restore(@Nullable Scope previous) {
        if (previous == null) CURRENT.remove();
        else CURRENT.set(previous);
    }

    static @Nullable Frame frame(AbstractClientPlayer player) {
        var scope = CURRENT.get();
        return scope != null && scope.player() == player && scope.custom() == null ? scope.frame() : null;
    }

    private static @Nullable Pass pass(Object renderer, Entity entity) {
        var scope = CURRENT.get();
        if (scope == null || scope.player() != entity) return null;
        if (scope.custom() != null) {
            return renderer == scope.custom() ? new Pass(scope.frame(), scope.outgoing()) : null;
        }
        Frame frame = scope.frame();
        if (renderer != scope.vanilla() || !frame.vanilla(frame.from()) && !frame.vanilla(frame.to())) return null;
        return new Pass(frame, !frame.vanilla(frame.to()));
    }

    public static boolean drawsLayer(Object renderer, Entity entity, RenderLayer<?, ?> layer) {
        Pass pass = pass(renderer, entity);
        if (pass == null) return true;
        // The old eyes, armour and held items follow only one skeleton and would float off the blended body.
        if (pass.frame().morphing()) return false;
        if (layer instanceof ModernPlayerOverlayLayer) return true;
        if (layer instanceof ItemInHandLayer<?, ?> || layer instanceof WerewolfHeldItemLayer<?>) return pass.ownsHands();
        return layer instanceof WerewolfEyeGlowLayer<?, ?> ? pass.ownsHead() : pass.ownsLayers();
    }

    static boolean isTransitionPass(Object renderer, Entity entity) {
        return pass(renderer, entity) != null;
    }

    static boolean drawsName(Object renderer, Entity entity) {
        Pass pass = pass(renderer, entity);
        return pass == null || pass.ownsHead();
    }

    public static void pose(Object renderer, Entity entity, EntityModel<?> model, PoseStack pose) {
        Pass pass = pass(renderer, entity);
        if (pass == null) return;
        Frame frame = pass.frame();
        var movie = frame.plan().cinematic();
        if (movie != null) {
            var restore = FormTransitionPose.cinematic(model, movie, frame.age());
            if (restore != null) CURRENT.get().restores().add(restore);
            var motion = movie.motion(frame.age());
            float match = movie.match(frame.age(), height(frame, frame.from()), height(frame, frame.to()), pass.outgoing());
            scaleAtFeet(pose, match * (1 + motion.bulk()), match * (1 + motion.lift()));
            return;
        }
        if (!pass.outgoing() && frame.authoredBody() && model instanceof ModernPlayerModel<?> modern) {
            if (frame.clipStarted()) {
                applyClip(frame, modern, CURRENT.get().restores());
                if (frame.route() == FormTransitionRoute.HUMAN_TO_WEREWOLF) {
                    CURRENT.get().arms().capture(modern.rig, pose);
                }
            }
            return;
        }

        boolean source = pass.outgoing() || frame.sharedBody();
        float weight = source ? frame.prepare() : frame.recover();
        if (frame.sharedBody()) weight *= frame.recover();
        var action = source ? frame.route().sourcePose() : frame.route().targetPose();
        Runnable restorePose = FormTransitionPose.apply(model, action, weight);
        if (restorePose != null) {
            CURRENT.get().restores().add(restorePose);
            if (pass.outgoing() && frame.route() == FormTransitionRoute.HUMAN_TO_WEREWOLF
                    && frame.authoredBody() && model instanceof HumanoidModel<?> human) {
                CURRENT.get().arms().align(human, pose);
            }
        }
        if (!source && frame.plan().mode() == ClipMode.MOTION && model instanceof ModernPlayerModel<?> modern) {
            applyClip(frame, modern, CURRENT.get().restores());
        }

        if (pass.outgoing() && frame.route().matchesStandingHeight()) {
            float scale = Mth.lerp(weight, 1F, height(frame, frame.to()) / height(frame, frame.from()));
            scaleAtFeet(pose, scale, scale);
        } else if (!source && frame.to() == WerewolfForm.QUADRUPED) {
            scaleAtFeet(pose, 1 + 0.035F * weight, 1 - 0.07F * weight);
        } else if (!source && frame.clip() == null) {
            float spring = 0.12F * weight * (1 - weight);
            scaleAtFeet(pose, 1 - spring * 0.5F, 1 + spring);
        }
    }

    /**
     * The incoming model renders first. Capture its two upper-arm transforms before that pass
     * restores the rig, then express them in the outgoing player's coordinates. This includes
     * the different renderer scales, the hunched spine and the live shoulder rotation.
     */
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
            if (human instanceof PlayerModel<?> player) {
                player.rightSleeve.copyFrom(human.rightArm);
                player.leftSleeve.copyFrom(human.leftArm);
            }
        }

        private static void align(ModelPart arm, @Nullable Target target, Matrix4f inverse) {
            if (target == null) return;
            var local = inverse.mul(target.transform(), new Matrix4f());
            var position = local.getTranslation(new Vector3f()).mul(16);
            var rotation = local.getUnnormalizedRotation(new Quaternionf()).normalize();
            var blended = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot)
                    .slerp(rotation, target.weight()).normalize();
            // JOML 1.10.5's quaternion ZYX extraction miscomputes pitch on a yawed arm.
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
        // The outer arm bones pivot away from the torso. Swing both arms at the shoulder sockets.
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
        // LivingEntityRenderer has moved the model origin up from the foot plane.
        pose.translate(0, FEET_ORIGIN, 0);
        pose.scale(width, height, width);
        pose.translate(0, -FEET_ORIGIN, 0);
    }

    public static boolean drawBody(EntityRenderer<LivingEntity> renderer, LivingEntity entity, EntityModel<?> model,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color) {
        Pass pass = pass(renderer, entity);
        if (pass == null || pass.frame().sharedBody()) return false;
        if (pass.frame().plan().cinematic() != null) {
            var exchange = CURRENT.get().exchange();
            if (exchange == null) {
                if (!pass.frame().drawsCustom(pass.outgoing())) return true;
                var frame = pass.frame();
                if (frame.age() < 1 || frame.age() >= frame.plan().duration() - 1)
                    return false;
                var body = new CinematicMesh.Body(model, pose, renderer.getTextureLocation(entity), light, overlay, color);
                body.flex(buffers.getBuffer(RenderType.entityCutoutNoCull(body.texture)), frame.plan().cinematic(), frame.age());
                return true;
            }
            exchange.capture(pass.outgoing(), new CinematicMesh.Body(model, pose, renderer.getTextureLocation(entity),
                    light, overlay, color), buffers);
            return true;
        }
        if (!pass.outgoing() && pass.frame().authoredBody()) return !pass.frame().clipStarted();

        boolean visible = false, fading = false;
        for (Part part : PARTS) {
            float opacity = pass.opacity(part);
            visible |= opacity > 0;
            fading |= opacity < 1;
        }
        if (!visible) return true;
        if (!fading) return false;

        var texture = renderer.getTextureLocation(entity);
        if (model instanceof PlayerModel<?> player) {
            VertexConsumer output = buffers.getBuffer(RenderType.entityTranslucent(texture));
            drawPlayerPart(player.body, player.jacket, pass.opacity(Part.BODY), pose, output, light, overlay, color);
            drawPlayerPart(player.head, player.hat, pass.opacity(Part.HEAD), pose, output, light, overlay, color);
            drawPlayerPart(player.rightArm, player.rightSleeve, pass.opacity(Part.RIGHT_ARM), pose, output, light, overlay, color);
            drawPlayerPart(player.leftArm, player.leftSleeve, pass.opacity(Part.LEFT_ARM), pose, output, light, overlay, color);
            drawPlayerPart(player.rightLeg, player.rightPants, pass.opacity(Part.RIGHT_LEG), pose, output, light, overlay, color);
            drawPlayerPart(player.leftLeg, player.leftPants, pass.opacity(Part.LEFT_LEG), pose, output, light, overlay, color);
            return true;
        }

        ModelPart root = root(model);
        if (root == null) return false;
        VertexConsumer output = buffers.getBuffer(RenderType.entityTranslucent(texture));
        var alphas = new int[PARTS.length];
        for (Part part : PARTS) alphas[part.ordinal()] = withOpacity(color, pass.opacity(part));
        drawParts(root, Part.BODY, alphas, pose, output, light, overlay);
        return true;
    }

    // Request the coat buffer only after the vanilla body consumer has been submitted.
    public static void drawGrowingCoat(EntityRenderer<?> renderer, LivingEntity entity, EntityModel<?> model,
                                       PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(entity instanceof AbstractClientPlayer player) || !(model instanceof PlayerModel<?> human)) return;
        var pass = pass(renderer, player);
        if (pass == null || pass.frame().plan().cinematic() == null) return;
        var frame = pass.frame();
        var movie = frame.plan().cinematic();
        float coatTime = movie.coatTime(frame.age());
        if (coatTime <= 9) return;
        float plant = movie.motion(frame.age()).plant();
        var set = WerewolfSkinRenderContext.getModelSet(player);
        var texture = WerewolfSkinCatalog.texture(WerewolfSkinRenderContext.getSkinId(player), set, WerewolfForm.WEREWOLF);
        // Recede under the growing surface before the original wrist and calf pivots diverge.
        float humanWeight = frame.outgoing(Part.BODY);
        if (frame.from() != WerewolfForm.HUMAN) humanWeight = 1 - humanWeight;
        float retract = CinematicTransform.ramp(humanWeight, .76F, 1);
        if (retract <= 0) return;
        var coat = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        for (int i = 0; i < 2; i++) {
            boolean right = i == 0;
            FirstPersonFurMesh.grow(pose, coat, light, set, slim, right, coatTime * retract, human, plant, 1, 1);
        }
    }

    private static void drawPlayerPart(ModelPart body, ModelPart clothing, float alpha, PoseStack pose,
                                       VertexConsumer output, int light, int overlay, int color) {
        if (alpha <= 0) return;
        int tinted = withOpacity(color, alpha);
        body.render(pose, output, light, overlay, tinted);
        clothing.render(pose, output, light, overlay, tinted);
    }

    private static void drawParts(ModelPart model, Part group, int[] colors, PoseStack pose,
                                  VertexConsumer output, int light, int overlay) {
        if (!model.visible || !BlockbenchModel.hasRenderScale(model)) return;
        pose.pushPose();
        try {
            model.translateAndRotate(pose);
            int color = colors[group.ordinal()];
            if (!model.skipDraw && (color >>> 24) != 0) {
                for (var cube : model.cubes) cube.compile(pose.last(), output, light, overlay, color);
            }
            // A parent with faded geometry still supplies its transform to independently fading children.
            for (var child : model.children.entrySet()) {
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
            case "head" -> Part.HEAD;
            case "rightArm", "right_arm", "right_upper_arm", "front_RightLeg", "right_front_leg" -> Part.RIGHT_ARM;
            case "leftArm", "left_arm", "left_upper_arm", "front_LeftLeg", "left_front_leg" -> Part.LEFT_ARM;
            case "rightLeg", "right_leg", "right_thigh", "right_hind_leg" -> Part.RIGHT_LEG;
            case "leftLeg", "left_leg", "left_thigh", "left_hind_leg" -> Part.LEFT_LEG;
            case "tail", "tail_base" -> Part.TAIL;
            default -> parent;
        };
    }

    static float overlayOpacity(AbstractClientPlayer player, Part part) {
        Frame frame = frame(player);
        if (frame == null) return WerewolfSkinRenderContext.usesModernPlayerModel(player) ? 1 : 0;
        if (frame.overlay(frame.to())) return frame.sharedBody() && frame.plan().cinematic() == null ? 1 : 1 - frame.outgoing(part);
        return frame.overlay(frame.from()) ? (frame.authoredOverlay() ? 1 : frame.outgoing(part)) : 0;
    }

    static int withOpacity(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round((color >>> 24) * alpha) << 24);
    }

    private FormTransitionRender() {}
}

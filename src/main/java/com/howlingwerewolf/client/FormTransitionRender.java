/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.ClientFormPresentation.Frame;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** The two render passes of one player morph. No entity or shared ModelPart state is changed. */
public final class FormTransitionRender {
    private record Pass(Frame frame, boolean outgoing) {
        boolean ownsLayers() { return frame.sharedBody() || outgoing != frame.targetEquipment(); }
        boolean ownsHead() { return frame.sharedBody() || outgoing == (frame.outgoing(Part.HEAD) > 0.5F); }

        float opacity(Part part) {
            float old = frame.outgoing(part);
            return outgoing ? old : 1 - old;
        }
    }

    private record Scope(AbstractClientPlayer player, PlayerRenderer vanilla, Frame frame,
                         @Nullable EntityRenderer<?> custom, boolean outgoing) {}
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    public static void withPlayerFrame(PlayerRenderer vanilla, AbstractClientPlayer player, float partialTick, Runnable render) {
        var previous = CURRENT.get();
        var frame = ClientFormPresentation.frame(player, partialTick);
        if (previous == null && frame == null) {
            render.run();
            return;
        }
        try {
            if (frame == null) CURRENT.remove();
            else CURRENT.set(new Scope(player, vanilla, frame, null, false));
            render.run();
        } finally {
            restore(previous);
        }
    }

    static void withCustomPass(AbstractClientPlayer player, EntityRenderer<?> renderer, boolean outgoing, Runnable render) {
        var scope = CURRENT.get();
        if (scope == null || scope.player() != player) {
            render.run();
            return;
        }
        CURRENT.set(new Scope(player, scope.vanilla(), scope.frame(), renderer, outgoing));
        try {
            render.run();
        } finally {
            restore(scope);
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
        if (layer instanceof ModernPlayerOverlayLayer) return true;
        Pass pass = pass(renderer, entity);
        if (pass == null) return true;
        return layer instanceof WerewolfEyeGlowLayer<?, ?> ? pass.ownsHead() : pass.ownsLayers();
    }

    static boolean drawsName(Object renderer, Entity entity) {
        Pass pass = pass(renderer, entity);
        return pass == null || pass.ownsHead();
    }

    public static void pose(Object renderer, Entity entity, PoseStack pose) {
        Pass pass = pass(renderer, entity);
        if (pass == null) return;
        Frame frame = pass.frame();
        boolean oldBody = pass.outgoing() || frame.sharedBody();
        if (!oldBody && frame.clip() != null) return;

        // LivingEntityRenderer has already flipped the model axes and moved the origin to its head.
        pose.translate(0, 1.501F, 0);
        if (oldBody) {
            float phase = Math.min(1, frame.progress() / 0.72F);
            float weight = Math.max(0, Mth.sin(phase * Mth.PI));
            float lean = switch (frame.to()) {
                case QUADRUPED -> 16;
                case BEAST -> 11;
                default -> 6;
            };
            pose.mulPose(Axis.XP.rotationDegrees(lean * weight));
            pose.scale(1, 1 - 0.045F * weight, 1);
        } else {
            ClientFormPresentation.scaleTarget(frame, pose);
        }
        pose.translate(0, -1.501F, 0);
    }

    public static boolean drawBody(EntityRenderer<LivingEntity> renderer, LivingEntity entity, EntityModel<?> model,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color) {
        Pass pass = pass(renderer, entity);
        if (pass == null || pass.frame().sharedBody() || !pass.outgoing() && pass.frame().authoredBody()) return false;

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

        ModelPart root = switch (model) {
            case ModernPlayerModel<?> modern -> modern.rig.root();
            case WerewolfPlayerModel<?> wolf -> wolf.root();
            case BeastPlayerModel<?> beast -> beast.root();
            case QuadrupedWerewolfModel<?> quadruped -> quadruped.root();
            default -> null;
        };
        if (root == null) return false;
        VertexConsumer output = buffers.getBuffer(RenderType.entityTranslucent(texture));
        var alphas = new int[Part.values().length];
        for (Part part : Part.values()) alphas[part.ordinal()] = withOpacity(color, pass.opacity(part));
        drawParts(root, Part.BODY, alphas, pose, output, light, overlay);
        return true;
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

    private static Part region(String bone, Part parent) {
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
        if (frame.overlay(frame.to())) return frame.sharedBody() ? 1 : 1 - frame.outgoing(part);
        return frame.overlay(frame.from()) ? frame.outgoing(part) : 0;
    }

    static int withOpacity(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round((color >>> 24) * alpha) << 24);
    }

    private FormTransitionRender() {}
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Adapts the vanilla extraction and submission phases to the transformed avatar models. */
public final class WerewolfRenderHooks {
    private static EntityRendererProvider.Context rendererContext;
    private static WerewolfPlayerRenderer werewolf;
    private static BeastPlayerRenderer beast;
    private static QuadrupedWerewolfRenderer quadruped;
    private static WerewolfEquipmentRenderer equipment;
    private static final Map<WerewolfForm, ModernPlayerRenderer> MODERN = new EnumMap<>(WerewolfForm.class);
    private static int modernRevision = -1;
    private static @Nullable ItemStack lastRenderedMainHand;

    public static void trackRenderedMainHand(ItemStack stack) {
        lastRenderedMainHand = stack;
    }

    record MainHandPresentation(WerewolfData data, @Nullable FirstPersonTransformAnimator.Frame frame) {}

    static @Nullable MainHandPresentation emptyMainHandPresentation(
            @Nullable AbstractClientPlayer player, ItemStack renderedStack, float partialTick) {
        if (player == null || !renderedStack.isEmpty() || player.isInvisible() || player.isScoping()) return null;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null) return null;
        var frame = ClientFormPresentation.handFrame(player, partialTick);
        if (frame == null && (!data.isTransformed() || WerewolfSkinRenderContext.usesModernPlayerModel(player))) return null;
        return new MainHandPresentation(data, frame);
    }

    static boolean leaveHandToMinecraft(Object player, boolean mainHand) {
        Minecraft minecraft = Minecraft.getInstance();
        var localPlayer = minecraft.player;
        if (!mainHand || localPlayer == null || player != localPlayer) return false;
        ItemStack stack = lastRenderedMainHand != null ? lastRenderedMainHand : localPlayer.getMainHandItem();
        return emptyMainHandPresentation(localPlayer, stack,
                minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true)) != null;
    }

    public static boolean renderEmptyMainHand(PoseStack pose, SubmitNodeCollector collector, int light,
                                              float swingProgress, float equipProgress, ItemStack stack,
                                              float partialTick) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        var hand = emptyMainHandPresentation(player, stack, partialTick);
        if (hand == null || player == null) return false;
        HumanoidArm arm = player.getMainArm();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float root = Mth.sqrt(swingProgress);
        var frame = hand.frame();
        pose.pushPose();
        try {
            if (frame != null) frame.moveHand(pose, arm);
            pose.translate(side * (-0.3F * Mth.sin(root * (float) Math.PI) + 0.64000005F),
                    0.4F * Mth.sin(root * (float) (Math.PI * 2)) - 0.6F - equipProgress * 0.6F,
                    -0.4F * Mth.sin(swingProgress * (float) Math.PI) - 0.71999997F);
            pose.rotate(Axis.YP.rotationDegrees(side * 45.0F));
            pose.rotate(Axis.YP.rotationDegrees(side * Mth.sin(root * (float) Math.PI) * 70.0F));
            pose.rotate(Axis.ZP.rotationDegrees(side * Mth.sin(swingProgress * swingProgress * (float) Math.PI) * -20.0F));
            pose.translate(side * -1.0F, 3.6F, 3.5F);
            pose.rotate(Axis.ZP.rotationDegrees(side * 120.0F));
            pose.rotate(Axis.XP.rotationDegrees(200.0F));
            pose.rotate(Axis.YP.rotationDegrees(side * -135.0F));
            pose.translate(side * 5.6F, 0.0F, 0.0F);
            var context = new ArmRenderContext(player, arm, pose, collector, light);
            if (frame == null) renderArm(context, WerewolfRenderData.forEntity(player, partialTick));
            else renderTransformingHand(context, hand.data(), frame);
        } finally {
            pose.popPose();
        }
        return true;
    }

    private static void renderTransformingHand(ArmRenderContext context, WerewolfData data,
                                               FirstPersonTransformAnimator.Frame frame) {
        WerewolfForm armForm = frame.to() == WerewolfForm.QUADRUPED ? frame.from() : frame.coatForm();
        boolean overlay = usesPlayerOverlay(data, armForm);
        boolean oldOverlay = frame.switching() && usesPlayerOverlay(data, frame.from());
        float human = Math.max(frame.humanScale(overlay), oldOverlay ? frame.oldArmScale() : 0);
        ModelPart anchor = FirstPersonTransformAnimator.drawSurface(context, frame, data.getModelSet(), data.getSkinId(), human, overlay);
        if (frame.switching()) drawTransformArm(context, data, anchor, frame.from(), frame.oldArmScale(), -frame.flex());
        drawTransformArm(context, data, anchor, armForm, frame.bodyArmScale(overlay), frame.flex());
    }

    private static boolean usesPlayerOverlay(WerewolfData data, WerewolfForm form) {
        return form == WerewolfForm.WEREWOLF && data.getModelSet() == WerewolfModelSet.MODERN && data.prefersModernPlayerModel();
    }

    private static void drawTransformArm(ArmRenderContext context, WerewolfData data, ModelPart anchor,
                                         WerewolfForm form, float scale, float flex) {
        if ((form != WerewolfForm.WEREWOLF && form != WerewolfForm.BEAST)
                || !FirstPersonTransformAnimator.validScale(scale)) return;
        if (usesPlayerOverlay(data, form)) {
            ModernPlayerOverlayLayer.renderArm(context.getPoseStack(), context.getSubmitNodeCollector(), context.getPackedLight(),
                    anchor, context.getArm(), data.getSkinId(), scale, flex);
        } else if (data.getModelSet() == WerewolfModelSet.MODERN) {
            ModernFirstPersonClawRenderer.render(context, form, data.getSkinId(), scale, flex, anchor);
        } else {
            WerewolfFirstPersonClawRenderer.render(context, form == WerewolfForm.BEAST, data.getSkinId(), scale, flex);
        }
    }

    static void initialize(EntityRendererProvider.Context context) {
        rendererContext = context;
        werewolf = new WerewolfPlayerRenderer(context);
        beast = new BeastPlayerRenderer(context);
        quadruped = new QuadrupedWerewolfRenderer(context);
        equipment = new WerewolfEquipmentRenderer(context);
        werewolf.addLayer(equipment.transitionLayer(werewolf));
        MODERN.clear();
    }

    public static void extract(AbstractClientPlayer player, AvatarRenderState state, float partialTick) {
        var data = WerewolfRenderData.forEntity(player, partialTick);
        var frame = data.transition();
        if (rendererContext != null && (data.form() == WerewolfForm.QUADRUPED
                || frame != null && frame.from() == WerewolfForm.QUADRUPED)) {
            rendererContext.getItemModelResolver().updateForLiving(data.mouthItem(), player.getMainHandItem(),
                    ItemDisplayContext.GROUND, player);
        }
        WerewolfRenderData.set(state, data);
        if (data.preview()) {
            state.nameTag = null;
            state.scoreText = null;
        } else if (data.perceptionSuffix() != null && state.nameTag != null) {
            state.nameTag = state.nameTag.copy().append(data.perceptionSuffix());
        }
    }

    /** Returns whether the hook handled this avatar's submission. */
    public static boolean submit(AvatarRenderer<?> vanilla, AvatarRenderState state, PoseStack pose,
                                 SubmitNodeCollector collector, CameraRenderState camera, Runnable submitVanilla) {
        if (rendererContext == null) return false;
        var data = WerewolfRenderData.get(state);
        boolean vanillaBody = data.form() == WerewolfForm.HUMAN || data.modernPlayerModel();
        var frame = FormTransitionRender.frame(state);
        if (frame == null && vanillaBody) return false;
        if (FirstPersonBodyCompat.active(state)) return !vanillaBody;

        if (frame != null) {
            if (!frame.vanilla(frame.to()) && frame.drawsCustom(false)) {
                submitForm(state, pose, collector, camera, data, frame.to(), frame, false);
            }
            if (!frame.vanilla(frame.from()) && frame.drawsCustom(true)) {
                submitForm(state, pose, collector, camera, data, frame.from(), frame, true);
            }
            if (frame.vanilla(frame.from()) || frame.vanilla(frame.to())) {
                FormTransitionRender.withPass(vanilla, state, frame, !frame.vanilla(frame.to()), submitVanilla);
            }
            var exchange = data.exchange();
            if (exchange != null) exchange.finish(frame);
        } else {
            submitForm(state, pose, collector, camera, data, data.form(), null, false);
        }
        return true;
    }

    private static void submitForm(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                   CameraRenderState camera, WerewolfRenderData data, WerewolfForm form,
                                   @Nullable ClientFormPresentation.Frame frame, boolean outgoing) {
        WerewolfLivingRenderer<AbstractClientPlayer, AvatarRenderState, ?> renderer;
        if (data.modelSet() == WerewolfModelSet.MODERN) {
            if (modernRevision != ModernModelResources.revision()) {
                MODERN.clear();
                modernRevision = ModernModelResources.revision();
            }
            renderer = MODERN.computeIfAbsent(form, selected -> new ModernPlayerRenderer(rendererContext, selected));
        } else {
            renderer = switch (form) {
                case BEAST -> beast;
                case QUADRUPED -> quadruped;
                default -> werewolf;
            };
        }
        pose.pushPose();
        try {
            if (frame != null) {
                FormTransitionRender.withPass(renderer, state, frame, outgoing,
                        () -> renderer.submit(state, pose, collector, camera));
            } else {
                renderer.submit(state, pose, collector, camera);
                if (renderer == werewolf && data.armoredInstinct() && HWConfig.SHOW_WEREWOLF_EQUIPMENT.get()) {
                    equipment.submit(state, pose, collector, camera);
                }
            }
        } finally {
            pose.popPose();
        }
    }

    public static void renderArm(ArmRenderContext context, AvatarRenderState state) {
        renderArm(context, WerewolfRenderData.get(state));
    }

    private static void renderArm(ArmRenderContext context, WerewolfRenderData data) {
        if (data.form() == WerewolfForm.HUMAN || data.modernPlayerModel()) return;
        if (data.form() == WerewolfForm.QUADRUPED) context.setCanceled(true);
        else if (data.modelSet() == WerewolfModelSet.MODERN) ModernFirstPersonClawRenderer.render(context, data);
        else WerewolfFirstPersonClawRenderer.render(context, data);
    }

    private WerewolfRenderHooks() {}
}

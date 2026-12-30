package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.network.RequestWerewolfSyncPacket;
import com.howlingwerewolf.network.TransformRequestPacket;
import com.howlingwerewolf.network.ToggleBeastModePacket;
import com.howlingwerewolf.network.ToggleQuadrupedModePacket;
import com.howlingwerewolf.network.ToggleNightVisionPacket;
import com.howlingwerewolf.network.UseAbilityPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private static net.minecraft.client.renderer.item.ItemModelResolver itemModelResolver;
    private static WerewolfPlayerRenderer renderer;
    private static BeastPlayerRenderer beastRenderer;
    private static QuadrupedWerewolfRenderer quadrupedRenderer;
    private static WerewolfEquipmentRenderer equipmentRenderer;
    private static final java.util.Map<WerewolfForm, ModernPlayerRenderer> modernRenderers = new java.util.EnumMap<>(WerewolfForm.class);
    private static ResourceKey<Level> lastClientDimension;
    private static int dimensionResyncTicks = -1;
    private static int secondDimensionResyncTicks = -1;


    @SubscribeEvent
    public static void onWheelMouseScroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) {
        if (com.howlingwerewolf.client.wheel.ClientSkillWheel.onMouseScroll(event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenOpening(net.neoforged.neoforge.client.event.ScreenEvent.Opening event) {
        if (!com.howlingwerewolf.client.wheel.ClientSkillWheel.isOpen()) return;
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen) {
            com.howlingwerewolf.client.wheel.ClientSkillWheel.cancel();
            event.setCanceled(true);
        } else {
            com.howlingwerewolf.client.wheel.ClientSkillWheel.closeImmediate();
        }
    }

    @SubscribeEvent
    public static void trackFeralTarget(RenderFrameEvent.Pre event) {
        ClientFeralMovement.track(Minecraft.getInstance(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPounceTarget.tick();
        ClientSkillVisuals.tick();
        ClientScentTracking.tick();
        ClientSkillScreenEffects.tick(minecraft);
        ClientInstinct.tick(minecraft);
        WerewolfEyeTextures.trimCache();
        if (minecraft.player == null || minecraft.level == null) {
            ClientPerception.clear();
            com.howlingwerewolf.content.AlphaWerewolfBadgeItem.setClientXpRate("");
            lastClientDimension = null;
            dimensionResyncTicks = -1;
            com.howlingwerewolf.client.wheel.ClientSkillWheel.onLogout();
            secondDimensionResyncTicks = -1;
            com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.onLogout();
            return;
        }

        com.howlingwerewolf.client.wheel.ClientSkillWheel.tick(minecraft);
        ResourceKey<Level> currentDimension = minecraft.level.dimension();
        if (lastClientDimension == null || !lastClientDimension.equals(currentDimension)) {
            lastClientDimension = currentDimension;
            ClientPerception.clear();
            ClientPacketHandlers.clearPendingSyncs();
            com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.clearPendingSyncs();
            // Server-side dimension events may sync before the client has finished swapping its
            // LocalPlayer/Level. Request authoritative state shortly afterwards, then once more
            // after one second as a safety net for slower integrated/dedicated servers.
            dimensionResyncTicks = 5;
            secondDimensionResyncTicks = 20;
        }
        if (dimensionResyncTicks >= 0 && --dimensionResyncTicks == 0) {
            ClientPacketDistributor.sendToServer(new RequestWerewolfSyncPacket());
            ClientPacketDistributor.sendToServer(new com.howlingwerewolf.hunter.network.RequestHunterSyncPacket());
        }
        if (secondDimensionResyncTicks >= 0 && --secondDimensionResyncTicks == 0) {
            ClientPacketDistributor.sendToServer(new RequestWerewolfSyncPacket());
            ClientPacketDistributor.sendToServer(new com.howlingwerewolf.hunter.network.RequestHunterSyncPacket());
        }
        ClientPacketHandlers.applyPendingSyncs();
        com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.applyPendingSyncs();
        while (ClientModEvents.OPEN_PROGRESSION.consumeClick()) {
            minecraft.setScreen(new WerewolfProgressionScreen());
        }
        while (ClientModEvents.OPEN_COMPANIONS.consumeClick()) {
            ClientPacketDistributor.sendToServer(new com.howlingwerewolf.network.CompanionActionPacket(
                    com.howlingwerewolf.network.CompanionActionPacket.Action.OPEN,
                    com.howlingwerewolf.network.CompanionActionPacket.NO_TARGET));
        }
        while (ClientModEvents.TRANSFORM.consumeClick()) {
            ClientPacketDistributor.sendToServer(new TransformRequestPacket());
        }
        while (ClientModEvents.BEAST_MODE.consumeClick()) {
            ClientPacketDistributor.sendToServer(new ToggleBeastModePacket());
        }
        while (ClientModEvents.QUADRUPED_MODE.consumeClick()) {
            ClientPacketDistributor.sendToServer(new ToggleQuadrupedModePacket());
        }
        while (ClientModEvents.NIGHT_VISION.consumeClick()) {
            ClientPacketDistributor.sendToServer(new ToggleNightVisionPacket());
        }
        while (ClientModEvents.SUMMON_WOLF_SPIRIT.consumeClick()) {
            ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.SUMMON_WOLF_SPIRIT));
        }
        while (ClientModEvents.BLOODY_BITE.consumeClick()) useBloodyBite();
        while (ClientModEvents.POUNCE.consumeClick()) {
            ClientPounceTarget.toggle();
        }
        while (ClientModEvents.SCENT_TRACKING.consumeClick()) {
            ClientScentTracking.onKeyPressed();
        }
        while (ClientModEvents.SEISMIC_HOWL.consumeClick()) {
            ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.SEISMIC_HOWL));
        }
        while (ClientModEvents.MOONBLOOD_SURGE.consumeClick()) {
            ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.MOONBLOOD_SURGE));
        }
    }

    @SubscribeEvent
    public static void extractSkillGeometry(ExtractLevelRenderStateEvent event) {
        float partialTick = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var frame = ClientSkillVisuals.extract(event.getCamera(), event.getLevel(), partialTick);
        event.getRenderState().setRenderData(ClientSkillVisuals.RENDER_FRAME, frame);
    }

    @SubscribeEvent
    public static void renderSkillGeometry(SubmitCustomGeometryEvent event) {
        var pose = event.getPoseStack();
        var collector = event.getSubmitNodeCollector();
        var client = Minecraft.getInstance();
        com.howlingwerewolf.moonfall.client.ClientMoonfall.render(pose, client.gameRenderer.getMainCamera(), collector,
                client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        ClientPounceTarget.draw(pose, Minecraft.getInstance().gameRenderer.getMainCamera(), collector);
        ClientSkillGeometry.submit(pose, collector, event.getLevelRenderState().getRenderData(ClientSkillVisuals.RENDER_FRAME));
    }

    @SubscribeEvent
    public static void renderSkillHud(RenderGuiEvent.Post event) {
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ClientSkillScreenEffects.draw(event.getGuiGraphics(), partialTick);
        ClientInstinct.draw(event.getGuiGraphics(), partialTick);
        com.howlingwerewolf.client.wheel.ClientSkillWheel.render(event.getGuiGraphics(), partialTick);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void skillFov(ViewportEvent.ComputeFov event) {
        ClientSkillScreenEffects.fov(event);
        if (event.usedConfiguredFov()) {
            com.howlingwerewolf.moonfall.client.ClientMoonfall.beginFrame((float) event.getPartialTick());
            event.setFOV((float) com.howlingwerewolf.moonfall.client.ClientMoonfall.fov(event.getFOV(), event.getCamera()));
        }
    }

    @SubscribeEvent
    public static void skillCamera(ViewportEvent.ComputeCameraAngles event) {
        ClientSkillScreenEffects.camera(event);
    }

    @SubscribeEvent
    public static void skillCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        ClientFormPresentation.cameraDistance(event);
    }

    public static void useBloodyBite() {
        Minecraft minecraft = Minecraft.getInstance();
        int targetId = minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity ? hit.getEntity().getId() : -1;
        ClientPacketDistributor.sendToServer(new UseAbilityPacket(WerewolfAbility.BLOODY_BITE, targetId));
    }

    static void initializeRenderers(EntityRendererProvider.Context context) {
        renderer = new WerewolfPlayerRenderer(context);
        beastRenderer = new BeastPlayerRenderer(context);
        quadrupedRenderer = new QuadrupedWerewolfRenderer(context);
        equipmentRenderer = new WerewolfEquipmentRenderer(context);
        renderer.addTransitionEquipment(equipmentRenderer);
        for (WerewolfForm form : ModernModelResources.FORMS) modernRenderers.put(form, new ModernPlayerRenderer(context, form));
        itemModelResolver = context.getItemModelResolver();
    }

    static void extractMouthItem(AbstractClientPlayer player,
                                 net.minecraft.client.renderer.item.ItemStackRenderState item) {
        if (itemModelResolver != null) itemModelResolver.updateForLiving(item, player.getMainHandItem(),
                net.minecraft.world.item.ItemDisplayContext.GROUND, player);
    }

    @SubscribeEvent
    public static void renderWerewolfPlayer(RenderPlayerEvent.Pre<?> event) {
        if (renderer == null) return;
        var state = event.getRenderState();
        var data = WerewolfRenderData.get(state);
        var frame = FormTransitionRender.frame(state);
        if (frame != null) {
            if (!frame.vanilla(frame.to()) && frame.drawsCustom(false)) renderFormBody(event, frame.to(), frame, false);
            if (!frame.vanilla(frame.from()) && frame.drawsCustom(true)) renderFormBody(event, frame.from(), frame, true);
            if (!frame.vanilla(frame.from()) && !frame.vanilla(frame.to())) {
                if (data.exchange() != null) data.exchange().finish(frame);
                event.setCanceled(true);
            }
            return;
        }
        WerewolfForm form = data.form();
        if (form == WerewolfForm.HUMAN || data.modernPlayerModel()) return;
        event.setCanceled(true);
        // Another mod is drawing our body in first person: a werewolf body would fill the camera.
        if (FirstPersonBodyCompat.active(state)) return;
        renderFormBody(event, form, null, false);
    }

    private static void renderFormBody(RenderPlayerEvent.Pre<?> event, WerewolfForm form,
                                       @Nullable ClientFormPresentation.Frame frame, boolean outgoing) {
        AvatarRenderState state = event.getRenderState();
        var data = WerewolfRenderData.get(state);
        var view = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        CameraRenderState camera = view == null ? new CameraRenderState() : view;
        var collector = event.getSubmitNodeCollector();
        var body = data.modelSet() == WerewolfModelSet.MODERN ? modernRenderers.get(form) : switch (form) {
            case BEAST -> beastRenderer;
            case QUADRUPED -> quadrupedRenderer;
            default -> renderer;
        };
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            if (frame != null) {
                FormTransitionRender.withPass(body, state, frame, outgoing, () -> body.submit(state, pose, collector, camera));
            } else {
                body.submit(state, pose, collector, camera);
                if (body == renderer && WerewolfEquipmentRenderer.showsEquipment(state)) {
                    equipmentRenderer.submit(state, pose, collector, camera);
                }
            }
        } finally {
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void suppressDuplicateName(RenderNameTagEvent.DoRender event) {
        if (event.getEntityRenderState() instanceof AvatarRenderState avatar) {
            var data = WerewolfRenderData.get(avatar);
            if (data.preview() && data.modernPlayerModel()) {
                event.setCanceled(true);
                return;
            }
        }
        if (!FormTransitionRender.drawsName(event.getEntityRenderer(), event.getEntityRenderState())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void renderWerewolfArm(RenderArmEvent event) {
        var data = WerewolfRenderData.forEntity(event.getPlayer());
        if (data.form() == WerewolfForm.HUMAN || data.modernPlayerModel()) return;
        if (data.form() == WerewolfForm.QUADRUPED) event.setCanceled(true);
        else if (data.modelSet() == WerewolfModelSet.MODERN) ModernFirstPersonClawRenderer.render(event, data);
        else WerewolfFirstPersonClawRenderer.render(event, data);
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

    /** Draws the empty main hand before other player-model renderers can replace the vanilla arm. */
    @SubscribeEvent
    public static void renderWerewolfHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player != null && event.getItemStack().isEmpty()
                && MoonfallActor.hands(event.getPoseStack(), event.getPartialTick(), event.getEquipProgress(),
                event.getPackedLight(), (side, lit) -> {
                    var matrices = event.getPoseStack();
                    var collector = event.getSubmitNodeCollector();
                    var armEvent = new RenderArmEvent(matrices, collector, lit, player, side);
                    renderWerewolfArm(armEvent);
                    if (armEvent.isCanceled()) return;
                    var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
                    var texture = player.getSkin().body().texturePath();
                    if (side == net.minecraft.world.entity.HumanoidArm.RIGHT) {
                        renderer.renderRightHand(matrices, collector, lit, texture,
                                player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE));
                    } else {
                        renderer.renderLeftHand(matrices, collector, lit, texture,
                                player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE));
                    }
                })) {
            event.setCanceled(true);
            return;
        }
        var hand = emptyMainHandPresentation(player, event.getItemStack(), event.getPartialTick());
        if (hand == null) return;
        var frame = hand.frame();
        event.setCanceled(true);
        net.minecraft.world.entity.HumanoidArm arm = player.getMainArm();
        float side = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float swing = event.getSwingProgress(), root = net.minecraft.util.Mth.sqrt(swing);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (frame != null) frame.moveHand(pose, arm);
        // ItemInHandRenderer.renderPlayerArm, unchanged.
        pose.translate(side * (-0.3F * net.minecraft.util.Mth.sin(root * (float) Math.PI) + 0.64000005F),
                0.4F * net.minecraft.util.Mth.sin(root * (float) (Math.PI * 2)) - 0.6F - event.getEquipProgress() * 0.6F,
                -0.4F * net.minecraft.util.Mth.sin(swing * (float) Math.PI) - 0.71999997F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * 45.0F));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * net.minecraft.util.Mth.sin(root * (float) Math.PI) * 70.0F));
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * net.minecraft.util.Mth.sin(swing * swing * (float) Math.PI) * -20.0F));
        pose.translate(side * -1.0F, 3.6F, 3.5F);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 120.0F));
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(200.0F));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * -135.0F));
        pose.translate(side * 5.6F, 0.0F, 0.0F);
        var armEvent = new RenderArmEvent(pose, event.getSubmitNodeCollector(), event.getPackedLight(), player, arm);
        if (frame == null) renderWerewolfArm(armEvent);
        else renderTransformingHand(armEvent, hand.data(), frame);
        pose.popPose();
    }

    private static void renderTransformingHand(RenderArmEvent event, WerewolfData data,
                                               FirstPersonTransformAnimator.Frame frame) {
        WerewolfForm armForm = frame.to() == WerewolfForm.QUADRUPED ? frame.from() : frame.coatForm();
        boolean overlay = usesPlayerOverlay(data, armForm);
        boolean oldOverlay = frame.switching() && usesPlayerOverlay(data, frame.from());
        float human = Math.max(frame.humanScale(overlay), oldOverlay ? frame.oldArmScale() : 0);
        ModelPart anchor = FirstPersonTransformAnimator.drawSurface(event, frame, data.getModelSet(),
                data.getSkinId(), human, overlay);
        if (frame.switching()) drawTransformArm(event, data, anchor, frame.from(), frame.oldArmScale(), -frame.flex());
        drawTransformArm(event, data, anchor, armForm, frame.bodyArmScale(overlay), frame.flex());
    }

    private static boolean usesPlayerOverlay(WerewolfData data, WerewolfForm form) {
        return form == WerewolfForm.WEREWOLF && data.getModelSet() == WerewolfModelSet.MODERN && data.prefersModernPlayerModel();
    }

    private static void drawTransformArm(RenderArmEvent event, WerewolfData data, ModelPart anchor,
                                         WerewolfForm form, float scale, float flex) {
        if ((form != WerewolfForm.WEREWOLF && form != WerewolfForm.BEAST)
                || !FirstPersonTransformAnimator.validScale(scale)) return;
        if (usesPlayerOverlay(data, form)) {
            ModernPlayerOverlayLayer.renderArm(event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(),
                    anchor, event.getArm(), data.getSkinId(), scale, flex);
        } else if (data.getModelSet() == WerewolfModelSet.MODERN) {
            ModernFirstPersonClawRenderer.render(event, form, data.getSkinId(), scale, flex, anchor);
        } else {
            WerewolfFirstPersonClawRenderer.render(event, form == WerewolfForm.BEAST, data.getSkinId(), scale, flex);
        }
    }

    private ClientForgeEvents() {}
}

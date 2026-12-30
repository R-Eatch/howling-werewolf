package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.client.animation.FirstPersonTransformAnimator;
import com.howlingwerewolf.network.ModNetwork;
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
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.jetbrains.annotations.Nullable;

@Mod.EventBusSubscriber(modid = HowlingWerewolf.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientForgeEvents {
    private static WerewolfPlayerRenderer renderer;
    private static BeastPlayerRenderer beastRenderer;
    private static QuadrupedWerewolfRenderer quadrupedRenderer;
    private static WerewolfEquipmentRenderer equipmentRenderer;
    private static EntityRendererProvider.Context rendererContext;
    private static final java.util.Map<WerewolfForm, ModernPlayerRenderer> MODERN = new java.util.EnumMap<>(WerewolfForm.class);
    private static int modernRevision = -1;
    private static ResourceKey<Level> lastClientDimension;
    private static int dimensionResyncTicks = -1;
    private static int secondDimensionResyncTicks = -1;

    @SubscribeEvent
    public static void onWheelMouseScroll(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent event) {
        if (com.howlingwerewolf.client.wheel.ClientSkillWheel.onMouseScroll(event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenOpening(net.minecraftforge.client.event.ScreenEvent.Opening event) {
        if (!com.howlingwerewolf.client.wheel.ClientSkillWheel.isOpen()) return;
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen) {
            com.howlingwerewolf.client.wheel.ClientSkillWheel.cancel();
            event.setCanceled(true);
        } else {
            com.howlingwerewolf.client.wheel.ClientSkillWheel.closeImmediate();
        }
    }

    @SubscribeEvent
    public static void movementInput(MovementInputUpdateEvent event) {
        ClientFeralMovement.move(Minecraft.getInstance(), event.getInput());
        com.howlingwerewolf.client.wheel.ClientSkillWheel.modifyMovement(event.getInput());
    }

    @SubscribeEvent
    public static void trackFeralTarget(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) ClientFeralMovement.track(Minecraft.getInstance(), event.renderTickTime);
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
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
            ModNetwork.CHANNEL.sendToServer(new RequestWerewolfSyncPacket());
            ModNetwork.CHANNEL.sendToServer(new com.howlingwerewolf.hunter.network.RequestHunterSyncPacket());
        }
        if (secondDimensionResyncTicks >= 0 && --secondDimensionResyncTicks == 0) {
            ModNetwork.CHANNEL.sendToServer(new RequestWerewolfSyncPacket());
            ModNetwork.CHANNEL.sendToServer(new com.howlingwerewolf.hunter.network.RequestHunterSyncPacket());
        }
        ClientPacketHandlers.applyPendingSyncs();
        com.howlingwerewolf.hunter.client.HunterClientPacketHandlers.applyPendingSyncs();
        while (ClientModEvents.OPEN_PROGRESSION.consumeClick()) {
            minecraft.setScreen(new WerewolfProgressionScreen());
        }
        while (ClientModEvents.TRANSFORM.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new TransformRequestPacket());
        }
        while (ClientModEvents.BEAST_MODE.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ToggleBeastModePacket());
        }
        while (ClientModEvents.QUADRUPED_MODE.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ToggleQuadrupedModePacket());
        }
        while (ClientModEvents.NIGHT_VISION.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ToggleNightVisionPacket());
        }
        while (ClientModEvents.SUMMON_WOLF_SPIRIT.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.SUMMON_WOLF_SPIRIT));
        }
        while (ClientModEvents.BLOODY_BITE.consumeClick()) useBloodyBite();
        while (ClientModEvents.POUNCE.consumeClick()) {
            ClientPounceTarget.toggle();
        }
        while (ClientModEvents.SCENT_TRACKING.consumeClick()) {
            ClientScentTracking.onKeyPressed();
        }
        while (ClientModEvents.SEISMIC_HOWL.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.SEISMIC_HOWL));
        }
        while (ClientModEvents.MOONBLOOD_SURGE.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.MOONBLOOD_SURGE));
        }
        while (ClientModEvents.OPEN_COMPANIONS.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new com.howlingwerewolf.network.CompanionActionPacket(
                    com.howlingwerewolf.network.CompanionActionPacket.Action.OPEN,
                    com.howlingwerewolf.network.CompanionActionPacket.NO_TARGET));
        }
    }

    @SubscribeEvent
    public static void renderSkillGeometry(RenderLevelStageEvent event) {
        // Forge folds the event pose into RenderSystem's model-view stack after this stage.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            float partialTick = event.getPartialTick();
            Minecraft mc = Minecraft.getInstance();
            if (ClientEffectStyle.current().usesWorldGeometry() && mc.level != null) {
                com.howlingwerewolf.client.vfx.SkillPostFrame.beginWorldFrame(
                        event.getCamera().getPosition(), (mc.level.getGameTime() + partialTick) / 20.0,
                        new org.joml.Matrix4f(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose()));
                ClientSkillScreenEffects.feedPost(mc, partialTick);
                ClientInstinct.feedPost(mc, partialTick);
            }
            ClientPounceTarget.draw(event, partialTick);
            ClientSkillVisuals.draw(event, partialTick);
        }
    }

    @SubscribeEvent
    public static void renderSkillHud(RenderGuiEvent.Post event) {
        float partialTick = event.getPartialTick();
        ClientSkillScreenEffects.draw(event.getGuiGraphics(), partialTick);
        ClientInstinct.draw(event.getGuiGraphics(), partialTick);
        com.howlingwerewolf.client.wheel.ClientSkillWheel.render(event.getGuiGraphics(), partialTick);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void skillFov(ViewportEvent.ComputeFov event) {
        ClientSkillScreenEffects.fov(event);
    }

    @SubscribeEvent
    public static void skillCamera(ViewportEvent.ComputeCameraAngles event) {
        ClientSkillScreenEffects.camera(event);
    }

    public static void useBloodyBite() {
        Minecraft minecraft = Minecraft.getInstance();
        int targetId = minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity ? hit.getEntity().getId() : -1;
        ModNetwork.CHANNEL.sendToServer(new UseAbilityPacket(WerewolfAbility.BLOODY_BITE, targetId));
    }

    @SubscribeEvent
    public static void renderWerewolfPlayer(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        var frame = FormTransitionRender.frame(player);
        if (frame != null) {
            if (!frame.vanilla(frame.to()) && frame.drawsCustom(false)) renderFormBody(event, player, frame.to(), false);
            if (!frame.vanilla(frame.from()) && frame.drawsCustom(true)) renderFormBody(event, player, frame.from(), true);
            if (!frame.vanilla(frame.from()) && !frame.vanilla(frame.to())) event.setCanceled(true);
            return;
        }
        WerewolfForm form = WerewolfSkinRenderContext.getForm(player);
        if (form == WerewolfForm.HUMAN || WerewolfSkinRenderContext.usesModernPlayerModel(player)) return;

        event.setCanceled(true);
        // Another mod is drawing our body in first person: a werewolf body would fill the camera.
        if (FirstPersonBodyCompat.active(null)) return;
        renderFormBody(event, player, form, false);
    }

    private static void renderFormBody(RenderPlayerEvent.Pre event, AbstractClientPlayer player,
                                       WerewolfForm form, boolean outgoing) {
        if (renderer == null || beastRenderer == null || quadrupedRenderer == null
                || equipmentRenderer == null) {
            Minecraft minecraft = Minecraft.getInstance();
            EntityRendererProvider.Context context = new EntityRendererProvider.Context(
                    minecraft.getEntityRenderDispatcher(), minecraft.getItemRenderer(), minecraft.getBlockRenderer(),
                    minecraft.getEntityRenderDispatcher().getItemInHandRenderer(), minecraft.getResourceManager(),
                    minecraft.getEntityModels(), minecraft.font);
            rendererContext = context;
            renderer = new WerewolfPlayerRenderer(context);
            beastRenderer = new BeastPlayerRenderer(context);
            quadrupedRenderer = new QuadrupedWerewolfRenderer(context);
            equipmentRenderer = new WerewolfEquipmentRenderer(context);
            renderer.addTransitionEquipment(equipmentRenderer);
        }

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        try {
            if (WerewolfSkinRenderContext.getModelSet(player) == WerewolfModelSet.MODERN) {
                if (modernRevision != ModernModelResources.revision()) {
                    MODERN.clear();
                    modernRevision = ModernModelResources.revision();
                }
                var modern = MODERN.computeIfAbsent(form, selected -> new ModernPlayerRenderer(rendererContext, selected));
                renderWithPass(event, player, modern, outgoing);
            } else {
                renderWithPass(event, player, switch (form) {
                    case BEAST -> beastRenderer;
                    case QUADRUPED -> quadrupedRenderer;
                    default -> renderer;
                }, outgoing);
                if (form == WerewolfForm.WEREWOLF && FormTransitionRender.frame(player) == null
                        && WerewolfEquipmentRenderer.showsEquipment(player)) {
                    equipmentRenderer.prepare(player, event.getRenderer(), event.getPartialTick());
                    renderWithPass(event, player, equipmentRenderer, outgoing);
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderWithPass(RenderPlayerEvent.Pre event, AbstractClientPlayer player,
                                       EntityRenderer<AbstractClientPlayer> body,
                                       boolean outgoing) {
        FormTransitionRender.withCustomPass(player, body, outgoing,
                () -> body.render(player, player.getYRot(), event.getPartialTick(), event.getPoseStack(),
                        event.getMultiBufferSource(), event.getPackedLight()));
    }

    @SubscribeEvent
    public static void suppressDuplicateName(RenderNameTagEvent event) {
        ClientPerception.decorate(event);
        if (event.getEntity() instanceof AbstractClientPlayer player
                && (!FormTransitionRender.drawsName(event.getEntityRenderer(), player)
                || WerewolfSkinRenderContext.isPreview(player) && WerewolfSkinRenderContext.usesModernPlayerModel(player))) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void renderWerewolfArm(RenderArmEvent event) {
        if (WerewolfSkinRenderContext.usesModernPlayerModel(event.getPlayer())) return;
        WerewolfApi.get(event.getPlayer()).ifPresent(data -> {
            if (!data.isTransformed()) return;
            if (data.isQuadrupedMode()) event.setCanceled(true);
            else if (data.getModelSet() == WerewolfModelSet.MODERN) ModernFirstPersonClawRenderer.render(event, data);
            else WerewolfFirstPersonClawRenderer.render(event, data.isBeastMode());
        });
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
        var armEvent = new RenderArmEvent(pose, event.getMultiBufferSource(), event.getPackedLight(), player, arm);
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
            ModernPlayerOverlayLayer.renderArm(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(),
                    event.getPlayer(), anchor, event.getArm(), scale, flex);
        } else if (data.getModelSet() == WerewolfModelSet.MODERN) {
            ModernFirstPersonClawRenderer.render(event, form, data.getSkinId(), scale, flex, anchor);
        } else {
            WerewolfFirstPersonClawRenderer.render(event, form == WerewolfForm.BEAST, scale, flex);
        }
    }

    private ClientForgeEvents() {}
}

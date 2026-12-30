package com.howlingwerewolf.client;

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
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.jetbrains.annotations.Nullable;

public final class ClientEvents {
    private static EntityRendererProvider.Context rendererContext;
    private static int modernRevision = -1;
    private static WerewolfPlayerRenderer renderer;
    private static BeastPlayerRenderer beastRenderer;
    private static QuadrupedWerewolfRenderer quadrupedRenderer;
    private static WerewolfEquipmentRenderer equipmentRenderer;
    private static final java.util.Map<WerewolfForm, ModernPlayerRenderer> modernRenderers = new java.util.EnumMap<>(WerewolfForm.class);
    private static ResourceKey<Level> lastClientDimension;
    private static int dimensionResyncTicks = -1;
    private static int secondDimensionResyncTicks = -1;

    public static void clientTick(Minecraft minecraft) {
        ClientPounceTarget.tick();
        ClientSkillVisuals.tick();
        ClientScentTracking.tick();
        ClientSkillScreenEffects.tick(minecraft);
        ClientInstinct.tick(minecraft);
        com.howlingwerewolf.client.music.TrialMusicEvents.tick(minecraft);
        WerewolfEyeTextures.trimCache();
        if (minecraft.player == null || minecraft.level == null) {
            lastClientDimension = null;
            dimensionResyncTicks = -1;
            ClientPerception.clear();
            com.howlingwerewolf.client.wheel.ClientSkillWheel.onLogout();
            secondDimensionResyncTicks = -1;
            return;
        }
        if (!ClientPlayNetworking.canSend(RequestWerewolfSyncPacket.TYPE)) return;

        com.howlingwerewolf.client.wheel.ClientSkillWheel.tick(minecraft);
        ResourceKey<Level> currentDimension = minecraft.level.dimension();
        if (lastClientDimension == null || !lastClientDimension.equals(currentDimension)) {
            lastClientDimension = currentDimension;
            ClientPerception.clear();
            ClientPacketHandlers.clearPendingSyncs();
            // Server-side dimension events may sync before the client has finished swapping its
            // LocalPlayer/Level. Request authoritative state shortly afterwards, then once more
            // after one second as a safety net for slower integrated/dedicated servers.
            dimensionResyncTicks = 5;
            secondDimensionResyncTicks = 20;
        }
        if (dimensionResyncTicks >= 0 && --dimensionResyncTicks == 0) {
            ClientPlayNetworking.send(new RequestWerewolfSyncPacket());
        }
        if (secondDimensionResyncTicks >= 0 && --secondDimensionResyncTicks == 0) {
            ClientPlayNetworking.send(new RequestWerewolfSyncPacket());
        }
        ClientPacketHandlers.applyPendingSyncs();
        while (ClientModEvents.OPEN_PROGRESSION.consumeClick()) {
            minecraft.setScreen(new WerewolfProgressionScreen());
        }
        while (ClientModEvents.OPEN_COMPANIONS.consumeClick()) {
            ClientPlayNetworking.send(new com.howlingwerewolf.network.CompanionActionPacket(
                    com.howlingwerewolf.network.CompanionActionPacket.Action.OPEN,
                    com.howlingwerewolf.network.CompanionActionPacket.NO_TARGET));
        }
        while (ClientModEvents.TRANSFORM.consumeClick()) {
            ClientPlayNetworking.send(new TransformRequestPacket());
        }
        while (ClientModEvents.BEAST_MODE.consumeClick()) {
            ClientPlayNetworking.send(new ToggleBeastModePacket());
        }
        while (ClientModEvents.QUADRUPED_MODE.consumeClick()) {
            ClientPlayNetworking.send(new ToggleQuadrupedModePacket());
        }
        while (ClientModEvents.NIGHT_VISION.consumeClick()) {
            ClientPlayNetworking.send(new ToggleNightVisionPacket());
        }
        while (ClientModEvents.SUMMON_WOLF_SPIRIT.consumeClick()) {
            ClientPlayNetworking.send(new UseAbilityPacket(WerewolfAbility.SUMMON_WOLF_SPIRIT));
        }
        while (ClientModEvents.BLOODY_BITE.consumeClick()) useBloodyBite();
        while (ClientModEvents.POUNCE.consumeClick()) {
            ClientPounceTarget.toggle();
        }
        while (ClientModEvents.SCENT_TRACKING.consumeClick()) {
            ClientScentTracking.onKeyPressed();
        }
        while (ClientModEvents.SEISMIC_HOWL.consumeClick()) {
            ClientPlayNetworking.send(new UseAbilityPacket(WerewolfAbility.SEISMIC_HOWL));
        }
        while (ClientModEvents.MOONBLOOD_SURGE.consumeClick()) {
            ClientPlayNetworking.send(new UseAbilityPacket(WerewolfAbility.MOONBLOOD_SURGE));
        }
    }

    public static void useBloodyBite() {
        Minecraft minecraft = Minecraft.getInstance();
        int targetId = minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity ? hit.getEntity().getId() : -1;
        ClientPlayNetworking.send(new UseAbilityPacket(WerewolfAbility.BLOODY_BITE, targetId));
    }

    private static void initializeRenderers() {
        Minecraft minecraft = Minecraft.getInstance();
        var dispatcher = minecraft.getEntityRenderDispatcher();
        rendererContext = new EntityRendererProvider.Context(dispatcher, minecraft.getItemRenderer(),
                minecraft.getBlockRenderer(), dispatcher.getItemInHandRenderer(),
                minecraft.getResourceManager(), minecraft.getEntityModels(), minecraft.font);
        renderer = new WerewolfPlayerRenderer(rendererContext);
        beastRenderer = new BeastPlayerRenderer(rendererContext);
        quadrupedRenderer = new QuadrupedWerewolfRenderer(rendererContext);
        equipmentRenderer = new WerewolfEquipmentRenderer(rendererContext);
        renderer.addTransitionEquipment(equipmentRenderer);
    }

    public static boolean renderWerewolfPlayer(PlayerRenderer vanilla, AbstractClientPlayer player, float yaw,
                                                float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var frame = FormTransitionRender.frame(player);
        if (frame != null) {
            if (!frame.vanilla(frame.to()) && frame.drawsCustom(false)) {
                renderFormBody(vanilla, player, frame.to(), false, yaw, partial, pose, buffers, light);
            }
            if (!frame.vanilla(frame.from()) && frame.drawsCustom(true)) {
                renderFormBody(vanilla, player, frame.from(), true, yaw, partial, pose, buffers, light);
            }
            return !frame.vanilla(frame.from()) && !frame.vanilla(frame.to());
        }
        WerewolfForm form = WerewolfSkinRenderContext.getForm(player);
        if (form == WerewolfForm.HUMAN || WerewolfSkinRenderContext.usesModernPlayerModel(player)) return false;
        // The transformed body would fill the camera during another mod's first-person pass.
        if (FirstPersonBodyCompat.active(null)) return true;
        renderFormBody(vanilla, player, form, false, yaw, partial, pose, buffers, light);
        return true;
    }

    private static void renderFormBody(PlayerRenderer vanilla, AbstractClientPlayer player, WerewolfForm form,
                                       boolean outgoing, float yaw, float partial, PoseStack pose,
                                       MultiBufferSource buffers, int light) {
        if (rendererContext == null) initializeRenderers();

        pose.pushPose();
        try {
            if (WerewolfSkinRenderContext.getModelSet(player) == WerewolfModelSet.MODERN) {
                if (modernRevision != ModernModelResources.revision()) {
                    modernRenderers.clear();
                    modernRevision = ModernModelResources.revision();
                }
                var modern = modernRenderers.computeIfAbsent(form, selected -> new ModernPlayerRenderer(rendererContext, selected));
                renderWithPass(modern, player, outgoing, yaw, partial, pose, buffers, light);
            } else {
                renderWithPass(switch (form) {
                    case BEAST -> beastRenderer;
                    case QUADRUPED -> quadrupedRenderer;
                    default -> renderer;
                }, player, outgoing, yaw, partial, pose, buffers, light);
                if (form == WerewolfForm.WEREWOLF && FormTransitionRender.frame(player) == null
                        && WerewolfEquipmentRenderer.showsEquipment(player)) {
                    equipmentRenderer.prepare(player, vanilla, partial);
                    renderWithPass(equipmentRenderer, player, outgoing, yaw, partial, pose, buffers, light);
                }
            }
        } finally {
            pose.popPose();
        }
    }

    private static void renderWithPass(EntityRenderer<AbstractClientPlayer> body, AbstractClientPlayer player,
                                       boolean outgoing, float yaw, float partial, PoseStack pose,
                                       MultiBufferSource buffers, int light) {
        FormTransitionRender.withCustomPass(player, body, outgoing,
                () -> body.render(player, yaw, partial, pose, buffers, light));
    }

    record MainHandPresentation(WerewolfData data, @Nullable FirstPersonTransformAnimator.Frame frame) {}

    static @Nullable MainHandPresentation emptyMainHandPresentation(
            AbstractClientPlayer player, ItemStack renderedStack, float partialTick) {
        if (!renderedStack.isEmpty() || player.isInvisible() || player.isScoping()) return null;
        WerewolfData data = WerewolfApi.get(player).orElse(null);
        if (data == null) return null;
        var frame = ClientFormPresentation.handFrame(player, partialTick);
        if (frame == null && (!data.isTransformed() || WerewolfSkinRenderContext.usesModernPlayerModel(player))) return null;
        return new MainHandPresentation(data, frame);
    }

    /** Draws the empty main hand with vanilla placement before other player renderers can replace it. */
    public static boolean renderWerewolfHand(AbstractClientPlayer player, ItemStack renderedStack, float partialTick,
                                             float swing, float equipProgress,
                                             PoseStack pose, MultiBufferSource buffers, int light) {
        if (renderedStack.isEmpty() && MoonfallActor.hands(player, partialTick, equipProgress, pose, buffers, light)) return true;
        var hand = emptyMainHandPresentation(player, renderedStack, partialTick);
        if (hand == null) return false;
        var frame = hand.frame();
        var data = hand.data();
        if (frame == null && data.isQuadrupedMode()) return true;
        HumanoidArm arm = player.getMainArm();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float root = Mth.sqrt(swing);
        pose.pushPose();
        try {
            if (frame != null) frame.moveHand(pose, arm);
            // ItemInHandRenderer.renderPlayerArm placement, with the current swing and equip progress.
            pose.translate(side * (-0.3F * Mth.sin(root * (float) Math.PI) + 0.64000005F),
                    0.4F * Mth.sin(root * (float) Math.TAU) - 0.6F - equipProgress * 0.6F,
                    -0.4F * Mth.sin(swing * (float) Math.PI) - 0.71999997F);
            pose.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
            pose.mulPose(Axis.YP.rotationDegrees(side * Mth.sin(root * (float) Math.PI) * 70.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(side * Mth.sin(swing * swing * (float) Math.PI) * -20.0F));
            pose.translate(-side, 3.6F, 3.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 120.0F));
            pose.mulPose(Axis.XP.rotationDegrees(200.0F));
            pose.mulPose(Axis.YP.rotationDegrees(side * -135.0F));
            pose.translate(side * 5.6F, 0.0F, 0.0F);
            var event = new ArmRenderContext(player, arm, pose, buffers, light);
            if (frame != null) renderTransformingHand(event, data, frame);
            else if (data.getModelSet() == WerewolfModelSet.MODERN) ModernFirstPersonClawRenderer.render(event, data);
            else WerewolfFirstPersonClawRenderer.render(event, data.isBeastMode());
        } finally {
            pose.popPose();
        }
        return true;
    }

    private static void renderTransformingHand(ArmRenderContext event, WerewolfData data,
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

    private static void drawTransformArm(ArmRenderContext event, WerewolfData data, ModelPart anchor,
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

    private ClientEvents() {}
}

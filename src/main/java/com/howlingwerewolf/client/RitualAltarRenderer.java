package com.howlingwerewolf.client;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Renders altar offerings and their convergence during trial activation. */
public final class RitualAltarRenderer implements BlockEntityRenderer<RitualAltarBlockEntity> {
    private final ItemRenderer itemRenderer;

    public RitualAltarRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public AABB getRenderBoundingBox(RitualAltarBlockEntity altar) {
        // The activation renderer draws offerings up to three blocks from the center.
        return altar.isCentral() && altar.isTrialActive()
                ? new AABB(altar.getBlockPos()).inflate(4.0D, 4.0D, 4.0D)
                : BlockEntityRenderer.super.getRenderBoundingBox(altar);
    }

    @Override
    public void render(RitualAltarBlockEntity altar, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (ClientEffectStyle.current().usesWorldGeometry() && altar.isCentral() && altar.isCompanionRitualActive()) {
            float ticks = (float) altar.clientRitualAge(altar.getLevel().getGameTime() + (double) partialTick, true);
            float progress = Math.min(1, ticks / com.howlingwerewolf.companion.CompanionRitual.DURATION);
            renderStack(new ItemStack(ModItems.MOONBANE_PEARL.get()), poseStack, buffer, packedLight, 0.5, 1 + progress * 2, 0.5, ticks * 4, 0.8F);
            ItemStack flower = new ItemStack(com.howlingwerewolf.content.ModBlocks.WOLFSBANE.get());
            for (int i = 0; i < 4; i++) {
                double angle = i * Math.PI / 2 + ticks * 0.04;
                double radius = 3 * (1 - progress);
                renderStack(flower, poseStack, buffer, packedLight, 0.5 + Math.cos(angle) * radius,
                        1 + progress * 1.8, 0.5 + Math.sin(angle) * radius, ticks * 3, 0.6F);
            }
            return;
        }
        if (ClientEffectStyle.current().usesWorldGeometry() && altar.isCentral() && altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION) {
            renderActivation(altar, partialTick, poseStack, buffer, packedLight);
            return;
        }
        if (!altar.getOffering().isEmpty()) {
            float time = altar.getLevel() == null ? 0.0F
                    : altar.getLevel().getGameTime() + partialTick;
            renderStack(altar.getOffering(), poseStack, buffer, packedLight,
                    0.5D, 1.0D + Math.sin(time * 0.08D) * 0.08D, 0.5D,
                    time * 2.5F, 0.8F);
        }
    }

    private void renderActivation(RitualAltarBlockEntity altar, float partialTick, PoseStack poseStack,
                                  MultiBufferSource buffer, int packedLight) {
        float ticks = (float) altar.clientRitualAge(altar.getLevel().getGameTime() + (double) partialTick, false);
        int convergence = ClientRitualVisuals.convergenceStart(altar);
        List<ItemStack> offerings = altar.getStageOfferings();
        var stage = altar.getStageType();
        MoonOathRitual ritual = stage == null ? MoonOathRitual.ALPHA_TRIAL : stage.ritual();
        float badgeRise = Math.min(1.0F, ticks / convergence);
        double badgeY = 1.0D + badgeRise * 1.35D;
        renderStack(offerings.isEmpty() ? new ItemStack(ritual.centerOffering()) : offerings.getFirst(), poseStack, buffer,
                packedLight, 0.5D, badgeY, 0.5D, ticks * 2.4F, 0.9F);

        if (ticks < convergence) return;
        float progress = Math.min(1.0F, (ticks - convergence) / (altar.getActivationTicks() - convergence));
        double travel = progress * progress;
        double twist = ticks * (0.07 + progress * 0.18);
        for (int i = 0; i < 4; i++) {
            Vec3 from = ClientRitualVisuals.outer(new Vec3(0.5, 1.0, 0.5), i);
            Vec3 to = new Vec3(0.5, 4.5, 0.5);
            Vec3 point = ClientRitualVisuals.arcPoint(from, to, travel, 1.4)
                    .add(Math.cos(twist + i) * 0.34 * Math.sin(Math.PI * travel), 0,
                         Math.sin(twist + i) * 0.34 * Math.sin(Math.PI * travel));
            ItemStack outer = offerings.size() > i + 1 ? offerings.get(i + 1) : new ItemStack(ritual.outerOffering(i));
            renderStack(outer, poseStack, buffer,
                    packedLight, point.x, point.y, point.z, (float) Math.toDegrees(-twist), 0.65F);
        }
    }

    private void renderStack(ItemStack stack, PoseStack poseStack, MultiBufferSource buffer,
                             int packedLight, double x, double y, double z, float rotation,
                             float scale) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        poseStack.scale(scale, scale, scale);
        itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, null, 0);
        poseStack.popPose();
    }
}

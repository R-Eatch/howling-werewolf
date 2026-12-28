/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter.client;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Renders placed Eclipse Silver Cores (1..4) and the Alpha Werewolf Badge hovering over a Silver-Oath
 * Tempering Anvil, and animates their dramatic spiral ascension during the 10-second Hunter Alpha Trial ritual.
 */
public final class SilverForgeAnvilRenderer implements
        BlockEntityRenderer<SilverForgeBlockEntity, SilverForgeAnvilRenderer.State> {
    private final ItemModelResolver resolver;

    public SilverForgeAnvilRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        int phase;
        int cores;
        boolean badge;
        final ItemStackRenderState contractModel = new ItemStackRenderState();
        double gameTime;
        double ritualAge;
        final ItemStackRenderState coreModel = new ItemStackRenderState();
        final ItemStackRenderState badgeModel = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SilverForgeBlockEntity anvil, State state, float partialTick,
                                   Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(anvil, state, partialTick, cameraPosition, breaking);
        var level = anvil.getLevel();
        state.phase = anvil.getTrialPhase();
        var contract = anvil.isContractTrialActive() ? anvil.getActiveContract() : anvil.getPlacedContract();
        resolver.updateForTopItem(state.contractModel, SilverForgeBlockEntity.contractStack(contract),
                ItemDisplayContext.GROUND, level, null, 0);
        state.cores = anvil.getPlacedCores();
        state.badge = anvil.hasAlphaBadge();
        state.gameTime = level == null ? 0 : level.getGameTime() + (double) partialTick;
        state.ritualAge = anvil.clientRitualAge(state.gameTime);
        resolver.updateForTopItem(state.coreModel, new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get()),
                ItemDisplayContext.GROUND, level, null, 0);
        resolver.updateForTopItem(state.badgeModel, new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get()),
                ItemDisplayContext.GROUND, level, null, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector buffer, CameraRenderState camera) {
        int packedLight = state.lightCoords;
        double gameTime = state.gameTime;
        if (state.phase == SilverForgeBlockEntity.PHASE_ACTIVATION) {
            renderActivationCeremony(state, poseStack, buffer, packedLight);
            return;
        }
        if (state.phase == SilverForgeBlockEntity.PHASE_CONTRACT_ACTIVATION) {
            renderContractActivationCeremony(state, poseStack, buffer, packedLight);
            return;
        }
        if (state.phase != SilverForgeBlockEntity.PHASE_IDLE) return;
        if (!state.contractModel.isEmpty()) {
            double y = 1.28D + Math.sin(gameTime * 0.09D) * 0.06D;
            renderStack(state.contractModel, poseStack, buffer, packedLight, 0.5D, y, 0.5D, (float) (gameTime * 2.6D), 0.88F);
            return;
        }
        int cores = state.cores;
        if (cores > 0) {
            ItemStackRenderState coreStack = state.coreModel;
            for (int i = 0; i < cores; i++) {
                double angle = (Math.PI * 2.0D * i / Math.max(1, cores)) + gameTime * 0.045D;
                double radius = cores == 1 ? 0.0D : 0.42D;
                double x = 0.5D + Math.cos(angle) * radius;
                double z = 0.5D + Math.sin(angle) * radius;
                double y = 1.16D + Math.sin(gameTime * 0.10D + i * 1.57D) * 0.06D;
                renderStack(coreStack, poseStack, buffer, packedLight, x, y, z, (float) (gameTime * 3.0D + i * 90.0D), 0.62F);
            }
        }
        if (state.badge) {
            ItemStackRenderState badgeStack = state.badgeModel;
            double y = (cores > 0 ? 1.54D : 1.28D) + Math.sin(gameTime * 0.08D) * 0.07D;
            renderStack(badgeStack, poseStack, buffer, packedLight, 0.5D, y, 0.5D, (float) (gameTime * 2.4D), 0.85F);
        }
    }

    private void renderContractActivationCeremony(State state,
                                                  PoseStack poseStack, SubmitNodeCollector buffer, int packedLight) {
        double ticks = state.ritualAge;
        double total = HunterTrialManager.ACTIVATION_TICKS;
        if (ticks >= total) return;
        ItemStackRenderState contract = state.contractModel;
        if (contract.isEmpty()) return;
        double prog = Mth.clamp(ticks / Math.max(1.0D, total - 6.0D), 0.0D, 1.0D);
        double ease = 1.0D - (1.0D - prog) * (1.0D - prog);
        double y = 1.32D + ease * 3.10D;
        float scale = 0.90F + (float) Math.sin(prog * Math.PI) * 0.28F;
        if (ticks > total - 10.0D) {
            scale *= (float) Mth.clamp((total - ticks) / 10.0D, 0.05D, 1.0D);
        }
        renderStack(contract, poseStack, buffer, packedLight, 0.5D, y, 0.5D,
                (float) (ticks * (4.5D + prog * 16.0D)), scale);
    }

    private void renderActivationCeremony(State state,
                                          PoseStack poseStack, SubmitNodeCollector buffer, int packedLight) {
        double ticks = state.ritualAge;
        double total = HunterAlphaTrialManager.ACTIVATION_TICKS;
        double conv = HunterAlphaTrialManager.CONVERGENCE_START;
        if (ticks >= total) return;

        ItemStackRenderState badge = state.badgeModel;
        ItemStackRenderState core = state.coreModel;

        // Badge rises smoothly to the singularity apex (y = 5.4) with accelerating spin
        double badgeProg = Mth.clamp(ticks / (total - 10.0D), 0.0D, 1.0D);
        double badgeEase = 1.0D - (1.0D - badgeProg) * (1.0D - badgeProg);
        double badgeY = 1.48D + badgeEase * 3.92D;
        float badgeScale = 0.88F + (float) Math.sin(badgeProg * Math.PI) * 0.30F;
        if (ticks > total - 16.0D) {
            badgeScale *= (float) Mth.clamp((total - ticks) / 16.0D, 0.05D, 1.0D);
        }
        renderStack(badge, poseStack, buffer, packedLight, 0.5D, badgeY, 0.5D,
                (float) (ticks * (3.5D + badgeProg * 14.0D)), badgeScale);

        // 4 Eclipse Silver Cores expand outward during Act 1, then spiral inward & upward into the Singularity!
        double coreRadius;
        double coreY;
        double spinSpeed;
        if (ticks < conv) {
            double p = Mth.clamp(ticks / conv, 0.0D, 1.0D);
            double ease = p * p * (3.0D - 2.0D * p);
            coreRadius = Mth.lerp(ease, 0.42D, 3.0D);
            coreY = Mth.lerp(ease, 1.16D, 2.35D);
            spinSpeed = 0.06D + ease * 0.06D;
        } else {
            double p = Mth.clamp((ticks - conv) / Math.max(1.0D, total - conv), 0.0D, 1.0D);
            double ease = p * p;
            coreRadius = Mth.lerp(ease, 3.0D, 0.12D);
            coreY = Mth.lerp(1.0D - (1.0D - p) * (1.0D - p), 2.35D, 5.40D) + Math.sin(p * Math.PI) * 0.85D;
            spinSpeed = 0.12D + p * 0.24D;
        }
        float coreScale = 0.68F * (ticks > total - 14.0D ? (float) Mth.clamp((total - ticks) / 14.0D, 0.1D, 1.0D) : 1.0F);
        for (int i = 0; i < SilverForgeBlockEntity.REQUIRED_CORES; i++) {
            double angle = (Math.PI * 0.5D * i) + ticks * spinSpeed;
            double x = 0.5D + Math.cos(angle) * coreRadius;
            double z = 0.5D + Math.sin(angle) * coreRadius;
            double bob = Math.sin(ticks * 0.18D + i * 1.57D) * 0.14D;
            renderStack(core, poseStack, buffer, packedLight, x, coreY + bob, z,
                    (float) (-ticks * 6.0D + i * 90.0D), coreScale);
        }
    }

    private void renderStack(ItemStackRenderState stack, PoseStack poseStack, SubmitNodeCollector buffer,
                             int packedLight, double x, double y, double z, float rotationDeg, float scale) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDeg));
        poseStack.scale(scale, scale, scale);
        stack.submit(poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.trial.MoonOathRitual;
import com.howlingwerewolf.trial.RitualAltarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Renders offerings and the original badge/pearl convergence using extracted item states. */
public final class RitualAltarRenderer implements BlockEntityRenderer<RitualAltarBlockEntity, RitualAltarRenderer.State> {
    private final ItemModelResolver itemModelResolver;
    public RitualAltarRenderer(BlockEntityRendererProvider.Context context) { itemModelResolver = context.itemModelResolver(); }
    public static final class State extends BlockEntityRenderState {
        boolean activation;
        boolean companion;
        float companionTicks;
        float ritualTicks;
        float time;
        int activationTicks;
        int convergenceStart;
        final ItemStackRenderState offering = new ItemStackRenderState();
        final ItemStackRenderState centerOffering = new ItemStackRenderState();
        final ItemStackRenderState[] outerOfferings = {
                new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()
        };
        final ItemStackRenderState pearl = new ItemStackRenderState();
        final ItemStackRenderState flower = new ItemStackRenderState();
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(RitualAltarBlockEntity altar, State state, float partialTick,
                                              Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(altar, state, partialTick, cameraPosition, breaking);
        boolean enhanced = ClientEffectStyle.current().usesWorldGeometry();
        state.activation = enhanced && altar.isCentral() && altar.getTrialPhase() == RitualAltarBlockEntity.PHASE_ACTIVATION;
        state.companion = enhanced && altar.isCentral() && altar.isCompanionRitualActive();
        double time = altar.getLevel() == null ? 0 : altar.getLevel().getGameTime() + (double) partialTick;
        state.companionTicks = (float) altar.clientRitualAge(time, true);
        state.ritualTicks = (float) altar.clientRitualAge(time, false);
        state.time = (float) (time % 24000);
        itemModelResolver.updateForTopItem(state.offering, altar.getOffering(), ItemDisplayContext.GROUND,
                altar.getLevel(), null, 0);
        if (state.activation) {
            state.activationTicks = altar.getActivationTicks();
            state.convergenceStart = ClientRitualVisuals.convergenceStart(altar);
            var stage = altar.getStageType();
            var ritual = stage == null ? MoonOathRitual.ALPHA_TRIAL : stage.ritual();
            var offerings = altar.getStageOfferings();
            var center = offerings.isEmpty() ? new ItemStack(ritual.centerOffering()) : offerings.getFirst();
            itemModelResolver.updateForTopItem(state.centerOffering, center, ItemDisplayContext.GROUND,
                    altar.getLevel(), null, 0);
            for (int i = 0; i < state.outerOfferings.length; i++) {
                var outer = offerings.size() > i + 1 ? offerings.get(i + 1) : new ItemStack(ritual.outerOffering(i));
                itemModelResolver.updateForTopItem(state.outerOfferings[i], outer, ItemDisplayContext.GROUND,
                        altar.getLevel(), null, 0);
            }
        }
        itemModelResolver.updateForTopItem(state.pearl, new ItemStack(ModItems.MOONBANE_PEARL.get()),
                ItemDisplayContext.GROUND, altar.getLevel(), null, 0);
        itemModelResolver.updateForTopItem(state.flower, new ItemStack(com.howlingwerewolf.content.ModBlocks.WOLFSBANE.get().asItem()),
                ItemDisplayContext.GROUND, altar.getLevel(), null, 0);
    }
    // The activation pearls orbit three blocks away from the altar's own block bounds.
    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.companion) {
            float progress = Math.min(1, state.companionTicks / com.howlingwerewolf.companion.CompanionRitual.DURATION);
            renderStack(state.pearl, pose, collector, state.lightCoords, 0.5, 1 + progress * 2, 0.5, state.companionTicks * 4, 0.8F);
            for (int i = 0; i < 4; i++) {
                double angle = i * Math.PI / 2 + state.companionTicks * 0.04;
                double radius = 3 * (1 - progress);
                renderStack(state.flower, pose, collector, state.lightCoords, 0.5 + Math.cos(angle) * radius,
                        1 + progress * 1.8, 0.5 + Math.sin(angle) * radius, state.companionTicks * 3, 0.6F);
            }
        } else if (state.activation) {
            float ticks = state.ritualTicks;
            int convergence = state.convergenceStart;
            float badgeRise = Math.min(1.0F, ticks / convergence);
            renderStack(state.centerOffering, pose, collector, state.lightCoords,
                    0.5D, 1.0D + badgeRise * 1.35D, 0.5D, ticks * 2.4F, 0.9F);
            if (ticks < convergence) return;
            double progress = Math.min(1.0, (ticks - convergence) / (state.activationTicks - convergence));
            double travel = progress * progress;
            double twist = ticks * (0.07 + progress * 0.18);
            for (int i = 0; i < 4; i++) {
                Vec3 from = ClientRitualVisuals.outer(new Vec3(0.5, 1.0, 0.5), i);
                Vec3 point = ClientRitualVisuals.arcPoint(from, new Vec3(0.5, 4.5, 0.5), travel, 1.4)
                        .add(Math.cos(twist + i) * 0.34 * Math.sin(Math.PI * travel), 0,
                             Math.sin(twist + i) * 0.34 * Math.sin(Math.PI * travel));
                renderStack(state.outerOfferings[i], pose, collector, state.lightCoords,
                        point.x, point.y, point.z, (float) Math.toDegrees(-twist), 0.65F);
            }
        } else if (!state.offering.isEmpty()) {
            renderStack(state.offering, pose, collector, state.lightCoords,
                    0.5D, 1.0D + Math.sin(state.time * 0.08D) * 0.08D, 0.5D, state.time * 2.5F, 0.8F);
        }
    }
    private void renderStack(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector,
                             int light, double x, double y, double z, float rotation, float scale) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.rotate(Axis.YP.rotationDegrees(rotation));
        pose.scale(scale, scale, scale);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

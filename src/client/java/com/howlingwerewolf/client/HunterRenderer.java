package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.HunterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

public final class HunterRenderer extends WerewolfLivingRenderer<HunterEntity, HunterRenderState, HunterModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            HowlingWerewolf.MOD_ID, "textures/entity/hunter.png");
    private static final Identifier WATCHER_TEXTURE = Identifier.fromNamespaceAndPath(
            HowlingWerewolf.MOD_ID, "textures/entity/hunter_watcher.png");

    private HunterModel hunterModel;
    private HunterModel watcherModel;
    private int modelRevision;

    public HunterRenderer(EntityRendererProvider.Context context) {
        super(context, new HunterModel(HunterModelResources.bakeHunter(false)), 0.5F, HunterRenderState::new);
        hunterModel = model;
        watcherModel = new HunterModel(HunterModelResources.bakeHunter(true));
        modelRevision = HunterModelResources.revision();
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()));
    }

    @Override
    protected boolean shouldShowName(HunterEntity hunter, double distance) {
        if (hunter.hasCustomName() && hunter.isCustomNameVisible()) return true;
        return super.shouldShowName(hunter, distance) && (hunter.shouldShowName()
                || hunter.hasCustomName() && entityRenderDispatcher.crosshairPickEntity == hunter);
    }

    @Override
    public void submit(HunterRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int revision = HunterModelResources.revision();
        if (revision != modelRevision) {
            hunterModel = new HunterModel(HunterModelResources.bakeHunter(false));
            watcherModel = new HunterModel(HunterModelResources.bakeHunter(true));
            model = hunterModel;
            modelRevision = revision;
        }
        HunterModel previous = model;
        model = state.trialHunter ? watcherModel : hunterModel;
        try {
            super.submit(state, pose, collector, camera);
        } finally {
            model = previous;
        }
    }

    @Override
    public void extractRenderState(HunterEntity entity, HunterRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.trialHunter = entity.isTrialHunter();
        if (entity.holdsHunterCrossbow()) {
            var pose = entity.isUsingItem() ? net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_CHARGE
                    : net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
            if (entity.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) state.rightArmPose = pose;
            else state.leftArmPose = pose;
        }
    }

    @Override
    public Identifier getTextureLocation(HunterRenderState state) {
        return state.trialHunter ? WATCHER_TEXTURE : TEXTURE;
    }
}

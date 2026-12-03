package com.howlingwerewolf.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.entity.HunterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public final class HunterRenderer extends HumanoidMobRenderer<HunterEntity, HunterModel<HunterEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            HowlingWerewolf.MOD_ID, "textures/entity/hunter.png");
    /** The Silver-Oath Watcher of the Alpha Trial wears the same cut in silver-trimmed colors. */
    private static final ResourceLocation WATCHER_TEXTURE = new ResourceLocation(
            HowlingWerewolf.MOD_ID, "textures/entity/hunter_watcher.png");

    private HunterModel<HunterEntity> hunterModel;
    private HunterModel<HunterEntity> watcherModel;
    private int modelRevision;

    public HunterRenderer(EntityRendererProvider.Context context) {
        super(context, new HunterModel<>(HunterModelResources.bakeHunter(false)), 0.5F);
        hunterModel = model;
        watcherModel = new HunterModel<>(HunterModelResources.bakeHunter(true));
        modelRevision = HunterModelResources.revision();
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public void render(HunterEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        int revision = HunterModelResources.revision();
        if (revision != modelRevision) {
            hunterModel = new HunterModel<>(HunterModelResources.bakeHunter(false));
            watcherModel = new HunterModel<>(HunterModelResources.bakeHunter(true));
            model = hunterModel;
            modelRevision = revision;
        }
        HunterModel<HunterEntity> previous = model;
        model = entity.isTrialHunter() ? watcherModel : hunterModel;
        try {
            super.render(entity, yaw, partialTick, pose, buffers, light);
        } finally {
            model = previous;
        }
    }

    @Override
    protected boolean shouldShowName(HunterEntity entity) {
        return entity.hasCustomName() && entity.isCustomNameVisible() || super.shouldShowName(entity);
    }

    @Override
    protected void scale(HunterEntity entity, PoseStack pose, float partialTick) {
        super.scale(entity, pose, partialTick);
        float size = entity.getScale();
        pose.scale(size, size, size);
    }

    @Override
    public ResourceLocation getTextureLocation(HunterEntity entity) {
        return entity.isTrialHunter() ? WATCHER_TEXTURE : TEXTURE;
    }
}

package com.howlingwerewolf.client;

import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public final class HunterCaptainRenderer extends HumanoidMobRenderer<SettlementLeaderEntity, HunterModel<SettlementLeaderEntity>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("howlingwerewolf", "textures/entity/hunter_captain.png");
    private int modelRevision;

    public HunterCaptainRenderer(EntityRendererProvider.Context context) {
        super(context, new HunterModel<>(HunterModelResources.bakeCaptain()), 0.5F);
        modelRevision = HunterModelResources.revision();
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public void render(SettlementLeaderEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        int revision = HunterModelResources.revision();
        if (revision != modelRevision) {
            model = new HunterModel<>(HunterModelResources.bakeCaptain());
            modelRevision = revision;
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(SettlementLeaderEntity entity) { return TEXTURE; }
}

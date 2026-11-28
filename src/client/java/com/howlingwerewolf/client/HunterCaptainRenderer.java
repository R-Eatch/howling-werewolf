package com.howlingwerewolf.client;

import com.howlingwerewolf.entity.SettlementLeaderEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

public final class HunterCaptainRenderer extends WerewolfLivingRenderer<SettlementLeaderEntity, HunterRenderState, HunterModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("howlingwerewolf", "textures/entity/hunter_captain.png");

    private int modelRevision;

    public HunterCaptainRenderer(EntityRendererProvider.Context context) {
        super(context, new HunterModel(HunterModelResources.bakeCaptain()), 0.5F, HunterRenderState::new);
        modelRevision = HunterModelResources.revision();
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()));
    }

    @Override
    public void submit(HunterRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int revision = HunterModelResources.revision();
        if (revision != modelRevision) {
            model = new HunterModel(HunterModelResources.bakeCaptain());
            modelRevision = revision;
        }
        super.submit(state, pose, collector, camera);
    }

    @Override public Identifier getTextureLocation(HunterRenderState state) { return TEXTURE; }
}

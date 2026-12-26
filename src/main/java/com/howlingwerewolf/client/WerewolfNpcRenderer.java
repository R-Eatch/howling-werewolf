package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.WerewolfModelSet;
import com.howlingwerewolf.entity.WerewolfNpcAppearance;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** The server's tracked appearance is the only NPC model selector. */
class WerewolfNpcRenderer<T extends LivingEntity & WerewolfNpcAppearance> extends LivingEntityRenderer<T, EntityModel<T>> {
    private final EntityModel<T> classic;
    private ModernPlayerModel<T> modern;
    private final WerewolfForm form;
    private int revision = -1;

    WerewolfNpcRenderer(EntityRendererProvider.Context context, WerewolfForm form, float shadow) {
        super(context, classicModel(form), shadow);
        classic = model;
        this.form = form;
        addLayer(new WerewolfEyeGlowLayer<>(this,
                entity -> !entity.isSleeping() && com.howlingwerewolf.HWConfig.SPEC.isLoaded() && com.howlingwerewolf.HWConfig.NPC_GLOWING_EYES.get(),
                entity -> WerewolfEyeTextures.resolve(entity.getNpcSkinId(), entity.getNpcModelSet(), form)));
    }

    private static <T extends LivingEntity> EntityModel<T> classicModel(WerewolfForm form) {
        return switch (form) {
            case BEAST -> new BeastPlayerModel<>(BeastPlayerModel.createBodyLayer().bakeRoot());
            case QUADRUPED -> new QuadrupedWerewolfModel<>(QuadrupedWerewolfModel.createBodyLayer().bakeRoot());
            default -> new WerewolfPlayerModel<>(WerewolfPlayerModel.createBodyLayer().bakeRoot());
        };
    }

    @Override public void render(T entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (entity.getNpcModelSet() == WerewolfModelSet.MODERN) {
            if (revision != ModernModelResources.revision()) {
                modern = new ModernPlayerModel<>(form);
                revision = ModernModelResources.revision();
            }
            model = modern;
        } else model = classic;
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    /** Mob name rules: no tag without a custom name, and a custom name shows when aimed at or marked visible. */
    @Override protected boolean shouldShowName(T entity) {
        return entity.hasCustomName() && (entity.isCustomNameVisible()
                || super.shouldShowName(entity) && entity == entityRenderDispatcher.crosshairPickEntity);
    }

    @Override
    protected void scale(T entity, PoseStack pose, float partialTick) {
        super.scale(entity, pose, partialTick);
        if (entity instanceof com.howlingwerewolf.entity.WerewolfEntity werewolf) {
            float size = werewolf.getScale();
            pose.scale(size, size, size);
        } else if (entity instanceof com.howlingwerewolf.entity.TribeWerewolfEntity tribe) {
            float size = tribe.getScale();
            pose.scale(size, size, size);
        }
    }

    @Override public ResourceLocation getTextureLocation(T entity) {
        return WerewolfSkinCatalog.texture(entity.getNpcSkinId(), entity.getNpcModelSet(), form);
    }

    ModernPlayerModel<T> modernModel() { return model == modern ? modern : null; }
}

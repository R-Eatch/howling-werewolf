package com.howlingwerewolf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Predicate;

/** Emissive eye overlay rendered with vanilla's RenderType.eyes (same pipeline as Enderman/Spider eyes). */
final class WerewolfEyeGlowLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private final Predicate<T> enabled;
    private final Function<T, @Nullable ResourceLocation> eyeTexture;

    WerewolfEyeGlowLayer(RenderLayerParent<T, M> parent, Predicate<T> enabled,
                         Function<T, @Nullable ResourceLocation> eyeTexture) {
        super(parent);
        this.enabled = enabled;
        this.eyeTexture = eyeTexture;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !enabled.test(entity)) return;
        ResourceLocation texture = eyeTexture.apply(entity);
        if (texture == null) return;
        VertexConsumer consumer = buffers.getBuffer(RenderType.eyes(texture));
        boolean surging = ClientSkillVisuals.hasMoonbloodEyes(entity);
        getParentModel().renderToBuffer(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                1.0F, surging ? 43 / 255.0F : 1.0F, surging ? 67 / 255.0F : 1.0F, 1.0F);
    }
}

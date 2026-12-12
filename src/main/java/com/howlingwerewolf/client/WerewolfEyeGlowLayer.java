package com.howlingwerewolf.client;

import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.form.InstinctRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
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

/** Emissive eye overlay shared by the Classic and Modern renderers. */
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
        boolean feral = entity instanceof AbstractClientPlayer player && player.isAlive()
                && !WerewolfSkinRenderContext.isPreview(player) && WerewolfApi.get(player)
                .map(data -> data.isTransformed() && InstinctRules.stage(player, data) == Stage.FERAL).orElse(false);
        // Additive eyes would blend the yellow base iris into orange in daylight.
        VertexConsumer consumer = buffers.getBuffer(feral ? RenderType.entityTranslucentEmissive(texture, false)
                : RenderType.eyes(texture));
        boolean surging = ClientSkillVisuals.hasMoonbloodEyes(entity);
        getParentModel().renderToBuffer(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                1.0F, feral ? 12 / 255.0F : surging ? 43 / 255.0F : 1.0F,
                feral ? 24 / 255.0F : surging ? 67 / 255.0F : 1.0F, 1.0F);
    }
}

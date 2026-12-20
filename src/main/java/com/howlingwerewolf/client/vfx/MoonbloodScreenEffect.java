/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.HowlingWerewolf;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;

/** Composites Moonblood onto the rendered first-person world before vanilla draws the HUD. */
public final class MoonbloodScreenEffect implements AutoCloseable {
    public record Frame(float time, float surge, float heartbeat, float frost, float flash) {}

    private static final String UNIFORMS = "MoonbloodScreen";
    private static final int UNIFORM_BYTES = 8 * Float.BYTES;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "pipeline/moonblood_screen"))
            .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, "post/moonblood_screen"))
            .withCull(false)
            .withSampler("InSampler")
            .withUniform(UNIFORMS, UniformType.UNIFORM_BUFFER)
            .build();

    private static boolean hudFallback = true;

    private @Nullable TextureTarget sceneCopy;
    private @Nullable MappableRingBuffer uniforms;

    public static boolean usesHudFallback() { return hudFallback; }

    public static @Nullable Frame prepare(@Nullable Frame frame, RenderTarget target) {
        var view = target.getColorTextureView();
        var override = RenderSystem.outputColorTextureOverride;
        var texture = target.getColorTexture();
        hudFallback = frame == null || view == null || texture == null || texture.getFormat() != TextureFormat.RGBA8
                || (texture.usage() & GpuTexture.USAGE_COPY_SRC) == 0
                || (override != null && override != view)
                || !RenderSystem.getDevice().precompilePipeline(PIPELINE).isValid();
        return hudFallback ? null : frame;
    }

    public void draw(Frame frame, RenderTarget target) {
        if (sceneCopy == null) {
            sceneCopy = new TextureTarget("Howling Werewolf Moonblood scene", target.width, target.height, false);
        } else if (sceneCopy.width != target.width || sceneCopy.height != target.height) {
            sceneCopy.resize(target.width, target.height);
        }
        if (uniforms == null) {
            uniforms = new MappableRingBuffer(() -> "Howling Werewolf Moonblood uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, UNIFORM_BYTES);
        }

        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(target.getColorTexture(), sceneCopy.getColorTexture(),
                0, 0, 0, 0, 0, target.width, target.height);
        var uniform = uniforms.currentBuffer();
        try (var mapped = encoder.mapBuffer(uniform, false, true)) {
            Std140Builder.intoBuffer(mapped.data())
                    .putVec4(frame.time(), frame.surge(), frame.heartbeat(), frame.frost())
                    .putVec4(1.0F, 58.0F / 255.0F, 78.0F / 255.0F, frame.flash());
        }
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (var pass = encoder.createRenderPass(() -> "Howling Werewolf Moonblood screen",
                target.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.bindTexture("InSampler", sceneCopy.getColorTextureView(), sampler);
            pass.setUniform(UNIFORMS, uniform);
            pass.draw(0, 3);
        }
        uniforms.rotate();
    }

    @Override
    public void close() {
        if (sceneCopy != null) {
            sceneCopy.destroyBuffers();
            sceneCopy = null;
        }
        if (uniforms != null) {
            uniforms.close();
            uniforms = null;
        }
    }
}

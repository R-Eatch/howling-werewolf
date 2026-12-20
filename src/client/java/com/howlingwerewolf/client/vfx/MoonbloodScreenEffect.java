/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.vfx;

import com.howlingwerewolf.content.ModRegistry;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

import java.util.Optional;

/** Composites Moonblood onto the rendered first-person world before vanilla draws the HUD. */
public final class MoonbloodScreenEffect {
    public record Frame(float time, float surge, float heartbeat, float frost, float flash) {}

    private static final String UNIFORMS = "MoonbloodScreen";
    private static final int UNIFORM_BYTES = 8 * Float.BYTES;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(ModRegistry.id("pipeline/moonblood_screen"))
            .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
            .withFragmentShader(ModRegistry.id("post/moonblood_screen"))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
            .withBindGroupLayout(BindGroupLayout.builder().withUniform(UNIFORMS, UniformType.UNIFORM_BUFFER).build())
            .build();

    private static volatile boolean shaderUnavailable;

    public static boolean usesHudFallback() { return shaderUnavailable; }

    public static void draw(Frame frame, RenderTarget target, GraphicsResourceAllocator resources) {
        var pipeline = RenderSystem.getCompiledPipelineNullable(PIPELINE);
        shaderUnavailable = pipeline == null;
        if (shaderUnavailable || target.getColorTexture() == null) return;

        var color = new RenderTargetDescriptor.TextureProperties(null, target.getColorTexture().getFormat());
        var descriptor = new RenderTargetDescriptor(target.width, target.height, color, null);
        RenderTarget scene = resources.acquire(descriptor);
        try (var stack = MemoryStack.stackPush()) {
            scene.copyColorFrom(target);
            var device = RenderSystem.getDevice();
            var encoder = device.createCommandEncoder();
            var uniformData = Std140Builder.onStack(stack, UNIFORM_BYTES)
                    .putVec4(frame.time(), frame.surge(), frame.heartbeat(), frame.frost())
                    .putVec4(1.0F, 58.0F / 255.0F, 78.0F / 255.0F, frame.flash())
                    .get();
            var uniform = encoder.transientMemory().uploadGpu(uniformData,
                    device.getDeviceInfo().limits().minUniformOffsetAlignment(), GpuBuffer.USAGE_UNIFORM);
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            try (var pass = encoder.createRenderPass(() -> "Howling Werewolf Moonblood screen", target.getColorTextureView(), Optional.empty())) {
                pass.setPipeline(pipeline);
                pass.setUniform("InSampler", scene.getColorTextureView(), sampler);
                pass.setUniform(UNIFORMS, uniform);
                pass.draw(3, 1, 0, 0);
            }
        } finally {
            resources.release(descriptor, scene);
        }
    }

    private MoonbloodScreenEffect() {}
}

/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.moonfall.client;

import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.client.ClientSkillGeometry;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import static com.howlingwerewolf.moonfall.client.MoonfallScene.smooth;

/** Each submission carries its own clock and tint so deferred rendering never reads live world state. */
final class MoonfallRenderer {
    private static final Vec3 EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1), UP = new Vec3(0, 1, 0);
    private static final RenderType SKY = layer("moonfall_sky", false);
    private static final RenderType DIAL = layer("moonfall_dial", false);
    private static final RenderType MOON = layer("moonfall", true);

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(HowlingWerewolf.MOD_ID, name);
    }

    private static RenderType layer(String name, boolean textured) {
        var pipeline = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/" + name)).withFragmentShader(id("core/" + name))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                .withCull(false);
        if (textured) pipeline.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        var setup = RenderSetup.builder(pipeline.build());
        if (textured) setup.withTexture("Sampler0", id("textures/effect/moonfall.png"));
        return RenderType.create("howlingwerewolf_" + name, setup.createRenderSetup());
    }

    static void draw(PoseStack pose, Camera camera, SubmitNodeCollector collector,
                     Vec3 origin, MoonfallScene shot, double fade) {
        Vec3 eye = camera.position();
        Vec3 base = origin.subtract(eye);
        quad(pose, collector, SKY, base, Vec3.ZERO, Vec3.ZERO, shot, fade);
        double close = fade * (1 - smooth(64, 112, base.length()));
        if (close <= 0) return;
        Vec3 focus = origin.add(0, shot.height(), 0);
        if (shot.time() < 35) quad(pose, collector, DIAL, base.add(0, .786, 0), EAST.scale(4), SOUTH.scale(4), shot, close);
        ClientSkillGeometry.submit(pose, collector, ClientSkillGeometry.extract(camera,
                layers -> MoonfallGeometry.draw(layers, origin, focus, eye, shot.time(), close, shot.sun())));
        Vec3 offset = focus.subtract(eye);
        if (offset.length() < .24) return;
        Vec3 normal = offset.normalize();
        Vec3 right = normal.cross(UP);
        right = right.lengthSqr() < .0001 ? EAST : right.normalize();
        Vec3 up = right.cross(normal).normalize();
        double span = shot.radius() * 3;
        quad(pose, collector, MOON, offset, right.scale(span), up.scale(span), shot,
                close * smooth(.24, shot.radius() + .27, offset.length()) * (1 - shot.depart()));
    }

    private static void quad(PoseStack pose, SubmitNodeCollector collector, RenderType layer, Vec3 center,
                             Vec3 x, Vec3 y, MoonfallScene shot, double fade) {
        int turns = (int) Math.round(shot.turns() * 4096);
        int opacity = (int) Math.round(fade * 255);
        collector.submitCustomGeometry(pose, layer, (transform, out) -> {
            for (int i = 0; i < 4; i++) {
                var point = center.add(x.scale(i == 1 || i == 2 ? 1 : -1)).add(y.scale(i >= 2 ? 1 : -1));
                out.addVertex(transform, (float) point.x, (float) point.y, (float) point.z)
                        .setUv((float) shot.time(), (float) shot.sun())
                        .setColor(i * 85, opacity, (turns >> 8) & 255, turns & 255);
            }
        });
    }

    private MoonfallRenderer() {}
}

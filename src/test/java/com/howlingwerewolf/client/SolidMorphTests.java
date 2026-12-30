/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Objects;
import java.util.List;

/** Sample actual model polygons, including their loader-specific pivots and skin UVs. */
public final class SolidMorphTests {
    static EnumMap<WerewolfForm, EntityModel<?>> models(boolean modern, boolean slim) throws Exception {
        var models = new EnumMap<WerewolfForm, EntityModel<?>>(WerewolfForm.class);
        var body = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim),
                64, 64).bakeRoot(), slim);
        models.put(WerewolfForm.HUMAN, body);
        for (var form : WerewolfForm.values()) {
            if (form == WerewolfForm.HUMAN) continue;
            models.put(form, modern ? new ModernPlayerModel<>(form, FormTransitionPoseTests.baked(form)) : switch (form) {
                case WEREWOLF -> new WerewolfPlayerModel<>(WerewolfPlayerModel.createBodyLayer().bakeRoot());
                case BEAST -> new BeastPlayerModel<>(BeastPlayerModel.createBodyLayer().bakeRoot());
                case QUADRUPED -> new QuadrupedWerewolfModel<>(QuadrupedWerewolfModel.createBodyLayer().bakeRoot());
                default -> throw new AssertionError(form);
            });
        }
        return models;
    }

    private static float height(WerewolfForm form, boolean modern) {
        if (form == WerewolfForm.HUMAN) return 1.875F;
        if (modern) return ModernPlayerModel.height(form);
        return switch (form) {
            case BEAST -> 2.64F;
            case QUADRUPED -> 0.85F;
            default -> 2.10F;
        };
    }

    static CinematicMesh.Body capture(EntityModel<?> model, CinematicTransform movie, float time, boolean outgoing,
                                      boolean modern) {
        var pose = new PoseStack();
        var form = outgoing ? movie.route.from() : movie.route.to();
        float nativeScale = form == WerewolfForm.HUMAN ? 0.9375F : 1;
        float size = movie.match(time, height(movie.route.from(), modern), height(movie.route.to(), modern), outgoing);
        var motion = movie.motion(time);
        float breadth = nativeScale * size * (1 + motion.bulk());
        pose.scale(breadth, nativeScale * size * (1 + motion.lift()), breadth);
        pose.translate(0, -1.501F, 0);
        var undo = Objects.requireNonNull(FormTransitionPose.cinematic(model, movie, time));
        try {
            var body = new CinematicMesh.Body(model, pose, new ResourceLocation("test:" + form.id()), 0, 0, -1);
            if (!body.complete()) throw new AssertionError("Missing anatomical region " + form + " modern=" + modern);
            return body;
        } finally {
            undo.run();
        }
    }

    static CinematicMesh.Shape shape(EnumMap<WerewolfForm, EntityModel<?>> models, boolean modern,
                                     CinematicTransform movie, float time) {
        return new CinematicMesh.Shape(capture(models.get(movie.route.from()), movie, time, true, modern),
                capture(models.get(movie.route.to()), movie, time, false, modern), movie, time);
    }

    // Separating axes of the two posed boxes, in blocks. Positive values mean a visible gap.
    private static float gap(Matrix4f a, Matrix4f b) {
        var offset = a.transformPosition(.5F, .5F, .5F, new Vector3f())
                .sub(b.transformPosition(.5F, .5F, .5F, new Vector3f()));
        float gap = -Float.MAX_VALUE;
        Vector3f[] axes = new Vector3f[6];
        for (int i = 0; i < 6; i++) axes[i] = (i < 3 ? a : b).getColumn(i % 3, new Vector3f());
        var n = new Vector3f();
        for (int i = 0; i < axes.length; i++) for (int j = i + 1; j < axes.length; j++) {
            axes[i].cross(axes[j], n);
            if (n.lengthSquared() < 1e-10F) continue;
            n.normalize();
            float distance = Math.abs(n.dot(offset));
            for (var axis : axes) distance -= Math.abs(axis.dot(n)) * .5F;
            gap = Math.max(gap, distance);
        }
        return gap;
    }

    public static void run() throws Exception {
        for (int variant = 0; variant < 4; variant++) {
            boolean modern = (variant & 1) != 0, slim = variant > 1;
            var models = models(modern, slim);
            for (var movie : CinematicTransform.values()) {
                float worst = -100, worstTime = 0, speed = 0, delta = 0;
                Vector3f last = null;
                float shoulderGap = -10, hipGap = -10;
                var probe = new Probe();
                boolean focus = movie == CinematicTransform.AWAKENING || movie == CinematicTransform.BREAKOUT
                        || movie == CinematicTransform.RETURN;
                for (float t = focus ? 0 : movie.impact; t <= (focus ? movie.duration : movie.release); t += .5F) {
                    var mesh = shape(models, modern, movie, t);
                    var skull = mesh.chains.get(Part.HEAD);
                    var torso = mesh.chains.get(Part.BODY);
                    if (skull.length != 1) throw new AssertionError("Double head");
                    float separation = gap(skull[0].surface, torso[0].surface);
                    if (t >= movie.impact && t <= movie.release) {
                        for (Part side : List.of(Part.LEFT_ARM, Part.RIGHT_ARM))
                            shoulderGap = Math.max(shoulderGap, gap(mesh.chains.get(side)[0].surface, torso[0].surface));
                        for (Part side : List.of(Part.LEFT_LEG, Part.RIGHT_LEG))
                            hipGap = Math.max(hipGap, gap(mesh.chains.get(side)[0].surface, torso[torso.length - 1].surface));
                    }
                    if (separation > worst) { worst = separation; worstTime = t; }
                    var center = skull[0].center();
                    if (last != null) speed = Math.max(speed, last.distance(center));
                    last = center;
                    if (t == movie.handoff) {
                        var a = shape(models, modern, movie, movie.impact).chains.get(Part.HEAD)[0].center();
                        delta = center.distance(a);
                    }
                    for (var segment : mesh.segments) {
                        float volume = segment.surface.determinant3x3();
                        if (!(volume > 0.000001F)) throw new AssertionError("Folded joint " + movie + " " + segment.part
                                + " " + segment.index + " " + t + " volume=" + volume);
                    }
                    mesh.draw(probe, false);
                    mesh.draw(probe, true);
                }
                if (hipGap > 0.003F) throw new AssertionError("Hip separation " + movie + " " + hipGap);
                // The deltoids and chest mane are separate from the two primary cuboids.
                if (shoulderGap > .09F) throw new AssertionError("Shoulder outside the mantle " + movie + " " + shoulderGap);
                if (worst > 0.002F || speed > 0.10F) throw new AssertionError("Detached or jumping skull "
                        + modern + " " + movie + " gap=" + worst + " at=" + worstTime + " speed=" + speed);
                if (probe.count == 0 || probe.count % 4 != 0) throw new AssertionError("Broken quads");
                if (!slim) System.out.printf("Morph %s %s neck %.4f at %.1f speed %.4f displacement %.3f shoulder %.4f hip %.4f%n",
                        modern ? "Modern" : "Classic", movie, worst, worstTime, speed, delta, shoulderGap, hipGap);
            }
        }
    }

    static class Probe implements VertexConsumer {
        int count;
        @Override public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v,
                                     int overlay, int light, float nx, float ny, float nz) {
            if (a < 0.99F || !Float.isFinite(x+y+z+u+v+nx+ny+nz)
                    || Math.abs(nx*nx+ny*ny+nz*nz-1) > 0.001F) throw new AssertionError("Invalid solid vertex");
            count++;
        }
        @Override public VertexConsumer vertex(double x, double y, double z) { throw new AssertionError(); }
        @Override public VertexConsumer color(int r, int g, int b, int a) { throw new AssertionError(); }
        @Override public VertexConsumer uv(float u, float v) { throw new AssertionError(); }
        @Override public VertexConsumer overlayCoords(int u, int v) { throw new AssertionError(); }
        @Override public VertexConsumer uv2(int u, int v) { throw new AssertionError(); }
        @Override public VertexConsumer normal(float x, float y, float z) { throw new AssertionError(); }
        @Override public void endVertex() { throw new AssertionError(); }
        @Override public void defaultColor(int r, int g, int b, int a) { throw new AssertionError(); }
        @Override public void unsetDefaultColor() { throw new AssertionError(); }
    }

    private SolidMorphTests() {}
}

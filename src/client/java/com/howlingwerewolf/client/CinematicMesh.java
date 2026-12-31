/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.WerewolfForm;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/**
 * One solid surface through a change of skeleton. Sample both posed bodies after each renderer
 * has applied its own scale, pivot and floor offset. A straight Steve limb can then be partitioned
 * into the same segments as an articulated paw. No model or render buffer survives the player pass.
 */
final class CinematicMesh {
    private static final Part[] PARTS = Part.values();
    private static final float EPS = 1e-5F;

    /** The map from [0,1]^3 includes inflation, mirroring and the complete chain of parent bones. */
    record Box(ModelPart.Cube cube, Matrix4f pose, Vector3f min, Vector3f size) {
        static Box read(ModelPart.Cube cube, Matrix4f pose) {
            var min = new Vector3f(Float.POSITIVE_INFINITY);
            var max = new Vector3f(Float.NEGATIVE_INFINITY);
            var p = new Vector3f();
            for (var face : cube.polygons) for (var v : face.vertices()) {
                p.set(v.worldX() * 16F, v.worldY() * 16F, v.worldZ() * 16F);
                min.min(p);
                max.max(p);
            }
            return new Box(cube, pose, min, max.sub(min));
        }

        Matrix4f unit(float from, float to) {
            return new Matrix4f(pose).translate(min.x / 16, (min.y + from * size.y) / 16, min.z / 16)
                    .scale(size.x / 16, (to - from) * size.y / 16, size.z / 16);
        }

        boolean solid() {
            if (size.x <= EPS || size.y <= EPS || size.z <= EPS) return false;
            for (var face : cube.polygons) if (face.vertices().length != 4) return false;
            return true;
        }
    }

    private record Detail(Box box, int slot, String name, int ordinal) {}
    private static final class Chain {
        final Box[] bones = new Box[4];
        final List<Detail> details = new ArrayList<>();
        final Map<String, List<Box>> attachments = new HashMap<>();

        int length() {
            for (int i = bones.length - 1; i >= 0; i--) if (bones[i] != null) return i + 1;
            return 0;
        }

        void add(Box box, int slot, boolean decoration, String name) {
            if (!decoration && box.solid() && bones[slot] == null) {
                bones[slot] = box;
                return;
            }
            var group = attachments.computeIfAbsent(name, ignored -> new ArrayList<>());
            details.add(new Detail(box, slot, name, group.size()));
            group.add(box);
        }

        Box counterpart(Detail detail) {
            var group = attachments.get(detail.name);
            return group != null && group.size() > detail.ordinal ? group.get(detail.ordinal) : null;
        }

        // If a joint is absent, share the preceding volume between adjacent segments.
        Slice slice(int i, int count) {
            int start = i;
            while (start > 0 && bones[start] == null) start--;
            int end = start + 1;
            while (end < count && bones[end] == null) end++;
            float fraction = 1F / (end - start);
            return new Slice(bones[start], (i - start) * fraction, (i - start + 1) * fraction);
        }
    }

    static final class Body {
        private final EnumMap<Part, Chain> regions = new EnumMap<>(Part.class);
        private final boolean classicWolf;
        final Identifier texture;
        final int light, overlay, color;

        Body(EntityModel<?> model, PoseStack pose, Identifier texture, int light, int overlay, int color) {
            this.texture = texture;
            classicWolf = model instanceof QuadrupedWerewolfModel<?>;
            this.light = light;
            this.overlay = overlay;
            this.color = color;
            for (Part part : PARTS) regions.put(part, new Chain());
            if (model instanceof PlayerModel human) {
                human(pose, Part.HEAD, human.head, human.hat);
                human(pose, Part.BODY, human.body, human.jacket);
                human(pose, Part.RIGHT_ARM, human.rightArm, human.rightSleeve);
                human(pose, Part.LEFT_ARM, human.leftArm, human.leftSleeve);
                human(pose, Part.RIGHT_LEG, human.rightLeg, human.rightPants);
                human(pose, Part.LEFT_LEG, human.leftLeg, human.leftPants);
            } else {
                var root = FormTransitionRender.root(model);
                if (root != null) visit(root, pose, Part.BODY, 0, false, "root", null);
            }
        }

        private void human(PoseStack pose, Part part, ModelPart base, ModelPart clothing) {
            // In 26.3 each skin layer is a child of its limb. Capture it once in the
            // parent pose and mark it for the same moving seam as the base skin.
            visit(base, pose, part, 0, false, "base", clothing);
        }

        private void visit(ModelPart bone, PoseStack pose, Part part, int slot, boolean detail, String owner,
                           ModelPart clothing) {
            if (!bone.visible || !BlockbenchModel.hasRenderScale(bone)) return;
            pose.pushPose();
            try {
                bone.translateAndRotate(pose);
                if (!bone.skipDraw && !bone.cubes.isEmpty()) {
                    Matrix4f matrix = new Matrix4f(pose.last().pose());
                    for (var cube : bone.cubes) {
                        if (cube.polygons.length > 0)
                            regions.get(part).add(Box.read(cube, matrix), slot, detail || part == Part.TAIL, owner);
                    }
                }
                for (var child : bone.children.entrySet()) {
                    if (child.getValue() == clothing) {
                        visit(clothing, pose, part, slot, true, "clothing", null);
                        continue;
                    }
                    String name = child.getKey();
                    Part next = FormTransitionRender.region(name, part);
                    int index = switch (name) {
                        case "body" -> classicWolf ? 1 : 0;
                        case "body_lower_bone", "body_lower", "right_forearm", "left_forearm",
                                "right_forearn", "left_forearn", "right_shin", "left_shin",
                                "right_leg_lower", "left_leg_lower", "right_foot_upper2", "left_foot_upper2" -> 1;
                        case "right_foot_upper", "left_foot_upper", "right_paw", "left_paw",
                                "right_foot_lower2", "left_foot_lower2" -> 2;
                        case "right_foot_lower", "left_foot_lower" -> 3;
                        default -> next == part ? slot : 0;
                    };
                    // The skull must come from the head cube, never an ear, jaw, hat or nose.
                    boolean decoration = next == part && (detail || name.equals("pelvis") || name.equals("chest_mane")
                            || name.equals("chest") || part == Part.HEAD
                            && !name.startsWith("cube_") && !name.equals("real_head"));
                    String key = switch (name) {
                        case "snout" -> "muzzle";
                        case "real_tail" -> "tail_base";
                        default -> name.startsWith("cube_") ? owner : name;
                    };
                    visit(child.getValue(), pose, next, index, decoration, key, null);
                }
            } finally {
                pose.popPose();
            }
        }

        boolean complete() {
            for (Part p : PARTS) if (p != Part.TAIL && regions.get(p).bones[0] == null) return false;
            return true;
        }

        void original(VertexConsumer out) {
            for (var chain : regions.values()) {
                for (var box : chain.bones) if (box != null) drawDetail(box, box.pose, out);
                for (var detail : chain.details) drawDetail(detail.box, detail.box.pose, out);
            }
        }

        void flex(VertexConsumer out, CinematicTransform movie, float age) {
            if (!complete()) {
                original(out);
                return;
            }
            for (Part part : PARTS) {
                Chain chain = regions.get(part);
                for (int i = 0; i < chain.bones.length; i++) {
                    var box = chain.bones[i];
                    if (box == null) continue;
                    float tension = movie.swell(part, i, 0, age);
                    if (tension < EPS) drawDetail(box, box.pose, out);
                    else {
                        var slice = new Slice(box, 0, 1);
                        new Segment(part, i, slice, slice, 0, tension, 0).draw(this, out, false, false);
                    }
                }
                for (var detail : chain.details) drawDetail(detail.box, detail.box.pose, out);
            }
        }

        void submitFlex(SubmitNodeCollector collector, CinematicTransform movie, float age) {
            collector.submitCustomGeometry(new PoseStack(), RenderTypes.entityCutout(texture),
                    (transform, out) -> flex(out, movie, age));
        }

        private void drawDetail(Box box, Matrix4f matrix, VertexConsumer out) {
            var point = new Vector3f();
            var normal = new Vector3f();
            if (Math.abs(matrix.determinant3x3()) < 1e-12F) return;
            var normals = new Matrix3f(matrix).normal();
            for (var face : box.cube.polygons) {
                normals.transform(face.normal(), normal).normalize();
                for (var v : face.vertices()) {
                    matrix.transformPosition(v.worldX(), v.worldY(), v.worldZ(), point);
                    out.addVertex(point.x, point.y, point.z, color, v.u(), v.v(), overlay, light, normal.x, normal.y, normal.z);
                }
            }
        }
    }

    record Slice(Box box, float low, float high) {
        Matrix4f matrix() { return box.unit(low, high); }
    }

    /** Equivalent half turns of a box avoid turning inside out on back-bent hocks. */
    private record Flip(boolean x, boolean y, boolean z) {
        static Flip align(Matrix4f a, Matrix4f b) {
            float x = axisDot(a, b, 0), y = axisDot(a, b, 1), z = axisDot(a, b, 2);
            float least = Math.min(x + y, Math.min(y + z, x + z));
            if (least >= -0.01F) return new Flip(false, false, false);
            if (least == x + y) return new Flip(true, true, false);
            if (least == y + z) return new Flip(false, true, true);
            return new Flip(true, false, true);
        }

        private static float axisDot(Matrix4f a, Matrix4f b, int column) {
            return a.getColumn(column, new Vector3f()).normalize().dot(b.getColumn(column, new Vector3f()).normalize());
        }

        void apply(Matrix4f m) {
            m.translate(x ? 1 : 0, y ? 1 : 0, z ? 1 : 0).scale(x ? -1 : 1, y ? -1 : 1, z ? -1 : 1);
        }
    }

    static final class Segment {
        final Part part;
        final int index;
        final Slice from, to;
        final Matrix4f surface;
        final float growth, swell, skin;
        final Flip flip;

        Segment(Part part, int index, Slice from, Slice to, float growth, float swell, float skin) {
            this.part = part;
            this.index = index;
            this.from = from;
            this.to = to;
            this.growth = growth;
            this.swell = swell;
            this.skin = skin;
            var start = from.matrix();
            var end = to.matrix();
            flip = Flip.align(start, end);
            flip.apply(end);
            surface = start.lerp(end, growth);
        }

        Vector3f center() { return surface.transformPosition(.5F, .5F, .5F, new Vector3f()); }

        // Both textures occupy complementary bands of the very same moving surface.
        void draw(Body body, VertexConsumer out, boolean target, boolean returning) {
            if (target ? skin <= 0 : skin >= 1) return;
            drawBand(body, out, target, returning, target ? to : from, surface);
        }

        // Clip sleeves, trousers, jacket and hat at the same seam as the underlying skin.
        // Preserve their native inflation at the ends of the motion, including slim arms.
        void clothing(Body body, VertexConsumer out, boolean target, Box layer, int count) {
            if (target ? skin <= 0 : skin >= 1) return;
            Slice base = target ? to : from;
            float weight = target ? growth : 1 - growth;
            var margin = new Vector3f(layer.size).div(base.box.size).sub(1, 1, 1).mul(.5F * weight);
            float top = index == 0 ? count * margin.y : 0;
            float bottom = index == count - 1 ? count * margin.y : 0;
            var shell = new Matrix4f(surface).translate(-margin.x, -top, -margin.z)
                    .scale(1 + 2 * margin.x, 1 + top + bottom, 1 + 2 * margin.z);
            drawBand(body, out, target, target, new Slice(layer, base.low, base.high), shell);
        }

        private void drawBand(Body body, VertexConsumer out, boolean target, boolean returning,
                              Slice slice, Matrix4f matrix) {
            Box box = slice.box;
            float cut = returning ? skin : 1 - skin;
            boolean distal = target != returning;
            float lo = distal ? cut : 0, hi = distal ? 1 : cut;
            boolean reversed = target && flip.y;
            var axes = new Matrix4f(matrix);
            if (target) flip.apply(axes);
            var normals = new Matrix3f(axes).normal();
            var normal = new Vector3f();
            var point = new Vector3f();
            int bands = swell > 0.001F ? 5 : 1;
            for (var face : box.cube.polygons) {
                var fn = face.normal();
                normals.transform(fn, normal).normalize();
                if (Math.abs(fn.y()) > 0.5F) {
                    boolean top = fn.y() < 0;
                    float y = top ? 0 : 1;
                    if (reversed) y = 1 - y;
                    if (y < lo || y > hi) continue;
                    for (var v : face.vertices()) {
                        emit(body, out, matrix, box, v, v, 0, top ? 0 : 1, target, normal, point);
                    }
                    continue;
                }
                for (int band = 0; band < bands; band++) {
                    float a = Math.max(lo, (float) band / bands), b = Math.min(hi, (float) (band + 1) / bands);
                    if (a >= b) continue;
                    var verts = face.vertices();
                    for (int j = 0; j < 4; j++) {
                        var v = verts[j];
                        var other = verts[(j + 1) % 4];
                        if (Math.abs(other.worldY() - v.worldY()) * 16F < EPS) other = verts[(j + 3) % 4];
                        boolean top = v.worldY() < other.worldY();
                        float y = top != reversed ? a : b;
                        float local = reversed ? 1 - y : y;
                        float uv = Mth.lerp(local, slice.low, slice.high);
                        emit(body, out, matrix, box, v, other, top ? uv : 1 - uv, local, target, normal, point);
                    }
                }
            }
        }

        private void emit(Body body, VertexConsumer out, Matrix4f matrix, Box box,
                          ModelPart.Vertex v, ModelPart.Vertex other, float along,
                          float y, boolean target, Vector3f normal, Vector3f point) {
            float x = (v.worldX() * 16F - box.min.x) / box.size.x;
            float z = (v.worldZ() * 16F - box.min.z) / box.size.z;
            if (target) {
                if (flip.x) x = 1 - x;
                if (flip.y) y = 1 - y;
                if (flip.z) z = 1 - z;
            }
            float tension = swell * 4 * y * (1 - y);
            matrix.transformPosition(x + (x - .5F) * tension, y, z + (z - .5F) * tension, point);
            out.addVertex(point.x, point.y, point.z, body.color, Mth.lerp(along, v.u(), other.u()),
                    Mth.lerp(along, v.v(), other.v()), body.overlay, body.light, normal.x, normal.y, normal.z);
        }
    }

    static final class Shape {
        final List<Segment> segments = new ArrayList<>();
        final EnumMap<Part, Segment[]> chains = new EnumMap<>(Part.class);
        final Body source, target;
        final boolean changesCoat, returning;
        final float plant;

        Shape(Body source, Body target, CinematicTransform movie, float age) {
            this.source = source;
            this.target = target;
            changesCoat = movie.changesCoat();
            returning = movie.route.to() == WerewolfForm.HUMAN;
            plant = movie.motion(age).plant();
            for (Part part : PARTS) {
                if (part == Part.TAIL) continue;
                Chain a = source.regions.get(part), b = target.regions.get(part);
                int count = Math.max(a.length(), b.length());
                var group = new Segment[count];
                float t = 1 - movie.outgoing(part, age);
                float coverage = changesCoat ? movie.coat(part, age)
                        : part == Part.HEAD ? CinematicTransform.ramp(t, .20F, .60F) : t;
                for (int i = 0; i < count; i++) {
                    // The distal end stays furry until the last patch leaves the fingertips.
                    float distal = Mth.clamp(coverage * count - (count - 1 - i), 0, 1);
                    float skin = returning ? 1 - distal : distal;
                    group[i] = new Segment(part, i, a.slice(i, count), b.slice(i, count), t,
                            movie.swell(part, i, t, age), skin);
                    segments.add(group[i]);
                }
                chains.put(part, group);
            }
            // Transfer the skull socket with the rib cage. Muzzle/ear growth can lag behind,
            // but the head must never travel on an independent alpha or yaw track.
            Segment head = chains.get(Part.HEAD)[0], ribs = chains.get(Part.BODY)[0];
            Vector3f a = head.from.matrix().transformPosition(.5F, .5F, .5F, new Vector3f());
            Vector3f b = head.to.matrix().transformPosition(.5F, .5F, .5F, new Vector3f());
            head.surface.setTranslation(head.surface.getTranslation(new Vector3f())
                    .add(a.lerp(b, ribs.growth).sub(head.center())));
            // Draw the proximal ends inward as the rib cage widens. The distal plane stays
            // fixed, so the claws retain their ground contact throughout the transfer.
            shoulder(chains.get(Part.RIGHT_ARM)[0], ribs);
            shoulder(chains.get(Part.LEFT_ARM)[0], ribs);
        }

        private static void shoulder(Segment arm, Segment ribs) {
            float pull = 4 * ribs.growth * (1 - ribs.growth);
            if (pull <= 0) return;
            var at = arm.surface.transformPosition(.5F, .14F, .5F, new Vector3f());
            var socket = new Matrix4f(ribs.surface).invert().transformPosition(at, new Vector3f());
            socket.max(new Vector3f(.08F)).min(new Vector3f(.92F));
            var offset = ribs.surface.transformPosition(socket).sub(at);
            // The correction is relative to arm thickness and is independent of GUI scale.
            float limit = arm.surface.getColumn(0, new Vector3f()).length() * .31F;
            if (offset.length() > limit) offset.normalize(limit);
            offset.mul(pull);
            var m = arm.surface;
            m.setTranslation(m.m30() + offset.x, m.m31() + offset.y, m.m32() + offset.z);
            m.m10(m.m10() - offset.x).m11(m.m11() - offset.y).m12(m.m12() - offset.z);
        }

        private static Matrix4f attachment(Box box, Box mate, float t) {
            // Flattened fur cards have a zero dimension. Use their pivot and preserve the
            // unused normal axis when converting from the two texture atlases.
            var start = local(box);
            var end = local(mate);
            var relative = new Matrix4f(start).invert().mul(box.pose);
            return start.lerp(end, t).mul(relative);
        }

        private static Matrix4f local(Box box) {
            Vector3f center = new Vector3f(box.min).fma(.5F, box.size).div(16);
            var size = new Vector3f(box.size).max(new Vector3f(.125F)).div(16);
            return new Matrix4f(box.pose).translate(center).scale(size);
        }

        private static Matrix4f emerge(Box box, Slice slice, Segment bone, float amount, boolean incoming) {
            // The roots of new features sit just inside the nearest face of their host bone.
            // This keeps the ears above the skull and the muzzle on its front as it extends.
            var nativeFrame = slice.matrix();
            var offset = local(box).getTranslation(new Vector3f());
            new Matrix4f(nativeFrame).invert().transformPosition(offset);
            offset.max(new Vector3f(.04F)).min(new Vector3f(.96F));
            var root = nativeFrame.transformPosition(offset, new Vector3f());
            var anchor = new Matrix4f(bone.surface);
            if (incoming) bone.flip.apply(anchor);
            anchor.transformPosition(offset);
            return new Matrix4f().translation(offset).scale(amount)
                    .translate(-root.x, -root.y, -root.z).mul(box.pose);
        }

        void draw(VertexConsumer out, boolean incoming) {
            var body = incoming ? target : source;
            for (var segment : segments) segment.draw(body, out, incoming, returning);
            if (changesCoat && incoming != returning) {
                var fur = new CinematicFur(body, out, plant);
                for (var segment : segments) fur.draw(segment, chains.get(segment.part).length, incoming);
            }
            // Shrink secondary geometry into its moving bone, never into the model origin.
            for (Part part : PARTS) {
                var chain = chains.get(part == Part.TAIL ? Part.BODY : part);
                for (var detail : body.regions.get(part).details) {
                    if (changesCoat && detail.name.equals("clothing") && detail.box.solid()) {
                        for (var segment : chain) segment.clothing(body, out, incoming, detail.box, chain.length);
                        continue;
                    }
                    var bone = chain[part == Part.TAIL ? chain.length - 1 : Math.min(detail.slot, chain.length - 1)];
                    float volume = incoming ? bone.growth : 1 - bone.growth;
                    if (volume < 0.001F) continue;
                    var mate = (incoming ? source : target).regions.get(part).counterpart(detail);
                    Matrix4f matrix;
                    if (mate != null) {
                        // A jaw, ear, tuft or tail shared by both forms has one trajectory. Never
                        // shrink both copies through the skull or fan two tails out of the hip.
                        if (incoming != (bone.growth >= 0.5F)) continue;
                        matrix = attachment(detail.box, mate, 1 - volume);
                    } else {
                        if (part == Part.HEAD) {
                            // Fold the old snout under the skin as the new expression reaches the eyes.
                            volume = incoming ? CinematicTransform.ramp(volume, .10F, .63F)
                                    : CinematicTransform.ramp(volume, .20F, .89F);
                            if (volume < .001F) continue;
                        }
                        matrix = emerge(detail.box, incoming ? bone.to : bone.from, bone, volume, incoming);
                    }
                    body.drawDetail(detail.box, matrix, out);
                }
            }
        }
    }

    /** A player can be drawn vanilla-first or custom-first. Collect by role, never by order. */
    static final class Exchange {
        private Body source, target;
        private SubmitNodeCollector collector;

        void capture(boolean outgoing, Body body, SubmitNodeCollector collector) {
            if (outgoing) source = body;
            else target = body;
            this.collector = collector;
        }

        void finish(ClientFormPresentation.Frame frame) {
            Body src = source, dst = target;
            SubmitNodeCollector out = collector;
            source = target = null;
            collector = null;
            if (out == null || (src == null && dst == null)) return;
            PoseStack identity = new PoseStack();
            if (src == null || dst == null || !src.complete() || !dst.complete()) {
                var body = src == null || dst != null && frame.targetEquipment() ? dst : src;
                out.submitCustomGeometry(identity, RenderTypes.entityCutout(body.texture),
                        (transform, consumer) -> body.original(consumer));
                return;
            }
            var shape = new Shape(src, dst, frame.plan().cinematic(), frame.age());
            out.submitCustomGeometry(identity, RenderTypes.entityCutout(src.texture),
                    (transform, consumer) -> shape.draw(consumer, false));
            out.submitCustomGeometry(identity, RenderTypes.entityCutout(dst.texture),
                    (transform, consumer) -> shape.draw(consumer, true));
        }
    }

    private CinematicMesh() {}
}

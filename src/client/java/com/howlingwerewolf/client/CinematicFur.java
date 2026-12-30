/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.client.CinematicMesh.Body;
import com.howlingwerewolf.client.CinematicMesh.Segment;
import com.howlingwerewolf.client.animation.FormTransitionTiming.Part;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

import static com.howlingwerewolf.client.CinematicTransform.ramp;

/** Short-lived guard hairs rooted on the same moving surface as the permanent coat. */
final class CinematicFur {
    private final Body body;
    private final VertexConsumer out;
    private final float plant;
    private final Vector3f x = new Vector3f(), y = new Vector3f(), z = new Vector3f();
    private final Vector3f root = new Vector3f(), direction = new Vector3f(), normal = new Vector3f();
    private final Vector3f across = new Vector3f(), up = new Vector3f(), tip = new Vector3f();
    private final Vector3f[] ring = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private float u, v, unit;

    CinematicFur(Body body, VertexConsumer out, float plant) {
        this.body = body;
        this.out = out;
        this.plant = plant;
    }

    void draw(Segment bone, int count, boolean incoming) {
        float coverage = incoming ? bone.skin : 1 - bone.skin;
        float wolf = incoming ? bone.growth : 1 - bone.growth;
        float lift = 1 - ramp(wolf, .52F, .98F);
        if (coverage <= 0 || lift <= 0) return;
        var atlas = (incoming ? bone.to : bone.from).box().cube();
        // Pick actual texels from the selected model. Face and limb UVs differ across
        // Classic, Modern, Beast and resource packs. Avoid the eyes and mouth.
        var patch = atlas.polygons[0];
        for (var face : atlas.polygons) {
            if (face.normal().z() > .5F) {
                patch = face;
                break;
            }
        }
        var a = patch.vertices()[0];
        var b = patch.vertices()[2];
        u = a.u() * .63F + b.u() * .37F;
        v = a.v() * .54F + b.v() * .46F;
        var surface = bone.surface;
        surface.getColumn(0, x);
        surface.getColumn(1, y);
        surface.getColumn(2, z);
        var human = (incoming ? bone.from : bone.to).box();
        unit = x.length() / human.size().x;
        x.normalize();
        y.normalize();
        z.normalize();

        boolean arm = bone.part == Part.RIGHT_ARM || bone.part == Part.LEFT_ARM;
        boolean head = bone.part == Part.HEAD, chest = bone.part == Part.BODY;
        float side = bone.part == Part.LEFT_ARM || bone.part == Part.LEFT_LEG ? 1 : -1;
        // Place tufts by length along the *whole* limb. A forearm and a paw must not
        // each replay a full set when a straight arm splits into three bones.
        int rows = head ? 3 : chest ? 6 : 5;
        for (int i = 0; i < rows; i++) {
            float position = (i + .52F) / rows;
            float along = position * count - bone.index;
            if (along <= 0 || along > 1) continue;
            float growth = lift * ramp(coverage + along, 1, 1 + Math.min(.16F * count, along));
            if (growth < .01F) continue;
            float stagger = (i % 2 == 0 ? .18F : -.18F) * side;
            float length = (head ? 1.5F : chest ? 2.25F : 1.85F) + .24F * (i % 3);
            if (chest || head) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    // Ribs, cheek ruffs and nape. Keep the face uncovered.
                    tuft(bone, sign, along, stagger + .16F, length, growth, 1.34F);
                    tuft(bone, sign * (.42F + stagger), along, 1, length, growth, 1.55F);
                }
                if (chest) tuft(bone, stagger * 2, along, -1, length * .83F, growth, 1.6F);
            } else {
                // Brush the lowest locks back up the shin or the loaded wrist at ground contact.
                float contact = ramp(position, .60F, .90F) * (arm ? plant : 1);
                float sweep = 1.45F - 2.4F * contact;
                tuft(bone, side, along, stagger * 2, length, growth, sweep);
                tuft(bone, stagger * 2, along, -1, length * .9F, growth, sweep);
                tuft(bone, stagger, along, 1, length * .76F, growth, sweep);
            }
        }
        if (arm && bone.index == count - 1) {
            float reach = (1 - ramp(wolf, .32F, .84F)) * ramp(coverage, .04F, .54F);
            if (reach < .01F) return;
            for (int i = 0; i < 4; i++) {
                float spread = i - 1.5F;
                surface.transformPosition(.5F + .22F * spread, .98F, .17F, root);
                // The claws splay forward, clear of the floor, as the hands take weight.
                direction.set(y).mul(1 - plant).fma(-.22F - plant, z).fma(.11F * spread, x).normalize();
                spike(reach, 3.45F - .38F * Math.abs(spread), .31F, 0xFF393338);
            }
        }
    }

    private void tuft(Segment bone, float dx, float along, float dz, float length, float growth, float sweep) {
        float radius = .49F * (1 + bone.swell * 4 * along * (1 - along));
        bone.surface.transformPosition(.5F + radius * dx, along, .5F + radius * dz, root);
        // A longer swept lock with a second, shorter point against its base.
        direction.set(y).mul(sweep).fma(dx, x).fma(dz, z).normalize();
        spike(growth, length * 1.24F, .48F, 0xFFECE6DB);
        root.fma(.45F * unit * growth * dz, x).fma(-.45F * unit * growth * dx, z);
        direction.fma(.30F * dz, x).fma(-.30F * dx, z).normalize();
        spike(growth, length * .83F, .32F, 0xFFDFD8D0);
    }

    // Four tapered faces with a narrow, flat tip. Reuse vectors for the entire player pass.
    private void spike(float growth, float length, float width, int tint) {
        float size = unit * growth;
        tip.set(root).fma(size * length, direction);
        direction.cross(Math.abs(direction.dot(x)) < .85F ? x : z, across).normalize();
        across.cross(direction, up).normalize();
        across.mul(size * width);
        up.mul(size * width);
        ring[0].set(across).add(up);
        ring[1].set(across).sub(up);
        ring[2].set(ring[0]).negate();
        ring[3].set(ring[1]).negate();
        for (int i = 0; i < 4; i++) {
            var a = ring[i];
            var b = ring[(i + 1) % 4];
            normal.set(a).add(b).normalize();
            vertex(root, a, 1, body.color);
            vertex(root, b, 1, body.color);
            vertex(tip, b, .18F, tint);
            vertex(tip, a, .18F, tint);
        }
    }

    private void vertex(Vector3f point, Vector3f offset, float scale, int color) {
        out.addVertex(point.x + scale * offset.x, point.y + scale * offset.y, point.z + scale * offset.z,
                color, u, v, body.overlay, body.light, normal.x, normal.y, normal.z);
    }
}

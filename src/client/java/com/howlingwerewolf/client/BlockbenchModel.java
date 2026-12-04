package com.howlingwerewolf.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads Blockbench 5 modded-entity projects without generating Java geometry. */
final class BlockbenchModel {
    private static final List<String> HUMANOID_BONES = List.of("head", "body", "right_arm", "left_arm",
            "right_leg", "left_leg");
    private final JsonObject document;
    private final Map<String, JsonObject> groups = new HashMap<>();
    private final Map<String, JsonObject> elements = new HashMap<>();
    private final int textureWidth;
    private final int textureHeight;

    BlockbenchModel(JsonObject document) {
        this.document = document;
        JsonObject meta = document.getAsJsonObject("meta");
        if (!"5.0".equals(GsonHelper.getAsString(meta, "format_version"))
                || !"modded_entity".equals(GsonHelper.getAsString(meta, "model_format"))
                || !GsonHelper.getAsBoolean(meta, "box_uv", false)
                || !GsonHelper.getAsBoolean(document, "modded_entity_flip_y", true)) {
            throw new IllegalArgumentException("Expected a Blockbench 5.0 modded_entity project with box UV and flip Y");
        }
        JsonObject resolution = document.getAsJsonObject("resolution");
        textureWidth = GsonHelper.getAsInt(resolution, "width");
        textureHeight = GsonHelper.getAsInt(resolution, "height");
        if (textureWidth < 1 || textureWidth > 2048 || textureHeight < 1 || textureHeight > 2048) {
            throw new IllegalArgumentException("Invalid model UV resolution");
        }
        index(document.getAsJsonArray("groups"), groups, 256);
        index(document.getAsJsonArray("elements"), elements, 1024);
        for (JsonObject element : elements.values()) {
            if (!"cube".equals(GsonHelper.getAsString(element, "type", "cube"))
                    || !GsonHelper.getAsBoolean(element, "box_uv", true)) {
                throw new IllegalArgumentException("Only box-UV cubes are supported");
            }
        }
    }

    /** {@code flats} lists the zero-thickness fur cards each bone carries directly. */
    record Baked(ModelPart root, Map<String, ModelPart> bones, Map<String, List<ModelPart>> paths,
                 Map<String, List<ModelPart>> flats, float scale) {
        ModelPart bone(String name) {
            ModelPart part = bones.get(name);
            if (part == null) throw new IllegalArgumentException("Missing Blockbench bone: " + name);
            return part;
        }
        void transform(String name, PoseStack pose) {
            for (ModelPart part : paths.get(name)) part.translateAndRotate(pose);
        }
        boolean drawable(String name) {
            return paths.get(name).stream().allMatch(part -> part.visible && hasRenderScale(part));
        }
    }

    Baked bake(float height) {
        BoneIndex index = new BoneIndex(new LinkedHashMap<>(), new HashMap<>(), new HashMap<>());
        ModelPart root = new ModelPart(List.of(), children(document.getAsJsonArray("outliner"),
                new float[3], index, "", new HashSet<>(), 0, null));
        float[] bounds = bounds(root);
        float scale = height * 16.0F / (bounds[4] - bounds[1]);
        if (!Float.isFinite(scale) || scale <= 0.0F) throw new IllegalArgumentException("Empty model bounds");
        PartPose rootPose = PartPose.offset(0.0F, 24.0F - bounds[4] * scale, 0.0F).withScale(scale);
        root.setInitialPose(rootPose);
        root.loadPose(rootPose);
        for (String name : index.paths().keySet()) {
            List<ModelPart> path = new ArrayList<>();
            path.add(root);
            path.addAll(index.paths().get(name));
            index.paths().put(name, List.copyOf(path));
        }
        return new Baked(root, Map.copyOf(index.bones()), Map.copyOf(index.paths()), Map.copyOf(index.flats()), scale);
    }

    ModelPart bakeHumanoid() {
        // Blockbench measures from the floor. The vanilla humanoid root is 24 pixels above it.
        List<ModelPart.Cube> rootCubes = new ArrayList<>();
        Map<String, ModelPart> parts = children(document.getAsJsonArray("outliner"), new float[]{0, 24, 0},
                null, "", new HashSet<>(), 0, rootCubes);
        for (String name : HUMANOID_BONES) {
            if (!parts.containsKey(name)) throw new IllegalArgumentException("Missing humanoid root bone: " + name);
        }
        ModelPart head = parts.get("head");
        if (!head.hasChild("hat")) {
            // 26.1.2 expects hat below head. Accept a top-level hat from older model packs, too.
            Map<String, ModelPart> children = new LinkedHashMap<>(head.children);
            ModelPart hat = parts.remove("hat");
            if (hat == null) {
                hat = new ModelPart(List.of(), Map.of());
                hat.visible = false;
            }
            children.put("hat", hat);
            ModelPart replacement = new ModelPart(head.cubes, children);
            replacement.setInitialPose(head.getInitialPose());
            replacement.resetPose();
            parts.put("head", replacement);
        }
        return new ModelPart(rootCubes, parts);
    }

    private record BoneIndex(Map<String, ModelPart> bones, Map<String, List<ModelPart>> paths,
                             Map<String, List<ModelPart>> flats) {}

    private Map<String, ModelPart> children(JsonArray outliner, float[] parentOrigin, BoneIndex index, String owner,
                                           Set<String> visited, int depth, List<ModelPart.Cube> partCubes) {
        if (depth > 64) throw new IllegalArgumentException("Model hierarchy is too deep");
        Map<String, ModelPart> result = new LinkedHashMap<>();
        for (JsonElement entry : outliner) {
            String uuid = entry.isJsonPrimitive() ? entry.getAsString() : entry.getAsJsonObject().get("uuid").getAsString();
            if (!visited.add(uuid)) throw new IllegalArgumentException("Repeated model node: " + uuid);
            if (entry.isJsonPrimitive()) {
                JsonObject cube = elements.get(uuid);
                if (cube == null) throw new IllegalArgumentException("Missing cube: " + uuid);
                if (!GsonHelper.getAsBoolean(cube, "export", true)) continue;
                float[] rotation = vector(cube, "rotation");
                if (partCubes != null && rotation[0] == 0 && rotation[1] == 0 && rotation[2] == 0) {
                    partCubes.add(cube(cube, parentOrigin));
                    continue;
                }
                float[] origin = vector(cube, "origin");
                ModelPart part = new ModelPart(List.of(cube(cube, origin)), Map.of());
                setPose(part, origin, parentOrigin, rotation);
                addChild(result, "cube_" + uuid, part);
                if (index != null && vector(cube, "to")[1] == vector(cube, "from")[1]) {
                    index.flats().computeIfAbsent(owner, ignored -> new ArrayList<>()).add(part);
                }
            } else {
                JsonObject group = groups.get(uuid);
                if (group == null) throw new IllegalArgumentException("Missing group: " + uuid);
                if (!GsonHelper.getAsBoolean(group, "export", true)) continue;
                float[] origin = vector(group, "origin");
                Set<String> before = index == null ? Set.of() : new HashSet<>(index.paths().keySet());
                String name = GsonHelper.getAsString(group, "name");
                List<ModelPart.Cube> cubes = partCubes == null ? null : new ArrayList<>();
                var children = children(entry.getAsJsonObject().getAsJsonArray("children"),
                        origin, index, name, visited, depth + 1, cubes);
                ModelPart part = new ModelPart(cubes == null ? List.of() : cubes, children);
                setPose(part, origin, parentOrigin, vector(group, "rotation"));
                if (index != null) {
                    if (index.bones().put(name, part) != null) {
                        throw new IllegalArgumentException("Duplicate bone name: " + name);
                    }
                    for (String child : index.paths().keySet()) {
                        if (!before.contains(child)) {
                            List<ModelPart> path = new ArrayList<>();
                            path.add(part);
                            path.addAll(index.paths().get(child));
                            index.paths().put(child, path);
                        }
                    }
                    index.paths().put(name, List.of(part));
                }
                addChild(result, name, part);
            }
        }
        return result;
    }

    private static void addChild(Map<String, ModelPart> children, String name, ModelPart part) {
        if (children.putIfAbsent(name, part) != null) throw new IllegalArgumentException("Duplicate child: " + name);
    }

    private ModelPart.Cube cube(JsonObject json, float[] origin) {
        float[] from = vector(json, "from");
        float[] to = vector(json, "to");
        float[] size = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
        for (float value : size) if (value < 0) throw new IllegalArgumentException("Negative cube size");
        JsonObject faces = json.getAsJsonObject("faces");
        float[] north = faceUv(faces, "north");
        float[] east = faceUv(faces, "east");
        float u = Math.min(east[0], east[2]);
        float v = Math.min(north[1], north[3]) - Math.abs(east[2] - east[0]);
        if (json.has("uv_offset")) {
            u = json.getAsJsonArray("uv_offset").get(0).getAsFloat();
            v = json.getAsJsonArray("uv_offset").get(1).getAsFloat();
        }
        if (!Float.isFinite(u) || !Float.isFinite(v)) throw new IllegalArgumentException("Invalid box UV offset");
        boolean mirror = GsonHelper.getAsBoolean(json, "mirror_uv", false);
        float inflate = number(json, "inflate", 0);
        var directions = EnumSet.allOf(Direction.class);
        ModelPart.Cube cube = new AuthoredUvCube(origin[0] - to[0], origin[1] - to[1], from[2] - origin[2],
                size[0], size[1], size[2], inflate, inflate, inflate, mirror, textureWidth, textureHeight, directions);
        // Blockbench rounds box-UV sizes separately from the actual fractional geometry.
        ModelPart.Cube uv = new ModelPart.Cube(0, 0, 0, 0, 0,
                Math.abs(north[2] - north[0]), Math.abs(north[3] - north[1]), Math.abs(east[2] - east[0]),
                0, 0, 0, mirror, textureWidth, textureHeight, directions);
        for (int index = 0; index < cube.polygons.length; index++) {
            ModelPart.Vertex[] points = cube.polygons[index].vertices().clone();
            ModelPart.Vertex[] tex = uv.polygons[index].vertices();
            for (int vertex = 0; vertex < points.length; vertex++) {
                points[vertex] = points[vertex].remap(tex[vertex].u() + u / textureWidth, tex[vertex].v() + v / textureHeight);
            }
            cube.polygons[index] = new ModelPart.Polygon(points, cube.polygons[index].normal());
        }
        return cube;
    }

    /**
     * These fractional boxes have UV dimensions independent of their geometry.
     * Entity optimizers may cache vanilla constructor arguments, before our authored
     * UVs are installed. Emit the final polygons directly so every consumer receives
     * the same vertices, without depending on a renderer mod's private cache or API.
     */
    static final class AuthoredUvCube extends ModelPart.Cube {
        AuthoredUvCube(float x, float y, float z, float width, float height, float depth,
                       float growX, float growY, float growZ, boolean mirror,
                       float textureWidth, float textureHeight, Set<Direction> faces) {
            super(0, 0, x, y, z, width, height, depth, growX, growY, growZ,
                    mirror, textureWidth, textureHeight, faces);
        }

        @Override public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color) {
            Vector3f normal = new Vector3f();
            for (ModelPart.Polygon polygon : polygons) {
                pose.transformNormal(polygon.normal(), normal);
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    consumer.addVertex(pose, vertex.worldX(), vertex.worldY(), vertex.worldZ())
                            .setColor(color).setUv(vertex.u(), vertex.v()).setOverlay(overlay).setLight(light)
                            .setNormal(normal.x, normal.y, normal.z);
                }
            }
        }
    }

    /** The collector stores part references, so keep the submitted pose independent of the shared rig. */
    static @org.jetbrains.annotations.Nullable ModelPart snapshot(ModelPart part) {
        if (!part.visible || !hasRenderScale(part)) return null;
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for (var entry : part.children.entrySet()) {
            ModelPart child = snapshot(entry.getValue());
            if (child != null) children.put(entry.getKey(), child);
        }
        ModelPart snapshot = new ModelPart(part.cubes, children);
        snapshot.loadPose(part.storePose());
        snapshot.xScale = part.xScale;
        snapshot.yScale = part.yScale;
        snapshot.zScale = part.zScale;
        snapshot.skipDraw = part.skipDraw;
        return snapshot;
    }

    static void submitPosedPart(ModelPart part, PoseStack pose, OrderedSubmitNodeCollector collector,
                               RenderType type, int light, int overlay, int color) {
        ModelPart posed = snapshot(part);
        if (posed == null) return;
        collector.submitCustomGeometry(pose, type, (transform, buffer) -> {
            PoseStack draw = new PoseStack();
            draw.last().set(transform);
            render(posed, draw, buffer, light, overlay, color);
        });
    }

    private static void render(ModelPart part, PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        // submitPosedPart has already pruned invisible and collapsed subtrees.
        pose.pushPose();
        try {
            part.translateAndRotate(pose);
            if (!part.skipDraw) {
                for (ModelPart.Cube cube : part.cubes) cube.compile(pose.last(), buffer, light, overlay, color);
            }
            for (ModelPart child : part.children.values()) render(child, pose, buffer, light, overlay, color);
        } finally {
            pose.popPose();
        }
    }

    static boolean hasRenderScale(ModelPart part) {
        return validScale(part.xScale) && validScale(part.yScale) && validScale(part.zScale);
    }

    private static boolean validScale(float value) { return Float.isFinite(value) && Math.abs(value) >= 1e-4F; }

    static float[] bounds(ModelPart root) {
        float[] result = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            for (var polygon : cube.polygons) for (var vertex : polygon.vertices()) {
                Vector3f point = pose.pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), new Vector3f()).mul(16);
                result[0] = Math.min(result[0], point.x); result[3] = Math.max(result[3], point.x);
                result[1] = Math.min(result[1], point.y); result[4] = Math.max(result[4], point.y);
                result[2] = Math.min(result[2], point.z); result[5] = Math.max(result[5], point.z);
            }
        });
        return result;
    }

    private static void setPose(ModelPart part, float[] origin, float[] parent, float[] rotation) {
        // Same coordinate conversion as Blockbench's official Java modded-entity exporter.
        PartPose pose = PartPose.offsetAndRotation(parent[0] - origin[0], parent[1] - origin[1], origin[2] - parent[2],
                -rotation[0] * Mth.DEG_TO_RAD, -rotation[1] * Mth.DEG_TO_RAD, rotation[2] * Mth.DEG_TO_RAD);
        part.setInitialPose(pose);
        part.loadPose(pose);
    }

    private static void index(JsonArray entries, Map<String, JsonObject> target, int limit) {
        if (entries.size() > limit) throw new IllegalArgumentException("Too many model nodes");
        for (JsonElement entry : entries) {
            JsonObject object = entry.getAsJsonObject();
            if (target.put(GsonHelper.getAsString(object, "uuid"), object) != null) {
                throw new IllegalArgumentException("Duplicate model UUID");
            }
        }
    }

    private static float[] vector(JsonObject object, String key) {
        float[] result = new float[3];
        if (!object.has(key)) return result;
        JsonArray array = object.getAsJsonArray(key);
        if (array.size() != 3) throw new IllegalArgumentException("Invalid vector: " + key);
        for (int index = 0; index < 3; index++) {
            result[index] = array.get(index).getAsFloat();
            if (!Float.isFinite(result[index]) || Math.abs(result[index]) > 4096) throw new IllegalArgumentException("Invalid vector: " + key);
        }
        return result;
    }

    private static float number(JsonObject object, String key, float fallback) {
        float value = GsonHelper.getAsFloat(object, key, fallback);
        if (!Float.isFinite(value) || Math.abs(value) > 4096) throw new IllegalArgumentException("Invalid number: " + key);
        return value;
    }

    private static float[] faceUv(JsonObject faces, String name) {
        JsonArray array = faces.getAsJsonObject(name).getAsJsonArray("uv");
        float[] values = new float[4];
        for (int index = 0; index < 4; index++) {
            values[index] = array.get(index).getAsFloat();
            if (!Float.isFinite(values[index]) || Math.abs(values[index]) > 4096) throw new IllegalArgumentException("Invalid face UV");
        }
        return values;
    }
}

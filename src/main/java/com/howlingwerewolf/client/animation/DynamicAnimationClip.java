/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client.animation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record DynamicAnimationClip(float lengthSeconds, Map<String, BoneTrack> bones) {
    public DynamicAnimationClip {
        bones = Map.copyOf(bones);
    }

    public record Value(float x, float y, float z) {
        Value lerp(Value end, float amount) {
            return new Value((float) Mth.lerp((double) amount, x, end.x),
                    (float) Mth.lerp((double) amount, y, end.y), (float) Mth.lerp((double) amount, z, end.z));
        }
    }

    public record Keyframe(float time, Value value) {}

    public record BoneTrack(List<Keyframe> rotation, List<Keyframe> position, List<Keyframe> scale) {
        public BoneTrack {
            rotation = List.copyOf(rotation);
            position = List.copyOf(position);
            scale = List.copyOf(scale);
        }

        void apply(ModelPart part, float seconds) {
            if (!rotation.isEmpty()) {
                Value value = sample(rotation, seconds);
                part.xRot += value.x * Mth.DEG_TO_RAD;
                part.yRot += value.y * Mth.DEG_TO_RAD;
                part.zRot += value.z * Mth.DEG_TO_RAD;
            }
            if (!position.isEmpty()) {
                Value value = sample(position, seconds);
                part.x += value.x;
                part.y -= value.y;
                part.z += value.z;
            }
            if (!scale.isEmpty()) {
                Value value = sample(scale, seconds);
                part.xScale *= value.x;
                part.yScale *= value.y;
                part.zScale *= value.z;
            }
        }
    }

    public static DynamicAnimationClip parse(JsonObject root) {
        if (GsonHelper.getAsFloat(root, "format_version") != 1) {
            throw new JsonParseException("Unsupported animation format_version");
        }
        float length = GsonHelper.getAsFloat(root, "length");
        if (!Float.isFinite(length) || length <= 0) throw new JsonParseException("Invalid animation length");
        Map<String, BoneTrack> tracks = new LinkedHashMap<>();
        for (var entry : GsonHelper.getAsJsonObject(root, "bones").entrySet()) {
            JsonObject bone = GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey());
            BoneTrack track = new BoneTrack(read(bone, "rotation", length), read(bone, "position", length),
                    read(bone, "scale", length));
            if (track.rotation.isEmpty() && track.position.isEmpty() && track.scale.isEmpty()) {
                throw new JsonParseException("No keyframes for " + entry.getKey());
            }
            tracks.put(entry.getKey(), track);
        }
        if (tracks.isEmpty()) throw new JsonParseException("Animation must contain bone tracks");
        return new DynamicAnimationClip(length, tracks);
    }

    private static List<Keyframe> read(JsonObject bone, String name, float length) {
        if (!bone.has(name)) return List.of();
        List<Keyframe> frames = new ArrayList<>();
        for (var element : GsonHelper.getAsJsonArray(bone, name)) {
            JsonObject frame = GsonHelper.convertToJsonObject(element, name);
            float time = GsonHelper.getAsFloat(frame, "time");
            JsonArray vector = GsonHelper.getAsJsonArray(frame, "value");
            if (!Float.isFinite(time) || time < 0 || time > length || vector.size() != 3) {
                throw new JsonParseException("Invalid " + name + " keyframe");
            }
            frames.add(new Keyframe(time, new Value(axis(vector, 0), axis(vector, 1), axis(vector, 2))));
        }
        frames.sort(Comparator.comparingDouble(Keyframe::time));
        for (int i = 1; i < frames.size(); i++) {
            if (frames.get(i - 1).time == frames.get(i).time) throw new JsonParseException("Duplicate " + name + " time");
        }
        return frames;
    }

    private static float axis(JsonArray vector, int index) {
        if (!GsonHelper.isNumberValue(vector.get(index))) throw new JsonParseException("Keyframe axes must be numbers");
        float value = vector.get(index).getAsFloat();
        if (!Float.isFinite(value)) throw new JsonParseException("Keyframe axes must be finite");
        return value;
    }

    /** Samples a nonempty channel with the same endpoint clamping as vanilla keyframes. */
    public static Value sample(List<Keyframe> frames, float seconds) {
        Keyframe first = frames.get(0);
        if (seconds <= first.time) return first.value;
        Keyframe last = frames.get(frames.size() - 1);
        if (seconds >= last.time) return last.value;
        int next = Mth.binarySearch(1, frames.size(), i -> seconds <= frames.get(i).time);
        Keyframe from = frames.get(next - 1);
        Keyframe to = frames.get(next);
        return from.value.lerp(to.value, (seconds - from.time) / (to.time - from.time));
    }

    void apply(Map<String, ModelPart> model, float seconds) {
        for (var entry : bones.entrySet()) {
            ModelPart part = model.get(entry.getKey());
            if (part != null) entry.getValue().apply(part, seconds);
        }
    }
}

#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
layout(std140) uniform MoonbloodScreen {
    vec4 Atmosphere; // time, surge strength, heartbeat, crash frost
    vec4 Flash;      // tint and intensity
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.11369, 0.13787));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
}

vec2 hash2(vec2 p) {
    return vec2(hash(p), hash(p + vec2(41.7, 23.1)));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
            mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    mat2 rotation = mat2(1.62, 1.24, -1.24, 1.62);
    float value = 0.0, amplitude = 0.52;
    for (int i = 0; i < 4; i++) {
        value += amplitude * noise(p);
        p = rotation * p + 13.7;
        amplitude *= 0.5;
    }
    return value;
}

float voronoiEdge(vec2 p) {
    vec2 cell = floor(p), offset = fract(p);
    float nearest = 8.0, second = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 grid = vec2(float(x), float(y));
            vec2 delta = grid + hash2(cell + grid) - offset;
            float distanceSquared = dot(delta, delta);
            if (distanceSquared < nearest) {
                second = nearest;
                nearest = distanceSquared;
            } else if (distanceSquared < second) {
                second = distanceSquared;
            }
        }
    }
    return sqrt(second) - sqrt(nearest);
}

void main() {
    vec4 original = texture(InSampler, texCoord);
    vec3 scene = original.rgb;
    vec3 glow = vec3(0.0);
    float time = Atmosphere.x, surge = Atmosphere.y, beat = Atmosphere.z, frost = Atmosphere.w;
    vec2 centered = texCoord * 2.0 - 1.0;
    float radius = length(centered * vec2(0.88, 1.0));
    float rim = smoothstep(0.56, 1.24, radius);

    if (surge > 0.0 && radius > min(0.56, 0.66 - 0.08 * beat)) {
        vec2 polar = vec2(atan(centered.y, centered.x) * 3.8, radius * 5.2);
        vec2 warp = vec2(fbm(polar * 1.2 + vec2(0.0, -time * 0.35)),
                         fbm(polar * 1.2 + vec2(5.2, time * 0.28)));
        float ridgeA = abs(fbm(polar * 1.9 + warp * 1.4) - 0.5);
        float ridgeB = abs(fbm(polar * 3.6 - warp * 1.1) - 0.5);
        float vein = (pow(max(0.0, 1.0 - ridgeA * 10.0), 3.0)
                + 0.55 * pow(max(0.0, 1.0 - ridgeB * 11.0), 3.0))
                * smoothstep(0.66 - 0.08 * beat, 1.20, radius);
        vec3 bloodMist = mix(vec3(0.46, 0.015, 0.055), vec3(0.92, 0.10, 0.16),
                beat * 0.55 + min(1.0, vein) * 0.45);
        scene = mix(scene, scene * vec3(0.76, 0.52, 0.55), rim * surge * 0.44);
        glow += bloodMist * surge * (smoothstep(0.76, 1.32, radius) * (0.28 + 0.20 * beat)
                + vein * (0.45 + 0.42 * beat));
    }

    if (frost > 0.0) {
        float luma = dot(scene, vec3(0.299, 0.587, 0.114));
        scene = mix(scene, vec3(luma) * vec3(0.88, 0.94, 1.04), frost * 0.42 * (0.35 + 0.65 * rim));
        if (radius > 0.64) {
            float ice = 1.0 - smoothstep(0.02, 0.11, voronoiEdge(centered * 7.5 + vec2(time * 0.05)));
            float band = smoothstep(0.64, 1.24, radius);
            glow += vec3(0.76, 0.90, 1.0) * band * (0.24 + ice * 0.52) * frost;
        }
    }

    glow += Flash.rgb * (0.14 + 0.86 * rim) * Flash.a * 0.46;
    // Soften the added highlights while preserving the unmodified center between flashes.
    scene += glow / (vec3(1.0) + max(vec3(0.0), scene + glow - vec3(0.85)) * 0.22);
    fragColor = vec4(scene, original.a);
}

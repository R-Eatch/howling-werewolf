#version 330
#extension GL_ARB_separate_shader_objects : require

// Howling Werewolf — 3D Volumetric Hex-Rune Barrier, Shockwave Dome, Sky Pillar & Scent Sonar Curtain (v2 Refined)
// Gossamer crystal-clear readability: never obscures the arena centerpiece or ground astrolabes!

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 vPos;
layout(location = 2) in vec4 Frame;   // x: timeSec, y: opacity, z: progress/pulse, w: mode (0..3)
layout(location = 3) in vec4 ColorA;  // rgb: primary field color, w: scale/radius
layout(location = 4) in vec4 ColorB;  // rgb: highlight/core color, w: flags/variant
layout(location = 5) in vec4 Focus;   // xyz: camera-relative focus/player/reticle dir, w: proximity/impact radius
layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318531;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.11369, 0.13787));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
}

vec2 hash2(vec2 p) {
    return vec2(hash(p), hash(p + vec2(37.2, 17.9)));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm(vec2 p) {
    mat2 m = mat2(1.62, 1.24, -1.24, 1.62);
    float n = 0.0, a = 0.52;
    for (int i = 0; i < 4; i++) {
        n += a * noise(p);
        p = m * p + 12.1;
        a *= 0.5;
    }
    return n;
}

// Analytical hexagonal honeycomb grid: returns (edgeDist, cellHash)
vec2 hexGrid(vec2 p) {
    vec2 r = vec2(1.0, 1.7320508);
    vec2 h = r * 0.5;
    vec2 a = mod(p, r) - h;
    vec2 b = mod(p - h, r) - h;
    vec2 gv = dot(a, a) < dot(b, b) ? a : b;
    vec2 id = p - gv;
    float edge = 0.5 - max(abs(gv.x), dot(abs(gv), normalize(r)));
    return vec2(edge, hash(floor(id * 2.0 + 0.5)));
}

float voronoiEdge(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    float d1 = 8.0, d2 = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 g = vec2(float(x), float(y));
            vec2 o = hash2(i + g);
            vec2 r = g + o - f;
            float d = dot(r, r);
            if (d < d1) { d2 = d1; d1 = d; }
            else if (d < d2) { d2 = d; }
        }
    }
    return sqrt(d2) - sqrt(d1);
}

void main() {
    float t = Frame.x;
    float opacity = Frame.y;
    float prog = Frame.z;
    int mode = int(Frame.w + 0.5);

    vec3 colA = ColorA.rgb;
    vec3 colB = ColorB.rgb;
    float scaleParam = ColorA.w;
    float flagParam = ColorB.w;

    vec3 N = cross(dFdx(vPos), dFdy(vPos));
    N /= max(1e-5, length(N));
    vec3 V = normalize(-vPos);
    float fresnel = pow(max(0.0, 1.0 - abs(dot(N, V))), 2.35);
    float camDist = length(vPos);
    float camFade = smoothstep(0.25, 0.85, camDist);

    vec3 rgb = vec3(0.0);
    float alpha = 0.0;

    if (mode == 0) {
        // === MODE 0: GOSSAMER INTERACTIVE HEX-RUNE LUNAR TRIAL BARRIER ===
        // Crystal-sheer in the center of the arena view; razor-fine hex cells ignite gracefully near the player & along silhouette edges!
        float u = uv.x;
        float h = clamp(uv.y, 0.0, 1.0);
        float circ = max(12.0, scaleParam);
        vec2 hexUV = vec2(u * circ * 0.92, h * 11.0);
        vec2 hx = hexGrid(hexUV);
        // Razor-thin hairline hex borders (never chunky white bars!)
        float aaHex = clamp(fwidth(hx.x) * 1.4, 0.008, 0.045);
        float hexLine = 1.0 - smoothstep(0.012, 0.012 + aaHex, hx.x);
        float cellBreath = 0.5 + 0.5 * sin(t * 2.1 + hx.y * TAU);

        // Real-time 3D proximity ripple around player (Focus.xyz = player cam-rel pos)
        float proxDist = length(vPos - Focus.xyz);
        float proxRadius = max(2.5, Focus.w);
        float prox = pow(1.0 - smoothstep(0.4, proxRadius, proxDist), 1.6);
        float proxWave = exp(-abs(proxDist - fract(t * 0.52) * proxRadius) * 2.8) * prox;

        // Also gently reveal delicate hex silhouette on grazing Fresnel edges & near the base
        float baseBand = exp(-h * 5.2);
        float hexVis = baseBand * 0.42 + fresnel * 0.58 + prox * 0.92;
        float hexLit = hexLine * hexVis * (0.28 + 0.25 * cellBreath + proxWave * 0.85);
        float cellFill = prox * smoothstep(0.04, 0.28, hx.x) * (0.06 + 0.08 * cellBreath);

        // Delicate vertical lunar aurora drapes clinging to lower 28% + crisp base & crown rings
        float curtainN = fbm(vec2(u * 26.0 + t * 0.14, h * 3.4 - t * 0.42));
        float waveTop = 0.18 + 0.08 * sin(u * TAU * 8.0 - t * 1.2) + 0.09 * curtainN;
        float baseAurora = exp(-max(0.0, h - waveTop * 0.35) * 6.8) * (0.45 + 0.55 * curtainN);
        float groundRim = exp(-h * 34.0) * 0.95;
        float crownRim = exp(-abs(h - 0.96) * 38.0) * 0.65;
        float pillarStreaks = pow(max(0.0, 0.5 + 0.5 * cos(u * TAU * 24.0)), 18.0) * (1.0 - h * 0.78) * (0.45 + 0.35 * sin(t * 2.6 + u * TAU * 6.0));

        // Gently attenuate fragments immediately in front of the camera so centerpiece stays 100% unobstructed
        float nearClear = smoothstep(1.2, 4.8, camDist);
        float heightFade = smoothstep(0.0, 0.015, h) * smoothstep(1.0, 0.84, h);
        alpha = clamp((baseAurora * 0.10 + cellFill * 0.18) * heightFade * nearClear, 0.0, 0.24);
        rgb = colA * (baseAurora * 0.42 + cellFill * 0.45 + pillarStreaks * 0.28 + fresnel * 0.18 * heightFade);
        rgb += colB * (hexLit * 0.58 + groundRim * 0.72 + crownRim * 0.58 + pillarStreaks * 0.36 + proxWave * 0.48);
        rgb *= smoothstep(1.0, 0.92, h) * (0.35 + 0.65 * nearClear);

    } else if (mode == 1) {
        // === MODE 1: CRYSTALLINE 3D FRESNEL SHOCKWAVE DOME & SHATTERED-FROST SHELL ===
        // Translucent interior so ground astrolabes & fractures shine brilliantly right through!
        float u = uv.x;
        float h = clamp(uv.y, 0.0, 1.0);
        float flow = fbm(vec2(u * 10.0 + t * 0.45, h * 5.0 - t * 1.8));
        float fine = fbm(vec2(u * 22.0 - t * 0.7, h * 11.0 + flow * 1.8));

        float groundCollar = exp(-h * 20.0) * 0.95;
        float latRings = exp(-abs(fract(h * 3.0 - t * 0.75) - 0.5) * 32.0) * (1.0 - h * 0.60);
        float meridian = pow(max(0.0, 0.5 + 0.5 * cos(u * TAU * 12.0 + flow * 2.2)), 14.0) * (1.0 - h * 0.45);
        float rimGlow = fresnel * (0.95 + 0.70 * flow) + groundCollar * 0.75;

        float frostCracks = 0.0;
        float shatterMask = 1.0;
        if (flagParam > 0.5) {
            float ve = voronoiEdge(vec2(u * 14.0, h * 7.5));
            frostCracks = (1.0 - smoothstep(0.018, 0.072, ve)) * 1.25;
            shatterMask = smoothstep(prog * 1.1 - 0.25, prog * 1.1 + 0.15, fine + (1.0 - h) * 0.35);
        }

        alpha = clamp((0.06 + 0.24 * fresnel + 0.08 * flow) * shatterMask, 0.0, 0.42);
        rgb = colA * (0.14 * flow + fresnel * (0.72 + 0.52 * fine) + meridian * 0.42 + latRings * 0.45);
        rgb += colB * (rimGlow * 0.55 + groundCollar * 0.52 + latRings * 0.42 + frostCracks * 1.05);
        rgb *= shatterMask;

    } else if (mode == 2) {
        // === MODE 2: SKY-PIERCING SWIRLING PLASMA PILLAR ===
        // Rich translucent velvet energy core + razor-bright spiraling ribbons (no solid white-out!)
        float u = uv.x;
        float h = clamp(uv.y, 0.0, 1.0);
        float spiralA = u * TAU * 3.0 + h * 11.0 - t * 5.2;
        float spiralB = u * TAU * 2.0 - h * 8.0 - t * 3.8;
        float flow = fbm(vec2(u * 8.0 + t * 0.5, h * 6.0 - t * 2.8));

        float strandA = pow(max(0.0, 0.5 + 0.5 * sin(spiralA + flow * 2.2)), 8.0);
        float strandB = pow(max(0.0, 0.5 + 0.5 * sin(spiralB - flow * 1.8)), 7.0);
        float vertFade = smoothstep(0.0, 0.04, h) * pow(max(0.0, 1.0 - h), 1.35);
        float baseFlare = exp(-h * 14.0) * 0.95;
        float edgeRim = fresnel * 0.85 + 0.24;

        float fpSafe = 1.0;
        if (flagParam > 0.5) {
            vec2 hDir = normalize(vPos.xz + vec2(1e-5, 0.0));
            vec2 viewDir = normalize(Focus.xz + vec2(1e-5, 0.0));
            float reticleAlign = dot(hDir, viewDir);
            fpSafe = (1.0 - smoothstep(0.62, 0.90, reticleAlign)) * smoothstep(0.85, 1.75, camDist);
        }

        alpha = clamp((0.12 + 0.16 * flow) * vertFade * fpSafe, 0.0, 0.34);
        rgb = colA * ((0.32 + 0.48 * flow) * edgeRim + strandB * 0.68);
        rgb += colB * (strandA * 1.05 + baseFlare * 0.72 + fresnel * 0.42);
        rgb *= vertFade * fpSafe;

    } else if (mode == 3) {
        // === MODE 3: TERRAIN-HUGGING SCENT SONAR CURTAIN ===
        float u = uv.x;
        float h = clamp(uv.y, 0.0, 1.0);
        bool fullMoon = (flagParam > 0.5 && flagParam < 1.5) || (flagParam > 2.5);
        bool rain = (flagParam > 1.5);

        float wave = fbm(vec2(u * 28.0 - t * 0.65, h * 3.5 - t * 1.2));
        float ticks = pow(max(0.0, 0.5 + 0.5 * cos(u * TAU * 48.0)), 14.0) * exp(-h * 5.0);
        float crest = exp(-abs(h - 0.16) * 22.0) * 1.20;
        float mist = exp(-h * 3.0) * (0.40 + 0.68 * wave);
        float breakup = rain ? (0.30 + 0.70 * pow(max(0.0, 0.5 + 0.5 * sin(u * TAU * 27.0 - t * 4.5)), 2.0)) : 1.0;

        alpha = clamp(mist * 0.20 * breakup, 0.0, 0.36);
        rgb = colA * (mist * 0.82 + ticks * 0.55);
        rgb += colB * (crest * 0.95 + ticks * 0.45);
        if (fullMoon) {
            float stars = pow(max(0.0, noise(vec2(u * 72.0, h * 18.0 - t * 2.5))), 7.0);
            rgb += colB * stars * 2.6;
        }
        rgb *= breakup * smoothstep(1.0, 0.75, h);

    } else {
        // === MODE 4: SHIMMERING AURORA BOREALIS SKY-VEIL (Alpha Phase 2 Revived Original Halo) ===
        float u = uv.x;
        float h = clamp(uv.y, 0.0, 1.0);
        float sway = fbm(vec2(u * 10.0 + t * 0.22, h * 2.0 - t * 0.30));
        float folds = 0.5 + 0.5 * sin(u * TAU * 9.0 + sway * 5.5 - t * 1.35);
        float fineCurtain = pow(max(0.0, 0.5 + 0.5 * sin(u * TAU * 34.0 + sway * 7.2 + t * 0.9)), 3.0);
        // Bright luminous lower dancing hem tapering gracefully upward into sheer starlight veil
        float hem = exp(-abs(h - (0.14 + 0.07 * sway)) * 15.0);
        float drape = smoothstep(0.0, 0.10, h) * pow(max(0.0, 1.0 - h), 1.45) * (0.38 + 0.62 * folds);
        vec3 auroraTint = mix(colA, colB, smoothstep(0.15, 0.75, h) * 0.55 + hem * 0.45);

        alpha = clamp(drape * 0.16, 0.0, 0.24);
        rgb = auroraTint * (drape * (0.58 + 0.72 * fineCurtain) + hem * 0.88);
        rgb *= smoothstep(1.0, 0.82, h);
    }

    float master = opacity * camFade;
    fragColor = vec4(max(vec3(0.0), rgb), clamp(alpha, 0.0, 1.0)) * master;
}

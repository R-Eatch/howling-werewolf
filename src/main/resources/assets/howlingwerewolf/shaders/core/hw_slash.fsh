#version 330
#extension GL_ARB_separate_shader_objects : require

// Howling Werewolf — Fluid Spatial-Rending Slash, Spectral Fang & Energy Ribbon Engine
// Premultiplied Radiance (ONE, ONE_MINUS_SRC_ALPHA)
// Mode 0: Spatial-Rending Claw Slash & Wind Crescent (uv.x: 0..1 along arc, uv.y: -1..1 across width)
// Mode 1: Blood-Crystal Spectral Fang & Jaw (uv.x: 0..1 around tooth, uv.y: 0 root -> 1 tip)
// Mode 2: Braided Spectral Flight / Spirit Rush Ribbon (uv.x: 0..1 tail->head, uv.y: -1..1 across)
// Mode 3: Helical Arcane Stream / Tether (uv.x: 0..1 along path, uv.y: -1..1 across)

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 vPos;
layout(location = 2) in vec4 Frame;   // x: timeSec, y: opacity, z: progress/ageNorm (0..1), w: mode (0..3)
layout(location = 3) in vec4 ColorA;  // rgb: primary plasma/blade color, w: flameStrength (mode 0) or seed
layout(location = 4) in vec4 ColorB;  // rgb: white-hot core color, w: abyssTearStrength (mode 0) or snapFlare (mode 1)
layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.11369, 0.13787));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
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
        p = m * p + 9.3;
        a *= 0.5;
    }
    return n;
}

void main() {
    float t = Frame.x;
    float opacity = Frame.y;
    float prog = clamp(Frame.z, 0.0, 1.0);
    int mode = int(Frame.w + 0.5);

    vec3 colA = ColorA.rgb;
    vec3 colB = ColorB.rgb;
    float extraA = ColorA.w;
    float extraB = ColorB.w;

    float camFade = smoothstep(0.18, 0.55, length(vPos));
    vec3 rgb = vec3(0.0);
    float alpha = 0.0;

    if (mode == 0) {
        // === MODE 0: SPATIAL-RENDING CLAW SLASH ===
        // uv.x: 0 (tail) -> 1 (leading blade tip), uv.y: -1 (trailing wake) -> +1 (leading sharp edge)
        float u = clamp(uv.x, 0.0, 1.0);
        float v = uv.y;

        // High-speed kinetic shear noise streaming along the slash curve
        float streak = fbm(vec2(u * 5.5 - t * 3.8, v * 4.5 + u * 2.2));
        float fine = fbm(vec2(u * 14.0 - t * 6.5, v * 9.0 + streak * 1.8));

        // Sweeping reveal & turbulent tail-to-tip FBM dissolve as age progresses
        float revealFront = smoothstep(0.0, 0.34, prog);
        float headMask = 1.0 - smoothstep(revealFront - 0.14, revealFront + 0.02, u);
        float dissolveEdge = smoothstep(0.26, 1.0, prog);
        float erosion = smoothstep(dissolveEdge * 1.15 - 0.18, dissolveEdge * 1.15 + 0.14, u + (streak - 0.45) * 0.42);
        float envelope = sin(PI * u) * headMask * erosion;

        // Asymmetric razor-blade profile: razor-sharp on leading edge (+v), feathery plasma wake on trailing edge (-v)
        float tipTaper = max(0.08, sin(PI * u));
        float leadingEdge = 0.52 * tipTaper;
        float distFromEdge = v - leadingEdge;
        float sharpCut = smoothstep(0.16, -0.02, distFromEdge);
        float wakeFalloff = exp(-max(0.0, -distFromEdge) * (2.6 + 1.4 * dissolveEdge) / tipTaper);
        float bladeBody = sharpCut * wakeFalloff * smoothstep(-1.0, -0.45, v);

        // Razor white-hot leading filament + sheared plasma ribbons inside the wake
        float hotSpine = exp(-abs(distFromEdge + 0.04) * (24.0 / tipTaper)) * sharpCut;
        float plasmaFolds = smoothstep(0.28, 0.82, streak * 0.65 + fine * 0.45) * bladeBody;
        float sparks = pow(max(0.0, noise(vec2(u * 30.0 - t * 10.0, v * 16.0))), 6.0) * bladeBody;

        // Beast / Critical / Moonblood spatial-rending abyssal shadow spine (premultiplied dark core!)
        float abyssMask = extraB * exp(-abs(distFromEdge + 0.14) * (16.0 / tipTaper)) * bladeBody * envelope;
        alpha = clamp(bladeBody * envelope * (0.28 + 0.68 * extraB) + abyssMask * 0.65, 0.0, 0.96);

        rgb = colA * (bladeBody * (0.65 + 1.15 * plasmaFolds) + sparks * 1.8);
        rgb += colB * (hotSpine * 2.1 + pow(max(0.0, plasmaFolds), 2.5) * 0.95 + sparks * 1.4);

        // Carve a pitch-black spatial tear right behind the white-hot edge on Beast/Crit strikes!
        if (extraB > 0.01) {
            rgb = mix(rgb, colA * 0.06, abyssMask * 0.85);
            // Blinding rim framing the spatial tear
            float tearRim = exp(-abs(abs(distFromEdge + 0.14) - 0.085) * 32.0) * bladeBody * extraB;
            rgb += colB * tearRim * 1.5;
        }

        // Fire Claws: roaring turbulent orange-gold flame tongues licking off the trailing wake
        if (extraA > 0.01) {
            float flameN = fbm(vec2(u * 10.0 - t * 9.0, v * 7.0 - t * 4.5));
            float fireTongue = smoothstep(0.32, 0.82, flameN) * exp(-abs(v + 0.28) * 3.4) * smoothstep(-0.98, -0.1, v);
            vec3 fireCol = mix(vec3(1.0, 0.28, 0.02), vec3(1.2, 0.88, 0.25), flameN);
            rgb += fireCol * fireTongue * extraA * 1.95;
            alpha = max(alpha, fireTongue * extraA * 0.35);
        }
        rgb *= envelope;

    } else if (mode == 1) {
        // === MODE 1: BLOOD-CRYSTAL SPECTRAL FANG & JAW ===
        // uv.x: circumference/width (0..1), uv.y: 0 (root) -> 1 (razor tip)
        vec3 N = cross(dFdx(vPos), dFdy(vPos));
        N /= max(1e-5, length(N));
        vec3 V = normalize(-vPos);
        float fresnel = pow(max(0.0, 1.0 - abs(dot(N, V))), 2.1);

        float veins = fbm(vec2(uv.x * 6.0, uv.y * 8.0 - t * 3.2));
        float veinPulse = pow(max(0.0, 1.0 - abs(veins - 0.5) * 5.0), 3.0);
        float tipGlow = smoothstep(0.45, 1.0, uv.y);
        float rootFade = smoothstep(0.0, 0.14, uv.y);
        float snapFlare = extraB;

        // Translucent dark obsidian-crimson enamel body + glowing blood veins + gleaming razor ivory tip
        alpha = rootFade * (0.82 + 0.16 * tipGlow);
        vec3 enamel = mix(vec3(0.07, 0.005, 0.022), colA * 0.42, 0.25 + 0.55 * uv.y);
        rgb = enamel + colA * (veinPulse * 1.15 + fresnel * 0.95);
        rgb += colB * (pow(tipGlow, 1.5) * (1.05 + 1.1 * snapFlare) + fresnel * (0.65 + 0.85 * snapFlare));
        rgb *= rootFade;

    } else if (mode == 2) {
        // === MODE 2: BRAIDED SPECTRAL FLIGHT / SPIRIT RUSH RIBBON ===
        float u = uv.x;
        float v = uv.y;
        float n = fbm(vec2(u * 8.0 - t * 5.5, v * 3.5));
        float edgeFade = smoothstep(1.0, 0.12, abs(v));
        float endFade = smoothstep(0.0, 0.15, u) * smoothstep(1.0, 0.78, u);

        // Twin braided plasma strands oscillating inside the ribbon
        float s1 = exp(-abs(v - 0.36 * sin(u * 14.0 - t * 8.0)) * 7.5);
        float s2 = exp(-abs(v + 0.36 * sin(u * 14.0 - t * 8.0 + 1.4)) * 7.5);
        float spine = exp(-abs(v) * 6.5) * (0.65 + 0.55 * n);
        float motes = pow(max(0.0, noise(vec2(u * 26.0 - t * 11.0, v * 10.0))), 6.0) * edgeFade;

        alpha = edgeFade * endFade * 0.26;
        rgb = colA * (edgeFade * (0.42 + 0.75 * n) + (s1 + s2) * 0.85);
        rgb += colB * (spine * 0.95 + max(s1, s2) * 1.25 + motes * 2.2);
        rgb *= endFade;
        // Keep first-person flight trails cleanly out of the immediate camera center
        camFade = smoothstep(0.75, 1.95, length(vPos));

    } else {
        // === MODE 3: HELICAL ARCANE STREAM / TETHER ===
        float u = uv.x;
        float v = uv.y;
        float flow = fbm(vec2(u * 9.0 - t * 4.2, v * 4.0 + extraA));
        float endFade = sin(PI * clamp(u, 0.0, 1.0));
        float across = exp(-abs(v) * 3.8);
        float pulsePacket = 0.55 + 0.45 * sin(u * 18.0 - t * 7.5 + extraA * 6.0);
        float coreLine = exp(-abs(v) * 13.0) * pulsePacket;

        alpha = across * endFade * 0.22;
        rgb = colA * across * (0.55 + 0.85 * flow) * (0.75 + 0.45 * pulsePacket);
        rgb += colB * (coreLine * 1.65 + pow(max(0.0, flow), 3.0) * across * 0.9);
        rgb *= endFade;
    }

    float master = opacity * camFade;
    fragColor = vec4(max(vec3(0.0), rgb), clamp(alpha, 0.0, 1.0)) * master;
}

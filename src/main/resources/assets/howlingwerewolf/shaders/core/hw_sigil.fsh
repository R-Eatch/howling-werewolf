#version 330
#extension GL_ARB_separate_shader_objects : require

// Howling Werewolf — Enhanced Planar Arcane Engine (Premultiplied Radiance)
// Mode 0: Lunar Astrolabe Sigil (counter-rotating gear rings, 8-phase moons, braided star, burn-in wave)
// Mode 1: Abyssal Rift & Molten Claw Gouges (fractured earth cracks, curved colossal gouges, shockwave)
// Mode 2: Twin-Crescent Lunar Vortex (swept logarithmic crescent blades + stardust mist wake)
// Mode 3: Tactical Pounce Landing Reticle (compass arcs, radar pulse, double-diamond lock, reachable/blocked)
// Mode 4: Glowing Scent Wolf Pawprint (analytical wolf track SDF + lunar thermal ember mist)
// Mode 5: Bloody Bite & Venom Curse Seal (jagged fang rune + blood stain + optional emerald poison wisps)

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 vPos;
layout(location = 2) in vec4 Frame;   // x: timeSec, y: opacity, z: progress (0..1), w: mode (0..5)
layout(location = 3) in vec4 ColorA;  // rgb: primary color, w: extra/seed
layout(location = 4) in vec4 ColorB;  // rgb: bright core color, w: accent/variant param
layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318531;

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
        p = m * p + 11.7;
        a *= 0.5;
    }
    return n;
}

mat2 rot(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, s, -s, c);
}

float stroke(float d, float w, float aa) {
    return 1.0 - smoothstep(w, w + aa, abs(d));
}

float span(float x, float lo, float hi, float aa) {
    return smoothstep(lo - aa, lo, x) * (1.0 - smoothstep(hi, hi + aa, x));
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / max(1e-5, dot(ba, ba)), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdEllipse(vec2 p, vec2 r) {
    return (length(p / r) - 1.0) * min(r.x, r.y);
}

float radialTicks(float r, float aNorm, float count, float r0, float r1, float w, float aa) {
    float edge = (fract(aNorm * count + 0.5) - 0.5) * TAU * r / count;
    return stroke(edge, w, aa) * span(r, r0, r1, aa);
}

// Regular star-polygon SDF (p-pointed star with skip step)
float starPolygon(vec2 p, float rad, float points, float skip, float w, float aa) {
    float sector = TAU / points;
    float a = atan(p.y, p.x);
    float k = floor((a + PI) / sector);
    float a0 = k * sector - PI;
    float a1 = a0 + sector * skip;
    vec2 v0 = vec2(cos(a0), sin(a0)) * rad;
    vec2 v1 = vec2(cos(a1), sin(a1)) * rad;
    float d = sdSegment(p, v0, v1);
    // Check adjacent overlapping edge too
    float aPrev = a0 - sector;
    float aNext = aPrev + sector * skip;
    d = min(d, sdSegment(p, vec2(cos(aPrev), sin(aPrev)) * rad, vec2(cos(aNext), sin(aNext)) * rad));
    float aPrev2 = a0 - 2.0 * sector;
    float aNext2 = aPrev2 + sector * skip;
    d = min(d, sdSegment(p, vec2(cos(aPrev2), sin(aPrev2)) * rad, vec2(cos(aNext2), sin(aNext2)) * rad));
    return stroke(d, w, aa);
}

void main() {
    float t = Frame.x;
    float opacity = Frame.y;
    float prog = Frame.z;
    int mode = int(Frame.w + 0.5);

    vec3 colA = ColorA.rgb;
    vec3 colB = ColorB.rgb;
    float extraA = ColorA.w;
    float extraB = ColorB.w;

    float r = length(uv);
    float a = atan(uv.y, uv.x);
    float aNorm = a / TAU;
    float aa = clamp(fwidth(r), 0.002, 0.032);
    float camFade = smoothstep(0.18, 0.55, length(vPos));

    vec3 rgb = vec3(0.0);
    float alpha = 0.0;

    if (mode == 0) {
        // === MODE 0: LUNAR ASTROLABE SIGIL ===
        float swirl = fbm(rot(t * 0.14) * uv * 3.4 + vec2(t * 0.12, -t * 0.09));
        float fine = fbm(rot(-t * 0.22) * uv * 8.5 + swirl * 1.4);

        // Smooth radial reveal & ember rim
        float unveil = clamp(prog, 0.0, 1.0);
        float maxR = mix(0.18, 1.06, smoothstep(0.0, 0.35, unveil));
        float revealMask = 1.0 - smoothstep(maxR - 0.08, maxR + 0.04, r - swirl * 0.05);
        float frontier = exp(-abs(r - maxR) * 26.0) * smoothstep(0.02, 0.14, unveil) * (1.0 - smoothstep(0.32, 0.55, unveil));

        float turnA = aNorm + t * 0.028;
        float turnB = aNorm - t * 0.044;
        float turnC = aNorm + t * 0.017;

        // Concentric precision astrolabe rings
        float rings = 0.0;
        rings += stroke(r - 0.92, 0.0065, aa) * 1.15;
        rings += stroke(r - 0.89, 0.0028, aa) * 0.72;
        rings += stroke(r - 0.75, 0.008, aa) * 1.10;
        rings += stroke(r - 0.72, 0.003, aa) * 0.65;
        rings += stroke(r - 0.44, 0.006, aa) * 0.90;
        rings += stroke(r - 0.41, 0.0025, aa) * 0.55;
        rings += stroke(r - 0.19, 0.0045, aa) * 0.75;

        // Degree ticks & counter-rotating escapement teeth
        float ticks = 0.0;
        ticks += radialTicks(r, turnA, 120.0, 0.755, 0.79, 0.0022, aa) * 0.65;
        ticks += radialTicks(r, turnA, 24.0, 0.755, 0.82, 0.0042, aa) * 1.05;
        ticks += radialTicks(r, turnB, 64.0, 0.895, 0.92, 0.0025, aa) * 0.72;
        ticks += radialTicks(r, turnC, 16.0, 0.445, 0.51, 0.004, aa) * 0.82;

        // Engraved triangular chevron band between 0.79 and 0.885
        float tooth = abs(fract(turnB * 16.0 + 0.5) - 0.5);
        float chevron = stroke(tooth * 0.24 + abs(r - 0.838) - 0.046, 0.0045, aa) * span(r, 0.78, 0.895, aa);
        chevron += stroke(tooth * 0.24 + abs(r - 0.838) - 0.022, 0.003, aa) * span(r, 0.79, 0.885, aa) * 0.7;

        // Inner interlaced octagram & braided harmonic rosette
        vec2 pStar1 = rot(t * 0.22) * uv;
        vec2 pStar2 = rot(-t * 0.16 + PI / 8.0) * uv;
        float star = starPolygon(pStar1, 0.715, 8.0, 3.0, 0.0052, aa);
        star += starPolygon(pStar2, 0.435, 8.0, 2.0, 0.0038, aa) * 0.78;
        float rosette = stroke(r - (0.57 + 0.075 * cos(8.0 * (a - t * 0.28))), 0.0042, aa) * 0.85;
        float innerRose = stroke(r - (0.31 + 0.055 * cos(8.0 * (a + t * 0.35))), 0.0035, aa) * 0.72;

        // Eight orbital Moon-Phase seals along r = 0.838 (counter-rotating)
        float sector = floor((a + t * 0.18) * 4.0 / PI + 0.5);
        float locA = (a + t * 0.18) - sector * PI * 0.25;
        vec2 mp = vec2(cos(locA) * r - 0.838, sin(locA) * r);
        float mr = length(mp);
        float sealMask = smoothstep(0.052, 0.068, mr);
        vec2 orb = mp / 0.046;
        float ph = sector * PI * 0.25;
        float zOrb = sqrt(max(0.0, 1.0 - dot(orb, orb)));
        float litMoon = smoothstep(-0.08, 0.08, dot(vec2(orb.y, zOrb), vec2(sin(ph), cos(ph))));
        float moonDisk = 1.0 - smoothstep(0.045, 0.045 + aa, mr);
        float moonRim = stroke(mr - 0.052, 0.003, aa) + 0.45 * exp(-mr * 32.0);

        // Sweeping radar hand + arcane surface aura
        float hand = abs(fract(turnA + 0.5) - 0.5);
        float sweep = exp(-hand * 48.0) * span(r, 0.19, 0.92, aa);
        float energyWave = exp(-abs(r - fract(t * 0.38) * 0.94) * 18.0) * (0.45 + 0.55 * fine);

        // Obsidian arcane backdrop disc so bright runes pop cleanly even over sunlit grass or snow
        float underShadow = (1.0 - smoothstep(0.86, 0.98, r)) * (0.28 + 0.24 * span(r, 0.72, 0.92, aa) + 0.18 * swirl);
        alpha = max(underShadow, moonDisk * 0.88) * revealMask;

        float lineEnergy = (rings + ticks + chevron * 0.85) * sealMask + star * 0.95 + rosette + innerRose;
        rgb = colA * (0.14 * swirl * underShadow + 0.45 * exp(-abs(r - 0.75) * 14.0) * (0.6 + 0.5 * fine));
        rgb += mix(colA, colB, 0.42) * lineEnergy * (0.85 + 0.35 * fine);
        rgb += colB * (sweep * 0.65 + energyWave * 0.55 + frontier * 1.9);
        rgb += colB * (exp(-abs(r - 0.92) * 28.0) * 0.52 + exp(-r * 6.5) * (0.55 + 0.35 * sin(t * 4.2)));
        // Paint the 8 moon discs cleanly over the ring
        vec3 moonCol = mix(vec3(0.025, 0.018, 0.055), colB * 1.25, litMoon);
        rgb = mix(rgb, moonCol, moonDisk);
        rgb += mix(colA, colB, 0.65) * moonRim * 0.88;
        rgb *= revealMask;

    } else if (mode == 1) {
        // === MODE 1: ABYSSAL RIFT & MOLTEN CLAW GOUGES ===
        float n1 = fbm(uv * 4.5 + vec2(extraA * 3.1, t * 0.25));
        float n2 = fbm(uv * 11.0 - vec2(t * 0.42, n1 * 2.2));
        float spread = clamp(prog, 0.05, 1.0);
        float maxR = mix(0.20, 0.96, spread);

        // 4 curved beast claw trenches torn into the earth
        int claws = extraB > 0.5 ? 4 : 3;
        float gougeCore = 0.0;
        float gougeGlow = 0.0;
        for (int i = 0; i < 4; i++) {
            if (i >= claws) break;
            float idx = float(i) - float(claws - 1) * 0.5;
            float yOff = idx * 0.24;
            float arch = 0.16 * (1.0 - uv.x * uv.x);
            float warp = (n1 - 0.5) * 0.095 + (n2 - 0.5) * 0.04;
            float along = (uv.x + 0.86 * spread) / max(0.01, 1.72 * spread);
            float inLen = smoothstep(0.0, 0.14, along) * (1.0 - smoothstep(0.84, 1.0, along));
            float taper = sin(PI * clamp(along, 0.0, 1.0));
            float d = abs(uv.y - (yOff + arch * sign(idx + 0.01) * 0.5 + arch * 0.65 + warp));
            float w = (0.044 - abs(idx) * 0.005) * taper;
            gougeCore = max(gougeCore, (1.0 - smoothstep(w * 0.35, w + aa, d)) * inLen);
            gougeGlow = max(gougeGlow, exp(-d / max(0.014, w * 1.45)) * inLen * (0.65 + 0.55 * n2));
        }

        // Radial jagged tectonic lightning fissures bursting outward
        float radialAngle = a + (n1 - 0.5) * 0.52 + (n2 - 0.5) * 0.22;
        float spoke = abs(fract(radialAngle * 6.0 / TAU + 0.5) - 0.5) * r;
        float fissureMask = smoothstep(0.08, 0.20, r) * (1.0 - smoothstep(maxR * 0.65, maxR, r));
        float crack = (1.0 - smoothstep(0.004, 0.014 + aa, spoke)) * fissureMask;
        float crackGlow = exp(-spoke * 38.0) * fissureMask * (0.6 + 0.6 * n2);

        // Expanding scorching shockwave ring
        float shockR = maxR * 0.94;
        float shock = exp(-abs(r - shockR) * 20.0) * (0.6 + 0.6 * n2);
        float innerScorch = (1.0 - smoothstep(0.15, maxR * 0.95, r)) * (0.28 + 0.30 * n1);

        alpha = clamp(innerScorch * 0.72 + gougeCore * 0.92 + crack * 0.85, 0.0, 0.95);
        // Pitch-black abyssal fracture core bordered by blinding incandescent plasma!
        vec3 rimHeat = mix(colA, colB, clamp(gougeGlow * 0.85 + crackGlow * 0.7, 0.0, 1.0));
        rgb = colA * (gougeGlow * 1.15 + crackGlow * 0.95 + shock * 0.85);
        rgb += colB * (pow(max(0.0, gougeGlow), 3.0) * 1.35 + shock * 0.75 + crack * 0.45);
        // Burn deep charred canyon right down the center of each gouge
        rgb = mix(rgb, colA * 0.14, gougeCore * 0.78);
        rgb += colB * stroke(gougeCore - 0.45, 0.08, 0.12) * 0.95;

    } else if (mode == 2) {
        // === MODE 2: TWIN-CRESCENT LUNAR VORTEX ===
        float n = fbm(rot(t * 0.45) * uv * 4.2 + vec2(t * 0.2, 0.0));
        float spinA = a + t * 0.55;
        vec2 pRot = rot(-t * 0.55) * uv;

        float cres = 0.0;
        float core = 0.0;
        for (int i = 0; i < 2; i++) {
            float ang = mod(spinA + float(i) * PI, TAU);
            float uArc = ang / (PI * 0.88);
            if (uArc > 0.0 && uArc < 1.0) {
                float taper = sin(PI * uArc);
                float targetR = mix(0.86, 0.62, uArc) + 0.03 * sin(uArc * 12.0 - t * 3.0);
                float d = abs(r - targetR);
                float w = 0.11 * taper;
                cres = max(cres, exp(-d / max(0.008, w * 0.75)) * taper);
                core = max(core, (1.0 - smoothstep(w * 0.18, w * 0.28 + aa, d)) * taper);
            }
        }
        float guide = stroke(r - 0.88, 0.004, aa) * 0.65 + stroke(r - 0.58, 0.003, aa) * 0.5;
        float sparks = pow(max(0.0, noise(rot(t * 0.8) * uv * 18.0)), 6.0) * span(r, 0.45, 0.96, 0.08);
        float veil = (1.0 - smoothstep(0.65, 0.96, r)) * 0.22 * (0.5 + 0.5 * n);
        alpha = clamp(veil + cres * 0.35, 0.0, 0.65);
        rgb = colA * (cres * (0.95 + 0.55 * n) + guide * 0.6);
        rgb += colB * (core * 1.45 + sparks * 2.2 + guide * 0.5);

    } else if (mode == 3) {
        // === MODE 3: TACTICAL POUNCE LANDING RETICLE ===
        float pulse = 0.5 + 0.5 * sin(t * 4.5);
        float radarR = fract(t * 0.55) * 0.94;
        float radar = exp(-abs(r - radarR) * 24.0) * smoothstep(0.95, 0.1, radarR);

        float outerRim = stroke(r - 0.94, 0.012, aa) * 1.25;
        float innerRim = stroke(r - 0.84, 0.0055, aa) * 0.95;
        // Rotating dashed tactical segments
        float dashMask = smoothstep(0.18, 0.24, abs(fract((aNorm + t * 0.06) * 8.0) - 0.5));
        float dashed = stroke(r - 0.89, 0.008, aa) * dashMask;
        float ticks = radialTicks(r, aNorm + t * 0.02, 8.0, 0.68, 0.92, 0.008, aa) * 1.1;
        float fineTicks = radialTicks(r, aNorm - t * 0.03, 32.0, 0.84, 0.88, 0.003, aa) * 0.55;

        // Center double diamond lock
        float manhattan = abs(uv.x) + abs(uv.y);
        float dOuter = stroke(manhattan - (0.14 + 0.02 * pulse), 0.009, aa);
        float dInner = 1.0 - smoothstep(0.06, 0.06 + aa, manhattan);
        float crossH = (stroke(uv.y, 0.005, aa) * span(abs(uv.x), 0.18, 0.34, aa)
                      + stroke(uv.x, 0.005, aa) * span(abs(uv.y), 0.18, 0.34, aa)) * 0.85;

        float fill = (1.0 - smoothstep(0.0, 0.93, r)) * (0.16 + 0.12 * pulse + 0.25 * radar);
        alpha = clamp(fill * 0.55 + outerRim * 0.35, 0.0, 0.72);
        rgb = colA * (fill * 1.15 + outerRim + dashed * 0.9 + radar * 0.85);
        rgb += colB * (innerRim + ticks + fineTicks + dOuter * 1.25 + dInner * 0.95 + crossH + exp(-abs(r - 0.94) * 18.0) * 0.55);

    } else if (mode == 4) {
        // === MODE 4: GLOWING SCENT WOLF PAWPRINT ===
        // uv.y forward (-1..1), uv.x side (-1..1)
        float n = fbm(uv * 5.0 + vec2(0.0, -t * 0.6));
        // Sculpted metacarpal heel pad (slightly heart/triangular base)
        vec2 heelP = uv - vec2(0.0, -0.24);
        float heel = sdEllipse(heelP, vec2(0.28, 0.23));
        heel = min(heel, sdEllipse(heelP - vec2(-0.12, -0.07), vec2(0.14, 0.12)));
        heel = min(heel, sdEllipse(heelP - vec2(0.12, -0.07), vec2(0.14, 0.12)));

        // Four sculpted wolf toe pads + sharp claw tips
        float toes = 1e5;
        float claws = 1e5;
        vec2 toePos[4];
        toePos[0] = vec2(-0.36, 0.15);
        toePos[1] = vec2(-0.14, 0.36);
        toePos[2] = vec2( 0.14, 0.36);
        toePos[3] = vec2( 0.36, 0.15);
        float toeTilt[4];
        toeTilt[0] = 0.28;
        toeTilt[1] = 0.09;
        toeTilt[2] = -0.09;
        toeTilt[3] = -0.28;
        for (int i = 0; i < 4; i++) {
            vec2 q = rot(toeTilt[i]) * (uv - toePos[i]);
            toes = min(toes, sdEllipse(q, vec2(0.105, 0.165)));
            claws = min(claws, sdSegment(q, vec2(0.0, 0.18), vec2(0.0, 0.29)) - 0.018);
        }
        float pad = min(heel, toes);
        float padFill = 1.0 - smoothstep(-0.01, 0.025 + aa, pad);
        float padRim = exp(-abs(pad) * 26.0);
        float clawFill = 1.0 - smoothstep(0.0, 0.02 + aa, claws);
        float halo = exp(-max(0.0, pad) * 7.5) * (0.55 + 0.45 * n);

        alpha = clamp(padFill * 0.42 + clawFill * 0.35, 0.0, 0.55);
        rgb = colA * (halo * 0.85 + padFill * (0.75 + 0.45 * n));
        rgb += colB * (padRim * 1.15 + clawFill * 1.25);

    } else {
        // === MODE 5: BLOODY BITE & VENOM CURSE SEAL ===
        float n = fbm(rot(t * 0.35) * uv * 5.2 + vec2(t * 0.22, -t * 0.18));
        float pulse = 0.55 + 0.45 * sin(t * 4.2);
        // Jagged twin bite-arc rings
        float jag = 0.055 * abs(fract(aNorm * 12.0 + t * 0.08) - 0.5);
        float biteRing = stroke(r - (0.72 + jag), 0.012, aa);
        float innerRing = stroke(r - 0.48, 0.006, aa);
        float bloodPool = (1.0 - smoothstep(0.25, 0.82, r + (n - 0.5) * 0.22)) * (0.48 + 0.32 * n);

        alpha = clamp(bloodPool * 0.72, 0.0, 0.78);
        rgb = colA * (bloodPool * 0.65 + biteRing * (1.1 + 0.5 * pulse) + exp(-abs(r - 0.72) * 16.0) * 0.6);
        rgb += colB * (innerRing * 0.9 + biteRing * 0.75);

        // Optional swirling emerald venom wisps when poisoned (extraB > 0.5)
        if (extraB > 0.5) {
            float poisonSpiral = sin(a * 3.0 + r * 14.0 - t * 3.8 + n * 4.0);
            float venom = smoothstep(0.45, 0.95, poisonSpiral) * span(r, 0.22, 0.90, 0.10);
            rgb += vec3(0.22, 0.92, 0.28) * venom * (0.75 + 0.35 * pulse);
        }
    }

    float borderFade = 1.0 - smoothstep(0.95, 1.02, r);
    float master = opacity * camFade * borderFade;
    vec4 outCol = vec4(max(vec3(0.0), rgb), clamp(alpha, 0.0, 1.0)) * master;
    fragColor = outCol;
}

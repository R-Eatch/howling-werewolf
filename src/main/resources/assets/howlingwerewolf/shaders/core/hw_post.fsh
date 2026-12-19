#version 150

// Howling Werewolf — Unified Depth-Reconstructed Dynamic Relighting, Spatial Shockwave Refraction,
// Scent Terrain Contour Radar, Radial God-Rays & Cinematic Screen Atmosphere (AFTER_LEVEL)

in vec2 uv;
out vec4 fragColor;

uniform sampler2D Sampler0; // copied scene color
uniform sampler2D Sampler1; // copied scene depth
uniform mat4 Transform;     // inverse(Projection * ModelView)
uniform mat4 ViewProjection;// Projection * ModelView
uniform vec4 Frame;         // x: timeSec, y: masterOpacity, z: moonfallActive (0/1), w: aspect

// Up to 4 dynamic world point lights: Pos(cam-rel xyz, radius), Col(hdr rgb, intensity)
uniform vec4 LightPos0; uniform vec4 LightCol0;
uniform vec4 LightPos1; uniform vec4 LightCol1;
uniform vec4 LightPos2; uniform vec4 LightCol2;
uniform vec4 LightPos3; uniform vec4 LightCol3;

// Up to 2 spatial shockwaves: Pos(cam-rel xyz, radius), Param(strength, thickness, chromatic, mode)
uniform vec4 WavePos0;  uniform vec4 WaveParam0;
uniform vec4 WavePos1;  uniform vec4 WaveParam1;

// Scent tracking 3D terrain radar sweep: Origin(cam-rel xyz, radius), Param(intensity, maxRange, targetMode, fullMoon)
uniform vec4 ScentOrigin;
uniform vec4 ScentParam;

// Screen-edge cinematic atmosphere
uniform vec4 ScreenA;  // x: moonbloodIntensity, y: heartbeatPulse, z: crashFrost, w: pounceWind
uniform vec4 ScreenB;  // x: instinctIntensity, y: instinctFeral(0/1), z: instinctPulse, w: scentEdge
uniform vec4 FlashCol; // rgb: flash tint, w: flashIntensity
uniform vec4 FlashDir; // xy: screen-space focus uv, z: godRayStrength, w: bloomStrength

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
        p = m * p + 13.7;
        a *= 0.5;
    }
    return n;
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

vec3 worldPosAt(vec2 st, float depth) {
    vec4 p = Transform * vec4(st * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / max(1e-5, abs(p.w)) * sign(p.w);
}

vec3 highlightAt(vec2 st) {
    vec3 c = texture(Sampler0, clamp(st, 0.001, 0.999)).rgb;
    float mx = max(max(c.r, c.g), c.b);
    return c * smoothstep(0.68, 1.0, mx);
}

vec3 evalPointLight(vec3 worldP, vec3 N, vec3 V, vec4 lightPos, vec4 lightCol, float t) {
    if (lightCol.w <= 0.001) return vec3(0.0);
    vec3 delta = lightPos.xyz - worldP;
    float d2 = dot(delta, delta);
    float rad = max(1.0, lightPos.w);
    float d = sqrt(d2);
    if (d > rad * 1.45) return vec3(0.0);
    vec3 L = delta / max(1e-4, d);
    float atten = 1.0 / (1.0 + (d / (rad * 0.42)) * (d / (rad * 0.42)));
    atten *= (1.0 - smoothstep(rad * 0.72, rad * 1.40, d));
    float lambert = 0.24 + 0.76 * max(0.0, dot(N, L));
    // Subtle rim specular glint off damp stone/grass
    vec3 H = normalize(L + V);
    float spec = pow(max(0.0, dot(N, H)), 14.0) * 0.28;
    // Gentle animated lunar caustic ripple radiating across terrain
    float caustic = 0.88 + 0.12 * sin(d * 3.8 - t * 4.2 + atan(delta.z, delta.x) * 4.0);
    return lightCol.rgb * lightCol.w * atten * (lambert * caustic + spec);
}

void evalShockwave(
    vec2 aspectVec, vec3 worldP, vec3 eye, float depth,
    vec4 wPos, vec4 wParam,
    inout vec2 uvShift, inout float chromaAmt, inout vec3 rimGlow
) {
    if (wParam.x <= 0.001) return;
    vec4 clip = ViewProjection * vec4(wPos.xyz, 1.0);
    float str = wParam.x;
    float thick = max(0.04, wParam.y);
    float chroma = wParam.z;

    // 1. 3D world-space expanding luminous shock ring across real block surfaces
    if (depth < 0.99995) {
        float dist3D = length(worldP - wPos.xyz);
        float shell = exp(-abs(dist3D - wPos.w) / max(0.25, thick * 4.5));
        rimGlow += vec3(shell * str * 0.42);
    }

    // 2. Screen-space optical refraction ripple (with foreground protection)
    if (clip.w > 0.15) {
        vec2 center = clip.xy / clip.w * 0.5 + 0.5;
        vec2 delta = (uv - center) * aspectVec;
        float dist2D = length(delta);
        float projRad = wPos.w / max(1.2, clip.w * 0.85);
        float ringEnv = exp(-pow((dist2D - projRad) / max(0.035, thick), 2.0));
        // Protect pixels strictly in front of the shockwave origin from false warping
        float depthOk = 1.0;
        if (depth < 0.99995) {
            float dFrag = length(worldP - eye);
            float dOrig = length(wPos.xyz - eye);
            depthOk = smoothstep(-1.4, 0.3, dFrag - dOrig + wPos.w);
        }
        float edgeSafe = smoothstep(0.0, 0.06, min(min(uv.x, uv.y), min(1.0 - uv.x, 1.0 - uv.y)));
        vec2 dir = delta / max(0.005, dist2D);
        float disp = str * 0.028 * ringEnv * depthOk * edgeSafe;
        uvShift += (dir / aspectVec) * disp;
        chromaAmt = max(chromaAmt, chroma * ringEnv * str * depthOk);
    }
}

void main() {
    float t = Frame.x;
    float master = Frame.y;
    float moonfallOn = Frame.z;
    vec2 px = 1.0 / vec2(textureSize(Sampler0, 0));
    vec2 aspectVec = vec2(max(0.5, Frame.w), 1.0);

    vec4 origSample = texture(Sampler0, uv);
    vec3 original = origSample.rgb;
    float depth = texture(Sampler1, uv).r;
    bool isTerrain = depth < 0.99995;

    vec3 eye = Transform[2].xyz / max(1e-5, abs(Transform[2].w)) * sign(Transform[2].w);
    vec3 worldP = isTerrain ? worldPosAt(uv, depth) : vec3(0.0);
    vec3 N = vec3(0.0, 1.0, 0.0);
    vec3 V = vec3(0.0, 0.0, 1.0);
    float edgeHighlight = 0.0;
    if (isTerrain) {
        vec3 crossN = cross(dFdx(worldP), dFdy(worldP));
        float nLen = length(crossN);
        N = nLen > 1e-6 ? (crossN / nLen) : vec3(0.0, 1.0, 0.0);
        V = normalize(eye - worldP);
        // Geometric surface crease / block-edge detector for Scent Radar
        edgeHighlight = clamp(length(fwidth(N)) * 1.4, 0.0, 1.0);
    }

    // === 1. SPATIAL SHOCKWAVE REFRACTION & CHROMATIC DISPERSION ===
    vec2 shift = vec2(0.0);
    float chroma = 0.0;
    vec3 shockTerrain = vec3(0.0);
    evalShockwave(aspectVec, worldP, eye, depth, WavePos0, WaveParam0, shift, chroma, shockTerrain);
    evalShockwave(aspectVec, worldP, eye, depth, WavePos1, WaveParam1, shift, chroma, shockTerrain);

    // Subtle predator heat-shimmer on extreme viewport edges during Feral Instinct
    vec2 centered = (uv - 0.5) * 2.0;
    float rScreen = length(centered * vec2(0.88, 1.0));
    if (ScreenB.x > 0.02 && ScreenB.y > 0.5) {
        float rimZone = smoothstep(0.58, 1.25, rScreen);
        float shN = noise(uv * 16.0 + vec2(t * 2.5, -t * 3.8)) - 0.5;
        shift += normalize(centered + vec2(1e-4)) * shN * 0.0045 * rimZone * ScreenB.x;
        chroma = max(chroma, 0.32 * rimZone * ScreenB.x);
    }

    vec3 scene = original;
    if (dot(shift, shift) > 1e-10 || chroma > 0.002) {
        vec2 cShift = shift;
        float ca = 0.0032 * chroma;
        vec2 rDir = normalize(centered + vec2(1e-4)) * ca / aspectVec;
        scene.r = texture(Sampler0, clamp(uv + cShift * 1.12 + rDir, 0.001, 0.999)).r;
        scene.g = texture(Sampler0, clamp(uv + cShift, 0.001, 0.999)).g;
        scene.b = texture(Sampler0, clamp(uv + cShift * 0.88 - rDir, 0.001, 0.999)).b;
    }

    // === 2. DEPTH-RECONSTRUCTED DYNAMIC WORLD RELIGHTING (4 POINT LIGHTS) ===
    if (isTerrain) {
        vec3 radiance = vec3(0.0);
        radiance += evalPointLight(worldP, N, V, LightPos0, LightCol0, t);
        radiance += evalPointLight(worldP, N, V, LightPos1, LightCol1, t);
        radiance += evalPointLight(worldP, N, V, LightPos2, LightCol2, t);
        radiance += evalPointLight(worldP, N, V, LightPos3, LightCol3, t);
        radiance += shockTerrain * mix(vec3(0.75, 0.88, 1.0), FlashCol.rgb + vec3(0.25), 0.55);

        // Apply rich physically-motivated bounce lighting (scales with scene albedo + additive floor lift)
        scene += radiance * (0.28 + scene * 0.88) * (1.0 - 0.45 * moonfallOn);
    }

    // === 3. SCENT TRACKING 3D TERRAIN CONTOUR RADAR SWEEP ===
    if (isTerrain && ScentParam.x > 0.001) {
        float dScent = length(worldP - ScentOrigin.xyz);
        float frontR = ScentOrigin.w;
        float maxR = max(4.0, ScentParam.y);
        float isTarget = ScentParam.z;
        float fullMoon = ScentParam.w;
        float distFade = 1.0 - smoothstep(maxR * 0.55, maxR * 1.04, dScent);
        float behindWave = smoothstep(frontR + 0.6, frontR - 0.15, dScent);
        float crest = exp(-abs(dScent - frontR) * 2.1);
        float wake = behindWave * exp(-max(0.0, frontR - dScent) * 0.42);

        vec3 leadCol = mix(vec3(0.74, 0.88, 1.0), vec3(0.22, 0.90, 1.0), isTarget);
        vec3 echoCol = mix(vec3(0.92, 0.72, 0.34), vec3(0.72, 0.98, 1.0), isTarget);
        // Block-edge contour scan lines + glowing wavefront
        float contour = edgeHighlight * (crest * 2.2 + wake * 1.25);
        float gridPulse = pow(max(0.0, 0.5 + 0.5 * sin(dScent * 4.5 - t * 5.0)), 6.0) * wake * 0.42;
        vec3 radarCol = leadCol * (crest * 0.85 + contour * 1.25) + echoCol * (wake * 0.30 + gridPulse);
        if (fullMoon > 0.5) {
            float shimmer = pow(max(0.0, noise(worldP.xz * 2.8 + vec2(t * 0.8))), 4.0);
            radarCol += vec3(0.85, 0.94, 1.0) * shimmer * (crest + wake * 0.5) * 0.65;
        }
        scene += radarCol * ScentParam.x * distFade * (0.45 + scene * 0.65);
    }

    // === 4. THRESHOLDED HIGHLIGHT BLOOM & RADIAL GOD-RAYS ===
    float bloomStr = FlashDir.w * (1.0 - 0.55 * moonfallOn);
    if (bloomStr > 0.005) {
        vec3 bloom = vec3(0.0);
        vec2 bDir = vec2(0.0032, 0.0);
        mat2 rotGold = mat2(-0.737, 0.675, -0.675, -0.737);
        for (int i = 0; i < 8; i++) {
            bloom += highlightAt(uv + bDir / aspectVec);
            bDir = rotGold * bDir * 1.14;
        }
        scene += bloom * (0.011 * bloomStr);
    }

    float rayStr = FlashDir.z * (1.0 - 0.55 * moonfallOn);
    if (rayStr > 0.005) {
        vec2 rayCenter = FlashDir.xy;
        vec3 rays = vec3(0.0);
        for (int j = 0; j < 10; j++) {
            float u = (float(j) + 0.5) / 10.0;
            rays += highlightAt(mix(uv, rayCenter, u * 0.55)) * (1.0 - u);
        }
        scene += rays * (0.018 * rayStr);
    }

    // === 5. CINEMATIC ORGANIC SCREEN ATMOSPHERE (CENTER 65% ALWAYS CRYSTAL CLEAR!) ===
    float rimMask = smoothstep(0.56, 1.24, rScreen);
    float outerRim = smoothstep(0.76, 1.32, rScreen);
    vec2 angUV = vec2(atan(centered.y, centered.x) * 3.8, rScreen * 5.2);

    // 5a. Moonblood Surge: Organic domain-warped meandering blood capillaries + warm heartbeat crimson aura
    if (ScreenA.x > 0.005) {
        float mb = ScreenA.x;
        float beat = ScreenA.y;
        vec2 wWarp = vec2(fbm(angUV * 1.2 + vec2(0.0, -t * 0.35)), fbm(angUV * 1.2 + vec2(5.2, t * 0.28)));
        float ridgeA = abs(fbm(angUV * 1.9 + wWarp * 1.4) - 0.5);
        float ridgeB = abs(fbm(angUV * 3.6 - wWarp * 1.1) - 0.5);
        float vein = (pow(max(0.0, 1.0 - ridgeA * 10.0), 3.0) + 0.55 * pow(max(0.0, 1.0 - ridgeB * 11.0), 3.0))
                   * smoothstep(0.66 - 0.08 * beat, 1.20, rScreen);
        vec3 bloodMist = mix(vec3(0.46, 0.015, 0.055), vec3(0.92, 0.10, 0.16), beat * 0.55 + min(1.0, vein) * 0.45);
        scene = mix(scene, scene * vec3(0.76, 0.52, 0.55), rimMask * mb * 0.44);
        scene += bloodMist * (outerRim * mb * (0.28 + 0.20 * beat) + vein * mb * (0.45 + 0.42 * beat));
    }

    // 5b. Moonblood Crash: Voronoi frost crystals creeping from corners + cold hypothermia desaturation
    if (ScreenA.z > 0.005) {
        float fr = ScreenA.z;
        float luma = dot(scene, vec3(0.299, 0.587, 0.114));
        scene = mix(scene, vec3(luma) * vec3(0.88, 0.94, 1.04), fr * 0.42 * (0.35 + 0.65 * rimMask));
        float iceEdge = 1.0 - smoothstep(0.02, 0.11, voronoiEdge(centered * 7.5 + vec2(t * 0.05)));
        float frostBand = smoothstep(0.64, 1.24, rScreen);
        scene += vec3(0.76, 0.90, 1.0) * (frostBand * 0.24 + iceEdge * frostBand * 0.52) * fr;
    }

    // 5c. Pounce Flight: Aerodynamic radial wind streaks + subtle peripheral speed-blur
    if (ScreenA.w > 0.005) {
        float pw = ScreenA.w;
        float speedStreak = pow(max(0.0, noise(vec2(atan(centered.y, centered.x) * 32.0, rScreen * 3.0 - t * 14.0))), 4.0);
        float band = smoothstep(0.68, 1.25, rScreen);
        // 3-tap micro radial motion blur on outer edge only
        vec2 rStep = centered * (0.008 * pw * band);
        vec3 blurC = (texture(Sampler0, clamp(uv - rStep, 0.001, 0.999)).rgb
                    + texture(Sampler0, clamp(uv - rStep * 2.0, 0.001, 0.999)).rgb) * 0.5;
        scene = mix(scene, blurC, 0.45 * band * pw);
        scene += mix(vec3(0.75, 0.94, 1.0), FlashCol.rgb + vec3(0.3), 0.35) * speedStreak * band * pw * 0.62;
    }

    // 5d. Instinct Bloodlust / Feral: Visceral crimson predator tunnel vision
    if (ScreenB.x > 0.005) {
        float ins = ScreenB.x;
        float feral = ScreenB.y;
        float pulse = ScreenB.z;
        float smoke = fbm(angUV * 1.4 - vec2(0.0, t * 1.1));
        float tunnel = smoothstep(feral > 0.5 ? 0.38 : 0.62, 1.18, rScreen);
        scene *= 1.0 - tunnel * ins * (feral > 0.5 ? 0.52 : 0.24);
        vec3 feralRed = mix(vec3(0.68, 0.02, 0.06), vec3(1.0, 0.10, 0.14), pulse * 0.55 + smoke * 0.45);
        scene += feralRed * tunnel * ins * ((feral > 0.5 ? 0.65 : 0.32) + 0.25 * pulse) * (0.7 + 0.6 * smoke);
    }

    // 5e. Scent subtle silvery/cyan breath edge
    if (ScreenB.w > 0.005) {
        vec3 scentTint = mix(vec3(0.75, 0.88, 1.0), vec3(0.28, 0.90, 1.0), ScentParam.z);
        scene += scentTint * outerRim * ScreenB.w * 0.26;
    }

    // 5f. Skill / Transform / Trial impact peripheral flash
    if (FlashCol.w > 0.005) {
        scene += FlashCol.rgb * (0.14 + 0.86 * rimMask) * FlashCol.w * 0.46;
    }

    // Subtle filmic highlight roll-off so HDR energy stays rich & saturated instead of clipping flat white
    vec3 mapped = scene / (vec3(1.0) + max(vec3(0.0), scene - vec3(0.85)) * 0.22);
    fragColor = vec4(mix(original, max(vec3(0.0), mapped), master), origSample.a);
}

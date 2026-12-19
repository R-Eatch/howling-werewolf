#version 330
#extension GL_ARB_separate_shader_objects : require

// Howling Werewolf — Multi-Theme Celestial & Ritual Core Engine (Premultiplied Radiance, v3 Original)
// Theme 0: Bloodmoon Eclipse (Moonblood Surge combat skill — untouched)
// Theme 1: Pale Moonfire Star-Core (Alpha Phase 2 Revived — pure sapphire star, zero wolf herald)
// Theme 2: Pure Sky-Moon Halo (Overworld Trial — clean sculpted pearl moon, zero wolf herald)
// Theme 3: Nether Molten Forge Sun (volcanic magma cells + solar prominence loops, NO accretion disc)
// Theme 4: End-Portal Parallax Starfield Core (view-parallax Minecraft End Portal void, NO accretion disc)
// Theme 5: Brotherhood Soul-Pearl (amethyst-jade twin harmony core)
// Theme 6: Sovereign Crimson Crown Heart (Alpha Phase 1 — dark-garnet ember heart, zero wolf herald, NO accretion disc)
// Theme 7: Triumph Cathedral Star-Sunburst (Ritual Victory Finale — radiant faceted jewel & 12-point laurel corona, zero wolf herald)

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 vPos;
layout(location = 2) in vec4 Frame;    // x: timeSec, y: opacity, z: progress/phase, w: theme (0..7)
layout(location = 3) in vec4 ColorA;   // rgb: primary plasma/corona color, w: agitation/pulse
layout(location = 4) in vec4 ColorB;   // rgb: bright core/highlight color, w: heraldStrength (0..1, theme 0 only)
uniform sampler2D Sampler0; // textures/effect/moonfall.png (ONLY sampled by Theme 0 when heraldStrength > 0.01)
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
    mat2 m = mat2(1.65, 1.29, -1.29, 1.65);
    float n = 0.0, a = 0.52;
    for (int i = 0; i < 5; i++) {
        n += a * noise(p);
        p = m * p + 14.2;
        a *= 0.49;
    }
    return n;
}

mat2 rot(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, s, -s, c);
}

float ring(float d, float w, float aa) {
    return 1.0 - smoothstep(w, w + aa, abs(d));
}

// Used exclusively by Theme 0 (Moonblood Surge combat skill)
vec3 accretionDisc(vec2 uvCoord, float t, float tilt, float openAmt, float aa, vec3 coolCol, vec3 hotCol, float jets) {
    vec2 b = rot(tilt) * uvCoord;
    float waist = 1.0 - smoothstep(0.16, 1.85, abs(b.x));
    float doppler = smoothstep(-2.0, 2.0, b.x);
    vec3 gas = mix(hotCol, coolCol, doppler);
    float orbit = t * 1.05;
    vec3 acc = vec3(0.0);

    for (int j = 0; j < 2; j++) {
        bool back = (j == 1);
        float y = back ? (b.y - 0.62 * waist) : (-b.y + 0.08 * waist);
        vec2 film = vec2(b.x, y / max(0.08, openAmt));
        float d = length(film);
        float edge = smoothstep(0.84, 1.18, d) * (1.0 - smoothstep(1.54, 2.75, d));
        edge *= smoothstep(-0.055, 0.072, y);
        if (edge <= 0.0) continue;
        vec2 stream = rot(orbit * (back ? -0.88 : 0.88) + d * 2.8) * film / max(0.01, d);
        float fidelity = 1.0 - smoothstep(0.025, 0.095, aa / max(0.08, openAmt));
        float folds = mix(0.50, fbm(3.2 * stream + vec2(6.8 * d, 2.1 * d - t * 0.52)), 0.48 + 0.52 * fidelity);
        float heat = smoothstep(0.22, 0.84, folds);
        float filament = sin(d * 34.0 + 2.2 * folds + stream.x * 1.6) * fidelity;
        float strand = exp(-abs(d - 1.24) * 20.0) + 0.65 * exp(-abs(d - 1.66) * 34.0);
        vec3 emission = gas * (0.34 + 0.62 * heat + 0.22 * filament) + mix(hotCol, coolCol, doppler) * strand * 0.85;
        acc += edge * emission * (back ? 0.76 : 1.0) * (0.62 + 0.58 * doppler);
    }
    float upper = abs(length(vec2(b.x, b.y * 1.12)) - 1.24);
    acc += mix(gas, coolCol, 0.20) * exp(-upper * 22.0) * smoothstep(-0.04, 0.52, b.y) * (0.35 + jets * 0.75);
    float caustic = abs(length(vec2(b.x, b.y * 1.26)) - 1.12);
    acc += gas * exp(-caustic * 25.0) * smoothstep(0.12, 0.58, -b.y) * (0.38 + jets * 0.75);
    return acc;
}

// Minecraft End-Portal-inspired multi-depth parallax starfield layer
vec3 endStarLayer(vec2 p, float scale, float t, vec3 tint, float density) {
    vec2 g = p * scale;
    vec2 id = floor(g);
    vec2 f = fract(g) - 0.5;
    float h1 = hash(id);
    float h2 = hash(id + vec2(17.3, 41.9));
    vec2 off = (vec2(h1, h2) - 0.5) * 0.68;
    float d = length(f - off);
    float star = exp(-d * 18.0) * step(1.0 - density, hash(id + vec2(9.1, 3.7)));
    float twinkle = 0.55 + 0.45 * sin(t * (2.5 + h1 * 4.0) + h2 * TAU);
    return tint * star * twinkle;
}

void main() {
    float t = Frame.x;
    float opacity = Frame.y;
    float phase = Frame.z;
    int theme = int(Frame.w + 0.5);

    vec3 colA = ColorA.rgb;
    vec3 colB = ColorB.rgb;
    float pulse = ColorA.w;
    float heraldAmt = ColorB.w;

    float r = length(uv);
    float a = atan(uv.y, uv.x);
    float aa = max(fwidth(r), 0.0012);
    vec2 radial = uv / max(r, 0.0001);
    float ridge = abs(r - 1.0);
    float shell = 1.0 - smoothstep(0.996 - aa, 1.0 + aa, r);
    float z = sqrt(max(0.0, 1.0 - r * r));
    vec2 rock = uv / (0.75 + z * 0.60);

    float spin = t * 0.52 + phase * 0.35;
    vec2 flow = rot(spin * 0.5 + 1.35 * log(0.20 + r)) * radial;
    float f = fbm(flow * (3.1 + ridge * 1.5) + vec2(ridge * 2.0, t * 0.22));
    float jets = fbm(rot(0.68 * f) * flow * (8.2 + 0.8 * r) + ridge * 2.6 - t * 0.34);
    float rays = pow(max(0.0, noise(rot(0.6 * f) * radial * 84.0 + spin * 0.14)), 3.0);
    float rim = exp(-ridge * (12.0 - 5.2 * f));
    float sparks = pow(max(0.0, 1.0 - abs(r - 1.085 - 0.085 * (jets - 0.5)) * 13.0), 3.0);

    vec3 color = vec3(0.0);
    float alpha = shell;
    float flareMult = 1.0;

    if (theme == 0) {
        // === THEME 0: BLOODMOON ECLIPSE (Moonblood Burst Combat Skill — Untouched) ===
        vec3 flame = mix(colA, vec3(1.0, 0.24, 0.12), 0.35 + 0.25 * pulse);
        color += flame * (0.16 + f * 0.30 + jets * 0.22) * exp(-ridge * 2.7);
        color += flame * (0.26 + rays * 0.85 + jets * 1.10) * exp(-ridge * (7.2 - 4.8 * f));
        color += flame * (rim * (0.45 + 3.1 * jets * jets) + sparks * 0.52);
        color += colB * ring(r - 1.0, 0.008, aa * 1.3) * 1.35;

        float basin = fbm(rock * 3.2 + vec2(9.2, 4.1) + t * 0.04);
        float grains = fbm(rock * 28.0 + basin * 1.5);
        vec3 inner = vec3(0.022, 0.004, 0.014) + colA * (0.14 + 0.26 * smoothstep(0.32, 0.78, basin) * (0.6 + 0.5 * grains));
        inner += flame * pow(max(0.0, 1.0 - z), 2.8) * (0.48 + 0.40 * f);
        float coil = abs(fract(3.2 * r + a / PI - spin * 0.30 + f * 0.14) - 0.5);
        inner += colB * pow(max(0.0, 1.0 - coil), 30.0) * smoothstep(0.12, 0.88, r) * (0.26 + 0.28 * pulse);

        if (heraldAmt > 0.01) {
            vec2 tc = uv * vec2(0.5, -0.5) + 0.5;
            vec3 mask = texture(Sampler0, clamp(tc, 0.001, 0.999)).rgb;
            vec3 ink = vec3(0.010, 0.002, 0.012) + colA * 0.50 * mask.b * (0.7 + 0.5 * grains);
            ink += mask.g * vec3(2.8, 0.55, 0.22);
            inner = mix(inner, ink, mask.r * heraldAmt);
        }
        color = mix(color, inner, shell);
        color += flame * exp(-ridge * 42.0) * 0.82;

        color += accretionDisc(uv, t, 0.24 + 0.08 * sin(t * 0.7), 0.22 + 0.03 * sin(t * 1.1), aa,
                               vec3(1.0, 0.82, 0.76), vec3(0.96, 0.11, 0.14), jets) * (0.76 + 0.24 * pulse);

        float ang = a + spin * 0.26;
        float sec = floor(ang * 4.0 / PI + 0.5);
        float loc = ang - sec * PI * 0.25;
        vec2 mp = vec2(cos(loc) * r - 1.56, sin(loc) * r);
        float pr = length(mp);
        float lane = ring(r - 1.56, 0.003, aa) * 0.52 + ring(r - 1.72, 0.004, aa) * 0.68;
        float marks = abs(fract(ang * 48.0 / PI + 0.5) - 0.5);
        lane += ring(r - 1.70, 0.030, aa) * (1.0 - smoothstep(0.045, 0.055 + aa * 6.0, marks)) * 0.72;
        color += mix(flame, colB, 0.42) * lane * smoothstep(0.11, 0.16, pr);
        vec2 orb = mp / 0.095;
        float ph = sec * PI * 0.25;
        float cres = dot(vec2(orb.y, sqrt(max(0.0, 1.0 - dot(orb, orb)))), vec2(sin(ph), cos(ph)));
        float dsk = 1.0 - smoothstep(0.095, 0.095 + aa, pr);
        color = mix(color, vec3(0.035, 0.006, 0.018) + colB * smoothstep(-0.07, 0.07, cres), dsk);
        color += flame * (ring(pr - 0.112, 0.004, aa) + 0.34 * exp(-pr * 12.0));
        alpha = max(alpha, dsk);

    } else if (theme == 1) {
        // === THEME 1: PALE MOONFIRE STAR-CORE (Alpha Phase 2 Revived — Pure Jewel, Zero Wolf Herald) ===
        flareMult = 0.55;
        vec3 deepSapphire = vec3(0.09, 0.26, 0.58);
        vec3 iceBlue = vec3(0.36, 0.80, 1.0);
        vec3 pureWhite = vec3(0.92, 0.97, 1.0);

        color += iceBlue * (0.14 + rays * 0.45 + jets * 0.52) * exp(-ridge * (6.8 - 3.0 * f));
        color += pureWhite * (rim * (0.38 + 1.15 * jets * jets) + sparks * 0.32);

        // Faceted star-sapphire lunar relief with crystalline geometric shimmer
        float sea = fbm(rock * 3.4 + vec2(t * 0.09, -t * 0.07));
        float detail = fbm(rock * 18.0 + sea * 1.4);
        float asterism = pow(max(0.0, cos(a * 6.0 - t * 0.25)), 6.0) * smoothstep(0.95, 0.08, r);
        vec3 inner = mix(deepSapphire, pureWhite * 0.92, smoothstep(0.20, 0.88, sea + 0.18 * (detail - 0.44))) * (0.80 + 0.22 * z);
        inner += iceBlue * (pow(max(0.0, 1.0 - z), 2.1) * 0.50 + asterism * 0.42);
        color = mix(color, inner, shell);
        color += pureWhite * ring(r - 1.0, 0.007, aa * 1.3) * 0.92;

        // Crisp slender 6-point pale moonfire star rays
        for (int k = 0; k < 3; k++) {
            vec2 sp = rot(float(k) * PI / 3.0 + t * 0.05) * uv;
            float spk = exp(-abs(sp.y) * (74.0 + 32.0 * r)) * exp(-r * 1.05);
            color += mix(iceBlue, pureWhite, 0.55) * spk * (0.62 + 0.22 * pulse) * (1.0 - shell * 0.88);
        }

    } else if (theme == 2) {
        // === THEME 2: PURE SKY-MOON HALO (Overworld Trial — Serene Pearl Moon, Zero Wolf Herald) ===
        flareMult = 0.35;
        float sea = fbm(rock * 3.2 + vec2(3.4, 7.1));
        float relief = fbm(rock * 20.0 + sea * 1.3);
        float terrain = smoothstep(0.18, 0.84, sea + 0.20 * (relief - 0.44));
        vec3 moonRock = mix(vec3(0.14, 0.34, 0.56), colB * 0.96, terrain) * (0.82 + 0.20 * z);
        moonRock += colA * 0.36 * pow(max(0.0, 1.0 - z), 2.2);

        color += colA * (0.14 + 0.24 * f + 0.18 * jets) * exp(-ridge * 3.2);
        color += colB * (exp(-ridge * 16.0) * 0.55 + ring(r - 1.24, 0.004, aa) * 0.45);
        color = mix(color, moonRock, shell);
        float mist = fbm(rot(t * 0.15) * radial * 4.6 + vec2(ridge * 2.8, -t * 0.12));
        color += colA * smoothstep(0.36, 0.84, mist) * exp(-ridge * 2.5) * 0.30 * (1.0 - shell);

    } else if (theme == 3) {
        // === THEME 3: NETHER MOLTEN FORGE SUN (Volcanic Magma + Magnetic Prominence Loops, NO Accretion Disc) ===
        flareMult = 0.45;
        float gran = fbm(rock * 5.8 + vec2(t * 0.16, -t * 0.12));
        float flare = fbm(rock * 14.0 - vec2(t * 0.36, gran * 2.1));
        float spot = smoothstep(0.22, 0.68, gran);
        // Deep volcanic basalt crust cracked by molten gold-orange forge rivers
        vec3 solar = mix(vec3(0.16, 0.012, 0.004), vec3(0.90, 0.26, 0.02), spot);
        solar = mix(solar, vec3(1.06, 0.78, 0.28), smoothstep(0.56, 0.88, gran * 0.58 + flare * 0.46));
        solar *= (0.74 + 0.30 * z);
        solar += vec3(1.0, 0.44, 0.08) * pow(max(0.0, 1.0 - z), 2.2) * 0.58;

        // Arching magnetic solar prominence loops erupting around the forge sun
        float loopsA = sin(a * 5.0 + t * 0.68 + f * 2.8) * 0.5 + 0.5;
        float loopsB = sin(a * 3.0 - t * 0.52 + jets * 2.4) * 0.5 + 0.5;
        float promA = exp(-abs(r - (1.08 + 0.30 * loopsA)) * 22.0) * smoothstep(0.26, 0.88, loopsA) * (0.45 + jets * 0.65);
        float promB = exp(-abs(r - (1.14 + 0.42 * loopsB)) * 26.0) * smoothstep(0.45, 0.94, loopsB) * (0.35 + f * 0.60);
        color += vec3(0.94, 0.26, 0.02) * (0.16 + rays * 0.48 + jets * 0.64) * exp(-ridge * (6.8 - 3.2 * f));
        color += vec3(1.02, 0.56, 0.12) * (promA * 0.95 + promB * 0.80 + rim * (0.38 + 1.4 * jets * jets) + sparks * 0.42);
        color = mix(color, solar, shell);
        color += vec3(1.0, 0.76, 0.28) * ring(r - 1.0, 0.006, aa * 1.4) * 0.65;

    } else if (theme == 4) {
        // === THEME 4: END-PORTAL PARALLAX STARFIELD VOID CORE (Authentic Minecraft End Portal Look, NO Accretion Disc) ===
        flareMult = 0.40;
        vec3 voidViolet = vec3(0.58, 0.18, 0.96);
        vec3 endTeal = vec3(0.20, 0.74, 0.78);
        vec3 pearlescent = vec3(0.92, 0.80, 1.0);

        // View-dependent parallax offset using camera-relative vPos so the inner starfield has true 3D depth!
        vec3 vDir = normalize(vPos);
        vec2 parallax = vec2(atan(vDir.x, vDir.z), vDir.y) * 0.65;

        // Deep cosmic End Portal interior with 4 layered drifting starfields
        vec3 inner = vec3(0.008, 0.006, 0.022);
        vec2 p1 = uv * 0.85 + parallax * 0.40 + vec2(t * 0.025, -t * 0.018);
        vec2 p2 = rot(0.75) * uv * 1.10 + parallax * 0.78 + vec2(-t * 0.032, t * 0.022);
        vec2 p3 = rot(-1.20) * uv * 1.45 + parallax * 1.18 + vec2(t * 0.018, t * 0.035);
        float neb = fbm(p1 * 2.6);
        inner += mix(vec3(0.06, 0.02, 0.14), endTeal * 0.30, smoothstep(0.32, 0.78, neb));
        inner += endStarLayer(p1, 5.5, t, endTeal * 1.65, 0.46);
        inner += endStarLayer(p2, 8.5, t * 1.2, voidViolet * 1.75, 0.40);
        inner += endStarLayer(p3, 12.5, t * 1.5, pearlescent * 1.55, 0.32);
        inner += voidViolet * pow(max(0.0, 1.0 - z), 2.6) * 0.65;

        // Crisp crystalline End-Gateway amethyst aura & subtle chorus-petal pulse rings
        color += voidViolet * (0.14 + rays * 0.42 + jets * 0.46) * exp(-ridge * (7.5 - 2.8 * f));
        color += pearlescent * (exp(-abs(r - 1.01) * 44.0) * 1.05 + ring(r - 1.0, 0.007, aa * 1.2) * 1.10);
        color = mix(color, inner, shell);

        // Subtle crackling Enderman-style violet spatial-blink sparks orbiting tightly
        float arcWave = abs(sin(a * 8.0 - t * 2.1 + f * 4.4));
        float rift = pow(max(0.0, 1.0 - arcWave), 18.0) * exp(-abs(r - 1.26) * 18.0);
        color += mix(endTeal, pearlescent, 0.65) * rift * 0.72;

    } else if (theme == 5) {
        // === THEME 5: BROTHERHOOD SOUL-PEARL (Amethyst & Jade Harmony) ===
        flareMult = 0.35;
        vec3 deepAmethyst = vec3(0.24, 0.09, 0.46);
        vec3 violet = vec3(0.68, 0.42, 1.0);
        vec3 jade = vec3(0.34, 0.94, 0.76);
        float spiral = sin(a * 2.0 + r * 6.0 - t * 2.0 + f * 2.2) * 0.5 + 0.5;
        vec3 blendCol = mix(violet, jade, spiral);
        vec3 inner = mix(deepAmethyst, blendCol * 0.95, 0.25 + 0.62 * smoothstep(0.2, 0.9, spiral) * z);
        inner += mix(jade, vec3(0.95, 1.0, 0.98), 0.45) * pow(max(0.0, 1.0 - z), 2.1) * 0.62;
        float beadA = exp(-length(uv - rot(t * 1.2) * vec2(0.42, 0.0)) * 9.5);
        float beadB = exp(-length(uv + rot(t * 1.2) * vec2(0.42, 0.0)) * 9.5);
        inner += jade * beadA * 0.72 + violet * beadB * 0.80;

        color += blendCol * (0.14 + 0.24 * f + 0.28 * jets) * exp(-ridge * 3.8);
        color += mix(jade, vec3(1.0), 0.45) * (rim * (0.36 + 1.1 * jets) + ring(r - 1.22, 0.004, aa) * 0.52);
        color = mix(color, inner, shell);

    } else if (theme == 6) {
        // === THEME 6: SOVEREIGN CRIMSON CROWN HEART (Alpha Phase 1 — Dark Garnet Core, Zero Wolf Herald, NO Accretion Disc) ===
        flareMult = 0.50;
        vec3 deepGarnet = vec3(0.08, 0.008, 0.022);
        vec3 crimson = mix(colA, vec3(0.92, 0.12, 0.20), 0.45);
        vec3 emberGold = vec3(1.0, 0.68, 0.42);

        // Tectonic molten heart fissures pulsing inside a brooding dark-garnet sphere
        float plate = fbm(rock * 3.6 + vec2(t * 0.07, -t * 0.05));
        float veinF = abs(fbm(rock * 6.2 + vec2(plate * 1.8, t * 0.14)) - 0.5);
        float cracks = pow(max(0.0, 1.0 - veinF * 8.5), 3.0);
        vec3 inner = deepGarnet + crimson * (0.16 + 0.24 * smoothstep(0.30, 0.78, plate));
        inner += mix(crimson, emberGold, 0.55) * cracks * (0.72 + 0.45 * pulse);
        inner += crimson * pow(max(0.0, 1.0 - z), 2.5) * (0.58 + 0.30 * f);

        // Regal sharp crown-corona rim (compact, fierce, zero Moonfall disc/rings!)
        color += crimson * (0.16 + rays * 0.52 + jets * 0.68) * exp(-ridge * (7.2 - 3.6 * f));
        color += mix(crimson, emberGold, 0.45) * (rim * (0.36 + 1.45 * jets * jets) + sparks * 0.38);
        color = mix(color, inner, shell);
        color += mix(crimson, colB, 0.50) * ring(r - 1.0, 0.008, aa * 1.3) * 0.95;

    } else {
        // === THEME 7: TRIUMPH CATHEDRAL STAR-SUNBURST (Ritual Victory Finale — Zero Wolf Herald, Zero Accretion Disc) ===
        flareMult = 0.85;
        vec3 royalBase = colA;
        vec3 champagne = mix(colB, vec3(1.0, 0.98, 0.92), 0.35);

        // Radiant faceted jewel interior with rotating 8-fold star-cut brilliance
        float facetA = pow(max(0.0, cos(a * 4.0 - t * 0.45)), 2.0);
        float facetB = pow(max(0.0, cos(a * 8.0 + t * 0.65)), 4.0);
        float sheen = fbm(rock * 4.2 + vec2(t * 0.12, -t * 0.10));
        vec3 inner = mix(royalBase * 0.78, champagne * 1.08, smoothstep(0.05, 0.92, z * 0.65 + facetA * 0.28 + sheen * 0.22));
        inner += champagne * (facetB * 0.48 * smoothstep(0.95, 0.15, r) + pow(max(0.0, 1.0 - z), 1.9) * 0.65);

        // 12-Point Ceremonial Cathedral Sunburst Rays (6 primary long + 6 secondary crisp)
        float rayPrimary = pow(max(0.0, cos(a * 3.0 - t * 0.32)), 14.0) * exp(-max(0.0, r - 0.92) * 1.35);
        float raySecond = pow(max(0.0, cos(a * 6.0 + t * 0.24 + PI / 6.0)), 18.0) * exp(-max(0.0, r - 0.92) * 2.15);
        // Engraved celestial laurel filigree ring + radial tick notches
        float laurelRing = ring(r - 1.38, 0.010, aa * 1.4) * 0.88 + ring(r - 1.56, 0.005, aa * 1.3) * 0.55;
        float notches = abs(fract((a - t * 0.18) * 18.0 / PI + 0.5) - 0.5);
        float ticks = ring(r - 1.47, 0.048, aa) * (1.0 - smoothstep(0.05, 0.08 + aa * 5.0, notches)) * 0.72;
        // Twinkling celebratory stardust drifting around the sunburst
        vec2 sparkGrid = rot(t * 0.20) * uv;
        float glints = pow(max(0.0, noise(sparkGrid * 18.0 - vec2(t * 0.6, t * 0.4))), 7.0)
                * smoothstep(0.95, 1.15, r) * (1.0 - smoothstep(1.65, 2.55, r));

        color += royalBase * (0.24 + rays * 0.52 + jets * 0.55) * exp(-ridge * (5.4 - 2.4 * f));
        color += mix(royalBase, champagne, 0.62) * (rayPrimary * 1.35 + raySecond * 0.92 + rim * (0.48 + 1.15 * jets));
        color += champagne * (laurelRing + ticks + glints * 2.4 + sparks * 0.45);
        color = mix(color, inner, shell);
        color += champagne * ring(r - 1.0, 0.010, aa * 1.3) * 1.15;
    }

    // Subtle horizontal anamorphic glint
    vec2 flareP = rot(0.11) * uv;
    float spike = exp(-abs(flareP.y) * (78.0 + 34.0 * r)) * exp(-r * 1.02);
    color += mix(colA, colB, 0.55) * spike * (0.45 + 0.65 * pulse) * flareMult * (1.0 - shell * 0.88);

    float edge = (1.0 - smoothstep(2.15, 2.90, r)) * opacity * smoothstep(0.20, 0.65, length(vPos));
    fragColor = vec4(max(vec3(0.0), color), clamp(alpha, 0.0, 1.0)) * edge;
}

// Blue-white starfield tear shared by 裂空 (poem_trial_space_cut) and the opening
// rift the scythe is drawn from (poem_trial_rift_draw).
// 2026-09-29 (user: both rifts melted into the skybox; blue-white and starry, not
// red): the native sky can be drawn after entity effects, and it painted over
// every tear pixel that did not write depth. Both tears are therefore opaque
// (alpha tested, depth writing): every pixel they keep is solid, and the "glow"
// is light inside the rim plus hard-edged spikes and cracks, never a blended halo.
#ifndef POEM_TRIAL_STAR_RIFT_H
#define POEM_TRIAL_STAR_RIFT_H

#define SR_RIM vec3(0.93, 0.97, 1.0)
#define SR_ARC vec3(0.55, 0.80, 1.0)

// Sine-free hash: fract(sin(x) * 43758) at large x let the compiler's rewrite of a
// noise corner (i + 1) disagree with the neighbouring cell's floor(p), which
// showed as hard-edged blocks in the nebula.
float srHash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float srNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = srHash(i);
    float b = srHash(i + vec2(1.0, 0.0));
    float c = srHash(i + vec2(0.0, 1.0));
    float d = srHash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float srStars(vec2 p, float density, float time) {
    vec2 cell = floor(p);
    float seed = srHash(cell);
    vec2 center = vec2(srHash(cell + 7.1), srHash(cell + 13.7)) * 0.6 + 0.2;
    float twinkle = 0.65 + 0.35 * sin(time * (1.5 + 3.0 * seed) + seed * 40.0);
    vec2 d = fract(p) - center;
    float core = max(0.0, 1.0 - length(d) * (3.0 + 2.5 * seed));
    // The brightest few carry a four-point glint.
    float glint = max(0.0, 1.0 - abs(d.x) * 30.0) * max(0.0, 1.0 - abs(d.y) * 2.4)
                + max(0.0, 1.0 - abs(d.y) * 30.0) * max(0.0, 1.0 - abs(d.x) * 2.4);
    float star = core * core + glint * 0.45 * step(0.9, seed);
    return star * step(1.0 - density, fract(seed * 7.13)) * twinkle;
}

// Deep space through the tear: a blue nebula and three star layers. Each layer
// takes its own coordinates so a caller can drift them or push them behind the
// surface (parallax). Brighter and bluer than the arena's violet night sky.
vec3 srSpace(vec2 nebula, vec2 far, vec2 mid, vec2 near, float time) {
    vec3 color = vec3(0.012, 0.03, 0.10);
    float haze = srNoise(nebula);
    haze = haze * 0.6 + 0.4 * srNoise(nebula * 2.3 + vec2(3.1, 7.4));
    float hue = srNoise(nebula * 0.5 + vec2(11.0, 2.0));
    vec3 cloud = mix(vec3(0.05, 0.20, 0.66), vec3(0.16, 0.50, 1.0), hue);
    cloud = mix(cloud, vec3(0.70, 0.90, 1.0), smoothstep(0.62, 0.92, haze) * 0.55);
    color += cloud * (0.12 + haze * haze * 0.95);
    color += vec3(0.60, 0.78, 1.00) * srStars(far, 0.34, time) * 0.85;
    color += vec3(0.82, 0.92, 1.00) * srStars(mid, 0.24, time * 1.3) * 1.2;
    color += vec3(1.00, 1.00, 1.00) * srStars(near, 0.18, time * 0.8) * 1.6;
    return color;
}

// Light spilling in over the inside of the edge; inside = 0 at the rim, 1 deep in.
vec3 srEdgeLight(float inside) {
    return SR_RIM * exp(-inside * 14.0) * 1.3 + vec3(0.22, 0.52, 1.0) * exp(-inside * 3.8) * 0.7;
}

// Rim band colour; across = 0 on the inner line, 1 at the outer tip of a spike.
vec3 srRim(float across) {
    return mix(vec3(1.0), SR_ARC * 1.15, smoothstep(0.2, 1.0, across));
}

#endif

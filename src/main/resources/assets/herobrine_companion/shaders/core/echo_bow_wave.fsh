#version 150
in vec2 texCoord0;
out vec4 fragColor;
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

uniform vec4 EchoParams;
uniform vec4 EchoShape;
in vec2 waveScale;

float echoEase(float x) {
    x = clamp(x, 0.0, 1.0);
    return 1.0 - (1.0 - x) * (1.0 - x) * (1.0 - x);
}

// Four-point star: 1 at the centre, 0 on its outline, negative outside.
float echoSparkle(vec2 p, float size) {
    vec2 a = abs(p) / max(size, 0.0001);
    return 1.0 - sqrt(a.x) - sqrt(a.y);
}

// A burst of stars thrown out from the centre: `sectors` slices round the centre,
// three stars in each; the outer one rides the shell (the reach), the inner two fill
// the volume. Each star leaves a tapered streak back toward the centre. Seen from
// outside, points of a sphere crowd toward its limb, so the stars do too.
// Returns (coverage > 0 inside, heat: 1 at a star's heart, lower down its streak).
vec2 echoBurst(vec2 q, float t, float sectors, float seed, float star, float streak,
               float pixel) {
    float angle = atan(q.y, q.x);
    float base = floor((angle + 3.14159265) / 6.2831853 * sectors);
    float travel = echoEase(t / 0.55);
    float shrink = 1.0 - smoothstep(0.55, 1.0, t);
    float tail = (1.0 - smoothstep(0.3, 0.85, t)) * 0.30;
    vec2 best = vec2(-1.0, 0.0);
    for (int j = 0; j < 3; j++) {
        float sector = mod(base + float(j) - 1.0, sectors);
        for (int l = 0; l < 3; l++) {
            vec2 cell = vec2(sector, float(l) * 3.7 + seed);
            float h1 = srHash(cell + 1.7);
            float h2 = srHash(cell + 9.2);
            float h3 = srHash(cell + 4.4);
            if (h1 < smoothstep(0.6, 1.0, t) * 1.05) continue;
            float theta = (sector + 0.5 + (h1 - 0.5) * 0.7) / sectors * 6.2831853 - 3.14159265;
            vec2 axis = vec2(cos(theta), sin(theta));
            float depth = l == 0 ? h2 * 0.8 : h2;
            float fraction = l == 0 ? 1.0 : mix(0.30, 0.82, h3);
            float head = fraction * sqrt(1.0 - depth * depth) * travel;
            vec2 p = vec2(dot(q, axis) - head, q.x * axis.y - q.y * axis.x);
            float twinkle = 0.75 + 0.25 * sin(t * 40.0 + h3 * 25.0);
            float size = max(star * (0.7 + 0.6 * h3) * shrink * twinkle, pixel * 1.2);
            float core = echoSparkle(p, size);
            if (core > 0.0) {
                best = max(best, vec2(core, 0.6 + 0.4 * smoothstep(0.0, 0.4, core)));
            }
            float reachBack = tail * fraction * (0.6 + 0.4 * h2);
            float behind = -p.x;
            if (behind > 0.0 && behind < reachBack) {
                float width = max(streak * shrink * (1.0 - behind / reachBack), pixel * 0.5);
                float line = 1.0 - abs(p.y) / width;
                if (line > 0.0) best = max(best, vec2(line, 0.45 * (1.0 - behind / reachBack)));
            }
        }
    }
    return best;
}

// Stars burn white at the heart and ice at the tips; their streaks cool to cyan.
vec3 echoBurstColour(float heat, vec3 white, vec3 ice, vec3 cyan) {
    if (heat >= 0.6) return mix(ice, white, smoothstep(0.75, 0.95, heat));
    return mix(cyan, ice, clamp(heat / 0.45, 0.0, 1.0));
}

void main() {
    if (EchoParams.w < 1.5 || EchoShape.w < 1.5) discard;
    float life = max(EchoParams.y, 0.001);
    float age = EchoParams.x;
    if (age >= life) discard;
    float t = age / life;
    vec2 q = texCoord0 * 2.0 - 1.0;
    float r = length(q);
    if (r > 1.0) discard;
    vec2 ray = q / max(r, 0.0001);
    float angle = atan(q.y, q.x);
    float style = EchoShape.x;
    float generation = clamp(EchoParams.z / 3.0, 0.0, 1.0);
    float pixel = waveScale.y;

    // The first shot is ice and cyan; each echo leans toward pale lavender.
    vec3 white = vec3(1.0);
    vec3 ice = mix(vec3(0.80, 0.97, 1.00), vec3(0.90, 0.89, 1.00), generation);
    vec3 cyan = mix(vec3(0.30, 0.84, 1.00), vec3(0.64, 0.66, 1.00), generation);
    vec3 azure = mix(vec3(0.13, 0.47, 1.00), vec3(0.44, 0.42, 1.00), generation);
    vec3 colour = vec3(0.0);
    float kept = 0.0;

    if (style < 0.5) {
        // Release: a sound ring and its echo standing across the shot, four glints
        // turning on the first.
        for (int i = 0; i < 2; i++) {
            float fi = float(i);
            float local = clamp((t - fi * 0.22) / (1.0 - fi * 0.22), 0.0, 1.0);
            float radius = (0.16 + 0.76 * echoEase(local)) * (1.0 - 0.28 * fi);
            radius += 0.006 * sin(angle * 7.0 + age * 24.0 + fi * 2.0);
            float width = max(0.055 * (1.0 - local) * (1.0 - 0.35 * fi), pixel);
            float across = (r - radius) / width;
            float grain = srNoise(ray * 3.2 + vec2(fi * 7.0 + age * 3.0, 1.0));
            float keep = (1.0 - step(1.0, abs(across))) * step(0.0001, local)
                       * step(smoothstep(0.3, 1.0, local) * 1.1, grain);
            if (keep > 0.5 && kept < 0.5) {
                vec3 c = mix(cyan, white, smoothstep(-0.7, 0.5, across));
                colour = mix(c, mix(cyan, azure, 0.5), fi * 0.6);
                kept = 1.0;
            }
        }
        float radius = 0.16 + 0.76 * echoEase(t);
        for (int i = 0; i < 4; i++) {
            float a = float(i) * 1.5707963 + 0.7853982 + t * 1.4;
            vec2 at = q - vec2(cos(a), sin(a)) * radius;
            float glint = echoSparkle(at, max(0.11 * (1.0 - t), pixel * 1.2));
            if (glint > 0.0) {
                colour = mix(ice, white, step(0.3, glint));
                kept = 1.0;
            }
        }
    } else if (style < 1.5) {
        // Impact: a four-point flash, one thin ring and a small burst of stars.
        vec2 burst = echoBurst(q, t, 11.0, 2.0 + generation, 0.075, 0.022, pixel);
        if (burst.x > 0.0) {
            colour = echoBurstColour(burst.y, white, ice, cyan);
            kept = 1.0;
        }
        float radius = 0.14 + 0.82 * echoEase(t * 1.2);
        float width = max(0.045 * (1.0 - t), pixel);
        float across = (r - radius) / width;
        float grain = srNoise(ray * 3.0 + vec2(age * 2.0, 4.0));
        if (kept < 0.5 && abs(across) < 1.0 && grain > smoothstep(0.25, 0.9, t) * 1.1) {
            colour = mix(cyan, white, smoothstep(-0.7, 0.5, across));
            kept = 1.0;
        }
        float flash = clamp(t / 0.4, 0.0, 1.0);
        float spin = 0.35 * t;
        vec2 p = vec2(cos(spin) * q.x - sin(spin) * q.y, sin(spin) * q.x + cos(spin) * q.y);
        vec2 p45 = vec2(p.x + p.y, p.y - p.x) * 0.70710678;
        float core = max(echoSparkle(p, 0.72 * (1.0 - flash * flash)),
                         echoSparkle(p45, 0.40 * (1.0 - flash)));
        if (core > 0.0) {
            colour = mix(cyan, white, smoothstep(0.0, 0.45, core));
            kept = 1.0;
        }
    } else {
        // Landing: the struck sphere fills with a burst of stars thrown from the heart;
        // the outer ones ride the true radius, so what is lit is what is struck. No
        // outline: the extent is shown by the stars themselves.
        vec2 burst = echoBurst(q, t, 36.0, 7.0, 0.050, 0.011, pixel);
        if (burst.x > 0.0) {
            colour = echoBurstColour(burst.y, white, ice, cyan);
            kept = 1.0;
        }
        float flash = clamp(t / 0.3, 0.0, 1.0);
        vec2 p45 = vec2(q.x + q.y, q.y - q.x) * 0.70710678;
        float core = max(echoSparkle(q, 0.22 * (1.0 - flash * flash)),
                         echoSparkle(p45, 0.12 * (1.0 - flash)));
        if (core > 0.0) {
            colour = mix(cyan, white, smoothstep(0.0, 0.4, core));
            kept = 1.0;
        }
    }
    if (kept < 0.5) discard;
    fragColor = vec4(colour, 1.0);
}

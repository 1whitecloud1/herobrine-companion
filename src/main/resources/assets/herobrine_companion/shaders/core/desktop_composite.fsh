#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform vec4 GlitchParams;
uniform vec4 RiftParams;
uniform vec4 BodyFxParams;

in vec2 texCoord0;
out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

vec4 safeSample(sampler2D tex, vec2 uv) {
    if (uv.x < 0.005 || uv.x > 0.995 || uv.y < 0.005 || uv.y > 0.995) {
        return vec4(0.0);
    }
    return texture(tex, uv);
}

void main() {
    vec2 uv = texCoord0;
    float edgeMask = step(0.004, uv.x) * step(uv.x, 0.996) * step(0.004, uv.y) * step(uv.y, 0.996);
    if (edgeMask <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }

    float glitch = clamp(GlitchParams.x, 0.0, 1.0);
    float seed = GlitchParams.y;
    float flash = clamp(GlitchParams.z, -1.0, 1.0);
    float time = GlitchParams.w;

    float riftClip = clamp(RiftParams.x, 0.0, 1.0);
    float riftSide = RiftParams.y < 0.0 ? -1.0 : 1.0;
    float riftPhase = RiftParams.w;

    float bodyDissolve = clamp(BodyFxParams.x, 0.0, 1.0);
    float eyeBoost = clamp(BodyFxParams.y, 0.0, 1.0);
    float eyeTrailStrength = clamp(BodyFxParams.z, 0.0, 1.0);
    float eyeDim = clamp(BodyFxParams.w, 0.0, 1.0);
    float eyeLight = 1.0 - eyeDim * 0.90;

    // Phase glitch horizontal slice tear & subtle dimensional jitter
    float sliceY = floor(uv.y * 30.0 + sin(uv.y * 11.0 + time * 18.0));
    float sliceRand = hash12(vec2(sliceY, floor(seed * 24.0 + time * 16.0)));
    float tearMask = step(0.68, sliceRand) * glitch;
    float shiftX = (hash12(vec2(sliceY + 7.3, floor(seed * 31.0 + time * 12.0))) - 0.5) * 0.052 * tearMask;
    shiftX += sin(uv.y * 115.0 + time * 46.0) * 0.0035 * glitch;

    // Rift stride offset shifts the sampled silhouette smoothly into/out of the vertical fissure
    float stride = 0.0;
    if (riftPhase > 0.5 && riftPhase != 2.0) {
        stride = 0.25 * riftSide * riftClip;
    }
    vec2 heroUv = vec2(uv.x - stride + shiftX, uv.y);

    // Chromatic tear RGB offset
    float chroma = glitch * (0.004 + 0.011 * sliceRand);
    vec4 bodyC = safeSample(Sampler0, heroUv);
    vec4 bodyR = chroma > 0.0005 ? safeSample(Sampler0, heroUv + vec2(chroma, 0.0)) : bodyC;
    vec4 bodyB = chroma > 0.0005 ? safeSample(Sampler0, heroUv - vec2(chroma, 0.0)) : bodyC;

    vec3 bodyRgb = vec3(bodyR.r, bodyC.g, bodyB.b);
    float bodyAlpha = max(bodyC.a, max(bodyR.a, bodyB.a) * 0.55);
    if (chroma > 0.0005 && bodyC.a < bodyAlpha) {
        vec3 fringeTint = mix(vec3(0.05, 0.92, 1.0), vec3(0.95, 0.18, 1.0), step(0.5, sliceRand));
        bodyRgb = mix(bodyRgb, fringeTint * bodyAlpha, 0.55 * glitch);
    }

    vec4 eyeSample = safeSample(Sampler1, heroUv) * eyeLight;
    vec4 trailSample = safeSample(Sampler2, uv) * eyeLight;

    // Apply Rift-Step horizontal fissure clip + blazing void-purple seam edge
    float seamGlow = 0.0;
    float heroClipMask = 1.0;
    if (riftPhase > 0.5) {
        if (riftPhase == 2.0) {
            heroClipMask = 0.0;
        } else {
            float riftX = 0.5 + riftSide * 0.14;
            float jag = (valueNoise(vec2(uv.y * 34.0, time * 10.0)) - 0.5) * 0.030;
            float distInside = (riftX - uv.x) * riftSide + jag;
            heroClipMask = smoothstep(-0.008, 0.012, distInside);
            seamGlow = smoothstep(0.030, 0.0, abs(distInside)) * (1.0 - step(1.0, abs(distInside) / 0.030)) * smoothstep(0.02, 0.18, riftClip) * (1.0 - smoothstep(0.94, 1.0, riftClip));
        }
    }

    bodyRgb *= heroClipMask;
    bodyAlpha *= heroClipMask;
    eyeSample *= heroClipMask;

    // Flash black/white silhouette pulse during severe reality rejection
    if (abs(flash) > 0.01 && bodyAlpha > 0.01) {
        vec3 unpremul = bodyRgb / max(bodyAlpha, 0.001);
        vec3 flashColor = flash > 0.0 ? vec3(0.96, 0.98, 1.0) : vec3(0.03, 0.02, 0.06);
        bodyRgb = mix(unpremul, flashColor, abs(flash)) * bodyAlpha;
    }

    // Dissolve seam glow into body edge
    if (seamGlow > 0.01 && bodyAlpha > 0.01) {
        vec3 rim = mix(vec3(0.56, 0.18, 0.98), vec3(0.92, 0.86, 1.0), seamGlow);
        bodyRgb = mix(bodyRgb, rim * bodyAlpha, clamp(seamGlow * 1.15, 0.0, 1.0));
    }

    // Gaze-Blink Easter Egg: dissolve solid body into spectral shadow while keeping glowing white eyes intact
    if (bodyDissolve > 0.005) {
        float wisp = valueNoise(vec2(uv.x * 46.0, uv.y * 46.0 - time * 3.2)) * 0.65
                   + valueNoise(vec2(uv.x * 92.0 + time * 1.4, uv.y * 92.0)) * 0.35;
        float edgeRemain = smoothstep(bodyDissolve - 0.18, bodyDissolve + 0.08, wisp);
        float phantom = mix(1.0, edgeRemain * 0.08, smoothstep(0.0, 0.85, bodyDissolve));
        float dissolveSpark = smoothstep(0.0, 0.09, abs(wisp - bodyDissolve)) < 1.0
                ? (1.0 - smoothstep(0.0, 0.09, abs(wisp - bodyDissolve))) * smoothstep(0.0, 0.3, bodyDissolve) * (1.0 - smoothstep(0.75, 1.0, bodyDissolve))
                : 0.0;
        bodyRgb = bodyRgb * phantom + vec3(0.45, 0.80, 1.0) * dissolveSpark * bodyAlpha * 0.45;
        bodyAlpha *= clamp(phantom + dissolveSpark * 0.25, 0.0, 1.0);
    }

    // Scanline micro-flicker on active glitch
    if (glitch > 0.05 && bodyAlpha > 0.01) {
        float scan = 0.90 + 0.10 * sin(uv.y * 320.0 + time * 55.0);
        bodyRgb *= mix(1.0, scan, glitch * 0.65);
    }

    // Composite order: (1) Eye trail behind eyes, (2) Body, (3) Crisp eyes + eye aura on top
    vec3 outRgb = bodyRgb;
    float outAlpha = bodyAlpha;

    // Layer trail beneath eyes, above empty background / dissolving body
    if (trailSample.a > 0.002 && (eyeTrailStrength > 0.005 || bodyDissolve > 0.005 || riftPhase > 0.5)) {
        float tVis = clamp(trailSample.a * 0.92, 0.0, 1.0);
        outRgb = trailSample.rgb + outRgb * (1.0 - tVis * 0.35);
        outAlpha = clamp(outAlpha + tVis * (1.0 - outAlpha), 0.0, 1.0);
    }

    // Crisp luminous white eyes over everything
    if (eyeSample.a > 0.002) {
        float ea = eyeSample.a;
        vec3 eRgb = eyeSample.rgb * (1.0 + eyeBoost * 0.30);
        outRgb = eRgb + outRgb * (1.0 - ea);
        outAlpha = ea + outAlpha * (1.0 - ea);
    }

    // Soft eye halo bloom when eyes fade out in Gaze Blink or Eye Trail
    if (eyeBoost > 0.01) {
        vec2 px = vec2(1.0 / 256.0);
        float glow = (safeSample(Sampler1, heroUv + vec2(px.x, 0.0)).a
                    + safeSample(Sampler1, heroUv - vec2(px.x, 0.0)).a
                    + safeSample(Sampler1, heroUv + vec2(0.0, px.y)).a
                    + safeSample(Sampler1, heroUv - vec2(0.0, px.y)).a) * 0.25;
        float halo = glow * (1.0 - eyeSample.a) * eyeBoost * eyeLight * 0.42;
        outRgb += vec3(0.75, 0.95, 1.0) * halo;
        outAlpha = clamp(max(outAlpha, halo), 0.0, 1.0);
    }

    outAlpha = clamp(outAlpha * edgeMask, 0.0, 1.0);
    outRgb = clamp(outRgb * edgeMask, vec3(0.0), vec3(outAlpha));
    fragColor = vec4(outRgb, outAlpha);
}

#version 150

in vec2 texCoord0;

uniform vec4 CrashMetrics;
uniform vec4 CrashImpacts;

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

float sdBox(vec2 p, vec2 b) {
    vec2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

void main() {
    vec2 res = max(CrashMetrics.xy, vec2(1.0));
    float timeTicks = CrashMetrics.z;
    float finalFadeOut = clamp(CrashMetrics.w, 0.0, 1.0);

    float impact1 = clamp(CrashImpacts.x, 0.0, 1.0);
    float impact2 = clamp(CrashImpacts.y, 0.0, 1.0);
    float impact3 = clamp(CrashImpacts.z, 0.0, 1.0);
    float shatterSec = max(CrashImpacts.w, 0.0);

    float aspect = res.x / res.y;
    vec2 uv = texCoord0;
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);

    vec3 col = vec3(0.0);

    // Subtle void energy stirring behind impact seams before full shatter
    vec2 epic1 = vec2(0.0, 0.0);
    vec2 epic2 = vec2(0.06 * aspect, -0.06);
    vec2 epic3 = vec2(-0.08 * aspect, 0.05);

    float stressGlow = 0.0;
    stressGlow += impact1 * exp(-length(p - epic1) * 6.5) * 0.55;
    stressGlow += impact2 * exp(-length(p - epic2) * 7.5) * 0.50;
    stressGlow += impact3 * exp(-length(p - epic3) * 7.5) * 0.55;

    float pulse = 0.85 + 0.15 * sin(timeTicks * 0.45);
    vec3 kleinGlow = vec3(0.18, 0.52, 1.00);
    vec3 voidViolet = vec3(0.45, 0.14, 0.88);
    col += mix(kleinGlow, voidViolet, 0.35) * stressGlow * pulse;

    if (shatterSec > 0.0) {
        float dist = length(p);
        float angle = atan(p.y, p.x);

        // Deep swirling dimensional abyss behind the shattered screen
        float n1 = valueNoise(vec2(angle * 3.0 + shatterSec * 0.4, dist * 5.0 - shatterSec * 1.4));
        float n2 = valueNoise(p * 4.5 + vec2(shatterSec * 0.35, -shatterSec * 0.25));
        float rays = pow(0.5 + 0.5 * sin(angle * 10.0 + n1 * 3.5 - shatterSec * 1.2), 3.0);

        vec3 deepAbyss = vec3(0.012, 0.016, 0.042);
        vec3 riftColor = mix(vec3(0.08, 0.32, 0.95), vec3(0.52, 0.16, 0.92), n2);
        float coreMask = exp(-dist * 2.4);

        vec3 voidSpace = deepAbyss + riftColor * (0.18 * coreMask + 0.22 * rays * exp(-dist * 1.1));

        // Expanding dimensional shockwave ring on detonation
        float waveR = shatterSec * 2.15;
        float waveBand = exp(-pow((dist - waveR) * 10.0, 2.0)) * exp(-shatterSec * 1.9);
        float burstFlash = exp(-shatterSec * 4.8);

        voidSpace += vec3(0.75, 0.92, 1.00) * waveBand * 1.15;
        voidSpace += vec3(0.88, 0.94, 1.00) * burstFlash * (0.45 + 0.55 * coreMask);

        // Herobrine's iconic luminous white eyes staring out from beyond the shattered barrier
        float eyeReveal = smoothstep(0.04, 0.40, shatterSec) * (1.0 - smoothstep(1.60, 2.70, shatterSec));
        float glitchJitter = (hash12(vec2(floor(timeTicks * 0.8), 17.0)) > 0.91)
                ? (hash12(vec2(timeTicks, 3.0)) - 0.5) * 0.012
                : 0.0;
        vec2 eyeOrigin = vec2(glitchJitter, -0.025);
        float leftDist = sdBox(p - eyeOrigin - vec2(-0.072, 0.0), vec2(0.030, 0.012));
        float rightDist = sdBox(p - eyeOrigin - vec2(0.072, 0.0), vec2(0.030, 0.012));
        float eyeDist = min(leftDist, rightDist);

        float eyeCore = 1.0 - smoothstep(0.0, 0.004, eyeDist);
        float eyeBloom = exp(-max(eyeDist, 0.0) * 26.0) * 0.65;
        vec3 eyeLight = vec3(1.0, 1.0, 1.0) * eyeCore + vec3(0.70, 0.90, 1.0) * eyeBloom;

        voidSpace += eyeLight * eyeReveal;

        float backdropMix = smoothstep(0.0, 0.06, shatterSec);
        col = mix(col, voidSpace, backdropMix);
    }

    // Subtle film grain to prevent banding in dark abyss gradients
    float grain = (hash12(gl_FragCoord.xy + vec2(fract(timeTicks * 0.17) * 131.0)) - 0.5) * 0.014;
    col = max(col + grain * (1.0 - finalFadeOut), vec3(0.0));
    col *= (1.0 - finalFadeOut);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

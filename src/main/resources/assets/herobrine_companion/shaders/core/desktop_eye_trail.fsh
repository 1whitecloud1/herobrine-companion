#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 TrailParams;
uniform vec4 TrailStride;

in vec2 texCoord0;
out vec4 fragColor;

vec4 safeSample(sampler2D tex, vec2 uv) {
    if (uv.x < 0.005 || uv.x > 0.995 || uv.y < 0.005 || uv.y > 0.995) {
        return vec4(0.0);
    }
    return texture(tex, uv);
}

void main() {
    vec2 uv = texCoord0;
    float edgeMask = step(0.005, uv.x) * step(uv.x, 0.995) * step(0.005, uv.y) * step(uv.y, 0.995);
    if (edgeMask <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }

    float decay = clamp(TrailParams.x, 0.0, 0.96);
    float inject = clamp(TrailParams.y, 0.0, 1.0);
    float px = max(TrailParams.z, 1.0 / 512.0);

    // 5-tap phosphor persistence on previous eye trail
    vec4 prev = safeSample(Sampler0, uv) * 0.52
              + safeSample(Sampler0, uv + vec2(px * 1.3, 0.0)) * 0.14
              + safeSample(Sampler0, uv - vec2(px * 1.3, 0.0)) * 0.14
              + safeSample(Sampler0, uv + vec2(0.0, px)) * 0.10
              + safeSample(Sampler0, uv - vec2(0.0, px)) * 0.10;
    prev *= decay;

    // Sample current eyes shifted consistently with any active rift stride
    float riftClip = clamp(TrailStride.x, 0.0, 1.0);
    float riftSide = TrailStride.y < 0.0 ? -1.0 : 1.0;
    float riftPhase = TrailStride.w;
    float stride = (riftPhase > 0.5 && riftPhase != 2.0) ? (0.25 * riftSide * riftClip) : 0.0;
    vec4 cur = safeSample(Sampler1, vec2(uv.x - stride, uv.y)) * inject;
    if (riftPhase > 0.5) {
        float riftX = 0.5 + riftSide * 0.14;
        float distInside = (riftX - uv.x) * riftSide;
        float clipMask = riftPhase == 2.0 ? 0.0 : smoothstep(-0.005, 0.015, distInside);
        cur *= clipMask;
    }

    // Phosphor luminance tint (crisp glowing ice-white -> ethereal cyan-violet fade)
    vec3 trailTint = cur.rgb * vec3(0.92, 0.98, 1.0);
    vec3 prevTinted = prev.rgb * vec3(0.90, 0.95, 1.0);
    vec3 rgb = max(prevTinted, trailTint);
    float alpha = max(prev.a, cur.a);
    if (alpha < 0.004) {
        fragColor = vec4(0.0);
        return;
    }
    alpha = clamp(alpha * edgeMask, 0.0, 1.0);
    rgb = clamp(rgb * edgeMask, vec3(0.0), vec3(alpha));
    fragColor = vec4(rgb, alpha);
}

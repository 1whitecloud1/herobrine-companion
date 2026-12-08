#version 150

uniform sampler2D Sampler0;
uniform float Emissive;
uniform vec4 GlitchParams;
uniform vec4 RiftParams;
in vec2 texCoord;
in vec4 vertexColor;
in vec2 canvasCoord;
in float shade;
out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    float glitch = clamp(GlitchParams.x, 0.0, 1.0);
    float seed = GlitchParams.y;
    float flash = clamp(GlitchParams.z, -1.0, 1.0);
    float dissolve = clamp(GlitchParams.w, 0.0, 1.0);

    vec2 uv = texCoord;
    if (glitch > 0.01) {
        float sliceY = floor(canvasCoord.y * 28.0 + seed * 0.7);
        float h = hash12(vec2(sliceY, floor(seed * 19.0)));
        float tear = step(0.70, h) * glitch;
        uv.x += (hash12(vec2(sliceY + 4.2, seed)) - 0.5) * 0.028 * tear;
    }

    vec4 color = texture(Sampler0, uv) * vertexColor;
    if (glitch > 0.05 && Emissive < 0.5) {
        float shift = 0.004 * glitch;
        color.r = mix(color.r, texture(Sampler0, uv + vec2(shift, 0.0)).r * vertexColor.r, glitch * 0.85);
        color.b = mix(color.b, texture(Sampler0, uv - vec2(shift, 0.0)).b * vertexColor.b, glitch * 0.85);
    }

    if (color.a < 0.1) discard;

    float riftClip = clamp(RiftParams.x, 0.0, 1.0);
    float riftSide = RiftParams.y < 0.0 ? -1.0 : 1.0;
    float riftActive = RiftParams.w;
    float rimGlow = 0.0;
    if (riftActive > 0.5 && riftClip > 0.001) {
        float riftX = 0.5 + riftSide * 0.14;
        float stride = 0.25 * riftSide * riftClip;
        float movedX = canvasCoord.x + stride;
        float jag = (hash12(vec2(floor(canvasCoord.y * 42.0), floor(seed * 7.0))) - 0.5) * 0.025;
        float distInside = (riftX - movedX) * riftSide + jag;
        if (distInside < -0.004) discard;
        rimGlow = smoothstep(0.032, 0.0, max(distInside, 0.0));
    }

    float alpha = Emissive > 0.5 ? color.a : 1.0;
    if (dissolve > 0.01 && Emissive < 0.5) {
        float n = hash12(floor(canvasCoord * 96.0) + floor(seed * 5.0));
        float cut = smoothstep(dissolve - 0.12, dissolve + 0.08, n);
        alpha *= mix(1.0, cut * 0.18, dissolve);
        if (alpha < 0.01) discard;
    }

    vec3 rgb = color.rgb * mix(shade, 1.0, Emissive);
    if (abs(flash) > 0.01 && Emissive < 0.5) {
        vec3 flashCol = flash > 0.0 ? vec3(0.95, 0.98, 1.0) : vec3(0.03, 0.02, 0.06);
        rgb = mix(rgb, flashCol, abs(flash));
    }
    rgb = mix(rgb, vec3(0.72, 0.36, 1.0), rimGlow * 0.85);
    rgb = min(rgb * alpha, vec3(alpha));
    fragColor = vec4(rgb, alpha);
}

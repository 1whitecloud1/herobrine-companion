#version 150

uniform sampler2D Sampler0;
uniform vec4 DecalParams;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    float time = DecalParams.x;
    float reveal = clamp(DecalParams.y, 0.0, 1.0);
    float chroma = DecalParams.z;
    float glowBoost = DecalParams.w;

    vec2 shift = vec2(chroma, chroma * 0.35);
    vec4 center = texture(Sampler0, texCoord0);
    float r = texture(Sampler0, texCoord0 + shift).r;
    float b = texture(Sampler0, texCoord0 - shift).b;

    vec3 sampled = mix(center.rgb, vec3(r, center.g, b), step(0.0001, chroma));
    float alpha = max(center.a, max(texture(Sampler0, texCoord0 + shift).a, texture(Sampler0, texCoord0 - shift).a) * 0.35);

    if (alpha < 0.01) discard;

    // Subtle animated tactile grain so 3D planes integrate with the Constructivist backdrop.
    float grain = (hash12(gl_FragCoord.xy + vec2(fract(time * 5.0) * 61.0)) - 0.5) * 0.05;
    vec3 rgb = sampled * vertexColor.rgb * (1.0 + glowBoost * 0.35) + grain * center.a;
    float outAlpha = alpha * vertexColor.a * reveal;

    fragColor = vec4(clamp(rgb, 0.0, 1.0), clamp(outAlpha, 0.0, 1.0));
}


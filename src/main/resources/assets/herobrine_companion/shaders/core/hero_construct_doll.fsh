#version 150

uniform sampler2D Sampler0;
uniform vec4 DollParams;   // x: mode (0=main, 1=kleinEcho, 2=chalkEcho, 3=eyes), y: time, z: reveal, w: tension
uniform vec4 DollMetrics;  // x: widthPx, y: heightPx, z: battleMode, w: alertPulse

in vec2 texCoord0;
in vec4 vertexColor;     // r: ndotl (0..1), g: rim (0..1), b: heightNorm (0..1), a: alpha

out vec4 fragColor;

float halftoneDot(vec2 fragPos, float cellPx, float radiusFrac) {
    mat2 rot45 = mat2(0.70710678, -0.70710678, 0.70710678, 0.70710678);
    vec2 cell = (rot45 * fragPos) / cellPx;
    vec2 local = fract(cell) - 0.5;
    float r = clamp(radiusFrac, 0.0, 1.0) * 0.60;
    return 1.0 - smoothstep(r - 0.08, r + 0.08, length(local));
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.08) {
        discard;
    }

    float mode = DollParams.x;
    float time = DollParams.y;
    float reveal = clamp(DollParams.z, 0.0, 1.0);
    float tension = clamp(DollParams.w, 0.0, 1.0);

    float ndotl = vertexColor.r;
    float rim = vertexColor.g;
    float heightNorm = vertexColor.b;
    float baseAlpha = vertexColor.a;

    // Mode 1: Klein-Blue Architectural Silhouette Offset Echo
    if (mode > 0.5 && mode < 1.5) {
        float diagStripe = smoothstep(0.35, 0.85, sin((gl_FragCoord.x + gl_FragCoord.y) * 0.38 - time * 1.4) * 0.5 + 0.5);
        vec3 kleinBlock = vec3(0.065, 0.255, 1.0);
        vec3 kleinRim = vec3(0.86, 0.94, 1.0);
        vec3 col = mix(kleinBlock * 0.88, kleinBlock * 1.08, diagStripe * 0.35);
        col = mix(col, kleinRim, smoothstep(0.45, 0.92, rim) * 0.65);
        if (DollMetrics.w > 0.01) {
            col = mix(col, vec3(0.95, 0.24, 0.32), DollMetrics.w * 0.25);
        }
        float fadeFeet = smoothstep(0.02, 0.24, heightNorm);
        fragColor = vec4(col, tex.a * baseAlpha * reveal * mix(0.65, 1.0, fadeFeet));
        return;
    }

    // Mode 2: Chalk-White Coarse Halftone / Deconstruction Scan Slice Echo
    if (mode >= 1.5 && mode < 2.5) {
        float ht = halftoneDot(gl_FragCoord.xy, 6.5, 0.68 - rim * 0.22);
        float scan = smoothstep(0.35, 0.72, sin(gl_FragCoord.y * 0.75 + time * 4.5) * 0.5 + 0.5);
        float mask = max(ht * 0.82, smoothstep(0.48, 0.92, rim));
        mask *= mix(0.45, 1.0, scan);
        if (mask < 0.08) {
            discard;
        }
        vec3 col = mix(vec3(0.76, 0.86, 1.0), vec3(0.14, 0.42, 1.0), smoothstep(0.55, 0.95, rim) * 0.45);
        fragColor = vec4(col, tex.a * baseAlpha * mask * reveal);
        return;
    }

    // Mode 3: Emissive White Herobrine Eyes Pass (unshadowed crisp focal glow)
    if (mode >= 2.5) {
        vec3 eyeGlow = mix(vec3(0.93, 0.97, 1.0), vec3(0.65, 0.90, 1.0), tension * 0.35);
        if (DollMetrics.w > 0.01) {
            eyeGlow = mix(eyeGlow, vec3(1.0, 0.52, 0.58), DollMetrics.w * 0.45);
        }
        fragColor = vec4(eyeGlow, tex.a * baseAlpha * reveal);
        return;
    }

    // Mode 0: Primary Constructivist Stylized Hero Pass
    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    float hardShade = smoothstep(0.26, 0.52, ndotl);

    // Posterized tonal contrast preserving 42% characteristic cyan/indigo/facial detail without crushing shadows black
    vec3 coolTint = mix(vec3(lum), tex.rgb * vec3(0.84, 0.94, 1.12), 0.42);
    vec3 inkShadow = mix(vec3(0.052, 0.082, 0.205), coolTint * 0.58, 0.56);
    vec3 chalkLit = mix(vec3(0.84, 0.91, 1.0) * (0.34 + lum * 0.80), coolTint * 1.06, 0.54);

    vec3 col = mix(inkShadow, chalkLit, hardShade);

    // Inject 45-degree screen-space halftone dots into the shadowed planes
    float shadowAmt = 1.0 - hardShade;
    float ht = halftoneDot(gl_FragCoord.xy, 5.5, shadowAmt * 0.72);
    col = mix(col, vec3(0.014, 0.024, 0.068), ht * shadowAmt * 0.62);

    // High-contrast Klein-blue & chalk rim contour anchored to the architectural palette
    float rimMask = smoothstep(0.30, 0.88, rim);
    vec3 rimCol = mix(vec3(0.08, 0.30, 1.0), vec3(0.88, 0.95, 1.0), smoothstep(0.42, 0.86, ndotl));
    if (DollMetrics.w > 0.01) {
        rimCol = mix(rimCol, vec3(1.0, 0.25, 0.35), DollMetrics.w * 0.55);
    }
    col += rimCol * rimMask * (0.68 + tension * 0.35 + DollMetrics.z * 0.18);

    // Subtle deep void ink vignette near lowest boots so the figure emerges out of the crossbeam
    float footBlend = smoothstep(0.0, 0.20, heightNorm);
    col = mix(vec3(0.025, 0.045, 0.12), col, mix(0.45, 1.0, footBlend));

    fragColor = vec4(clamp(col, 0.0, 1.0), tex.a * baseAlpha * reveal);
}

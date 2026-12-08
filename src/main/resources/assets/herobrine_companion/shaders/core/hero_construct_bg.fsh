#version 150

in vec2 texCoord0;

uniform vec4 UiMetrics;
uniform vec4 UiState;
uniform vec4 UiExtra;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

void main() {
    vec2 res = max(UiMetrics.xy, vec2(1.0));
    float time = UiMetrics.z;
    float reveal = clamp(UiMetrics.w, 0.0, 1.0);

    vec2 mouse = UiState.xy;
    float trust = clamp(UiState.z, 0.0, 1.0);
    float battle = clamp(UiState.w, 0.0, 1.0);

    float alert = clamp(UiExtra.x, 0.0, 1.0);
    float visited = clamp(UiExtra.y, 0.0, 1.0);
    float drawerOpen = clamp(UiExtra.z, 0.0, 1.0);

    vec2 uv = texCoord0;
    float aspect = res.x / res.y;
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float px = 1.0 / res.y;

    // Parallax offset scaled softly so the backdrop feels spatial without dizziness.
    vec2 par = mouse * vec2(0.032, 0.024);

    // 1. Primary Constructivist Diagonal Shear Axis & Frosted-Concrete Wedge (high-contrast planar split).
    float revealSlide = mix(0.75, 0.0, smoothstep(0.05, 0.72, reveal));
    vec2 diagOrigin = vec2(-0.14 * aspect + par.x * 0.55 + revealSlide, par.y * 0.35);
    vec2 diagNormal = normalize(vec2(0.84, 0.54));
    float diagDist = dot(p - diagOrigin, diagNormal);
    float diagMask = smoothstep(-px * 1.3, px * 1.3, diagDist);
    float diagLine = 1.0 - smoothstep(0.0, px * 2.4, abs(diagDist));

    // Stark Frosted Chalk-Concrete Cantilever Wedge spanning off top/bottom edges across the middle seam.
    float wedgeSlab = smoothstep(-px * 1.4, px * 1.4, diagDist - 0.012)
                    * (1.0 - smoothstep(0.32 - px * 1.4, 0.32 + px * 1.4, diagDist));
    float wedgeCut = smoothstep(-0.36, -0.35, dot(p - vec2(-0.08 * aspect, 0.05), normalize(vec2(-0.34, 0.94))));
    wedgeSlab *= wedgeCut;

    // Electric Klein-blue diagonal girder running tightly alongside the shear boundary.
    float girderBand = smoothstep(-0.024 - px, -0.024 + px, diagDist)
                     * (1.0 - smoothstep(0.008 - px, 0.008 + px, diagDist));

    // Secondary orthogonal & counter-diagonal blueprint struts.
    vec2 diag2Origin = vec2(0.12 * aspect - par.x * 0.3, -0.08 + par.y * 0.25);
    float diag2Dist = dot(p - diag2Origin, normalize(vec2(-0.54, 0.84)));
    float diag2Line = 1.0 - smoothstep(0.0, px * 1.5, abs(diag2Dist));

    // Bleed-cropped architectural End Ring arc sweeping across full height.
    vec2 ringCenter = vec2(-0.16 * aspect + par.x * 0.85, 0.02 + par.y * 0.70);
    float ringR = length(p - ringCenter);
    float ringScale = mix(0.72, 1.0, smoothstep(0.0, 0.65, reveal));
    float outerBand = smoothstep(0.58 * ringScale - px * 1.4, 0.58 * ringScale, ringR)
                    * (1.0 - smoothstep(0.625 * ringScale, 0.625 * ringScale + px * 1.4, ringR));
    float innerRingLine = 1.0 - smoothstep(0.0, px * 1.5, abs(ringR - 0.42 * ringScale));
    float outerRingLine = 1.0 - smoothstep(0.0, px * 1.5, abs(ringR - 0.74 * ringScale));

    // Technical architectural construction grid.
    vec2 gridP = (p + par * 0.25) * 6.0;
    vec2 gridF = abs(fract(gridP - 0.5) - 0.5) / max(fwidth(gridP), vec2(0.0005));
    float gridLine = (1.0 - min(min(gridF.x, gridF.y), 1.0)) * 0.11;

    // Bold high-contrast halftone screen along the concrete wedge edge & right dark field.
    vec2 htCoord = rot2(0.32) * (p - vec2(-0.04 * aspect + par.x * 0.4, -0.06));
    vec2 htCell = fract(htCoord * 32.0) - 0.5;
    float htFade = smoothstep(0.45, 0.02, abs(diagDist - 0.34)) * step(0.18, diagDist) * 0.44
                 + exp(-length(p - vec2(-0.24 * aspect, 0.28)) * 4.5) * (1.0 - diagMask) * 0.40;
    float htRadius = clamp(htFade, 0.0, 0.38);
    float halftone = (1.0 - smoothstep(htRadius - 0.05, htRadius + 0.05, length(htCell))) * step(0.04, htRadius);

    // Subtle horizontal scanline + animated editorial film grain.
    float scan = 0.5 + 0.5 * sin(uv.y * res.y * 1.57 + time * 1.8);
    float grain = (hash12(gl_FragCoord.xy + vec2(fract(time * 7.3) * 193.0, fract(time * 11.1) * 97.0)) - 0.5);

    // High-contrast Constructivist palette: Pitch Void Ink vs Chalk Paper Concrete vs Klein Blue.
    vec3 voidInk = vec3(0.010, 0.013, 0.032);
    vec3 deepSlate = vec3(0.028, 0.040, 0.078);
    vec3 concrete = vec3(0.84, 0.89, 0.98);
    vec3 klein = vec3(0.06, 0.25, 1.00);
    vec3 iceWhite = vec3(0.92, 0.96, 1.00);
    vec3 alertRed = vec3(1.00, 0.18, 0.27);

    vec3 col = mix(voidInk, deepSlate, diagMask * 0.72);

    // Embed the stark chalk-white concrete cantilever wedge + deep ink ring inversion.
    col = mix(col, concrete * (0.88 + 0.12 * grain), wedgeSlab);
    col = mix(col, voidInk, outerBand * wedgeSlab * 0.85);
    col = mix(col, concrete * 0.78, outerBand * (1.0 - wedgeSlab) * diagMask * 0.55);

    // Blazing Klein-blue diagonal girder strut pinning black & white zones together.
    col = mix(col, klein, girderBand * 0.92);

    // Precision architectural hairlines & halftone screen.
    float ringGlow = exp(-abs(ringR - 0.58 * ringScale) * 11.0) * (0.16 + 0.14 * trust);
    col += klein * ringGlow * (0.40 + 0.30 * battle) * (1.0 - wedgeSlab * 0.7);
    col += iceWhite * diagLine * 0.65;
    col += iceWhite * diag2Line * 0.35;
    col = mix(col, voidInk, innerRingLine * wedgeSlab * 0.65);
    col += iceWhite * innerRingLine * (1.0 - wedgeSlab) * 0.35;
    col += klein * outerRingLine * (visited > 0.5 ? 0.58 : 0.26);
    col += mix(vec3(0.32, 0.50, 0.92), voidInk, wedgeSlab * 0.82) * gridLine;
    col += mix(klein, iceWhite, 0.25) * halftone * 0.38;

    // Alert / high-risk state (3s confirmation or battle mode).
    if (alert > 0.01) {
        float pulse = 0.5 + 0.5 * sin(time * 18.0);
        col = mix(col, alertRed, girderBand * alert);
        col += alertRed * (diagLine * 0.85 + 0.08 * pulse) * alert;
    } else if (battle > 0.01) {
        float scanSlice = step(0.965, hash12(vec2(floor(uv.y * 60.0), floor(time * 14.0))));
        col += klein * scanSlice * 0.22 * battle;
    }

    // Apply subtle editorial grain & scan modulation.
    col += grain * 0.036;
    col *= 0.975 + 0.025 * scan;

    // Opening black-white / cobalt flash in the first ~0.22 of reveal progress.
    float flash = (1.0 - smoothstep(0.0, 0.22, reveal)) * smoothstep(0.0, 0.03, reveal);
    col = mix(col, mix(iceWhite, klein, diagMask), flash * 0.55);

    // Alpha: preserves darkened semi-transparent live world in Void zones while keeping concrete/girder crisp.
    float radialVig = smoothstep(0.18, 0.94, length((uv - vec2(0.34, 0.5)) * vec2(1.12, 1.0)));
    float rightRailDark = smoothstep(0.56, 0.74, uv.x) * (0.14 + 0.14 * drawerOpen);
    float alpha = 0.62 + radialVig * 0.16 + diagMask * 0.04 + rightRailDark;
    alpha = max(alpha, max(wedgeSlab * 0.82, girderBand * 0.92));
    alpha = mix(alpha, 0.92, flash * 0.4);
    alpha = clamp(alpha, 0.58, 0.92);

    fragColor = vec4(col, alpha);
}


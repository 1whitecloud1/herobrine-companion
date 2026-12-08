#version 150

in vec2 texCoord0;

uniform vec4 UiMetrics;
uniform vec4 UiState;
uniform vec4 UiExtra;

out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318530;

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

// Analytical approximate signed distance to an axis-aligned ellipse.
float sdEllipse(vec2 p, vec2 ab) {
    vec2 q = abs(p);
    float k0 = length(q / ab);
    float k1 = length(q / (ab * ab));
    return (k0 * (k0 - 1.0)) / max(k1, 0.0001);
}

float fourPointSparkle(vec2 p, float size) {
    vec2 a = abs(p) / max(size, 0.0001);
    return 1.0 - sqrt(a.x) - sqrt(a.y);
}

float drawCrosshair(vec2 p, float arm, float gap, float px) {
    vec2 a = abs(p);
    float h = (1.0 - smoothstep(0.0, px * 1.4, a.y)) * step(gap, a.x) * (1.0 - step(arm, a.x));
    float v = (1.0 - smoothstep(0.0, px * 1.4, a.x)) * step(gap, a.y) * (1.0 - step(arm, a.y));
    return max(h, v);
}

void main() {
    vec2 quadSize = max(UiMetrics.xy, vec2(1.0));
    float time = UiMetrics.z;
    float reveal = clamp(UiMetrics.w, 0.0, 1.0);

    vec2 mouse = UiState.xy;
    float trust = clamp(UiState.z, 0.0, 1.0);
    float battle = clamp(UiState.w, 0.0, 1.0);

    float alert = clamp(UiExtra.x, 0.0, 1.0);
    float visited = clamp(UiExtra.y, 0.0, 1.0);

    vec2 p = (texCoord0 - 0.5) * 2.0;
    float px = 2.0 / quadSize.y;

    // Gentle parallax drift around the focal centerpiece.
    p -= mouse * vec2(0.03, 0.025);

    vec3 klein = vec3(0.07, 0.28, 1.00);
    vec3 iceBlue = vec3(0.62, 0.80, 1.00);
    vec3 pureWhite = vec3(0.96, 0.98, 1.00);
    vec3 alertRed = vec3(1.00, 0.24, 0.30);

    vec3 col = vec3(0.0);
    float alpha = 0.0;

    // Radial sweep mask for opening animation.
    float angle = atan(p.y, p.x);
    float angleNorm = fract((angle + PI) / TAU);
    float sweepLimit = smoothstep(0.10, 0.85, reveal);
    float sweepVis = smoothstep(sweepLimit + 0.08, sweepLimit - 0.02, angleNorm);
    if (reveal > 0.92) sweepVis = 1.0;

    // 1. Three tilted elliptical orbits + radial tick rulers.
    float speedMul = mix(1.0, 2.2, battle);

    // Orbit A (-24 deg)
    vec2 qA = rot2(0.42 + sin(time * 0.18) * 0.04) * p;
    float dA = sdEllipse(qA, vec2(0.84, 0.26));
    float lineA = (1.0 - smoothstep(0.0, px * 1.9, abs(dA))) * sweepVis;
    float glowA = exp(-abs(dA) * 32.0) * 0.38 * sweepVis;
    float thetaA = atan(qA.y / 0.26, qA.x / 0.84);
    float ticksA = (1.0 - smoothstep(0.0, px * 1.6, abs(dA))) * step(0.84, cos(thetaA * 48.0));
    vec2 satA = vec2(cos(time * 0.55 * speedMul) * 0.84, sin(time * 0.55 * speedMul) * 0.26);
    float nodeA = 1.0 - smoothstep(0.012, 0.024, length(qA - satA));

    col += mix(iceBlue, pureWhite, 0.45) * (lineA * 0.78 + ticksA * 0.25);
    col += klein * glowA + pureWhite * nodeA * sweepVis;
    alpha = max(alpha, max(lineA * 0.85, max(glowA, nodeA * sweepVis)));

    // Orbit B (+16 deg): dashed interference when End Ring has not yet been visited.
    vec2 qB = rot2(-0.28 - time * 0.02 * speedMul) * p;
    float dB = sdEllipse(qB, vec2(0.92, 0.34));
    float thetaB = atan(qB.y / 0.34, qB.x / 0.92);
    float dashB = visited > 0.5 ? 1.0 : step(0.15, sin(thetaB * 28.0 + time * 1.5));
    float lineB = (1.0 - smoothstep(0.0, px * 1.6, abs(dB))) * dashB * sweepVis;
    float glowB = exp(-abs(dB) * 36.0) * 0.32 * dashB * sweepVis;
    col += mix(klein, iceBlue, 0.35) * lineB * 0.72 + klein * glowB;
    alpha = max(alpha, max(lineB * 0.75, glowB));

    // Orbit C (+64 deg steep astrolabe orbit).
    vec2 qC = rot2(-1.12) * p;
    float dC = sdEllipse(qC, vec2(0.76, 0.22));
    float lineC = (1.0 - smoothstep(0.0, px * 1.4, abs(dC))) * sweepVis;
    col += iceBlue * lineC * 0.45;
    alpha = max(alpha, lineC * 0.52);

    // 2. Hard-edged Constructivist Poppy-Starburst Emblem anchored behind Hero's chest/torso.
    vec2 starOrigin = p - vec2(0.0, -0.02);
    float starR = length(starOrigin);
    float starTheta = atan(starOrigin.y, starOrigin.x);
    float scalePoppy = smoothstep(0.12, 0.72, reveal);

    // Crisp outer icy-white sinuous petals (8 petals, tighter contrast edge).
    float waveW = 0.5 + 0.5 * cos(starTheta * 8.0 + time * 0.35 * speedMul + sin(starR * 12.0) * 0.4);
    float petalLenW = (0.13 + 0.28 * pow(waveW, 3.6)) * scalePoppy;
    float petalW = (1.0 - smoothstep(petalLenW - 0.012, petalLenW + 0.008, starR))
                 * smoothstep(0.03, 0.06, starR)
                 * smoothstep(0.50, 0.84, waveW);
    float petalGlowW = exp(-max(starR - petalLenW, 0.0) * 22.0) * pow(waveW, 2.5) * 0.32 * scalePoppy;

    // Inner deep Klein-blue petals (10 blades offset in phase).
    float waveB = 0.5 + 0.5 * cos(starTheta * 10.0 - time * 0.28 * speedMul + 1.1);
    float petalLenB = (0.10 + 0.21 * pow(waveB, 3.2)) * scalePoppy;
    float petalB = (1.0 - smoothstep(petalLenB - 0.012, petalLenB + 0.008, starR))
                 * smoothstep(0.025, 0.055, starR)
                 * smoothstep(0.45, 0.80, waveB);

    vec3 poppyCol = mix(klein, alertRed, alert * 0.75);
    col += poppyCol * petalB * 0.95;
    col += mix(pureWhite, iceBlue, 0.32) * petalW * 0.68;
    col += klein * petalGlowW;
    alpha = max(alpha, max(petalW * 0.74, max(petalB * 0.88, petalGlowW)));

    // 3. 11-phase Klein-blue Moon Phase Arc cutting diagonally across Void & Concrete (mapped to trust 0..100).
    int totalMoons = 11;
    float litCount = trust * float(totalMoons);
    for (int i = 0; i < 11; i++) {
        float fi = float(i);
        float tArc = fi / float(totalMoons - 1);
        float ang = mix(-2.65, -0.25, tArc);
        vec2 mCenter = vec2(cos(ang), -sin(ang) * 0.86) * 0.74 + vec2(0.05, 0.05);
        float mR = 0.036;
        vec2 mp = p - mCenter;

        float moonBody = 1.0 - smoothstep(mR - px, mR + px, length(mp));
        float shadowCut = 1.0 - smoothstep(mR * 0.86 - px, mR * 0.86 + px, length(mp - vec2(-mR * 0.44, -mR * 0.14)));
        float crescent = clamp(moonBody - shadowCut * (1.0 - tArc * 0.35), 0.0, 1.0);
        float rim = (1.0 - smoothstep(0.0, px * 1.5, abs(length(mp) - mR))) * 0.55;

        float lit = smoothstep(fi - 0.25, fi + 0.5, litCount);
        float frontier = exp(-abs(fi - litCount + 0.5) * 2.5) * (0.5 + 0.5 * sin(time * 4.0));
        vec3 moonCol = mix(vec3(0.08, 0.12, 0.22), klein * 1.35, lit) + iceBlue * frontier * 0.75;
        float moonAlpha = max(crescent * mix(0.45, 0.98, lit), rim * 0.65) * sweepVis;

        col += moonCol * moonAlpha;
        alpha = max(alpha, moonAlpha);
    }

    // 4. Watcher's Heartbeat Telemetry Waveform along lower axis (Fragment 8).
    float hbBaseY = 0.74;
    if (abs(p.y - hbBaseY) < 0.14 && abs(p.x) < 0.78) {
        float scanX = mix(-0.78, 0.78, fract(time * 0.24));
        float dx = p.x - scanX;
        float spike = (exp(-abs(dx - 0.015) * 90.0) * 0.075 - exp(-abs(dx + 0.018) * 110.0) * 0.042) * (1.0 + battle * 0.5);
        float waveY = hbBaseY - spike * smoothstep(0.78, 0.55, abs(p.x));
        float hbLine = 1.0 - smoothstep(0.0, px * 1.8, abs(p.y - waveY));
        float headGlow = exp(-length(p - vec2(scanX, waveY)) * 28.0);
        vec3 hbCol = mix(klein, alertRed, alert * 0.85);
        col += mix(hbCol, pureWhite, headGlow) * (hbLine * 0.68 + headGlow * 0.75) * sweepVis;
        alpha = max(alpha, max(hbLine * 0.70, headGlow * 0.70) * sweepVis);
    }

    // 5. Four-point star sparkles & precision CAD crosshairs.
    float sp1 = clamp(fourPointSparkle(p - vec2(0.54, -0.44), 0.075), 0.0, 1.0);
    float sp2 = clamp(fourPointSparkle(p - vec2(-0.62, 0.34), 0.055), 0.0, 1.0);
    float sp3 = clamp(fourPointSparkle(p - vec2(0.42, 0.50), 0.042), 0.0, 1.0);
    float sparkles = max(sp1, max(sp2, sp3)) * sweepVis;
    col += mix(klein, pureWhite, 0.65) * sparkles;
    alpha = max(alpha, sparkles * 0.90);

    float cross1 = drawCrosshair(p - vec2(-0.56, -0.48), 0.05, 0.014, px) * sweepVis;
    float cross2 = drawCrosshair(p - vec2(0.66, 0.28), 0.045, 0.012, px) * sweepVis;
    col += iceBlue * max(cross1, cross2) * 0.75;
    alpha = max(alpha, max(cross1, cross2) * 0.75);

    fragColor = vec4(col, clamp(alpha, 0.0, 1.0));
}


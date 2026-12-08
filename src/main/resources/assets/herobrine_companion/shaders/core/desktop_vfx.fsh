#version 150

uniform sampler2D Sampler0;
uniform vec4 VfxState;

in vec4 vertexColor;
in vec2 texCoord0;
in vec2 canvasCoord;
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

vec4 premulOut(vec3 rgb, float alpha, float edgeMask) {
    float a = clamp(alpha * edgeMask, 0.0, 1.0);
    vec3 p = max(rgb, vec3(0.0)) * a;
    float outA = clamp(max(a, max(p.r, max(p.g, p.b))), 0.0, 1.0);
    p = min(p, vec3(outA));
    return vec4(p, outA);
}

void main() {
    float edgeMask = step(0.008, canvasCoord.x) * step(canvasCoord.x, 0.992)
                   * step(0.008, canvasCoord.y) * step(canvasCoord.y, 0.992);
    if (edgeMask <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }

    float mode = VfxState.x;
    float time = VfxState.y;
    float progress = VfxState.z;
    float intensity = VfxState.w;
    vec2 uv = texCoord0;

    // Mode 0: Dimensional Rift Tear (void core, jagged plasma corona, pulsing caustics)
    if (mode < 0.5) {
        vec2 c = uv * 2.0 - 1.0;
        float open = clamp(intensity, 0.0, 1.0);
        float yNorm = c.y;
        float endTaper = pow(max(0.0, 1.0 - yNorm * yNorm), 0.72);
        float jaggedSpine = (valueNoise(vec2(yNorm * 4.5, time * 2.8)) - 0.5) * 0.24
                          + (valueNoise(vec2(yNorm * 13.0 - time * 5.0, time * 1.7)) - 0.5) * 0.11;
        float dx = abs(c.x - jaggedSpine);
        float halfWidth = (0.08 + 0.28 * open) * endTaper + 0.005;
        float dCore = dx / max(halfWidth, 0.02);

        float voidInside = 1.0 - smoothstep(0.32, 0.76, dCore);
        float rimBand = exp(-pow((dCore - 0.88) * 3.8, 2.0));
        float filament = sin(yNorm * 26.0 - time * 11.0 + jaggedSpine * 18.0) * 0.5 + 0.5;
        float halo = exp(-dx * (3.6 - 1.2 * open)) * endTaper;

        vec3 tint = length(vertexColor.rgb) > 0.05 ? vertexColor.rgb : vec3(0.62, 0.20, 1.0);
        vec3 colVoid = vec3(0.015, 0.005, 0.045);
        vec3 colRim = mix(tint, vec3(0.75, 0.85, 1.0), rimBand * 0.55 + filament * 0.25);
        vec3 rgb = mix(colRim * (0.85 + 0.75 * filament), colVoid, voidInside * 0.94);
        rgb += vec3(0.94, 0.96, 1.0) * exp(-pow((dCore - 0.72) * 8.0, 2.0)) * 0.85;

        float a = (voidInside * 0.97 + rimBand * 0.90 + halo * 0.55) * endTaper * vertexColor.a;
        fragColor = premulOut(rgb, a, edgeMask);
        return;
    }

    // Mode 1: Klein Blue / Void Violet Hologram Panel with scrolling telemetry & dismiss wipe
    if (mode < 1.5) {
        float wipeMask = 1.0;
        float wipeEdge = 0.0;
        vec2 distUv = uv;
        if (progress > 0.005) {
            float cellNoise = hash12(floor(uv * vec2(24.0, 18.0)));
            float threshold = progress * 1.25 - cellNoise * 0.25;
            float sweepLine = uv.x * 0.65 + (1.0 - uv.y) * 0.35;
            wipeMask = smoothstep(threshold - 0.08, threshold + 0.08, sweepLine);
            wipeEdge = smoothstep(0.14, 0.0, abs(sweepLine - threshold)) * smoothstep(0.0, 0.2, progress);
            distUv.x = clamp(distUv.x + wipeEdge * 0.09, 0.0, 1.0);
        }

        vec4 tex = texture(Sampler0, distUv);
        float lum = max(tex.r, max(tex.g, tex.b));

        // Procedural scrolling pixel telemetry data bars inside lower/mid panel region
        float gridY = floor(distUv.y * 26.0);
        float speed = 4.0 + hash12(vec2(gridY, 1.7)) * 7.0;
        float barNoise = hash12(vec2(floor(distUv.x * 32.0 + time * speed), gridY));
        float inDataBand = step(0.16, distUv.y) * step(distUv.y, 0.86) * step(0.10, distUv.x) * step(distUv.x, 0.90);
        float stripOn = step(0.62, barNoise) * step(0.32, fract(distUv.y * 26.0)) * inDataBand;

        // Sharp hologram border frame & corner reticle
        float edgeDist = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
        float border = smoothstep(0.032, 0.010, edgeDist);
        float scan = 0.84 + 0.16 * sin(uv.y * 96.0 + time * 14.0);
        float flicker = 0.90 + 0.10 * sin(time * 21.0 + uv.y * 9.0);

        vec3 kleinBlue = vec3(0.06, 0.36, 1.0);
        vec3 skyCyan = vec3(0.36, 0.86, 1.0);
        vec3 voidViolet = vec3(0.62, 0.26, 1.0);

        vec3 texTint = mix(kleinBlue, skyCyan, clamp(tex.g * 1.15, 0.0, 1.0));
        texTint = mix(texTint, voidViolet, clamp((1.0 - distUv.x) * 0.48 + 0.15 * sin(time * 3.0), 0.0, 0.55));
        vec3 bgPanel = mix(kleinBlue * 0.38, voidViolet * 0.32, uv.y);

        vec3 rgb = mix(bgPanel, texTint * 1.35, clamp(tex.a * lum * 1.4, 0.0, 1.0));
        rgb += mix(skyCyan, voidViolet, hash12(vec2(gridY, 9.1))) * stripOn * 0.55;
        rgb = mix(rgb, skyCyan * 1.35, border * 0.78);
        rgb += vec3(0.75, 0.90, 1.0) * wipeEdge * 1.25;
        rgb *= scan * flicker;

        float baseAlpha = 0.28 + tex.a * 0.62 + stripOn * 0.26 + border * 0.52 + wipeEdge * 0.5;
        float finalAlpha = clamp(baseAlpha, 0.0, 0.95) * wipeMask * vertexColor.a;
        fragColor = premulOut(rgb, finalAlpha, edgeMask);
        return;
    }

    // Mode 2: Spiderweb Glass Micro Cracks with Circuit-like Tip-to-Root Healing
    if (mode < 2.5) {
        float order = vertexColor.r;
        float thickNorm = max(0.25, vertexColor.g);
        float segSeed = vertexColor.b;
        float op = vertexColor.a;

        float life = clamp(progress, 0.0, 1.0);
        // Bloom expands center->tips (0..0.11), then heals tip->center like a circuit (0.32..1.0)
        float bloomFront = smoothstep(0.0, 0.11, life) * 1.08;
        float healFront = 1.08 - smoothstep(0.30, 1.0, life) * 1.14;
        if (order > bloomFront || order < 0.0) {
            fragColor = vec4(0.0);
            return;
        }
        float aliveSeg = (1.0 - smoothstep(healFront - 0.08, healFront + 0.02, order)) * smoothstep(order - 0.05, order + 0.04, bloomFront);
        if (aliveSeg <= 0.005) {
            fragColor = vec4(0.0);
            return;
        }

        float endFade = smoothstep(0.0, 0.06, uv.x) * smoothstep(1.0, 0.94, uv.x);
        float d = abs(uv.y - 0.5) * 2.0;
        float microJag = sin(uv.x * 18.0 + segSeed * 25.0) * 0.06;
        d = abs(d - microJag);
        float coreLine = exp(-pow(d / (0.16 * thickNorm + 0.05), 2.0));
        float halo = exp(-d * 3.8);

        // Bright circuit-closing weld pulse traveling along the healing frontier
        float weldPulse = exp(-pow((order - healFront) * 11.0, 2.0)) * smoothstep(0.25, 0.45, life);
        float shimmer = 0.80 + 0.20 * sin(time * 24.0 + segSeed * 40.0);

        vec3 iceWhite = vec3(0.95, 0.98, 1.0);
        vec3 cyanRefract = vec3(0.45, 0.88, 1.0);
        vec3 violetFract = vec3(0.72, 0.42, 1.0);
        vec3 rgb = mix(mix(cyanRefract, violetFract, fract(segSeed * 7.3)), iceWhite, clamp(coreLine * 1.2 + weldPulse, 0.0, 1.0));
        rgb *= (1.0 + weldPulse * (0.95 + 0.35 * intensity)) * shimmer;

        float a = (coreLine * 0.95 + halo * 0.42 + weldPulse * 0.55) * aliveSeg * (0.65 + 0.35 * endFade) * op;
        fragColor = premulOut(rgb, a, edgeMask);
        return;
    }

    // Mode 3: Pale Cyan-White Electric Arcs (HeroChargedLayer aesthetic)
    if (mode < 3.5) {
        float branchWeight = vertexColor.r;
        float phase = vertexColor.g * 6.28318;
        float seed = vertexColor.b;
        float op = vertexColor.a;

        float wiggle = sin(uv.x * 18.0 + time * 42.0 + phase) * 0.10;
        float d = abs((uv.y - 0.5) * 2.0 + wiggle);
        float core = exp(-d * d * (26.0 / max(0.35, branchWeight)));
        float corona = exp(-d * 4.8);
        float travelSurge = 0.65 + 0.45 * sin(uv.x * 14.0 - time * 48.0 + seed * 30.0);
        float flicker = 0.72 + 0.28 * sin(time * 58.0 + phase * 3.0);
        float endTaper = smoothstep(0.0, 0.08, uv.x) * smoothstep(1.0, 0.92, uv.x);

        vec3 coreWhite = vec3(0.96, 0.99, 1.0);
        vec3 paleCyan = vec3(0.54, 0.92, 1.0);
        vec3 rgb = mix(paleCyan, coreWhite, core) * travelSurge * flicker * (1.05 + 0.4 * intensity);
        float a = (core * 0.95 + corona * 0.52) * endTaper * op;
        fragColor = premulOut(rgb, a, edgeMask);
        return;
    }

    // Mode 4: 3D Obsidian/Bedrock Pocket Cube Face with End-Gateway Glowing Edges
    if (mode < 4.5) {
        vec2 centered = (uv - 0.5) * 2.0;
        float boxDist = max(abs(centered.x), abs(centered.y));
        float edgeGlow = smoothstep(0.70, 0.98, boxDist);
        float crispFrame = smoothstep(0.84, 0.95, boxDist);

        // Obsidian & subtle starfield interior parallax
        float texNoise = valueNoise(uv * 10.0 + vertexColor.gb * 4.0);
        float starCell = hash12(floor(uv * 16.0 + vec2(floor(time * 1.5) * 0.1, 0.0)));
        float star = step(0.90, starCell) * (0.4 + 0.6 * sin(time * 6.0 + starCell * 30.0));

        // Fracture flash lines when hand curls to crush the cube (progress = crushAmount)
        float crush = clamp(progress, 0.0, 1.0);
        float veinNoise = abs(valueNoise(uv * 8.0 + vec2(3.1, 7.4)) - 0.5);
        float fracture = crush > 0.01 ? (1.0 - smoothstep(0.0, 0.14 * crush + 0.02, veinNoise)) * crush : 0.0;

        vec3 obsidianBase = mix(vec3(0.06, 0.04, 0.11), vec3(0.18, 0.10, 0.26), texNoise) * vertexColor.rgb;
        vec3 violetEdge = mix(vec3(0.58, 0.22, 0.98), vec3(0.92, 0.68, 1.0), crispFrame);
        vec3 endStar = mix(vec3(0.32, 0.85, 1.0), vec3(0.85, 0.45, 1.0), starCell);

        vec3 rgb = obsidianBase + endStar * star * 0.75;
        rgb = mix(rgb, violetEdge * 1.25, edgeGlow * 0.92);
        rgb += vec3(0.92, 0.82, 1.0) * fracture * 1.4;

        float a = clamp((0.92 + edgeGlow * 0.08) * vertexColor.a, 0.0, 1.0);
        fragColor = premulOut(rgb, a, edgeMask);
        return;
    }

    // Mode 5: Voxel Shards / Landing Shimmer Motes / Reticles
    vec2 centered = (uv - 0.5) * 2.0;
    float radial = progress < 0.5
            ? (1.0 - smoothstep(0.25, 1.0, length(centered)))
            : (1.0 - smoothstep(0.45, 1.0, max(abs(centered.x), abs(centered.y))));
    float hotCore = exp(-dot(centered, centered) * 5.0);
    vec3 rgb = mix(vertexColor.rgb, vec3(0.96, 0.98, 1.0), hotCore * 0.55);
    float a = (radial * 0.88 + hotCore * 0.35) * vertexColor.a;
    fragColor = premulOut(rgb, a, edgeMask);
}

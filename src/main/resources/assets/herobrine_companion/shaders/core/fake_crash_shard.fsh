#version 150

uniform sampler2D Sampler0;
uniform vec4 CrashMetrics;
uniform vec4 CrashShatter;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec2 res = max(CrashMetrics.xy, vec2(1.0));
    float timeTicks = CrashMetrics.z;
    float finalFadeOut = clamp(CrashMetrics.w, 0.0, 1.0);

    float shatterSec = max(CrashShatter.x, 0.0);
    float flashStrength = clamp(CrashShatter.y, 0.0, 1.0);
    float stressIntensity = clamp(CrashShatter.z, 0.0, 1.0);

    vec2 halfTexel = vec2(0.5) / res;
    vec2 normalXY = vertexColor.rg * 2.0 - 1.0;
    float normalZ = sqrt(max(0.0, 1.0 - min(dot(normalXY, normalXY), 1.0)));
    vec3 N = normalize(vec3(normalXY, normalZ));

    float edge = clamp(vertexColor.b, 0.0, 1.0);
    float shardWeight = clamp(vertexColor.a, 0.0, 1.0);
    // Cap fwidth upper bound so dense central shards keep razor-sharp crack lines instead of wide gray bands
    float edgeFW = clamp(fwidth(edge), 0.004, 0.045);

    if (shatterSec <= 0.0001) {
        // Pre-shatter phase: terminal surface + progressive Voronoi glass fracture & refraction
        float crackActive = shardWeight;
        vec2 refractShift = normalXY * (0.008 * crackActive * (0.4 + 0.6 * stressIntensity));

        // Subtle CRT digital glitch pulse on typewriter/stress moments
        float glitchLine = step(0.985, hash12(vec2(floor(gl_FragCoord.y * 0.25), floor(timeTicks * 1.4))));
        float glitchShift = glitchLine * (hash12(vec2(timeTicks, floor(gl_FragCoord.y))) - 0.5) * (0.004 + 0.012 * stressIntensity);

        float chroma = 0.0008 + 0.0048 * crackActive * pow(edge, 3.0) + 0.0018 * stressIntensity;
        vec2 sampleUV = clamp(texCoord0 + refractShift + vec2(glitchShift, 0.0), halfTexel, vec2(1.0) - halfTexel);

        float r = texture(Sampler0, clamp(sampleUV + vec2(chroma, 0.0), halfTexel, vec2(1.0) - halfTexel)).r;
        float g = texture(Sampler0, sampleUV).g;
        float b = texture(Sampler0, clamp(sampleUV - vec2(chroma, 0.0), halfTexel, vec2(1.0) - halfTexel)).b;
        vec3 screenCol = vec3(r, g, b);

        // Subtle CRT scanlines
        float scan = 0.95 + 0.05 * sin(gl_FragCoord.y * 1.5 + timeTicks * 0.4);
        screenCol *= scan;

        float outAlpha = 1.0 - finalFadeOut;

        if (crackActive > 0.01) {
            float seamGap = smoothstep(1.0 - edgeFW * 1.1, 1.0, edge) * crackActive;
            float seamGlow = smoothstep(1.0 - edgeFW * 2.5, 1.0 - edgeFW * 0.65, edge) * crackActive;
            float seamShadow = smoothstep(1.0 - edgeFW * 4.2, 1.0 - edgeFW * 2.0, edge)
                             * (1.0 - smoothstep(1.0 - edgeFW * 2.0, 1.0 - edgeFW * 0.85, edge))
                             * crackActive;

            // Darken refraction shadow adjacent to crack, then ignite crisp ice-cyan fracture bevel
            screenCol *= (1.0 - seamShadow * 0.65);
            vec3 crackColor = mix(vec3(0.45, 0.78, 1.0), vec3(0.96, 0.99, 1.0), stressIntensity * 0.8 + 0.2);
            screenCol = mix(screenCol, crackColor, seamGlow * 0.92);

            // Narrow translucent split along the fracture seam lets backdrop void light bleed through
            float voidBleed = seamGap * (0.25 + 0.65 * stressIntensity);
            outAlpha *= (1.0 - voidBleed);
        }

        if (outAlpha <= 0.002) discard;
        fragColor = vec4(clamp(screenCol, 0.0, 1.0), clamp(outAlpha, 0.0, 1.0));
    } else {
        // Post-shatter 3D tumbling Voronoi glass shards
        float fade = shardWeight * (1.0 - finalFadeOut);
        if (fade <= 0.002) discard;

        vec2 refractUV = clamp(texCoord0 + normalXY * 0.026, halfTexel, vec2(1.0) - halfTexel);
        float disp = 0.003 + 0.013 * length(normalXY);

        float r = texture(Sampler0, clamp(refractUV + vec2(disp, disp * 0.35), halfTexel, vec2(1.0) - halfTexel)).r;
        float g = texture(Sampler0, refractUV).g;
        float b = texture(Sampler0, clamp(refractUV - vec2(disp, disp * 0.35), halfTexel, vec2(1.0) - halfTexel)).b;
        vec3 texCol = vec3(r, g, b);

        // Glass specular and Fresnel reflection against the 3D rotated normal
        vec3 L1 = normalize(vec3(0.18, 0.26, 0.95));
        vec3 L2 = normalize(vec3(-0.62, 0.58, 0.52));
        float spec1 = pow(max(0.0, abs(dot(N, L1))), 22.0);
        float spec2 = pow(max(0.0, abs(dot(N, L2))), 14.0);
        float fresnel = pow(1.0 - abs(N.z), 2.1);

        float bevel = smoothstep(1.0 - edgeFW * 2.8, 1.0 - edgeFW * 0.5, edge);
        float textLum = clamp(max(texCol.r, max(texCol.g, texCol.b)) * 1.75, 0.0, 1.0);

        vec3 glassTint = vec3(0.12, 0.22, 0.36) * fresnel;
        vec3 specularCol = vec3(0.85, 0.96, 1.0) * (spec1 * 1.15 + spec2 * 0.65);
        vec3 flashCol = vec3(0.92, 0.97, 1.0) * flashStrength * (0.28 + 0.65 * fresnel);
        vec3 edgeCol = vec3(0.72, 0.92, 1.0) * bevel * (0.85 + 0.45 * flashStrength);

        vec3 shardCol = texCol + glassTint + specularCol + flashCol + edgeCol;
        float glassAlpha = clamp(0.30 + textLum * 0.70 + bevel * 0.74 + (spec1 + spec2) * 0.55 + fresnel * 0.36, 0.0, 1.0);

        fragColor = vec4(clamp(shardCol, 0.0, 1.0), clamp(glassAlpha * fade, 0.0, 1.0));
    }
}

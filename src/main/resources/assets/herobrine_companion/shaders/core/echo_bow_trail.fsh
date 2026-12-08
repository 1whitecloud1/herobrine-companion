#version 150
in vec2 texCoord0;
out vec4 fragColor;
float srHash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float srNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = srHash(i);
    float b = srHash(i + vec2(1.0, 0.0));
    float c = srHash(i + vec2(0.0, 1.0));
    float d = srHash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

uniform vec4 EchoParams;
uniform vec4 EchoShape;
in vec4 trailPath;
in float trailPixel;

// Four-point star: 1 at the centre, 0 on its outline, negative outside.
float echoSparkle(vec2 p, float size) {
    vec2 a = abs(p) / max(size, 0.0001);
    return 1.0 - sqrt(a.x) - sqrt(a.y);
}

void main() {
    // Default actor uniforms are (1,1,1,1): an unconfigured effect stays invisible.
    if (EchoParams.w < 1.5 || EchoShape.w < 1.5) discard;
    float life = max(EchoParams.y, 0.001);
    float rawAge = trailPath.y;
    float age = max(rawAge, 0.0);
    if (EchoParams.x >= life || age >= life) discard;
    float k = age / life;
    float x = trailPath.x;
    float y = trailPath.z;
    float halfWidth = max(trailPath.w, 0.001);
    float pixel = trailPixel;
    float generation = clamp(EchoParams.z / 3.0, 0.0, 1.0);
    float echo = step(0.5, EchoParams.z);

    // The first shot is ice and cyan; each echo leans toward pale lavender.
    vec3 white = vec3(1.0);
    vec3 ice = mix(vec3(0.80, 0.97, 1.00), vec3(0.90, 0.89, 1.00), generation);
    vec3 cyan = mix(vec3(0.30, 0.84, 1.00), vec3(0.64, 0.66, 1.00), generation);
    vec3 azure = mix(vec3(0.13, 0.47, 1.00), vec3(0.44, 0.42, 1.00), generation);

    // The tail breaks into flakes as it ages instead of turning translucent.
    float grain = srNoise(vec2(x * 2.3, y * 1.4 + 5.0)) * 0.6
                + srNoise(vec2(x * 6.5 + 2.0, y * 3.5 - 7.0)) * 0.4;
    float erode = smoothstep(0.18, 1.0, k);

    // Body: widest just behind the arrow, closing to a point at the arrow itself,
    // and breathing along its length like a struck string.
    float head = smoothstep(-0.006, 0.02, rawAge);
    float taper = pow(1.0 - k, 0.75) * head;
    float breath = 0.86 + 0.14 * sin(x * 4.4 - age * 24.0);
    float body = (0.38 - 0.10 * echo) * taper * breath;
    body = max(body, pixel * 0.55 * head * (1.0 - step(0.85, k)));
    float d = abs(y) / max(body, 0.0001);
    float inBody = (1.0 - step(1.0, d)) * step(erode * 1.1, grain);

    // Sound strings: two spirals of different pitch wound tight round the body behind
    // the arrow, opening into wide waves as they age, like sound spreading from the
    // line of flight (one pitch would cross itself into a regular chain of loops).
    // Where a string passes in front of the body it covers it, behind it is covered.
    float phaseA = x * 1.9 + age * 6.0;
    float phaseB = x * 1.27 - age * 4.0 + 2.1;
    float amp = (0.22 + 0.62 * smoothstep(0.0, 0.7, k)) * (1.0 + 0.12 * echo) * head;
    float thick = max(0.055 * (1.0 - 0.5 * k), pixel * 0.5);
    float strandA = 1.0 - step(thick, abs(y - sin(phaseA) * amp));
    float strandB = 1.0 - step(thick * 0.75, abs(y - sin(phaseB) * amp * 0.8));
    float strandKeep = step(erode * 1.25, grain) * head;
    float strands = max(strandA, strandB) * strandKeep;
    float strandFront = max(strandA * step(0.0, cos(phaseA)), strandB * step(0.0, cos(phaseB))) * strandKeep;

    // Star motes shed to either side, drifting outward and shrinking with age.
    float cell = 0.45;
    float index = floor(x / cell);
    float h1 = srHash(vec2(index, 3.1 + generation));
    float h2 = srHash(vec2(index, 8.7));
    float h3 = srHash(vec2(index, 15.3));
    float h4 = srHash(vec2(index, 22.9));
    float along = (index + 0.5 + (h1 - 0.5) * 0.4) * cell;
    float offside = (h2 < 0.5 ? -1.0 : 1.0) * (0.22 + 0.30 * h3) * (0.6 + 0.65 * k);
    float twinkle = 0.75 + 0.25 * sin(age * 38.0 + h3 * 30.0);
    float size = (0.17 + 0.10 * h1) * (1.0 - k * k) * twinkle;
    size = max(size, pixel * 1.4) * step(0.03, k) * (1.0 - step(0.92, k)) * step(0.22 + 0.2 * echo, h4);
    float mote = step(0.0, echoSparkle(vec2((x - along) / halfWidth, y - offside), size));

    vec3 colour = vec3(0.0);
    float kept = 0.0;
    if (mote > 0.5) {
        colour = mix(white, ice, 0.45);
        kept = 1.0;
    }
    if (strands > 0.5) {
        colour = mix(ice, cyan, 0.50 + 0.40 * k);
        kept = 1.0;
    }
    if (inBody > 0.5 && strandFront < 0.5) {
        vec3 c = mix(white, ice, smoothstep(0.08, 0.30, d));
        c = mix(c, cyan, smoothstep(0.30, 0.70, d));
        c = mix(c, azure, smoothstep(0.72, 1.0, d));
        // The older body cools from white to blue.
        c = mix(c, mix(cyan, azure, 0.45), 0.55 * k * smoothstep(0.15, 0.4, d));
        colour = c;
        kept = 1.0;
    }
    if (kept < 0.5) discard;
    fragColor = vec4(colour, 1.0);
}

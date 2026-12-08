#version 150
in vec3 Position;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 EchoParams;
uniform vec4 EchoShape;
uniform float EchoExtent;
out vec2 texCoord0;
out vec2 waveScale;
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord0 = UV0;
    float pixel = 0.0026 * max(length(Position), 0.3) / max(EchoExtent, 0.001);
    waveScale = vec2(EchoExtent, pixel);
}

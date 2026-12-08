#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 texCoord;
out vec4 vertexColor;
out vec2 canvasCoord;
out float shade;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord = UV0;
    vertexColor = Color;
    canvasCoord = gl_Position.xy / max(abs(gl_Position.w), 0.0001) * 0.5 + 0.5;
    shade = 0.70 + 0.30 * max(dot(normalize(Normal), normalize(vec3(-0.4, 0.7, 0.6))), 0.0);
}

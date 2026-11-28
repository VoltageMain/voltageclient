#version 330 core

#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;

out vec3 vViewPos;
out vec2 uv;
out mat4 vProjMat;

void main() {
    vViewPos = Position;
    uv = UV0;
    vProjMat = ProjMat;
    gl_Position = ProjMat * vec4(Position, 1.0);
}


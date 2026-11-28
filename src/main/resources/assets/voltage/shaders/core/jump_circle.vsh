#version 330 core

#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;

out vec2 uv;

void main() {
    gl_Position = ProjMat * vec4(Position, 1.0);
    uv = UV0;
}


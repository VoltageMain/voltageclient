#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out vec4 vColor;
out vec2 vLocal;
flat out vec2 vShape;
out vec2 vScreenUV;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    vColor = Color;
    vLocal = UV0;
    vShape = vec2(float(UV2.x), float(UV2.y) / 16.0);
    vScreenUV = (gl_Position.xy / gl_Position.w) * 0.5 + 0.5;
}


#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec4 vColor;
in vec2 vUV;

out vec4 fragColor;

void main() {
    float coverage = texture(Sampler0, vUV).a;

    vec4 color = vColor * ColorModulator;
    color.a *= coverage;
    if (color.a < 0.002) {
        discard;
    }
    fragColor = color;
}


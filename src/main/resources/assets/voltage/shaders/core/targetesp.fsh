#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec4 vColor;
in vec2 vLocal;

out vec4 fragColor;

void main() {
    vec4 texColor = texture(Sampler0, vLocal);
    vec4 color = vColor * ColorModulator * texColor;
    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}


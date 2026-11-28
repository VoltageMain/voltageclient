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
flat in float vRange;

out vec4 fragColor;

float median(vec3 c) {
    return max(min(c.r, c.g), min(max(c.r, c.g), c.b));
}

float screenPxRange() {
    vec2 texSize = max(vec2(textureSize(Sampler0, 0)), vec2(1.0));
    vec2 unitRange = vec2(vRange) / texSize;
    vec2 screenTexSize = vec2(1.0) / max(fwidth(vUV), vec2(1e-6));
    return max(0.5 * dot(unitRange, screenTexSize), 1.0);
}

void main() {
    vec4 msdfSample = texture(Sampler0, vUV);

    float signedDistance = median(msdfSample.rgb) - 0.5;
    float alpha = clamp(signedDistance * screenPxRange() + 0.5, 0.0, 1.0);

    vec4 color = vColor * ColorModulator;
    color.a *= alpha;
    if (color.a < 0.002) {
        discard;
    }
    fragColor = color;
}


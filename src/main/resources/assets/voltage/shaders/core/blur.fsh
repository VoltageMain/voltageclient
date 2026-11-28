#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vColor;
in vec2 vUV;
flat in vec2 vData;
in vec2 vScreenUV;

out vec4 fragColor;

uniform sampler2D Sampler0;

float sdRoundBox(vec2 p, vec2 hs, float r) {
    vec2 q = abs(p) - hs + vec2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec2 boxSize = 1.0 / fwidth(vUV);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (vUV - 0.5) * boxSize;
    float cornerRadius = clamp(vData.x, 0.0, min(halfSize.x, halfSize.y));
    float dist = sdRoundBox(local, halfSize, cornerRadius);
    float aa = max(length(vec2(dFdx(dist), dFdy(dist))), 1e-4);
    float mask = clamp(0.5 - dist / aa, 0.0, 1.0);

    if (mask <= 0.001) {
        discard;
    }

    vec3 blurred = texture(Sampler0, vScreenUV).rgb;

    vec4 tint = vColor * ColorModulator;
    float tintA = clamp(tint.a, 0.0, 1.0);
    float transmission = mix(0.90, 0.12, tintA);
    vec3 finalColor = mix(tint.rgb, blurred, transmission);

    fragColor = vec4(finalColor, mask);
}


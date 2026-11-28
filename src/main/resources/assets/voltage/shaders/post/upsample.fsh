#version 330

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform KawaseConfig {
    float Offset;
};

in vec2 texCoord;

out vec4 fragColor;

const float BLUR_STRENGTH = 3.5;

void main() {
    vec2 uv = texCoord;
    vec2 hp = (0.5 / InSize) * Offset * BLUR_STRENGTH;

    vec4 sum = texture(InSampler, uv + vec2(-hp.x * 2.0, 0.0));
    sum += texture(InSampler, uv + vec2(-hp.x, hp.y)) * 2.0;
    sum += texture(InSampler, uv + vec2(0.0, hp.y * 2.0));
    sum += texture(InSampler, uv + vec2(hp.x, hp.y)) * 2.0;
    sum += texture(InSampler, uv + vec2(hp.x * 2.0, 0.0));
    sum += texture(InSampler, uv + vec2(hp.x, -hp.y)) * 2.0;
    sum += texture(InSampler, uv + vec2(0.0, -hp.y * 2.0));
    sum += texture(InSampler, uv + vec2(-hp.x, -hp.y)) * 2.0;

    fragColor = sum / 12.0;
}


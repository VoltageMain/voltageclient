#version 330

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D CurrentSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform MotionBlurData {
    vec4 params;
};

void main() {
    vec3 current = texture(CurrentSampler, texCoord).rgb;
    vec3 previous = texture(HistorySampler, texCoord).rgb;
    float trail = clamp(params.x, 0.0, 0.96);
    fragColor = vec4(clamp(mix(current, previous, trail), 0.0, 1.0), 1.0);
}


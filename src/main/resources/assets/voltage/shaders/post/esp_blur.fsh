#version 330

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};
layout(std140) uniform EspBlur {
    vec2 BlurDir;
    float Radius;
};

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// Гаусс по одной оси. Цепочка вызывает проход дважды — сначала по X, потом по Y, — и это
// вдвое дешевле двумерного ядра того же радиуса.
const int TAPS = 8;

void main() {
    if (Radius <= 0.01) {
        fragColor = texture(InSampler, texCoord);
        return;
    }

    vec2 step = BlurDir / InSize;
    float offsetStep = Radius / float(TAPS);
    // Сигма подобрана так, чтобы ядро гасло к самому краю радиуса.
    float sigma = Radius / 3.0;
    float twoSigmaSq = 2.0 * sigma * sigma;

    vec4 sum = texture(InSampler, texCoord);
    float total = 1.0;

    for (int i = 1; i <= TAPS; i++) {
        float offset = float(i) * offsetStep;
        float weight = exp(-offset * offset / twoSigmaSq);
        sum += texture(InSampler, texCoord + step * offset) * weight;
        sum += texture(InSampler, texCoord - step * offset) * weight;
        total += weight * 2.0;
    }

    fragColor = sum / total;
}

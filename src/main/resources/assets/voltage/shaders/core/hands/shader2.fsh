#version 330

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D InSampler;

layout(std140) uniform Shader2Data {
    vec4 resolutionPadding;
    vec4 color1;
    vec4 color2;
    vec4 params;
};

float hash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm2(vec2 p) {
    return noise(p) * 0.65 + noise(p * 2.03 + vec2(1.7, 9.2)) * 0.35;
}

float fbm3(vec2 p) {
    return noise(p) * 0.50 + noise(p * 2.03 + vec2(1.7, 9.2)) * 0.32 + noise(p * 4.05 + vec2(8.3, 2.8)) * 0.18;
}

void main() {
    vec2 uv = texCoord;
    vec4 source = texture(InSampler, uv);
    if (source.a <= 0.001) {
        discard;
    }

    float time = params.x;
    float speed = max(params.y, 0.02);
    float fill = params.z;
    float distortion = params.w;

    float t = time * speed;

    vec2 warp = vec2(
        fbm2(uv * 3.5 + vec2(t * 0.25, 0.0)),
        fbm2(uv * 3.5 + vec2(0.0, t * 0.2 + 4.2))
    );
    vec2 flowUv = uv + (warp - 0.5) * 0.08 * distortion;
    flowUv.y -= t * 0.04;

    float n = fbm3(flowUv * vec2(5.5, 3.5) + vec2(0.0, t * 0.35));
    float nDetail = fbm2(flowUv * vec2(12.0, 8.0) - vec2(t * 0.2, 0.0));
    float flame = smoothstep(0.22, 0.88, n * 0.72 + nDetail * 0.35 + (1.0 - uv.y) * 0.12);
    flame = clamp(flame, 0.0, 1.0);

    vec3 hi = mix(color2.rgb, vec3(1.0), 0.28);
    vec3 flameColor = mix(color1.rgb, color2.rgb, flame);
    flameColor = mix(flameColor, hi, flame * flame * 0.35);

    vec3 base = fill > 0.5 ? flameColor : mix(source.rgb, flameColor, 0.65);
    float alpha = source.a * mix(0.85, 1.0, fill);
    fragColor = vec4(base, alpha);
}


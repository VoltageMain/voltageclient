#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D iChannel0;

layout(std140) uniform JumpCircleUniforms {
    vec4 colorA;
    vec4 colorB;
    vec4 params;
    vec4 screen;
};

#define iTime params.x

void main() {
    vec2 local = (uv - 0.5) * 2.0;
    float dist = length(local);
    float quadFade = smoothstep(1.0, 0.85, dist);
    float alpha = params.w;

    if (dist > 1.0 || dist < 0.001 || quadFade <= 0.001 || alpha <= 0.001) {
        discard;
    }

    float ringRadius = 0.72;
    float ringWidth = 0.12;
    float ringDist = abs(dist - ringRadius);

    float core = 1.0 - smoothstep(0.0, ringWidth * 0.40, ringDist);
    float glow = 1.0 - smoothstep(0.0, ringWidth * 1.25, ringDist);
    float innerRipple = (1.0 - smoothstep(0.0, ringRadius, dist)) * 0.15;

    float intensity = core * 0.95 + glow * 0.40 + innerRipple;
    if (intensity <= 0.005) {
        discard;
    }

    vec3 tint = mix(colorA.rgb, colorB.rgb, 0.5 + 0.5 * (local.x * 0.7071 + local.y * 0.7071));
    vec3 color = tint * (core * 1.10 + glow * 0.80);
    color += vec3(core * core * 0.30);

    float finalAlpha = clamp(intensity * alpha * quadFade, 0.0, 1.0);
    finalColor = vec4(color, finalAlpha);
}

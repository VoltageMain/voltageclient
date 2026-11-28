#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 vColor;
in vec2 vUv;

out vec4 fragColor;

void main() {
    // Smooth analytical falloff across the ribbon. The old three uniformly
    // transparent ribbons produced visible grey bands on both sides.
    float distanceFromCore = abs(vUv.x * 2.0 - 1.0);
    float core = 1.0 - smoothstep(0.0, 0.16, distanceFromCore);
    float glow = pow(max(0.0, 1.0 - distanceFromCore), 1.35);

    float intensity = core * 0.88 + glow * 0.78;
    vec4 color = vColor * ColorModulator;
    float alpha = color.a * intensity;
    if (alpha < 0.003) discard;

    vec3 bloom = color.rgb * (glow * 1.18 + core * 1.35);
    bloom += vec3(core * core * 0.28);
    fragColor = vec4(bloom, alpha);
}

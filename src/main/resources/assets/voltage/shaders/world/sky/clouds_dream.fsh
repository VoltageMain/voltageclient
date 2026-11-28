#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;

#moj_import <voltage:block_outline_common.glsl>
#moj_import <voltage:world_sky_common.glsl>

void main() {
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;

    // Base pastel haze; also the alpha-0 bleed colour for terrain edges (no black rims).
    vec3 base = vec3(0.045, 0.038, 0.065);
    if (!skyNearby(DepthSampler, uv)) {
        finalColor = vec4(base, 0.0);
        return;
    }

    // Domain-warp with gradient fbm -> silky flowing sheets, organic and square-free.
    vec3 p = direction * 1.8;
    float w1 = fbmg(p + vec3(0.0, time * 0.05, 0.0));
    float w2 = fbmg(p * 1.3 + vec3(w1 * 2.0, -time * 0.04, 1.7));
    float field = fbmg(p + vec3(w2 * 1.6 - time * 0.03, w1 * 1.2, 0.0));

    // Silk sheets rippling through the field.
    float silk = sin(direction.y * 5.0 + w2 * 3.0 + time * 0.25 + direction.x * 1.5);
    silk = pow(silk * 0.5 + 0.5, 1.8);

    vec3 rose  = vec3(1.00, 0.68, 0.80);
    vec3 lilac = vec3(0.78, 0.66, 1.00);
    vec3 peach = vec3(1.00, 0.85, 0.68);
    vec3 mint  = vec3(0.70, 0.98, 0.90);

    vec3 grad = mix(lilac, rose, smoothstep(0.30, 0.75, field));
    grad = mix(grad, peach, smoothstep(0.55, 0.95, silk));
    grad = mix(grad, mint, smoothstep(0.20, 0.0, field) * 0.5);
    grad = mix(grad, PrimaryColor.rgb, 0.12);

    // Soft dream glow that drifts gently across the sky.
    vec2 gc = vec2(0.30 * sin(time * 0.11), 0.20 + 0.10 * sin(time * 0.15));
    float glow = exp(-length(direction.xy - gc) * 1.6);

    vec3 color = base
            + grad * (0.32 + 0.45 * silk + 0.25 * field)
            + mix(SecondaryColor.rgb, vec3(1.0, 0.97, 0.94), 0.6) * glow * 0.50;

    float alpha = clamp(silk * 0.70 + field * 0.40 + glow * 0.40, 0.0, 1.0);
    finalColor = vec4(color, alpha);
}

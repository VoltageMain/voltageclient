#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;

#moj_import <voltage:block_outline_common.glsl>
#moj_import <voltage:world_sky_common.glsl>

void main() {
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;
    float y = direction.y;

    // Cheap night backdrop. This is also what non-sky pixels bleed into (alpha 0) so the half-res
    // buffer never upscales a black rim along block silhouettes.
    vec3 night = mix(vec3(0.015, 0.035, 0.070), vec3(0.004, 0.008, 0.022),
            clamp(y * 1.3 + 0.25, 0.0, 1.0));
    night *= smoothstep(-0.35, -0.02, y) * 0.85 + 0.15;

    if (!skyNearby(DepthSampler, uv)) {
        finalColor = vec4(night, 0.0);
        return;
    }

    vec3 color = night;
    float alpha = 0.0;

    if (y > -0.06) {
        float az = atan(direction.z, direction.x);   // azimuth around the horizon
        float flow = time * 0.06;

        // Two drifting curtain fields. Gradient fbm -> smooth diagonal ribbons, no squares.
        float c1 = fbmg(vec3(az * 1.6 - flow, y * 1.2, time * 0.05));
        float c2 = fbmg(vec3(az * 2.7 + flow * 0.7 + 11.0, y * 1.6 + 3.0, time * 0.04));

        // Curtains hang from a noisy upper edge down to the horizon.
        float top1 = 0.28 + 0.46 * c1;
        float band1 = smoothstep(top1, -0.02, y) * smoothstep(-0.06, 0.10, y);
        float rays1 = pow(c1, 2.0) * band1;

        float top2 = 0.14 + 0.30 * c2;
        float band2 = smoothstep(top2, 0.0, y) * smoothstep(-0.04, 0.08, y);
        float rays2 = pow(c2, 2.4) * band2 * 0.7;

        // Bright fringe where the curtains ignite near the horizon.
        float fringe = exp(-abs(y - 0.02) * 15.0) * pow(c1, 1.5) * 0.85;

        vec3 green  = vec3(0.10, 1.00, 0.55);
        vec3 teal   = vec3(0.00, 0.85, 0.80);
        vec3 violet = vec3(0.60, 0.25, 1.00);
        vec3 pink   = vec3(1.00, 0.35, 0.80);

        vec3 hue1 = mix(green, teal, clamp(c2, 0.0, 1.0));
        hue1 = mix(hue1, violet, clamp((y - 0.25) * 2.0, 0.0, 1.0));
        hue1 = mix(hue1, PrimaryColor.rgb, 0.15);
        vec3 hue2 = mix(violet, pink, clamp(c1, 0.0, 1.0));
        hue2 = mix(hue2, SecondaryColor.rgb, 0.20);

        float mask = smoothstep(-0.05, 0.06, y);
        color += hue1 * rays1 * 1.50 * mask;
        color += hue2 * rays2 * 1.20 * mask;
        color += mix(green, vec3(0.85, 1.0, 0.95), 0.5) * fringe * 1.45 * mask;

        alpha = clamp(rays1 + rays2 + fringe, 0.0, 1.0) * mask;
    }

    finalColor = vec4(color, alpha);
}

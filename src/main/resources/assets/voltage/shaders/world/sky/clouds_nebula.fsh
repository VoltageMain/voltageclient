#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;

#moj_import <voltage:block_outline_common.glsl>
#moj_import <voltage:world_sky_common.glsl>

void main() {
    if (!skyNearby(DepthSampler, uv)) {
        finalColor = vec4(0.0);
        return;
    }
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;
    vec3 position = direction * 2.2;

    float warpX = warpNoise(position * 0.7 + vec3(time * 0.02, 0.0, 0.0));
    float warpY = warpNoise(position * 0.7 + vec3(5.2, time * 0.018, 1.3));
    position += vec3(warpX - 0.5, warpY - 0.5, warpX * warpY - 0.25) * 2.0;

    float firstNoise = fbm3(position * 1.15);
    float detail = valueNoise(position * 3.1 + 4.0);
    float density = pow(
        smoothstep(0.28, 0.90, firstNoise * 0.78 + detail * 0.22),
        1.35
    );
    float hue = clamp(warpY * 0.65 + detail * 0.45, 0.0, 1.0);
    vec3 nebula = mix(
        PrimaryColor.rgb,
        SecondaryColor.rgb,
        smoothstep(0.18, 0.85, hue)
    );
    nebula = mix(nebula, nebula * 1.7 + 0.25, density);
    vec3 cloud = vec3(0.010, 0.013, 0.024);
    cloud += nebula * density * 1.35;
    cloud += mix(PrimaryColor.rgb, SecondaryColor.rgb, 0.5)
            * (firstNoise * firstNoise) * 0.14;
    finalColor = vec4(cloud, 0.0);
}


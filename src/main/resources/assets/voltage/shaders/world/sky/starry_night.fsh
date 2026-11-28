#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;
uniform sampler2D CloudSampler;

#moj_import <voltage:block_outline_common.glsl>
#moj_import <voltage:world_sky_common.glsl>

void main() {
    if (!isSkyDepth(texture(DepthSampler, uv).r)) {
        discard;
    }
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;
    vec4 cloud = texture(CloudSampler, uv);

    vec3 color = cloud.rgb;
    float stars = starGlow(direction, 200.0, 0.055, time)
            + starGlow(direction * 1.7 + 23.0, 120.0, 0.03, time * 1.2) * 1.25;
    color += vec3(1.0, 0.87, 0.55) * stars * (0.55 + 0.90 * cloud.a);
    color *= SkyParams.y;
    color = color / (1.0 + color * 0.8);
    color = pow(color, vec3(0.88)) + ditherRgb(gl_FragCoord.xy);
    finalColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}


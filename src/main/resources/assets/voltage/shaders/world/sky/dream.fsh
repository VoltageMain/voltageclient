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
    float spark = starGlow(direction * 1.25 + 17.0, 95.0, 0.08, time);
    color += vec3(1.0, 0.95, 0.90) * spark * (0.35 + 0.65 * cloud.a);
    color *= SkyParams.y;
    color = color / (1.0 + color);
    color = pow(color, vec3(0.85)) + ditherRgb(gl_FragCoord.xy);
    finalColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}


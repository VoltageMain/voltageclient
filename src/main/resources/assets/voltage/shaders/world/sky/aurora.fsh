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
    float stars = starGlow(direction, 260.0, 0.05, time);
    color += vec3(0.82, 0.90, 1.0) * stars * (1.0 - cloud.a * 0.75);
    color *= SkyParams.y;
    color = color / (1.0 + color * 0.8);
    color = pow(color, vec3(0.88)) + ditherRgb(gl_FragCoord.xy);
    finalColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}


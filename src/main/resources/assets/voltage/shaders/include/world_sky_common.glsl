layout(std140) uniform WorldSkyUniforms {
    mat4 InvViewProjection;
    vec4 PrimaryColor;
    vec4 SecondaryColor;
    vec4 SkyParams;
    vec4 SkyTexel;
};

vec3 skyDirection(vec2 coords) {
    vec2 ndc = coords * 2.0 - 1.0;
    float nearZ = SkyParams.w > 0.5 ? 1.0 : -1.0;
    float farZ  = SkyParams.w > 0.5 ? 0.0 :  1.0;
    vec4 nearPoint = InvViewProjection * vec4(ndc, nearZ, 1.0);
    vec4 farPoint  = InvViewProjection * vec4(ndc, farZ, 1.0);
    return normalize(
        farPoint.xyz / farPoint.w - nearPoint.xyz / nearPoint.w
    );
}

bool isSkyDepth(float d) {
    return (d <= 0.001) || (d >= 0.999);
}

bool skyNearby(sampler2D depthSampler, vec2 coords) {
    return isSkyDepth(texture(depthSampler, coords).r);
}


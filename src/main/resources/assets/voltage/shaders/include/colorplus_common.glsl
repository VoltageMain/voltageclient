layout(std140) uniform ColorPlusData {
    mat4 CpInvViewProjection;
    vec4 CpSunDirection;
    vec4 CpColor;
    vec4 CpLight;
    vec4 CpWeather;
    vec4 CpSunScreen;
    vec4 CpViewport;
};

bool cpSkyDepth(float depth) {
    return CpWeather.z > 0.5 ? depth <= 0.001 : depth >= 0.999;
}

float cpNdcDepth(float depth) {
    return CpWeather.z > 0.5 ? depth : depth * 2.0 - 1.0;
}

vec3 cpRay(vec2 uv) {
    vec2 ndc = uv * 2.0 - 1.0;
    float nearZ = CpWeather.z > 0.5 ? 1.0 : -1.0;
    float farZ = CpWeather.z > 0.5 ? 0.0 : 1.0;
    vec4 a = CpInvViewProjection * vec4(ndc, nearZ, 1.0);
    vec4 b = CpInvViewProjection * vec4(ndc, farZ, 1.0);
    return normalize(b.xyz / b.w - a.xyz / a.w);
}

float cpHash(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

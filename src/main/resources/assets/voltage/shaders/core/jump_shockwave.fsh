#version 330

in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform JumpShockwaveUniforms {
    mat4 InvViewProj;
    vec3 CircleCenter;
    float ZZeroToOne;
    vec4 RingColor;
    float WorldRadius;
    float Thickness;
    float Strength;
    float Pad;
};

uniform sampler2D SceneColorSampler;
uniform sampler2D SceneDepthSampler;

const float REFRACT_BASE = 0.04;
const float GLOW = 1.0;
const float OCCLUDE_BIAS = 0.05;

bool isSky(float depth) {
    return ZZeroToOne > 0.5 ? (depth <= 0.00001) : (depth >= 0.99999);
}

float ndcZ(float depth) {
    return ZZeroToOne > 0.5 ? depth : (depth * 2.0 - 1.0);
}

vec3 viewFromDepth(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, ndcZ(depth), 1.0);
    vec4 pos = InvViewProj * clip;
    return pos.xyz / (abs(pos.w) < 1e-8 ? (pos.w < 0.0 ? -1e-8 : 1e-8) : pos.w);
}

void main() {
    vec2 uv = texCoord;
    vec3 base = texture(SceneColorSampler, uv).rgb;

    float farDepth = ZZeroToOne > 0.5 ? 0.0 : 1.0;
    vec3 rayDir = normalize(viewFromDepth(uv, farDepth));

    if (abs(rayDir.y) < 1e-4) {
        fragColor = vec4(base, 1.0);
        return;
    }

    float t = CircleCenter.y / rayDir.y;
    if (t <= 0.0) {
        fragColor = vec4(base, 1.0);
        return;
    }

    vec3 hit = rayDir * t;

    float d = length(hit.xz - CircleCenter.xz);
    float ringDist = abs(d - WorldRadius);
    if (Thickness <= 0.0001 || ringDist >= Thickness) {
        fragColor = vec4(base, 1.0);
        return;
    }

    float depth = texture(SceneDepthSampler, uv).r;
    if (!isSky(depth)) {
        vec3 scenePoint = viewFromDepth(uv, depth);
        float sceneDist = length(scenePoint);
        if (t > sceneDist + max(OCCLUDE_BIAS, sceneDist * 0.005)) {
            fragColor = vec4(base, 1.0);
            return;
        }
    }

    float band = 1.0 - (ringDist / Thickness);
    float refrProfile = band * band;
    float bandSq = band * band;
    float glowProfile = bandSq * bandSq;

    float refr = REFRACT_BASE * refrProfile * Strength;
    vec2 grad = vec2(dFdx(d), dFdy(d));
    float glen = length(grad);
    vec2 distortion = vec2(0.0);
    if (glen > 1e-6) {
        vec2 dir = grad / glen;
        float signVal = sign(d - WorldRadius);
        distortion = dir * refr * signVal;
    }

    vec2 finalUv = clamp(uv + distortion, 0.0, 1.0);
    vec3 refracted = texture(SceneColorSampler, finalUv).rgb;

    vec3 glow = RingColor.rgb * (glowProfile * GLOW * RingColor.a);

    fragColor = vec4(refracted + glow, 1.0);
}

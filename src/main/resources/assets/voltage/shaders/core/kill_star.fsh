#version 330 core

in vec2 uv;
out vec4 fragColor;

layout(std140) uniform KillStarUniforms {
    vec4 colorA;
    vec4 colorB;
    vec4 params;   // progress, alpha, shatter, spin
    vec4 params2;  // seed, spread, unused, unused
};

float hash(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453);
}

// Пятиконечная звезда (Inigo Quilez), rf — внутренний радиус.
float sdStar5(vec2 p, float r, float rf) {
    const vec2 k1 = vec2(0.809016994375, -0.587785252292);
    const vec2 k2 = vec2(-0.809016994375, -0.587785252292);
    p.x = abs(p.x);
    p -= 2.0 * max(dot(k1, p), 0.0) * k1;
    p -= 2.0 * max(dot(k2, p), 0.0) * k2;
    p.x = abs(p.x);
    p.y -= r;
    vec2 ba = rf * vec2(-k1.y, k1.x) - vec2(0.0, 1.0);
    float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);
    return length(p - ba * h) * sign(p.y * ba.x - p.x * ba.y);
}

const float TAU = 6.28318530718;
const float PI = 3.14159265359;
const float ARMS = 5.0;

void main() {
    vec2 p = (uv - 0.5) * 2.0;
    float progress = params.x;
    float alpha = params.y;
    float shatter = clamp(params.z, 0.0, 1.0);
    float spin = params.w;
    float seed = params2.x;
    float spread = max(0.1, params2.y);

    float radius = length(p);
    float angle = atan(p.y, p.x);

    float appear = smoothstep(0.0, 0.12, progress);
    float pop = mix(0.55, 1.0, smoothstep(0.0, 0.20, progress));
    float starRadius = 0.78 * pop;
    float innerR = starRadius * 0.46;

    // Ровно 6 кусков: сердцевина + 5 лучей. Граница — внутренний радиус звезды,
    // лучи делятся по 72 градуса, поэтому куски совпадают с формой звезды.
    bool isCore = radius <= innerR;
    float armAngle = angle - PI * 0.5;
    float armPos = (armAngle + PI) / TAU * ARMS;
    float arm = floor(armPos);
    float armFrac = fract(armPos);

    float piece = isCore ? 0.0 : 1.0 + arm;
    float h = hash(piece * 7.31 + seed * 13.7);

    float centerAngle = isCore ? 0.0 : ((arm + 0.5) / ARMS * TAU - PI) + PI * 0.5;
    vec2 pivot = isCore ? vec2(0.0) : vec2(cos(centerAngle), sin(centerAngle)) * innerR;

    // Лучи разлетаются наружу, сердцевина остаётся и сжимается.
    float travel = pow(shatter, 1.6) * (isCore ? 0.0 : (0.65 + 0.75 * h)) * spread;
    float dirAngle = centerAngle + (h - 0.5) * 0.35;
    vec2 dir = isCore ? vec2(0.0) : vec2(cos(dirAngle), sin(dirAngle));

    // Каждый кусок крутится вокруг своего пивота, а не вокруг центра звезды.
    float shardRot = (spin * 0.30 + (h - 0.5) * 1.5) * shatter;
    float cs = cos(-shardRot);
    float sn = sin(-shardRot);

    vec2 q;
    if (isCore) {
        // Сжатие: делим координату, поэтому звезда уменьшается вокруг центра.
        q = mat2(cs, -sn, sn, cs) * p * (1.0 + shatter * 1.8);
    } else {
        q = mat2(cs, -sn, sn, cs) * (p - pivot) + pivot - dir * travel;
    }

    float d = sdStar5(q, starRadius, 0.46);
    float shape = 1.0 - smoothstep(-0.012, 0.030, d);
    float glow = exp(-max(d, 0.0) * 6.0) * 0.50;
    float aura = exp(-radius * 3.2) * 0.18 * (1.0 - shatter);

    // Мягкий зазор по границам лучей, проявляется только при распаде.
    float gap = isCore ? 1.0 : smoothstep(0.0, 0.05, armFrac) * (1.0 - smoothstep(0.95, 1.0, armFrac));
    float seam = mix(1.0, gap, smoothstep(0.0, 0.35, shatter));

    float fade = 1.0 - smoothstep(0.60, 1.0, progress);
    float shardFade = 1.0 - smoothstep(0.70, 1.0, shatter) * 0.80;

    vec3 tint = mix(colorA.rgb, colorB.rgb, 0.5 + 0.5 * sin(angle * 1.3 + h * 4.0 + progress * 2.0));
    float core = 1.0 - smoothstep(0.0, 0.42, length(q));

    vec3 rgb = tint * (shape + glow + aura) + vec3(core * shape * 0.85);
    float a = clamp((shape + glow * 0.75 + aura) * alpha * fade * appear * shardFade * seam, 0.0, 1.0);
    if (a < 0.002) {
        discard;
    }

    // LIGHTNING = SRC_ALPHA/ONE: итог rgb * alpha + dst.
    fragColor = vec4(rgb, a);
}

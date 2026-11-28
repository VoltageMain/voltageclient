#version 330

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D MaskSampler;
uniform sampler2D SceneSampler;

layout(std140) uniform GlassData {
    vec4 p0; // screen.x, screen.y, time, opacity
    vec4 p1; // tint.r, tint.g, tint.b, refraction
    vec4 p2; // blur, sheen, chroma, outlineOn
    vec4 p3; // out.r, out.g, out.b, thickness
    vec4 p4; // glow, darkness, 0, 0
};

// Глубокое шелковистое 17-точечное спиральное размытие (настоящее матовое стекло)
vec3 sampleGlassBlur(vec2 uv, vec2 px, float blurPct, float chroma) {
    // Реальный видимый радиус размытия от 3 до 32 пикселей
    float radius = mix(3.0, 32.0, clamp(blurPct / 100.0, 0.0, 1.0));
    vec2 step = px * radius;
    vec2 cOff = px * (chroma * 4.0);

    vec3 acc = texture(SceneSampler, uv).rgb * 0.14;
    float totalWeight = 0.14;

    // 16 точек золотой спирали с 3 слоями охвата
    const vec2 samples[16] = vec2[16](
        vec2( 0.22,  0.10),
        vec2(-0.16,  0.22),
        vec2(-0.22, -0.14),
        vec2( 0.14, -0.24),
        
        vec2( 0.46,  0.24),
        vec2(-0.36,  0.44),
        vec2(-0.50, -0.22),
        vec2( 0.20, -0.52),
        vec2( 0.54, -0.30),
        vec2(-0.24,  0.58),
        
        vec2( 0.80,  0.36),
        vec2(-0.64,  0.68),
        vec2(-0.82, -0.30),
        vec2( 0.26, -0.88),
        vec2( 0.88, -0.46),
        vec2(-0.48,  0.90)
    );

    for (int i = 0; i < 16; i++) {
        float dist = length(samples[i]);
        float weight = exp(-dist * dist * 1.7);
        vec2 offset = samples[i] * step;

        vec2 offR = offset + cOff * dist;
        vec2 offB = offset - cOff * dist;

        float r = texture(SceneSampler, uv + offR).r;
        float g = texture(SceneSampler, uv + offset).g;
        float b = texture(SceneSampler, uv + offB).b;

        acc += vec3(r, g, b) * weight;
        totalWeight += weight;
    }

    return acc / totalWeight;
}

void main() {
    vec2 uv = texCoord;
    vec2 px = 1.0 / p0.xy;
    float time = p0.z;
    float opacity = clamp(p0.w, 0.0, 1.0);

    vec3 tint = p1.rgb;
    float refraction = clamp(p1.w, 0.0, 1.0);
    float blur = clamp(p2.x, 0.0, 100.0);
    float sheen = clamp(p2.y, 0.0, 1.0);
    float chroma = clamp(p2.z, 0.0, 1.0);
    bool outlineOn = p2.w > 0.5;
    vec3 outColor = p3.rgb;
    float thickness = clamp(p3.w, 0.0, 1.0);
    float glow = clamp(p4.x, 0.0, 2.0);
    float darkness = clamp(p4.y, 0.0, 1.0);

    float rawMask = texture(MaskSampler, uv).a;

    // Тонкий радиус обводки (1.0 - 2.8px)
    float stepPx = mix(1.0, 2.8, thickness);
    vec2 d = px * stepPx;

    // 8 сэмплов маски для тонкого чёткого контура
    float mR = texture(MaskSampler, uv + vec2( d.x,  0.0)).a;
    float mL = texture(MaskSampler, uv + vec2(-d.x,  0.0)).a;
    float mU = texture(MaskSampler, uv + vec2( 0.0,  d.y)).a;
    float mD = texture(MaskSampler, uv + vec2( 0.0, -d.y)).a;
    float m1 = texture(MaskSampler, uv + vec2( d.x,  d.y) * 0.7071).a;
    float m2 = texture(MaskSampler, uv + vec2(-d.x,  d.y) * 0.7071).a;
    float m3 = texture(MaskSampler, uv + vec2( d.x, -d.y) * 0.7071).a;
    float m4 = texture(MaskSampler, uv + vec2(-d.x, -d.y) * 0.7071).a;

    float maxNeighbor = max(max(max(mR, mL), max(mU, mD)), max(max(m1, m2), max(m3, m4)));
    float minNeighbor = min(min(min(mR, mL), min(mU, mD)), min(min(m1, m2), min(m3, m4)));

    // 1. Снаружи силуэта руки (rawMask < 0.01) -> Яркая неоновая обводка
    if (rawMask < 0.01) {
        if (!outlineOn || maxNeighbor < 0.01) {
            discard;
        }

        float edgeStrength = smoothstep(0.01, 0.85, maxNeighbor);
        float outlineAlpha = clamp(edgeStrength * max(0.6, glow), 0.0, 1.0);
        if (outlineAlpha < 0.005) {
            discard;
        }

        vec3 neonColor = outColor * (1.0 + glow * 0.4);
        fragColor = vec4(neonColor, outlineAlpha);
        return;
    }

    // 2. Внутри силуэта руки (rawMask >= 0.01) -> Глубоко размытое полупрозрачное стекло
    vec2 sampleUv = uv;
    if (refraction > 0.001) {
        sampleUv += vec2(
            sin(uv.y * 28.0 + time * 1.6),
            cos(uv.x * 28.0 + time * 1.6)
        ) * px * (refraction * 6.0);
    }

    // Получаем настоящее глубокое матовое размытие сцены за рукой
    vec3 sceneBlurred = sampleGlassBlur(sampleUv, px, blur, chroma);

    // Тонировка и затемнение стекла
    float darkFactor = mix(1.0, 0.20, darkness);
    vec3 glassBody = sceneBlurred * darkFactor;
    glassBody = mix(glassBody, glassBody * tint * 1.3 + tint * 0.15, 0.40);

    // Зеркальный блик
    if (sheen > 0.001) {
        float sweep = sin((uv.x * 2.2 - uv.y * 1.5) * 3.14159 - time * 0.8);
        float gloss = smoothstep(0.80, 0.98, sweep) * sheen;
        glassBody += vec3(gloss * 0.40);
    }

    float bodyAlpha = rawMask * mix(0.45, 0.95, opacity);

    // Яркая внутренняя кромка контура
    if (outlineOn && glow > 0.01) {
        float innerRim = clamp((1.0 - minNeighbor) * 1.5, 0.0, 1.0);
        if (innerRim > 0.01) {
            vec3 neonRim = outColor * (1.0 + glow * 0.5);
            glassBody = mix(glassBody, neonRim, innerRim * 0.85 * min(1.0, glow));
            bodyAlpha = max(bodyAlpha, innerRim * 0.95);
        }
    }

    fragColor = vec4(glassBody, clamp(bodyAlpha, 0.0, 0.98));
}

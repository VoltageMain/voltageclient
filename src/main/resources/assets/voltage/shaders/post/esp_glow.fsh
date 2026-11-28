#version 330

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};
layout(std140) uniform EspGlow {
    float OutlineWidth;
    float GlowStrength;
    float FillOpacity;
    float Pulse;
};

uniform sampler2D InSampler;
uniform sampler2D GlowSampler;

in vec2 texCoord;

out vec4 fragColor;

const float TAU = 6.28318530718;
const int OUTLINE_DIRS = 12;

float coverage(vec4 color) {
    return clamp(color.a, 0.0, 1.0);
}

void main() {
    vec4 source = texture(InSampler, texCoord);
    float mask = coverage(source);
    vec4 blurred = texture(GlowSampler, texCoord);
    float field = clamp(blurred.a, 0.0, 1.0);

    if (mask <= 0.001 && field <= 0.001) {
        fragColor = vec4(0.0);
        return;
    }

    // Цвет берём из самой картинки: внутри силуэта он свой, снаружи — из размытого поля.
    // Поэтому рядом стоящие цели светятся каждая своим цветом, заданным на сущность.
    vec3 tint = mask > 0.001 ? source.rgb : clamp(blurred.rgb / max(field, 0.001), 0.0, 1.0);

    // Контур ищем снаружи силуэта: у тонких целей вроде предметов внутренний контур
    // съел бы весь силуэт.
    vec2 oneTexel = 1.0 / InSize;
    float band = 0.0;
    vec3 bandTint = tint;

    if (OutlineWidth > 0.01) {
        for (int d = 0; d < OUTLINE_DIRS; d++) {
            float angle = TAU * (float(d) / float(OUTLINE_DIRS));
            vec4 nearby = texture(InSampler, texCoord + vec2(cos(angle), sin(angle)) * oneTexel * OutlineWidth);
            float edge = coverage(nearby) - mask;
            if (edge > band) {
                band = edge;
                bandTint = nearby.rgb;
            }
        }
    }

    float outlineAlpha = clamp(band, 0.0, 1.0);

    // Степень поджимает ореол к телу, иначе свечение расползается ровным пятном.
    float halo = pow(clamp(field - mask, 0.0, 1.0), 1.35) * GlowStrength * Pulse;
    float glowAlpha = clamp(halo, 0.0, 1.0);

    // Внутри силуэта поле падает к краю — это готовая координата глубины внутрь тела.
    float rim = clamp((1.0 - field) * 2.0, 0.0, 1.0);
    float fillAlpha = mask > 0.001
            ? clamp(FillOpacity * (0.25 + 0.75 * smoothstep(0.05, 0.95, rim)), 0.0, 1.0)
            : 0.0;

    vec3 outlineRgb = mix(bandTint, vec3(1.0), 0.35);

    float glowOver = glowAlpha * (1.0 - fillAlpha);
    float alpha = clamp(fillAlpha + glowOver + outlineAlpha, 0.0, 1.0);
    vec3 rgb = tint * fillAlpha + tint * glowOver + outlineRgb * outlineAlpha;

    fragColor = vec4(clamp(rgb / max(alpha, 0.001), 0.0, 1.0), alpha);
}

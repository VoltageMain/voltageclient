#version 330

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

#moj_import <voltage:chroma_common.glsl>

float chHash(vec3 p) {
    p = fract(p * 0.3183099 + vec3(0.11, 0.17, 0.13));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float chNoise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = chHash(i);
    float n100 = chHash(i + vec3(1.0, 0.0, 0.0));
    float n010 = chHash(i + vec3(0.0, 1.0, 0.0));
    float n110 = chHash(i + vec3(1.0, 1.0, 0.0));
    float n001 = chHash(i + vec3(0.0, 0.0, 1.0));
    float n101 = chHash(i + vec3(1.0, 0.0, 1.0));
    float n011 = chHash(i + vec3(0.0, 1.0, 1.0));
    float n111 = chHash(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
               mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y), f.z);
}

float chFbm(vec3 p, int octaves) {
    float sum = 0.0;
    float amp = 0.5;
    float norm = 0.0;
    for (int i = 0; i < octaves; i++) {
        sum += amp * chNoise(p);
        norm += amp;
        p = p * 2.07 + vec3(11.3, 7.1, 19.7);
        amp *= 0.5;
    }
    return sum / norm;
}

void main() {
    vec3 color = texture(SceneSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;

    // 1.0 — пиксель серый, 0.0 — остаётся цветным.
    float greyMask = 1.0;

    if (!chSkyDepth(depth)) {
        // Матрица без трансляции: позиция фрагмента относительно камеры.
        vec4 p = CpInvViewProjection * vec4(texCoord * 2.0 - 1.0, chNdcDepth(depth), 1.0);
        vec3 rp = p.xyz / p.w - CpPlayer.xyz;
        float radius = max(CpPlayer.w, 0.001);
        float d = length(rp);
        vec3 dir = d > 1e-4 ? rp / d : vec3(0.0, 1.0, 0.0);

        // Контур кляксы: неровный, лепестками — как у ляпнутой краски.
        float outline = chFbm(dir * 3.4 + vec3(17.0, 5.0, 31.0), 4);
        float rEdge = radius * (0.66 + 0.64 * outline);

        // Подтёки: краска стекает вниз узкими столбиками.
        float below = max(0.0, -rp.y);
        if (below > 0.0) {
            float col = chFbm(vec3(rp.x * 2.6, rp.y * 0.12, rp.z * 2.6), 3);
            rEdge += smoothstep(0.58, 0.86, col) * min(below, radius * 1.6) * 0.55;
        }

        float aa = clamp(fwidth(d), 1e-5, max(radius * 0.05, 1e-3));
        float feather = aa * 1.5 + CpParams.y * 0.05;
        float keep = smoothstep(rEdge + feather, rEdge - feather, d);

        // Разрывы по краю: часть края съедена, след от кисти неровный.
        if (keep > 0.001) {
            float rim = smoothstep(0.5, 1.0, d / max(rEdge, 1e-4));
            float erode = chFbm(dir * 7.5 + vec3(3.0, 29.0, 7.0), 3);
            keep *= mix(1.0, smoothstep(0.32, 0.6, erode), rim);
        }

        // Отдельные брызги вокруг кляксы.
        if (keep < 0.999 && d <= radius * 1.9) {
            float drop = chFbm(dir * 8.5 + vec3(41.0, 13.0, 67.0), 3);
            keep = max(keep, smoothstep(0.7, 0.76, drop));
        }

        greyMask = 1.0 - keep;
    }

    // Строго серый: только яркость, без оттенка.
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float amount = clamp(CpParams.x * greyMask, 0.0, 1.0);

    fragColor = vec4(mix(color, vec3(luma), amount), 1.0);
}

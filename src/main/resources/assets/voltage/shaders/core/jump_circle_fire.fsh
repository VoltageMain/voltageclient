#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D SceneSampler;

layout(std140) uniform JumpCircleUniforms {
    vec4 colorA;
    vec4 colorB;
    vec4 params;
    vec4 screen;
};

#define iTime      params.x
#define zoomFactor params.y
#define blurAmount params.z
#define fade       params.w

#define strength  screen.z
#define ringLocal screen.w

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.500 * vnoise(p);
    v += 0.250 * vnoise(p * 2.02 + vec2(1.2, -0.7));
    v += 0.125 * vnoise(p * 4.04 + vec2(-0.8, 1.5));
    return v;
}

void main() {
    vec2 local = (uv - 0.5) * 2.0;
    float r = length(local);
    float angle = atan(local.y, local.x);

    float quadFade = smoothstep(1.0, 0.82, r);
    float f = clamp(fade, 0.0, 1.0);
    float str = clamp(strength, 0.0, 1.0);

    if (quadFade <= 0.001 || f <= 0.001) discard;

    float ringR = max(ringLocal, 0.05);
    float rn = r / ringR;

    // Organic fiery turbulence
    vec2 fireCoords = vec2(angle * 2.5, rn * 3.5 - iTime * 3.8);
    float fn1 = fbm(fireCoords);
    float fn2 = fbm(fireCoords * 2.0 + vec2(iTime * 1.5, -iTime * 2.2));

    float flameDisplace = (fn1 * 0.65 + fn2 * 0.35 - 0.5) * 0.16 * (0.4 + 0.6 * str);
    float flameR = 1.0 + flameDisplace;
    float distToFlame = abs(rn - flameR);

    // Soft luminous fire layers (zero steps, continuous exponential decay)
    float fireCore = exp(-distToFlame * 12.0);
    float fireGlow = exp(-distToFlame * 3.5);
    float innerHeat = smoothstep(1.0, 0.0, rn) * exp(-rn * 2.5);

    vec2 px = 1.0 / screen.xy;
    vec2 sceneUv = gl_FragCoord.xy * px;
    vec2 radial = r > 1e-4 ? local / r : vec2(0.0);
    vec2 tangent = vec2(-radial.y, radial.x);

    // Shimmering turbulent heat-haze refraction
    vec2 heatDisp = (radial * (fireCore * 22.0 + fireGlow * 10.0)
                   + tangent * ((fn2 - 0.5) * 16.0 * fireGlow))
                   * px * str * (zoomFactor * 0.25 + 0.75);

    vec2 refractUv = clamp(sceneUv + heatDisp, px * 2.0, vec2(1.0) - px * 2.0);

    // Chromatic splitting through hot air
    float chromaAmt = (2.0 + 5.0 * str) * fireGlow;
    vec2 chromaOffset = radial * chromaAmt * px;

    vec3 sceneSample;
    sceneSample.r = texture(SceneSampler, clamp(refractUv + chromaOffset, px * 2.0, vec2(1.0) - px * 2.0)).r;
    sceneSample.g = texture(SceneSampler, refractUv).g;
    sceneSample.b = texture(SceneSampler, clamp(refractUv - chromaOffset, px * 2.0, vec2(1.0) - px * 2.0)).b;

    // Heat haze blur
    if (blurAmount > 0.2) {
        float bPx = blurAmount * (fireGlow * 1.5 + innerHeat * 0.8) * 0.8;
        vec3 blurred = texture(SceneSampler, clamp(refractUv + vec2(px.x, 0.0) * bPx, px * 2.0, vec2(1.0) - px * 2.0)).rgb * 0.25;
        blurred += texture(SceneSampler, clamp(refractUv - vec2(px.x, 0.0) * bPx, px * 2.0, vec2(1.0) - px * 2.0)).rgb * 0.25;
        blurred += texture(SceneSampler, clamp(refractUv + vec2(0.0, px.y) * bPx, px * 2.0, vec2(1.0) - px * 2.0)).rgb * 0.25;
        blurred += texture(SceneSampler, clamp(refractUv - vec2(0.0, px.y) * bPx, px * 2.0, vec2(1.0) - px * 2.0)).rgb * 0.25;
        sceneSample = mix(sceneSample, blurred, 0.65 * fireGlow);
    }

    float gmix = clamp(0.5 + 0.5 * sin(angle * 2.0 + iTime * 2.0), 0.0, 1.0);
    vec3 tint = mix(colorA.rgb, colorB.rgb, gmix);

    vec3 fireDeep = tint * 0.55;
    vec3 fireMid = tint * 1.25 + vec3(0.12, 0.04, 0.0);
    vec3 fireHot = mix(tint, vec3(1.0, 0.96, 0.85), 0.80);

    vec3 flameColor = mix(fireDeep, fireMid, clamp(fireGlow * 1.2, 0.0, 1.0));
    flameColor = mix(flameColor, fireHot, clamp(fireCore * 1.4, 0.0, 1.0));

    vec3 finalRgb = sceneSample + flameColor * (fireCore * 1.15 + fireGlow * 0.55 + innerHeat * 0.15) * (1.0 + 0.25 * fn2);
    float alpha = clamp((fireCore * 0.95 + fireGlow * 0.65 + innerHeat * 0.25) * f * quadFade, 0.0, 0.98);

    if (alpha <= 0.002) discard;
    finalColor = vec4(finalRgb, alpha);
}

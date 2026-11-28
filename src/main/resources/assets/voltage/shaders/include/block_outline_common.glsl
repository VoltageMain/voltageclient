float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    return fract(p * (p + p));
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p3) {
    p3 = fract(p3 * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yxz + 33.33);
    return fract((p3.xxy + p3.yxx) * p3.zyx);
}

float valueNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i);
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);
    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float warpNoise(vec3 p) {
    return valueNoise(p);
}

float fbm(vec3 p) {
    float sum = 0.0;
    float amplitude = 0.5;
    float frequency = 1.0;
    for (int i = 0; i < 4; i++) {
        sum += amplitude * valueNoise(p * frequency);
        frequency *= 2.02;
        amplitude *= 0.5;
    }
    return sum;
}

float fbm3(vec3 p) {
    float sum = valueNoise(p) * 0.5;
    sum += valueNoise(p * 2.03) * 0.25;
    return sum + valueNoise(p * 4.12) * 0.125;
}

// --- Gradient (Perlin-style) noise -----------------------------------------------------------
// valueNoise interpolates scalar lattice values, so its features sit on axis-aligned cells: once
// that is stretched across the half-res sky buffer it reads as blocky squares ("квадратики").
// gradNoise interpolates lattice *gradients* instead, giving diagonal, organic features with no
// visible grid. Added next to valueNoise (not replacing it) so Deep Space / Nebula / Plasma keep
// their exact original appearance.
float gradNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);

    vec3 g000 = hash33(i + vec3(0.0, 0.0, 0.0)) * 2.0 - 1.0;
    vec3 g100 = hash33(i + vec3(1.0, 0.0, 0.0)) * 2.0 - 1.0;
    vec3 g010 = hash33(i + vec3(0.0, 1.0, 0.0)) * 2.0 - 1.0;
    vec3 g110 = hash33(i + vec3(1.0, 1.0, 0.0)) * 2.0 - 1.0;
    vec3 g001 = hash33(i + vec3(0.0, 0.0, 1.0)) * 2.0 - 1.0;
    vec3 g101 = hash33(i + vec3(1.0, 0.0, 1.0)) * 2.0 - 1.0;
    vec3 g011 = hash33(i + vec3(0.0, 1.0, 1.0)) * 2.0 - 1.0;
    vec3 g111 = hash33(i + vec3(1.0, 1.0, 1.0)) * 2.0 - 1.0;

    float n000 = dot(g000, f - vec3(0.0, 0.0, 0.0));
    float n100 = dot(g100, f - vec3(1.0, 0.0, 0.0));
    float n010 = dot(g010, f - vec3(0.0, 1.0, 0.0));
    float n110 = dot(g110, f - vec3(1.0, 1.0, 0.0));
    float n001 = dot(g001, f - vec3(0.0, 0.0, 1.0));
    float n101 = dot(g101, f - vec3(1.0, 0.0, 1.0));
    float n011 = dot(g011, f - vec3(0.0, 1.0, 1.0));
    float n111 = dot(g111, f - vec3(1.0, 1.0, 1.0));

    float nx00 = mix(n000, n100, u.x);
    float nx10 = mix(n010, n110, u.x);
    float nx01 = mix(n001, n101, u.x);
    float nx11 = mix(n011, n111, u.x);
    return clamp(mix(mix(nx00, nx10, u.y), mix(nx01, nx11, u.y), u.z) * 0.6 + 0.5, 0.0, 1.0);
}

// Rotated fractal gradient noise. The per-octave rotation decorrelates the lattices so even the
// summed field never lines up on an axis — the key to a square-free sky.
float fbmg(vec3 p) {
    mat3 rot = mat3( 0.00,  0.80,  0.60,
                    -0.80,  0.36, -0.48,
                    -0.60, -0.48,  0.64);
    float sum = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 3; i++) {
        sum += amp * gradNoise(p);
        p = rot * p * 2.02;
        amp *= 0.5;
    }
    return sum;
}

float starGlow(vec3 direction, float scale, float density, float time) {
    // WetWorld/SSR should not inherit single-pixel sky stars as white points on
    // reflective surfaces. Keep the sky smooth and let scene geometry provide
    // all visible highlights.
    return 0.0;
    /*
    vec3 p = direction * scale;
    vec3 id = floor(p);
    vec3 fracP = p - id;
    vec3 h = hash33(id);
    if (h.x > density) {
        return 0.0;
    }

    vec3 center = 0.25 + 0.5 * h;
    vec3 starDir = fracP - center;
    float distSq = dot(starDir, starDir);
    if (distSq > 0.08) {
        return 0.0;
    }

    float distanceToStar = sqrt(distSq);
    float brightness = h.y * h.y;
    float twinkle = 0.6 + 0.4 * sin(time * 2.0 + h.z * 50.0);
    float core = smoothstep(0.06, 0.0, distanceToStar);
    float halo = exp(-distanceToStar * 10.0) * 0.4;
    return (core + halo) * (0.5 + brightness * 2.5) * twinkle;
    */
}

vec3 ditherRgb(vec2 fragCoord) {
    return vec3((hash21(fragCoord) - 0.5) / 255.0);
}


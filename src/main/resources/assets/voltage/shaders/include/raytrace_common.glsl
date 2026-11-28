layout(std140) uniform RayTraceUniforms {
    mat4 ProjMat;
    mat4 InvProjMat;
    mat4 ViewRotMat;
    mat4 InvViewRotMat;
    mat4 PrevViewRotMat;
    vec4 CamPosAndTime;
    vec4 DeltaCamAndZ;
    vec4 LightDirAndRain;
    vec4 LightColor;
    vec4 WetParams;
    vec4 ReflectParams;
    vec4 WaveParams;
    vec4 FogColorAndParams;
    vec4 MiscParams;
    vec4 BoltA;
    vec4 BoltB;
    vec4 Footprints[8];
};

bool rtIsSky(float depth) {
    return DeltaCamAndZ.w > 0.5 ? (depth <= 0.00001) : (depth >= 0.99999);
}

bool rtInScreen(vec2 coord) {
    return coord.x >= 0.001 && coord.x <= 0.999 && coord.y >= 0.001 && coord.y <= 0.999;
}

bool rtFinite(vec3 v) {
    return !(any(isnan(v)) || any(isinf(v)));
}

vec3 rtSafeNormalize(vec3 v, vec3 fallback) {
    float len = length(v);
    return len > 1.0e-6 ? v / len : fallback;
}

vec3 rtReconstructView(vec2 coord, float depth) {
    float ndcX = coord.x * 2.0 - 1.0;
    float ndcY = coord.y * 2.0 - 1.0;
    float ndcZ = DeltaCamAndZ.w > 0.5 ? depth : (depth * 2.0 - 1.0);
    vec4 view = InvProjMat * vec4(ndcX, ndcY, ndcZ, 1.0);
    return view.xyz / view.w;
}

vec2 rtProjectToUv(vec3 viewPos) {
    vec4 clip = ProjMat * vec4(viewPos, 1.0);
    if (clip.w <= 0.0001) return vec2(-1.0);
    return clip.xy / clip.w * 0.5 + 0.5;
}

float rtHash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float rtHash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

float rtNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(rtHash12(i), rtHash12(i + vec2(1.0, 0.0)), u.x),
        mix(rtHash12(i + vec2(0.0, 1.0)), rtHash12(i + vec2(1.0, 1.0)), u.x),
        u.y);
}

float rtFbm(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 3; i++) {
        v += amp * rtNoise(p);
        p = p * 2.02 + vec2(13.7, 7.3);
        amp *= 0.5;
    }
    return v;
}

float rtNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(rtHash13(i), rtHash13(i + vec3(1.0, 0.0, 0.0)), u.x),
            mix(rtHash13(i + vec3(0.0, 1.0, 0.0)), rtHash13(i + vec3(1.0, 1.0, 0.0)), u.x), u.y),
        mix(mix(rtHash13(i + vec3(0.0, 0.0, 1.0)), rtHash13(i + vec3(1.0, 0.0, 1.0)), u.x),
            mix(rtHash13(i + vec3(0.0, 1.0, 1.0)), rtHash13(i + vec3(1.0, 1.0, 1.0)), u.x), u.y),
        u.z);
}

bool rtWaterColor(vec3 c) {
    return (c.b > 0.18 && c.b > c.r * 1.25 && c.b >= c.g * 0.88)
        || (c.b > 0.28 && c.r < 0.22);
}

float rtPuddleMask(vec2 worldXZ) {
    float amount = WetParams.z;
    if (amount <= 0.005) return 0.0;
    float scale = max(WetParams.w, 0.05);
    vec2 p = worldXZ * 0.06 * scale;
    float n = rtFbm(p) * 0.82 + rtNoise(p * 5.3) * 0.18;
    float edge = mix(0.72, 0.30, clamp(amount, 0.0, 1.0));
    return smoothstep(edge, edge + 0.14, n);
}

vec2 rtWaveGrad(vec2 worldXZ, float time) {
    if (WaveParams.x <= 0.004) return vec2(0.0);
    float speed = max(WaveParams.y, 0.05);
    vec2 flow = vec2(time * 0.31, time * 0.19) * speed;
    vec2 p = worldXZ * 2.4 + flow;
    float e = 0.18;
    float c = rtFbm(p);
    float dx = rtFbm(p + vec2(e, 0.0));
    float dy = rtFbm(p + vec2(0.0, e));
    return vec2(dx - c, dy - c) / e;
}

vec2 rtRippleGrad(vec2 worldXZ, float time) {
    float intensity = WaveParams.z;
    if (intensity <= 0.005) return vec2(0.0);
    vec2 p = worldXZ * 0.85;
    vec2 cell = floor(p);
    vec2 g = vec2(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 c = cell + vec2(float(x), float(y));
            float h1 = rtHash12(c);
            float h2 = rtHash12(c + 31.71);
            float h3 = rtHash12(c + 57.31);
            vec2 center = c + vec2(h1, h2);
            float life = fract(time * 0.55 + h3);
            vec2 d = p - center;
            float dist = length(d) + 1.0e-4;
            float radius = life * 1.15;
            float front = (dist - radius) * 5.5;
            float wave = cos((dist - radius) * 21.0);
            g += (d / dist) * wave * exp(-front * front) * (1.0 - life);
        }
    }
    return g * intensity;
}

float rtFootWater(vec2 worldXZ) {
    float m = 0.0;
    for (int i = 0; i < 8; i++) {
        vec4 fp = Footprints[i];
        if (fp.w < 0.0 || fp.w > 9.0) continue;
        vec2 d = worldXZ - fp.xy;
        float cy = cos(fp.z), sy = sin(fp.z);
        float lx = dot(d, vec2(cy, sy));
        float lz = dot(d, vec2(-sy, cy));

        float hw = 0.056;
        hw = mix(hw, 0.048, smoothstep(0.02, 0.07, lz) * smoothstep(0.13, 0.07, lz));
        hw = mix(hw, 0.070, smoothstep(0.08, 0.17, lz));
        float body = (1.0 - smoothstep(hw - 0.011, hw + 0.011, abs(lx)))
                   * smoothstep(-0.014, 0.002, lz)
                   * (1.0 - smoothstep(0.224, 0.242, lz));
        float cap = length(vec2(max(abs(lx) - (hw - 0.028), 0.0), max(lz - 0.200, 0.0)));
        body *= 1.0 - smoothstep(0.024, 0.042, cap);

        float heel = (1.0 - smoothstep(0.050 - 0.010, 0.050 + 0.010, abs(lx)))
                   * smoothstep(-0.112, -0.098, lz)
                   * (1.0 - smoothstep(-0.034, -0.022, lz));

        float pad = max(body, heel);
        if (pad <= 0.002) continue;

        vec2 lug = abs(fract(vec2(lx / 0.036, lz / 0.052)) - 0.5);
        float lugMask = smoothstep(0.40, 0.26, max(lug.x, lug.y));
        float grooves = 1.0 - lugMask * 0.70;

        float rim = 0.30 + 0.70 * smoothstep(0.30, 0.85, abs(lx) / max(hw, 1.0e-3));

        float impact = 1.0 + 0.25 * (smoothstep(0.12, 0.19, lz) + smoothstep(-0.05, -0.095, -lz));

        float det = 0.82 + 0.18 * rtNoise(worldXZ * 30.0 + fp.xy * 5.0);

        float water = pad * grooves * rim * impact * det;
        float appear = smoothstep(0.0, 0.08, fp.w);
        float dry = 1.0 - smoothstep(3.0, 9.0, fp.w);
        m = max(m, clamp(water, 0.0, 1.0) * appear * dry);
    }
    return clamp(m, 0.0, 1.0);
}

vec2 rtFootprintRipple(vec2 worldXZ) {
    vec2 g = vec2(0.0);
    for (int i = 0; i < 8; i++) {
        vec4 fp = Footprints[i];
        if (fp.w < 0.0 || fp.w > 1.4) continue;
        vec2 d = worldXZ - fp.xy;
        float dist = length(d) + 1.0e-4;
        float ring = sin((dist - fp.w * 1.1) * 34.0) * exp(-dist * 9.0) * exp(-fp.w * 3.5);
        g += (d / dist) * ring;
    }
    return g;
}

float rtBoltDistance(vec2 uvA, vec2 uvB, vec2 texCoord, float seed, float timeSec) {
    vec2 dir = uvB - uvA;
    float segLen = max(length(dir), 1.0e-4);
    vec2 n = dir / segLen;
    vec2 perp = vec2(-n.y, n.x);
    float best = 1.0e3;
    for (int i = 0; i <= 18; i++) {
        float t = float(i) / 18.0;
        float wob = (rtNoise(vec2(t * 3.5, seed)) - 0.5)
                  + (rtNoise(vec2(t * 9.0, seed + 7.3)) - 0.5) * 0.35;
        vec2 p = mix(uvA, uvB, t) + perp * wob * 0.05 * (0.2 + t);
        p += perp * (rtHash12(vec2(t * 37.0, floor(timeSec * 24.0) + seed)) - 0.5) * 0.003;
        best = min(best, length(texCoord - p));
    }
    for (int b = 0; b < 2; b++) {
        float side = b == 0 ? 1.0 : -1.0;
        float bt = 0.30 + 0.35 * float(b) + fract(seed * 0.618 + float(b) * 0.377) * 0.15;
        vec2 origin = mix(uvA, uvB, bt);
        vec2 bdir = normalize(perp * side * 0.9 + n * 0.55);
        float blen = segLen * (0.16 + 0.10 * fract(seed * 3.7 + float(b) * 1.7));
        for (int i = 0; i <= 8; i++) {
            float t = float(i) / 8.0;
            float wob = rtNoise(vec2(t * 7.0, seed + 11.0 + float(b) * 3.0)) - 0.5;
            vec2 p = origin + bdir * (blen * t) + perp * wob * 0.02 * t;
            best = min(best, length(texCoord - p));
        }
    }
    return best;
}

vec3 rtWetNormal(vec3 geomNormalWorld, vec2 grad, float amp) {
    vec3 n = geomNormalWorld;
    vec3 up = abs(n.y) > 0.92 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
    vec3 t = rtSafeNormalize(cross(up, n), vec3(1.0, 0.0, 0.0));
    vec3 b = cross(n, t);
    return rtSafeNormalize(n + (t * -grad.x + b * -grad.y) * amp, n);
}

vec3 rtSurfaceNormalView(sampler2D depthTex, vec2 uv, vec3 centerView) {
    vec2 texel = 1.0 / vec2(textureSize(depthTex, 0));
    float dL = texture(depthTex, uv - vec2(texel.x, 0.0)).r;
    float dR = texture(depthTex, uv + vec2(texel.x, 0.0)).r;
    float dD = texture(depthTex, uv - vec2(0.0, texel.y)).r;
    float dU = texture(depthTex, uv + vec2(0.0, texel.y)).r;
    vec3 vL = rtReconstructView(uv - vec2(texel.x, 0.0), dL);
    vec3 vR = rtReconstructView(uv + vec2(texel.x, 0.0), dR);
    vec3 vD = rtReconstructView(uv - vec2(0.0, texel.y), dD);
    vec3 vU = rtReconstructView(uv + vec2(0.0, texel.y), dU);

    bool okL = !rtIsSky(dL) && rtFinite(vL) && dot(vL, vL) > 1.0e-12;
    bool okR = !rtIsSky(dR) && rtFinite(vR) && dot(vR, vR) > 1.0e-12;
    bool okD = !rtIsSky(dD) && rtFinite(vD) && dot(vD, vD) > 1.0e-12;
    bool okU = !rtIsSky(dU) && rtFinite(vU) && dot(vU, vU) > 1.0e-12;

    vec3 dx = vec3(0.0);
    if (okL && okR) dx = vR - vL;
    else if (okR)   dx = vR - centerView;
    else if (okL)   dx = centerView - vL;

    vec3 dy = vec3(0.0);
    if (okD && okU) dy = vU - vD;
    else if (okU)   dy = vU - centerView;
    else if (okD)   dy = centerView - vD;

    vec3 n = cross(dx, dy);
    if (!rtFinite(n) || dot(n, n) < 1.0e-12) {
        return vec3(0.0, 0.0, -1.0);
    }
    n = normalize(n);
    if (dot(n, -normalize(centerView)) < 0.0) n = -n;
    return n;
}

float rtSurfaceFlatness(sampler2D depthTex, vec2 uv, vec3 centerView, float nDotV) {
    vec2 texel = 1.0 / vec2(textureSize(depthTex, 0));
    float ref = max(length(centerView) * 0.045 / clamp(nDotV, 0.12, 1.0), 0.06);
    float bad = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 o = (i == 0) ? vec2(texel.x, 0.0) : (i == 1) ? vec2(-texel.x, 0.0)
               : (i == 2) ? vec2(0.0, texel.y) : vec2(0.0, -texel.y);
        float d = texture(depthTex, uv + o).r;
        if (rtIsSky(d)) { bad += 1.0; continue; }
        vec3 v = rtReconstructView(uv + o, d);
        if (length(v - centerView) > ref) bad += 1.0;
    }
    return clamp(1.0 - (bad - 1.0) / 3.0, 0.0, 1.0);
}

vec2 rtSurfaceWet(vec3 worldPos, vec3 geomNormalWorld, float mode, bool waterPixel, vec3 sceneColor) {
    bool foliage = sceneColor.g > sceneColor.r * 1.08
                && sceneColor.g > sceneColor.b * 1.02
                && sceneColor.g > 0.05;
    if (foliage && mode < 2.5) return vec2(0.0);

    float rain = LightDirAndRain.w;
    bool floorLike = geomNormalWorld.y > 0.5;

    float wet;
    float puddle = 0.0;
    if (mode < 0.5) {
        if (!floorLike) return vec2(0.0);
        wet = WetParams.x * (0.80 + 0.20 * rain) + rain * 0.08;
        puddle = rtPuddleMask(worldPos.xz);
        wet += puddle * 0.50;
    } else if (mode < 1.5) {
        wet = WetParams.x * (0.80 + 0.20 * rain) + rain * 0.08;
        if (floorLike) {
            puddle = rtPuddleMask(worldPos.xz);
            wet += puddle * 0.50;
        }
    } else if (mode < 2.5) {
        if (!waterPixel) return vec2(0.0);
        wet = 1.0;
    } else {
        wet = 1.0;
    }
    return vec2(clamp(wet, 0.0, 1.0), puddle);
}

float rtFresnel(float nDotV, float boost) {
    return clamp(0.55 * clamp(boost / 1.5, 0.0, 1.8), 0.0, 1.0);
}

vec3 rtSkyReflection(vec3 dirWorld) {
    vec3 fogC = FogColorAndParams.rgb;
    float up = clamp(dirWorld.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 zenith = mix(fogC, vec3(0.42, 0.52, 0.72), 0.45);
    vec3 sky = mix(fogC * 0.90, zenith, smoothstep(0.30, 0.95, up));
    float glint = pow(max(dot(dirWorld, LightDirAndRain.xyz), 0.0), 48.0);
    sky += LightColor.rgb * LightColor.a * glint * 0.90;
    return sky * mix(0.35, 1.0, clamp(LightColor.a * 1.4, 0.0, 1.0));
}

vec3 rtVolumetricFog(vec3 rayDirWorld, float sceneDist, float jitter, out float transmittanceOut) {
    transmittanceOut = 1.0;
    float density = FogColorAndParams.a * 1.3 * (1.0 + LightDirAndRain.w * 1.5);
    float maxDist = min(sceneDist, max(MiscParams.x, 30.0) * 1.6);
    if (density <= 0.001 || maxDist < 2.0) {
        return vec3(0.0);
    }

    const int STEPS = 10;
    float stepLen = maxDist / float(STEPS);
    vec3 origin = CamPosAndTime.xyz;
    float fogBase = origin.y - 3.0;

    vec2 flow = vec2(CamPosAndTime.w * 0.42, CamPosAndTime.w * 0.25);
    float phase = 0.65 + 0.85 * pow(max(dot(rayDirWorld, LightDirAndRain.xyz), 0.0), 7.0);
    float ambient = mix(0.45, 1.0, clamp(LightColor.a * 1.5, 0.0, 1.0));

    vec3 acc = vec3(0.0);
    float transmittance = 1.0;
    float t = stepLen * jitter;

    for (int i = 0; i < STEPS; i++) {
        vec3 p = origin + rayDirWorld * t;
        float wobble = (rtNoise3(p * 0.045 + vec3(flow * 0.5, CamPosAndTime.w * 0.03)) - 0.5) * 5.0;
        float heightFade = exp(-max(p.y - fogBase - wobble, 0.0) * 0.16);
        if (heightFade > 0.003) {
            float n3 = rtNoise3(p * 0.07 + vec3(flow * 0.35, CamPosAndTime.w * 0.05));
            float n2 = rtFbm(p.xz * 0.05 + flow);
            float n = n3 * 0.65 + n2 * 0.35;
            float near = smoothstep(2.0, 9.0, t);
            float d = smoothstep(0.34, 0.74, n) * heightFade * near * density * stepLen * 0.18;
            float alpha = 1.0 - exp(-d);
            vec3 lit = min(FogColorAndParams.rgb * phase * ambient, vec3(0.9));
            acc += transmittance * lit * alpha;
            transmittance *= 1.0 - alpha;
            if (transmittance < 0.03) break;
        }
        t += stepLen;
    }
    transmittanceOut = transmittance;
    return acc;
}


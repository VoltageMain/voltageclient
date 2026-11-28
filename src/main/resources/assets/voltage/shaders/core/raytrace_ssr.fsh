#version 330

// =============================================================================
//  WetWorld - Screen-Space Reflections (SSR).
//  Clear, vivid reflections of blocks, buildings, and lights on wet floors.
//  Zero dark overlay, zero dithering noise, zero ripples, foliage protection,
//  and no milky/whitish fog.
// =============================================================================

in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform RayTraceUniforms {
    mat4 ViewProjMat;    // Proj * ViewRot (camera-relative world coords)
    mat4 InvViewProjMat; // Inverse of ViewProjMat
    vec4 CamPosAndTime;  // xyz = camera pos, w = time seconds
    vec4 SunDirAndDay;   // xyz = sun dir (world, normalized), w = daylight 0..1
    vec4 Params0;        // x=Reflectivity(Глянец) y=Wetness(Влажность) z=Ripple(Рябь) w=Gloss(Блик света)
    vec4 Params1;        // x=Steps y=HitThickness z=MaxDistance w=UpOnly
    vec4 Params2;        // x=reversedZ flag(>0.5), yzw = daylight ambient sky color
    vec4 Params3;        // x=debug flag
};

uniform sampler2D SceneColorSampler; // bilinear, clamp-to-edge, LDR RGBA8
uniform sampler2D SceneDepthSampler; // point/nearest, clamp-to-edge, hardware depth

// ---- constants --------------------------------------------------------------
const int   REFINE_STEPS    = 3;
const float SURFACE_BIAS    = 0.08;
const float EDGE_FADE       = 0.06;
const float SURF_CULL_START = 22.0;
const float SURF_CULL_END   = 35.0;
const vec3  LUMA            = vec3(0.2126, 0.7152, 0.0722);

// ---- fixed-pipeline helpers -------------------------------------------------
bool rtIsSky(float depth) {
    return Params2.x > 0.5 ? (depth <= 0.00001) : (depth >= 0.99999);
}

float rtNdcZ(float depth) {
    return Params2.x > 0.5 ? depth : (depth * 2.0 - 1.0);
}

bool rtFinite(vec3 v) {
    return !(any(isnan(v)) || any(isinf(v)));
}

vec3 viewFromDepth(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, rtNdcZ(depth), 1.0);
    vec4 p = InvViewProjMat * clip;
    return p.xyz / (abs(p.w) < 1e-8 ? (p.w < 0.0 ? -1e-8 : 1e-8) : p.w);
}

float luma(vec3 c) { return dot(c, LUMA); }

vec3 clampFirefly(vec3 color, float maxLuma) {
    float y = luma(color);
    return color * min(1.0, maxLuma / max(y, 1e-5));
}

// ---- normal from depth with screen-space hardware derivatives ---------------
vec3 reconstructNormal(vec3 center, out float discontinuity) {
    vec3 ddx = dFdx(center);
    vec3 ddy = dFdy(center);
    float ldx = length(ddx);
    float ldy = length(ddy);
    float viewDist = length(center);
    float maxDelta = max(0.28, viewDist * 0.04);
    discontinuity = clamp(max(ldx, ldy) / maxDelta, 0.0, 1.0);

    vec3 n = cross(ddx, ddy);
    float len = length(n);
    if (len < 1e-7 || !rtFinite(n)) {
        discontinuity = 1.0;
        return vec3(0.0, 1.0, 0.0);
    }
    n /= len;
    return dot(n, -center) < 0.0 ? -n : n;
}

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 rippleGradient(vec2 p, float t) {
    vec2 k1 = vec2( 1.15,  0.85);
    vec2 k2 = vec2(-0.70,  1.45);
    float a2 = dot(p, k2) + t * 0.8;
    float a1 = dot(p, k1) + 1.4 * sin(a2) - t * 0.9;
    vec2 g = cos(a1) * (k1 + 1.4 * cos(a2) * k2);
    return g;
}

float edgeFade(vec2 uv) {
    vec2 f = smoothstep(vec2(0.0), vec2(EDGE_FADE), uv)
           * smoothstep(vec2(0.0), vec2(EDGE_FADE), 1.0 - uv);
    return f.x * f.y;
}

void main() {
    vec4 src = texture(SceneColorSampler, texCoord);
    float depth = texture(SceneDepthSampler, texCoord).r;

    // Early out: sky
    if (rtIsSky(depth)) { fragColor = src; return; }

    vec3 view = viewFromDepth(texCoord, depth);
    float viewDist = length(view);
    if (!rtFinite(view) || viewDist > 4000.0) { fragColor = src; return; }

    // Early out: first-person hand / held item
    if (viewDist < 0.70) { fragColor = src; return; }

    // Early out: distance cull
    if (viewDist >= SURF_CULL_END) { fragColor = src; return; }

    // Foliage protection: leaves/grass/plants are never darkened or glitched
    bool isFoliage = (src.g > src.r * 1.10 && src.g > src.b * 1.04 && src.g > 0.05);
    if (isFoliage) { fragColor = src; return; }

    float discontinuity;
    vec3 normal = reconstructNormal(view, discontinuity);

    // UpOnly: floor / horizontal surface masking (Params1.w)
    if (Params1.w > 0.5 && normal.y < 0.35) { fragColor = src; return; }

    float floorMask = smoothstep(0.35, 0.75, normal.y);
    float mask = mix(1.0, floorMask, Params1.w);
    if (mask <= 0.001) { fragColor = src; return; }

    // Edge suppression + smooth distance fade
    float edgeSuppress = 1.0 - smoothstep(0.35, 0.85, discontinuity);
    float distFade     = 1.0 - smoothstep(SURF_CULL_START, SURF_CULL_END, viewDist);

    vec3 world = CamPosAndTime.xyz + view;
    float time = CamPosAndTime.w;

    float wetVary = 0.94 + 0.06 * hash12(floor(world.xz * 1.5));
    float wet = clamp(Params0.y * mask * edgeSuppress * distFade * wetVary, 0.0, 1.0);
    if (wet <= 0.002) { fragColor = src; return; }

    // Level floor normal to true world up (0, 1, 0)
    // Completely eliminates depth reconstruction staircase noise & normal jitter!
    vec3 waterNormal = normal;
    if (normal.y > 0.35) {
        float levelFactor = smoothstep(0.35, 0.75, normal.y);
        waterNormal = normalize(mix(normal, vec3(0.0, 1.0, 0.0), levelFactor * 0.95));
    }

    // Optional gentle ripple (default = 0.0 = completely smooth mirror)
    if (Params0.z > 0.001) {
        float rDist = exp(-viewDist * 0.04);
        float rStrength = Params0.z * 0.025 * rDist * smoothstep(0.05, 0.30, wet);
        vec2 flowUv = (abs(waterNormal.y) > 0.45) ? world.xz * 0.75 : vec2(world.x + world.z, world.y) * 0.75;
        vec2 g = rippleGradient(flowUv, time);
        waterNormal = normalize(waterNormal + vec3(g.x, 0.0, g.y) * rStrength);
    }

    vec3 incident = normalize(view);
    vec3 V = -incident;
    float nDotV = clamp(dot(waterNormal, V), 0.0, 1.0);

    // Subtle dampness (clean, crisp blocks, NOT dark mud!)
    vec3 soaked = mix(src.rgb, src.rgb * 0.96, wet * 0.25);

    // --- Screen-Space Reflection Raymarching ---
    vec3 origin    = view + waterNormal * SURFACE_BIAS;
    vec3 reflected = reflect(incident, waterNormal);

    if (reflected.y < -0.02 && Params1.w > 0.5) {
        fragColor = src;
        return;
    }

    // Vulkan feeds a 4-step profile on midrange NVIDIA cards to keep queue latency bounded.
    int steps = clamp(int(Params1.x), 4, 28);
    float maxDistance = clamp(Params1.z, 15.0, 35.0);
    float stepLength  = maxDistance / float(steps);
    float thickness   = max(0.40, stepLength * 1.25);

    float travelled     = max(0.25, stepLength * 0.50);
    float prevTravelled = travelled;
    float prevBehind    = -1.0;
    bool  havePrev      = false;

    vec2  hitUv = texCoord;
    float hit   = 0.0;

    for (int i = 0; i < 28; i++) {
        if (i >= steps) break;

        vec3 marchPos = origin + reflected * travelled;
        vec4 clip = ViewProjMat * vec4(marchPos, 1.0);
        if (clip.w <= 0.001) break;

        vec2 uv = (clip.xy / clip.w) * 0.5 + 0.5;
        if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;

        float sceneDepth = texture(SceneDepthSampler, uv).r;

        // Sky: ray reached empty sky, no scene geometry hit
        if (rtIsSky(sceneDepth)) {
            break;
        }

        vec3 scenePos = viewFromDepth(uv, sceneDepth);
        if (!rtFinite(scenePos)) {
            havePrev = false;
            prevTravelled = travelled;
            travelled += stepLength;
            continue;
        }

        float marchDist = length(marchPos);
        float sceneDist = length(scenePos);
        float behind    = marchDist - sceneDist;

        // Reject source floor surface
        bool isSourceSurface = (length(scenePos - view) < 0.45) || (travelled < 0.35);

        if (!isSourceSurface && behind >= 0.0 && behind <= thickness) {
            // Binary search refinement
            float tLo = havePrev ? prevTravelled : max(0.1, travelled - stepLength);
            float tHi = travelled;
            vec2 refinedUv = uv;

            for (int r = 0; r < REFINE_STEPS; r++) {
                float tMid = (tLo + tHi) * 0.5;
                vec3 pMid = origin + reflected * tMid;
                vec4 pc = ViewProjMat * vec4(pMid, 1.0);
                if (pc.w > 0.001) {
                    vec2 pUv = clamp((pc.xy / pc.w) * 0.5 + 0.5, 0.0, 1.0);
                    float pDepth = texture(SceneDepthSampler, pUv).r;
                    if (!rtIsSky(pDepth)) {
                        float sDist = length(viewFromDepth(pUv, pDepth));
                        if (length(pMid) >= sDist) {
                            tHi = tMid;
                            refinedUv = pUv;
                        } else {
                            tLo = tMid;
                        }
                    } else {
                        tLo = tMid;
                    }
                }
            }

            hitUv = clamp(refinedUv, vec2(0.002), vec2(0.998));
            float hitDepth = texture(SceneDepthSampler, hitUv).r;
            if (!rtIsSky(hitDepth)) {
                float edge = edgeFade(hitUv);
                float distFalloff = 1.0 - smoothstep(maxDistance * 0.70, maxDistance, tHi);
                float conf = edge * distFalloff;
                if (conf > 0.03) {
                    hit = conf;
                    break;
                }
            }

            havePrev = false;
        } else {
            prevBehind = behind;
            prevTravelled = travelled;
            havePrev = !isSourceSurface;
        }

        travelled += stepLength;
    }

    // Fast 5-tap smooth blur on the sampled reflection to prevent any pixel noise/dithering
    vec3 refl = vec3(0.0);
    if (hit > 0.001) {
        vec2 tx = 1.0 / vec2(textureSize(SceneColorSampler, 0));
        float blurPx = mix(1.0, 2.2, 1.0 - Params0.w);
        vec3 s0 = texture(SceneColorSampler, hitUv).rgb;
        vec3 s1 = texture(SceneColorSampler, hitUv + vec2( tx.x, 0.0) * blurPx).rgb;
        vec3 s2 = texture(SceneColorSampler, hitUv + vec2(-tx.x, 0.0) * blurPx).rgb;
        vec3 s3 = texture(SceneColorSampler, hitUv + vec2(0.0,  tx.y) * blurPx).rgb;
        vec3 s4 = texture(SceneColorSampler, hitUv + vec2(0.0, -tx.y) * blurPx).rgb;

        vec3 neighbourMean = (s1 + s2 + s3 + s4) * 0.25;
        float fireflyCap = max(0.12, luma(neighbourMean) * 1.35 + 0.05);
        s0 = clampFirefly(s0, fireflyCap);
        s1 = clampFirefly(s1, fireflyCap);
        s2 = clampFirefly(s2, fireflyCap);
        s3 = clampFirefly(s3, fireflyCap);
        s4 = clampFirefly(s4, fireflyCap);

        refl = s0 * 0.36 + (s1 + s2 + s3 + s4) * 0.16;
    }

    // --- Fresnel and Reflection Opacity ---
    float fresnel = pow(1.0 - nDotV, 2.5);
    float reflStrength = clamp(Params0.x * (0.28 + 0.72 * fresnel), 0.0, 0.85) * wet;

    // Reflection is ONLY applied where a block is actually hit!
    // When hit == 0.0, blendAmount is EXACTLY 0.0 (no darkening, no white fog, no edge square!)
    float blendAmount = reflStrength * hit;

    // A reflection should NEVER turn the floor darker than its soaked base!
    vec3 reflectedBlock = max(refl, soaked * 0.75);

    // --- Specular Highlights (Sun & Moon Glint) ---
    float shininess = mix(80.0, 280.0, Params0.w);

    float sunUp = max(SunDirAndDay.y, 0.0);
    vec3 Hs = normalize(SunDirAndDay.xyz + V);
    float nDotHs = max(dot(waterNormal, Hs), 0.0);
    float sunSpec = pow(nDotHs, shininess) * SunDirAndDay.w * sunUp;

    float moonUp = max(-SunDirAndDay.y, 0.0);
    vec3 Hm = normalize(-SunDirAndDay.xyz + V);
    float nDotHm = max(dot(waterNormal, Hm), 0.0);
    float moonSpec = pow(nDotHm, shininess * 0.85) * (1.0 - 0.4 * SunDirAndDay.w) * moonUp;

    vec3 specLight = (vec3(1.0, 0.98, 0.92) * sunSpec * 1.0 + vec3(0.75, 0.85, 1.0) * moonSpec * 0.6);
    vec3 specular = specLight * Params0.w * wet * (1.0 - 0.8 * discontinuity);
    specular = min(specular, vec3(1.2));

    vec3 finalColor = mix(soaked, reflectedBlock, blendAmount) + specular;
    if (!rtFinite(finalColor)) finalColor = src.rgb;

    fragColor = vec4(clamp(finalColor, 0.0, 1.0), src.a);
}

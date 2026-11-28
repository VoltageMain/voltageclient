#version 330 core

in vec3 vViewPos;
in vec2 uv;
in mat4 vProjMat;
out vec4 finalColor;

uniform sampler2D SceneSampler;

layout(std140) uniform TNTBoomUniforms {
    vec4 fixedColor;
    vec4 params;
    vec4 screen;
    vec4 sphereCenter;
    vec4 worldParams;
};

#define iTime params.x
#define progress params.y
#define currentRadius params.z
#define globalAlpha params.w

vec3 sampleScene(vec2 coord, vec2 px) {
    vec3 c = texture(SceneSampler, coord).rgb * 0.40;
    c += texture(SceneSampler, coord + vec2(px.x * 0.75, 0.0)).rgb * 0.15;
    c += texture(SceneSampler, coord - vec2(px.x * 0.75, 0.0)).rgb * 0.15;
    c += texture(SceneSampler, coord + vec2(0.0, px.y * 0.75)).rgb * 0.15;
    c += texture(SceneSampler, coord - vec2(0.0, px.y * 0.75)).rgb * 0.15;
    return c;
}

void main() {
    if (globalAlpha <= 0.001 || currentRadius <= 0.001) discard;

    vec3 rayDir = normalize(vViewPos);
    vec3 center = sphereCenter.xyz;
    float R = currentRadius;
    float R2 = R * R;

    float tProj = dot(rayDir, center);
    float distSq = dot(center, center) - tProj * tProj;

    if (distSq > R2) discard;

    float camDistSq = dot(center, center);
    bool camInside = camDistSq < R2;

    float hSq = max(0.0, R2 - distSq);
    float h = sqrt(hSq);
    float tHit = camInside ? (tProj + h) : (tProj - h);
    if (tHit <= 0.0) discard;

    vec3 hitPos = rayDir * tHit;

    float shapeMode = sphereCenter.w;
    if (shapeMode < 0.5 || shapeMode > 1.5) {
        vec3 viewUp = worldParams.xyz;
        float heightRel = dot(hitPos - center, viewUp);
        if (heightRel < -0.06 * R) {
            discard;
        }
    }

    float rNorm = sqrt(max(0.0, distSq)) / max(0.001, R);
    rNorm = clamp(rNorm, 0.0, 1.0);

    float thickness = clamp(worldParams.w, 0.05, 0.50);
    float waveMin = 1.0 - thickness;

    float blastFront = 0.0;
    if (rNorm >= waveMin) {
        float f = (rNorm - waveMin) / thickness;
        blastFront = sin(f * 3.14159265) * exp((1.0 - f) * 0.85);
        blastFront = pow(max(0.0, blastFront), 0.70);
    }

    float lensThickness = sqrt(max(0.0, 1.0 - rNorm * rNorm));
    float interiorWake = lensThickness * 0.45 * (1.0 - progress * 0.5);

    float turbulence = sin(rNorm * 52.0 - iTime * 32.0) * 0.35 * blastFront
                     + cos(rNorm * 26.0 + iTime * 20.0) * 0.20 * (blastFront + interiorWake);

    float totalBlast = blastFront * 2.4 + interiorWake * 0.75 + turbulence;

    vec4 centerClip = vProjMat * vec4(center, 1.0);
    vec2 centerScreenUv = (centerClip.xy / max(0.0001, centerClip.w)) * 0.5 + 0.5;

    vec2 px = 1.0 / screen.xy;
    vec2 sceneUv = gl_FragCoord.xy * px;

    vec2 blastVector = sceneUv - centerScreenUv;
    blastVector.x *= screen.x / screen.y;
    vec2 radialDir = normalize(sceneUv - centerScreenUv + vec2(0.000001));

    float strength = clamp(screen.z, 0.0, 4.0);
    float decay = (1.0 - progress) * (1.0 - progress * 0.20);
    float dispMagnitude = totalBlast * strength * decay * 240.0;

    vec2 disp = radialDir * dispMagnitude * px;

    float chromaFlag = screen.w;
    float chromaAmount = chromaFlag * strength * blastFront * decay * 5.5;
    vec2 chromaDisp = radialDir * chromaAmount * px;

    vec2 refractUv = clamp(sceneUv - disp, px * 2.0, vec2(1.0) - px * 2.0);

    vec3 sceneColor;
    if (chromaFlag > 0.5) {
        vec2 rUv = clamp(refractUv - chromaDisp, px * 2.0, vec2(1.0) - px * 2.0);
        vec2 gUv = refractUv;
        vec2 bUv = clamp(refractUv + chromaDisp, px * 2.0, vec2(1.0) - px * 2.0);
        sceneColor.r = sampleScene(rUv, px).r;
        sceneColor.g = sampleScene(gUv, px).g;
        sceneColor.b = sampleScene(bUv, px).b;
    } else {
        sceneColor = sampleScene(refractUv, px);
    }

    float crestGlint = exp(-40.0 * pow(rNorm - (1.0 - thickness * 0.40), 2.0)) * 0.18 * decay;
    vec3 finalRgb = sceneColor + vec3(crestGlint);

    float edgeMask = 1.0 - smoothstep(0.96, 1.0, rNorm);
    float alpha = clamp(edgeMask * globalAlpha, 0.0, 1.0);

    if (alpha <= 0.002) discard;

    finalColor = vec4(finalRgb, alpha);
}


#version 330

// =============================================================================
//  3D Volumetric Fog - Raymarch Pass
//  Rockstar-Engineered Volumetric Fog Pass
// =============================================================================

in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform VolumetricFogUniforms {
    mat4 InvViewProj;
    vec3 CamPos;
    float ZZeroToOne;
    vec3 FogTint;
    float Pad0;
    vec2 Flow;
    vec2 FlowPatch;
    float Density;
    float LayerY;
    float Thickness;
    float MaxDistance;
    float Coverage;
    float TileScale;
    float StepWorld;
    float Pad1;
};

uniform sampler2D SceneDepthSampler;
uniform sampler2D NoiseSampler;

const int MAX_STEPS = 40;
const int MIN_STEPS = 6;
const float SLAB_MARGIN = 4.0;
const float OPTICAL_LIMIT = 4.0;
const float PATCH_FACTOR = 0.25;
const float SLICE_HEIGHT = 18.0;
const vec2 SLICE_OFFSET = vec2(37.0, 61.0);
const vec2 PATCH_SHEAR = vec2(0.55, -0.4);
const float DETAIL_NEAR = 26.0;
const float DETAIL_FAR = 90.0;

float densityAt(vec3 world, float detail) {
    // A volume needs a lower boundary as well. The old max(y - LayerY, 0)
    // kept full density all the way down to the bottom of the world, so a
    // horizontal view below LayerY became an effectively infinite white wall.
    float height = exp(-abs(world.y - LayerY) / max(Thickness, 0.5));
    if (height < 0.01) return 0.0;

    float slice = world.y / SLICE_HEIGHT;
    float lower = floor(slice);
    float blend = fract(slice);
    blend = blend * blend * (3.0 - 2.0 * blend);

    vec2 ground = world.xz + Flow;
    vec2 field = mix(
        texture(NoiseSampler, (ground + SLICE_OFFSET * lower) * TileScale).rg,
        texture(NoiseSampler, (ground + SLICE_OFFSET * (lower + 1.0)) * TileScale).rg,
        blend
    );

    float shape = smoothstep(Coverage, min(Coverage + 0.32, 1.0), mix(field.r, field.g, detail));
    if (shape <= 0.0) return 0.0;

    float patchNoise = texture(NoiseSampler, (world.xz + FlowPatch + PATCH_SHEAR * world.y) * (TileScale * PATCH_FACTOR)).b;
    return height * shape * (0.65 + 0.7 * patchNoise);
}

float interleavedGradient(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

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
    float farDepth = ZZeroToOne > 0.5 ? 0.0 : 1.0;
    vec3 rayDir = normalize(viewFromDepth(texCoord, farDepth));

    float depth = texture(SceneDepthSampler, texCoord).r;
    bool skyPixel = isSky(depth);
    float sceneDistance = MaxDistance;
    if (!skyPixel) {
        vec3 scenePoint = viewFromDepth(texCoord, depth);
        float reconstructedDistance = length(scenePoint);
        // A bad/transition-frame depth sample must never turn into a full-screen
        // fog wall while chunks or the framebuffer are being rebuilt.
        if (isnan(reconstructedDistance) || isinf(reconstructedDistance) || reconstructedDistance > 100000.0) {
            fragColor = vec4(0.0);
            return;
        }
        sceneDistance = min(reconstructedDistance, MaxDistance);
    }
    if (sceneDistance <= 0.05) {
        fragColor = vec4(0.0);
        return;
    }

    float slabBottom = LayerY - Thickness * SLAB_MARGIN;
    float slabTop = LayerY + Thickness * SLAB_MARGIN;
    float enter = 0.0;
    float exitAt = sceneDistance;

    // Intersect the camera ray with the finite vertical fog slab. This handles
    // cameras above, inside and below the layer symmetrically.
    if (abs(rayDir.y) > 1e-4) {
        float hit0 = (slabBottom - CamPos.y) / rayDir.y;
        float hit1 = (slabTop - CamPos.y) / rayDir.y;
        enter = max(enter, min(hit0, hit1));
        exitAt = min(exitAt, max(hit0, hit1));
    } else if (CamPos.y < slabBottom || CamPos.y > slabTop) {
        fragColor = vec4(0.0);
        return;
    }

    if (enter >= exitAt) {
        fragColor = vec4(0.0);
        return;
    }

    float span = exitAt - enter;
    int steps = clamp(int(ceil(span / max(StepWorld, 0.5))), MIN_STEPS, MAX_STEPS);
    float stepLength = span / float(steps);
    float jitter = interleavedGradient(gl_FragCoord.xy);
    float limit = OPTICAL_LIMIT / max(Density, 1e-4);

    float optical = 0.0;

    for (int i = 0; i < MAX_STEPS; i++) {
        if (i >= steps) break;

        float at = enter + (float(i) + jitter) * stepLength;
        float density = densityAt(CamPos + rayDir * at, smoothstep(DETAIL_NEAR, DETAIL_FAR, at));

        if (density > 1e-4) {
            // Keep the interaction area readable: the fullscreen pass must not
            // hide the block under the crosshair or its breaking overlay.
            float nearFade = smoothstep(1.5, 8.0, at);
            optical += density * stepLength * nearFade
                    * (1.0 - smoothstep(MaxDistance * 0.7, MaxDistance, at));
            if (optical >= limit) break;
        }
    }

    float fade = 1.0 - exp(-optical * Density);
    // Terrain remains distinguishable even at extreme UI settings; sky fog may
    // still form dense cloud banks.
    fade = min(fade, skyPixel ? 0.94 : 0.78);
    fragColor = vec4(FogTint * fade, fade);
}

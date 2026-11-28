#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;

#moj_import <voltage:block_outline_common.glsl>
#moj_import <voltage:world_sky_common.glsl>

void main() {
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;

    vec3 deepCobalt = vec3(0.035, 0.070, 0.210);
    vec3 azure      = vec3(0.145, 0.320, 0.640);
    vec3 paleCyan   = vec3(0.62, 0.80, 0.96);
    vec3 gold       = vec3(1.00, 0.80, 0.42);

    // Base night gradient; also the alpha-0 bleed colour for terrain edges (no black rims).
    vec3 base = mix(deepCobalt, azure * 0.5, clamp(direction.y * 1.2 + 0.2, 0.0, 1.0));
    if (!skyNearby(DepthSampler, uv)) {
        finalColor = vec4(base, 0.0);
        return;
    }

    float t = time * 0.04;
    vec3 p = direction * 2.2;

    // Van-Gogh swirl: warp with gradient fbm, then curl by rotating along the warp angle.
    float w1 = fbmg(p + vec3(t, -t * 0.5, 0.0));
    float w2 = fbmg(p * 1.4 + vec3(w1 * 2.2 + 4.0, t * 0.7, 1.3));
    float ang = w2 * 6.2831853;
    vec2 sw = vec2(cos(ang), sin(ang));
    vec3 q = p + vec3(sw * 1.6, w1 * 1.2);

    float v = fbmg(q * 1.6 + vec3(-t, t * 0.4, 0.3));
    float ridge = pow(clamp(1.0 - abs(v * 2.0 - 1.0), 0.0, 1.0), 2.5);
    float strokes = pow(clamp(1.0 - abs(gradNoise(q * 3.0) - 0.5) * 3.0, 0.0, 1.0), 2.0) * 0.5;

    float shade = clamp(w1 * 0.9 + v * 0.4, 0.0, 1.0);
    vec3 color = mix(deepCobalt, azure, smoothstep(0.15, 0.75, shade));
    color += vec3(0.02, 0.03, 0.06);
    float stroke = clamp(ridge * 0.60 + strokes * 0.40, 0.0, 0.80);
    color = mix(color, paleCyan, stroke);

    // Crescent moon — kept from the previous look, it reads beautifully.
    vec3 moonDir = normalize(vec3(0.52, 0.62, -0.35));
    float mAng = dot(direction, moonDir);
    float disk = smoothstep(0.99955, 0.99975, mAng);
    float bite = smoothstep(0.99960, 0.99985,
            dot(direction, normalize(moonDir + vec3(0.010, 0.012, 0.008))));
    float crescent = clamp(disk - bite * 0.92, 0.0, 1.0);
    color += gold * crescent * 2.20;
    color += mix(gold, paleCyan, 0.40) * exp((mAng - 1.0) * 26.0) * 0.55;
    color += gold * exp((mAng - 1.0) * 90.0) * 0.50;

    finalColor = vec4(color, clamp(stroke + crescent, 0.0, 1.0));
}

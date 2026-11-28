#version 330

in vec4 vColor;
in vec2 vUv;
in vec3 vNormal;
out vec4 fragColor;

void main() {
    vec2 p = vUv * 2.0 - 1.0;
    float d2 = dot(p, p);
    if (d2 > 1.0) discard;

    float phase = vColor.r;
    float pop = vColor.g;
    float visibility = vColor.b;

    if (vNormal.z < 0.0) {
        float glow = pow(max(1.0 - d2, 0.0), 2.3);
        vec3 tint = 0.72 + 0.28 * cos(6.28318 * (phase + vec3(0.0, .33, .67)));
        fragColor = vec4(tint, glow * visibility * .72);
        return;
    }

    vec3 normal = normalize(vec3(p.x, -p.y, sqrt(max(0.0, 1.0 - d2))));
    float fresnel = pow(1.0 - normal.z, 2.15);
    float bands = phase + normal.y * .16 + fresnel * .48 + normal.x * .045;
    vec3 film = .78 + .22 * cos(6.28318 * (bands + vec3(0.0, .33, .67)));

    float mainGlint = exp(-42.0 * dot(p - vec2(-.34, -.38), p - vec2(-.34, -.38)));
    float softGlint = exp(-10.0 * dot(p - vec2(-.20, -.22), p - vec2(-.20, -.22)));
    float lowerGlint = exp(-55.0 * dot(p - vec2(.42, .48), p - vec2(.42, .48)));
    vec3 rgb = film * (.75 + fresnel * .50) + vec3(mainGlint + softGlint*.28 + lowerGlint*.42);
    float shellAlpha = (.12 + fresnel * .55 + mainGlint*.75 + softGlint*.18 + lowerGlint*.35) * visibility;

    if (pop > 0.001) {
        float d = sqrt(d2);
        float ringRadius = .72 + pop * .25;
        float ring = 1.0 - smoothstep(.025, .095, abs(d - ringRadius));
        float angle = atan(p.y, p.x);
        float gaps = smoothstep(-.18, .28, sin(angle*7.0 + phase*37.0 + pop*5.0));
        float intact = 1.0 - smoothstep(0.0, .28, pop);
        shellAlpha = max(shellAlpha * intact, ring * gaps * (1.0-pop) * .72 * visibility);
        rgb += ring * .35;
    }

    if (shellAlpha < 0.006) discard;
    fragColor = vec4(rgb, clamp(shellAlpha, 0.0, .85));
}


#version 330 core

in vec2 vLocal;

uniform vec2      uSize;
uniform float     uRadius;
uniform vec4      uColor;
uniform sampler2D uBlurTex;
uniform vec2      uFbSize;

out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 hs, float r) {
    vec2 q = abs(p) - hs + vec2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec2 hs = uSize * 0.5;
    vec2 p = vLocal - hs;
    float r = clamp(uRadius, 0.0, min(hs.x, hs.y));
    float d = sdRoundBox(p, hs, r);
    float aa = max(length(vec2(dFdx(d), dFdy(d))), 1e-4);
    float mask = clamp(0.5 - d / aa, 0.0, 1.0);
    if (mask <= 0.001) discard;

    vec2 uv = gl_FragCoord.xy / uFbSize;
    vec3 blurred = texture(uBlurTex, uv).rgb;

    float opacity = clamp(uColor.a, 0.0, 1.0);
    fragColor = vec4(blurred, mask * opacity);
}


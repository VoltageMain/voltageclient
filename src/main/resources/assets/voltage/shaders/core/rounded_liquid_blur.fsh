#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vColor;
in vec2 vLocal;
flat in vec2 vShape;
in vec2 vScreenUV;

out vec4 fragColor;

uniform sampler2D Sampler0;

vec3 sdgSuperellipse(in vec2 p, in vec2 b, in float r, in float mode) {
    vec2 w = abs(p) - (b - r);
    vec2 s = vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    float g = max(w.x, w.y);
    vec2 q = max(w, 0.0);

    if (mode >= 3.0) {
        vec2 q2 = q * q;
        vec2 q4 = q2 * q2;
        float sum4 = q4.x + q4.y;
        float len4 = sqrt(sqrt(max(sum4, 1e-12)));
        float dist = (g > 0.0) ? len4 - r : g - r;
        vec2 q3 = q * q2;
        float denom = pow(max(sum4, 1e-12), 0.75);
        vec2 n4 = q3 / max(denom, 1e-6);
        vec2 n = (g > 0.0) ? n4 : ((w.x > w.y) ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
        return vec3(dist, s * n);
    } else {
        float l = length(q);
        float dist = (g > 0.0) ? l - r : g - r;
        vec2 n = (g > 0.0) ? (q / max(l, 1e-6)) : ((w.x > w.y) ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
        return vec3(dist, s * n);
    }
}

void main() {
    if (any(lessThan(vLocal, vec2(0.0))) || any(greaterThan(vLocal, vec2(1.0)))) {
        discard;
    }

    vec2 boxSize = 1.0 / fwidth(vLocal);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (vLocal - 0.5) * boxSize;
    float radius = clamp(vShape.x, 0.0, min(halfSize.x, halfSize.y));

    float shapeMode = vShape.y;
    vec3 g = sdgSuperellipse(local, halfSize, radius, shapeMode);
    float dist = g.x;
    vec2 normal = g.yz;
    float nlen = length(normal);
    if (nlen > 1e-6) normal /= nlen;

    float feather = max(fwidth(dist), 0.0001);
    float alpha = clamp(0.5 - dist / feather, 0.0, 1.0);
    if (alpha <= 0.001) {
        discard;
    }

    vec2 texSize = vec2(textureSize(Sampler0, 0));
    vec2 screenUv = vScreenUV;

    float refThickness = clamp(radius * 1.6, 12.0, 52.0);
    float refFactor = 1.42;
    float refDisp = 0.85;
    float refFresRange = clamp(radius * 1.8, 16.0, 56.0);
    float refFresHard = 0.04;
    float refFresFac = 0.90;
    float glareRange = clamp(radius * 1.6, 14.0, 50.0);
    float glareHard = 0.06;

    float nmerged = max(-dist, 0.0);
    float xR = clamp(1.0 - nmerged / max(refThickness, 1e-6), 0.0, 1.0);
    float thetaI = asin(pow(xR, 2.0));
    float thetaT = asin((1.0 / max(refFactor, 1e-6)) * sin(thetaI));
    float edgeFactor = -tan(thetaT - thetaI);
    if (nmerged >= refThickness) edgeFactor = 0.0;

    vec2 refrOffset = -normal * edgeFactor * 0.060 * vec2(texSize.y / texSize.x, 1.0);

    const float NR = 0.982;
    const float NG = 1.000;
    const float NB = 1.018;
    vec3 dispPixel;
    dispPixel.r = texture(Sampler0, clamp(screenUv + refrOffset * (1.0 - (NR - 1.0) * refDisp), vec2(0.001), vec2(0.999))).r;
    dispPixel.g = texture(Sampler0, clamp(screenUv + refrOffset * (1.0 - (NG - 1.0) * refDisp), vec2(0.001), vec2(0.999))).g;
    dispPixel.b = texture(Sampler0, clamp(screenUv + refrOffset * (1.0 - (NB - 1.0) * refDisp), vec2(0.001), vec2(0.999))).b;

    vec4 tint = vColor * ColorModulator;
    float tintA = clamp(tint.a, 0.0, 1.0);
    float transmission = mix(0.90, 0.12, tintA);
    vec3 finalColor = mix(tint.rgb, dispPixel, transmission);

    fragColor = vec4(finalColor, alpha);
}


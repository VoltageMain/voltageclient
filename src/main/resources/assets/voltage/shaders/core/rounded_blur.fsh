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

float roundedBox(vec2 p, vec2 halfSize, float radius, float mode) {
    vec2 w = abs(p) - (halfSize - radius);
    float g = max(w.x, w.y);
    vec2 q = max(w, 0.0);
    if (mode >= 3.0) {
        vec2 q2 = q * q;
        float sum4 = q2.x * q2.x + q2.y * q2.y;
        float len4 = sqrt(sqrt(max(sum4, 1e-12)));
        return (g > 0.0) ? len4 - radius : g - radius;
    }
    return (g > 0.0) ? length(q) - radius : g - radius;
}

void main() {
    if (any(lessThan(vLocal, vec2(0.0))) || any(greaterThan(vLocal, vec2(1.0)))) {
        discard;
    }

    vec2 boxSize = 1.0 / fwidth(vLocal);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (vLocal - 0.5) * boxSize;
    float radius = clamp(vShape.x, 0.0, min(halfSize.x, halfSize.y));
    float dist = roundedBox(local, halfSize, radius, vShape.y);

    float feather = max(fwidth(dist), 0.0001);
    float alpha = clamp(0.5 - dist / feather, 0.0, 1.0);
    if (alpha <= 0.001) {
        discard;
    }

    vec4 blurred = texture(Sampler0, vScreenUV);
    vec4 tint = vColor * ColorModulator;

    float tintA = clamp(tint.a, 0.0, 1.0);
    float transmission = mix(0.90, 0.12, tintA);
    vec3 finalColor = mix(tint.rgb, blurred.rgb, transmission);

    fragColor = vec4(finalColor, alpha);
}


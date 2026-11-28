#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec4 vColor;
in vec2 vLocal;
flat in vec2 vShape;

out vec4 fragColor;

float roundedBox(vec2 p, vec2 halfSize, float radius) {
    vec2 w = abs(p) - halfSize + radius;
    float g = max(w.x, w.y);
    vec2 q = max(w, 0.0);
    vec2 q2 = q * q;
    float len4 = sqrt(sqrt(max(q2.x * q2.x + q2.y * q2.y, 1e-12)));
    return (g > 0.0 ? len4 : g) - radius;
}

void main() {
    float u0, v0, u1, v1;
    if (vLocal.x > 0.5) {
        u0 = 0.625;
        v0 = 0.125;
        u1 = 0.75;
        v1 = 0.25;
    } else {
        u0 = 0.125;
        v0 = 0.125;
        u1 = 0.25;
        v1 = 0.25;
    }

    vec2 uv_norm = (vLocal - vec2(u0, v0)) / vec2(u1 - u0, v1 - v0);
    uv_norm = clamp(uv_norm, 0.0, 1.0);

    vec2 boxSize = 1.0 / fwidth(uv_norm);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (uv_norm - 0.5) * boxSize;

    float radius = clamp(vShape.x, 0.0, min(halfSize.x, halfSize.y));
    float dist = roundedBox(local, halfSize, radius);

    float alpha = smoothstep(fwidth(dist), -fwidth(dist), dist);

    vec4 texColor = texture(Sampler0, vLocal);
    vec4 color = vColor * ColorModulator * texColor;
    color.a *= alpha;

    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}


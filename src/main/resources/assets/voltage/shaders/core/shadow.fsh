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
    vec2 boxSize = 1.0 / fwidth(vLocal);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (vLocal - 0.5) * boxSize;
    float spread = max(vShape.y, 0.5);
    vec2 innerHalf = max(halfSize - spread, vec2(0.0));
    float radius = clamp(vShape.x, 0.0, min(innerHalf.x, innerHalf.y) + spread);
    float dist = roundedBox(local, innerHalf, radius);
    float alpha = 1.0 - smoothstep(-spread, spread, dist);
    vec4 color = vColor * ColorModulator;
    color.a *= alpha;
    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}


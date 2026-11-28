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

float roundedBox(vec2 p, vec2 halfSize, float radius, float mode) {
    if (mode >= 8.0) {
        vec2 q = vec2(-p.x - halfSize.x + radius, abs(p.y) - halfSize.y + radius);
        float leftCorners = min(max(q.x, q.y), 0.0) + (q.x > 0.0 && q.y > 0.0 ? sqrt(sqrt(dot(q * q, q * q))) : length(max(q, 0.0))) - radius;
        float rectangle = max(abs(p.x) - halfSize.x, abs(p.y) - halfSize.y);
        return p.x < -halfSize.x + radius && abs(p.y) > halfSize.y - radius ? leftCorners : rectangle;
    }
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
    vec2 boxSize = 1.0 / fwidth(vLocal);
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (vLocal - 0.5) * boxSize;
    float radius = clamp(vShape.x, 0.0, min(halfSize.x, halfSize.y));
    float dist = roundedBox(local, halfSize, radius, vShape.y);
    float alpha;
    if (vShape.y < 0.0) {
        float thickness = -vShape.y;
        float feather = max(fwidth(dist), 0.0001);
        float d = dist + thickness * 0.5;
        float strokeDist = abs(d) - thickness * 0.5;
        alpha = smoothstep(feather, -feather, strokeDist);
        alpha *= clamp(0.5 - dist / feather, 0.0, 1.0);
    } else {
        float feather = max(fwidth(dist), 0.0001);
        alpha = smoothstep(feather, -feather, dist);
    }
    vec4 color = vColor * ColorModulator;
    color.a *= alpha;
    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}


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
    vec2 w = abs(p) - (halfSize - radius);
    float g = max(w.x, w.y);
    vec2 q = max(w, 0.0);
    return (g > 0.0) ? length(q) - radius : g - radius;
}

void main() {
    vec2 localUV = clamp(vLocal, 0.0, 1.0);
    vec2 boxSize = 1.0 / max(fwidth(localUV), vec2(1e-6));
    vec2 halfSize = boxSize * 0.5;
    vec2 local = (localUV - 0.5) * boxSize;

    float radius = clamp(vShape.x, 0.0, min(halfSize.x, halfSize.y));
    float dist = roundedBox(local, halfSize, radius);
    float feather = max(fwidth(dist), 0.0001);
    float alpha = smoothstep(feather, -feather, dist);

    // UV2.y carries the visible fraction of the source texture (see RoundedImageElement):
    // 0 = full texture, 1..1000 = horizontal crop, 1000..2000 = vertical crop.
    float cropCode = floor(vShape.y * 16.0 + 0.5);
    vec2 uv = localUV;
    if (cropCode >= 1000.0) {
        float span = (cropCode - 1000.0) / 1000.0;
        float inset = (1.0 - span) * 0.5;
        uv.y = mix(inset, 1.0 - inset, localUV.y);
    } else if (cropCode >= 1.0) {
        float span = cropCode / 1000.0;
        float inset = (1.0 - span) * 0.5;
        uv.x = mix(inset, 1.0 - inset, localUV.x);
    }

    vec4 texColor = texture(Sampler0, clamp(uv, 0.0, 1.0));
    vec4 color = vColor * ColorModulator * texColor;
    color.a *= alpha;
    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}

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

void main() {
    vec2 p = vLocal - 0.5;
    float dist = length(p);

    vec2 boxSize = 1.0 / fwidth(vLocal);

    float startAngle = mod(vShape.x, 1000.0) - 180.0;
    float thickness = floor(vShape.x / 1000.0);

    float endAngle = vShape.y - 180.0;

    float outer = 0.5;
    float inner = 0.5 - (thickness / boxSize.x);

    float feather = fwidth(dist);
    float ringOuter = 1.0 - smoothstep(outer - feather, outer, dist);
    float ringInner = smoothstep(inner, inner + feather, dist);
    float ring = ringOuter * ringInner;

    float angleRad = atan(p.y, p.x);
    float angleDeg = degrees(angleRad);
    if (angleDeg < -90.0) {
        angleDeg += 360.0;
    }

    float featherAngle = 1.5;
    float arcStart = smoothstep(startAngle - featherAngle, startAngle + featherAngle, angleDeg);
    float arcEnd = 1.0 - smoothstep(endAngle - featherAngle, endAngle + featherAngle, angleDeg);
    float inArc = arcStart * arcEnd;

    if (endAngle - startAngle >= 359.9) {
        inArc = 1.0;
    }

    vec4 color = vColor * ColorModulator;
    color.a *= ring * inArc;

    if (color.a < 0.001) {
        discard;
    }
    fragColor = color;
}


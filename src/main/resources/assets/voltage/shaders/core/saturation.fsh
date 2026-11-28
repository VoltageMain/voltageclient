#version 330

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D InSampler;

layout(std140) uniform SaturationData {
    vec4 params;
};

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;

    float sat = params.x;
    float bright = params.y;
    float contrast = max(params.z, 0.0);
    float vib = clamp(params.w, 0.0, 1.0);

    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));

    float maxc = max(c.r, max(c.g, c.b));
    float minc = min(c.r, min(c.g, c.b));
    float chroma = maxc - minc;
    float vibMul = 1.0 + vib * (1.0 - chroma);
    float finalSat = sat * vibMul;

    c = mix(vec3(luma), c, finalSat);
    c *= bright;
    c = (c - 0.5) * contrast + 0.5;

    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}


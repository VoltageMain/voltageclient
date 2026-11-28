#version 330

in vec2 texCoord;
out vec4 fragColor;
uniform sampler2D SceneSampler;

#moj_import <voltage:colorplus_common.glsl>

vec3 bright(vec3 c) {
    float l = max(max(c.r, c.g), c.b);
    return c * smoothstep(0.58, 1.02, l);
}

void main() {
    vec2 px = CpViewport.xy * 2.0;
    vec3 c = bright(texture(SceneSampler, texCoord).rgb) * 0.18;
    c += bright(texture(SceneSampler, texCoord + vec2( 1.5, 0.0) * px).rgb) * 0.13;
    c += bright(texture(SceneSampler, texCoord + vec2(-1.5, 0.0) * px).rgb) * 0.13;
    c += bright(texture(SceneSampler, texCoord + vec2(0.0,  1.5) * px).rgb) * 0.13;
    c += bright(texture(SceneSampler, texCoord + vec2(0.0, -1.5) * px).rgb) * 0.13;
    c += bright(texture(SceneSampler, texCoord + vec2( 3.5,  3.5) * px).rgb) * 0.075;
    c += bright(texture(SceneSampler, texCoord + vec2(-3.5,  3.5) * px).rgb) * 0.075;
    c += bright(texture(SceneSampler, texCoord + vec2( 3.5, -3.5) * px).rgb) * 0.075;
    c += bright(texture(SceneSampler, texCoord + vec2(-3.5, -3.5) * px).rgb) * 0.075;
    fragColor = vec4(c, 1.0);
}

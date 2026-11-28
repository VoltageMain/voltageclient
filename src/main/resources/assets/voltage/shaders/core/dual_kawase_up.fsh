#version 330

#ifndef BLUR_OFFSET
#define BLUR_OFFSET 1.0
#endif

uniform sampler2D InSampler;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 pixel = float(BLUR_OFFSET) / vec2(textureSize(InSampler, 0));
    vec4 color = vec4(0.0);
    color += texture(InSampler, texCoord + pixel * vec2(-1.0, -1.0));
    color += texture(InSampler, texCoord + pixel * vec2( 1.0, -1.0));
    color += texture(InSampler, texCoord + pixel * vec2(-1.0,  1.0));
    color += texture(InSampler, texCoord + pixel * vec2( 1.0,  1.0));
    color += texture(InSampler, texCoord + pixel * vec2(-2.0,  0.0)) * 2.0;
    color += texture(InSampler, texCoord + pixel * vec2( 2.0,  0.0)) * 2.0;
    color += texture(InSampler, texCoord + pixel * vec2( 0.0, -2.0)) * 2.0;
    color += texture(InSampler, texCoord + pixel * vec2( 0.0,  2.0)) * 2.0;
    fragColor = color / 12.0;
}


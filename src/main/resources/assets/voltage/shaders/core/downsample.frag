#version 330 core

in vec2 vUv;

uniform sampler2D uTexture;
uniform vec2  uHalfpixel;
uniform float uOffset;

const float BLUR_STRENGTH = 1.25;

out vec4 fragColor;

void main() {
    vec2 uv = vUv;
    vec2 hp = uHalfpixel * uOffset * BLUR_STRENGTH;

    vec4 sum = texture(uTexture, uv) * 4.0;
    sum += texture(uTexture, uv - hp);
    sum += texture(uTexture, uv + hp);
    sum += texture(uTexture, uv + vec2(hp.x, -hp.y));
    sum += texture(uTexture, uv - vec2(hp.x, -hp.y));

    fragColor = sum / 8.0;
}


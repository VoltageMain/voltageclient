#version 330 core

in vec2 vUv;

uniform sampler2D uTexture;
uniform vec2  uTexelSize;
uniform vec2  uDirection;
uniform float uScale;

out vec4 fragColor;

void main() {
    float w0 = 0.227027;
    float w1 = 0.1945946;
    float w2 = 0.1216216;
    float w3 = 0.054054;
    float w4 = 0.016216;

    vec2 off = uTexelSize * uDirection * uScale;

    vec4 acc = texture(uTexture, vUv) * w0;
    acc += texture(uTexture, vUv + off * 1.0) * w1;
    acc += texture(uTexture, vUv - off * 1.0) * w1;
    acc += texture(uTexture, vUv + off * 2.0) * w2;
    acc += texture(uTexture, vUv - off * 2.0) * w2;
    acc += texture(uTexture, vUv + off * 3.0) * w3;
    acc += texture(uTexture, vUv - off * 3.0) * w3;
    acc += texture(uTexture, vUv + off * 4.0) * w4;
    acc += texture(uTexture, vUv - off * 4.0) * w4;

    fragColor = acc;
}


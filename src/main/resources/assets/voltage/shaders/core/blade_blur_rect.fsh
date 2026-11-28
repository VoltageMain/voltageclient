#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <voltage:ui_common.glsl>
#moj_import <voltage:ui_fragment.glsl>

uniform sampler2D Sampler0;

in vec2 localPos;
in vec2 screenUv;
in vec4 tintColor;
flat in vec2 halfSize;
flat in float cornerRadius;
flat in float overallAlpha;

out vec4 fragColor;

void main() {
    vec2 half_ = max(halfSize, vec2(0.5));
    float radius = clamp(cornerRadius, 0.0, min(half_.x, half_.y));
    float dist = ui_roundedBoxSdfUniform(localPos, half_, radius);

    float feather = max(fwidth(dist), 0.0001);
    float alphaMask = clamp(0.5 - dist / feather, 0.0, 1.0);
    if (alphaMask <= 0.001) {
        discard;
    }

    vec3 blurred = texture(Sampler0, clamp(screenUv, vec2(0.0), vec2(1.0))).rgb;
    vec4 tint = tintColor * ColorModulator;
    float tintA = clamp(tint.a, 0.0, 1.0);
    float transmission = mix(0.90, 0.12, tintA);
    vec3 panel = mix(tint.rgb, blurred, transmission);
    panel += vec3(ui_dither(gl_FragCoord.xy));

    float alpha = overallAlpha * alphaMask;
    if (alpha <= 0.003) {
        discard;
    }
    fragColor = vec4(panel, alpha);
}


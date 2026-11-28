#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <voltage:ui_common.glsl>
#moj_import <voltage:ui_fragment.glsl>

in vec2 localPos;
in vec4 fillColor;
flat in vec2 halfSize;
flat in vec4 cornerRadii;
flat in vec4 effectColor;
flat in float effectValue;
flat in float shadowMode;

out vec4 fragColor;

void main() {
    vec4 effect = effectColor * ColorModulator;
    vec2 half_ = max(halfSize, vec2(0.5));
    vec4 radii = ui_fitRadii(cornerRadii, half_ * 2.0);
    if (shadowMode > 0.5) {
        float dist = shadowMode > 1.5
                ? ui_circularBoxSdf(localPos, half_, radii)
                : ui_roundedBoxSdf(localPos, half_, radii);
        float alpha = effect.a * ui_gaussFalloff(dist, max(effectValue, 0.5));
        if (alpha <= 0.002) discard;
        fragColor = vec4(effect.rgb, alpha);
        return;
    }
    float dist = ui_roundedBoxSdf(localPos, half_, radii);
    float outerCoverage = ui_coverage(dist);
    float thickness = clamp(effectValue, 0.0, min(half_.x, half_.y));
    float innerCoverage = thickness > 0.0 ? ui_coverage(dist + thickness) : outerCoverage;
    if (outerCoverage <= 0.0) discard;
    vec4 fill = fillColor * ColorModulator;
    float fillAlpha = fill.a * innerCoverage;
    float borderAlpha = effect.a * max(outerCoverage - innerCoverage, 0.0);
    vec4 composed = ui_compositePremul(vec4(effect.rgb * borderAlpha, borderAlpha), vec4(fill.rgb * fillAlpha, fillAlpha));
    if (composed.a <= 0.0) discard;
    fragColor = ui_unpremultiply(composed);
}


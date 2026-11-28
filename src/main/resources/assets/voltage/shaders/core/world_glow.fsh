#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 vColor;
in vec2 vUv;

out vec4 fragColor;

void main() {
    float halo = 1.0;
    if (vUv.x > 0.001 || vUv.y > 0.001) {
        vec2 p = vUv * 2.0 - 1.0;
        float d = length(p);
        halo = pow(smoothstep(1.0, 0.0, d), 0.70);
    }
    vec4 color = vColor * ColorModulator;
    float alpha = color.a * halo;
    if (alpha < 0.002) discard;
    fragColor = vec4(color.rgb, alpha);
}



#version 330

// =============================================================================
//  3D Volumetric Fog - Composite / Upsample Pass
//  Voltage Ambience Engine
// =============================================================================

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D FogSampler;

void main() {
    vec4 fog = texture(FogSampler, texCoord);
    if (fog.a <= 0.001) {
        discard;
    }
    fragColor = fog;
}

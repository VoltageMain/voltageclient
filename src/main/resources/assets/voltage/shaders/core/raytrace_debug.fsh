#version 330

// Minimal debug shader: visualizes raw depth in the green channel.
// If this renders, pass execution + depth sampling are fine.

in vec2 texCoord;
out vec4 fragColor;

layout(std140) uniform RayTraceUniforms {
    mat4 ViewProjMat;
    mat4 InvViewProjMat;
    vec4 CamPosAndTime;
    vec4 SunDirAndDay;
    vec4 Params0;
    vec4 Params1;
    vec4 Params2;
    vec4 Params3;
};

uniform sampler2D SceneColorSampler;
uniform sampler2D SceneDepthSampler;

void main() {
    float d = texture(SceneDepthSampler, texCoord).r;
    fragColor = vec4(0.05, clamp(d, 0.0, 1.0), 0.10, 1.0);
}

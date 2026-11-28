#version 330

in vec2 texCoord;
out vec4 fragColor;
uniform sampler2D SceneSampler;
uniform sampler2D BloomSampler;
uniform sampler2D DepthSampler;

#moj_import <voltage:colorplus_common.glsl>

float luminance(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

void main() {
    vec3 color = texture(SceneSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;
    bool sky = cpSkyDepth(depth);
    vec3 ray = cpRay(texCoord);
    vec3 sun = normalize(CpSunDirection.xyz);
    float sunset = 1.0 - smoothstep(0.03, 0.43, abs(sun.y));
    float weather = 1.0 - CpWeather.y * 0.78;

    // Distance-based aerial perspective gives terrain the soft BSL horizon.
    if (!sky && CpColor.y > 0.001) {
        vec4 p = CpInvViewProjection * vec4(texCoord * 2.0 - 1.0, cpNdcDepth(depth), 1.0);
        float distanceToPixel = length(p.xyz / p.w);
        float haze = (1.0 - exp(-distanceToPixel * 0.0065 * CpColor.y)) * weather;
        vec3 hazeColor = mix(vec3(0.55, 0.67, 0.82), vec3(1.0, 0.55, 0.24), sunset * CpColor.x);
        color = mix(color, hazeColor, min(haze, 0.48));
    }

    vec3 bloom = texture(BloomSampler, texCoord).rgb;
    color += bloom * CpLight.x * (0.48 + sunset * 0.25);

    // Screen-space crepuscular rays. Depth samples make the light fan around silhouettes.
    if (CpLight.w > 0.001 && CpSunScreen.z > 0.5
            && all(greaterThan(CpSunScreen.xy, vec2(-0.15)))
            && all(lessThan(CpSunScreen.xy, vec2(1.15)))) {
        vec2 toSun = CpSunScreen.xy - texCoord;
        float radial = smoothstep(0.95, 0.04, length(toSun));
        float visibility = 0.0;
        for (int i = 1; i <= 12; ++i) {
            vec2 q = texCoord + toSun * (float(i) / 13.0);
            visibility += cpSkyDepth(texture(DepthSampler, q).r) ? 1.0 : 0.0;
        }
        visibility /= 12.0;
        float shafts = visibility * visibility * radial * CpLight.w * weather;
        color += vec3(1.0, 0.67, 0.31) * shafts * (0.055 + sunset * 0.08);
    }

    // Subtle anamorphic lens ghosts on the sun/centre axis.
    if (CpWeather.x > 0.001 && CpSunScreen.z > 0.5) {
        vec2 aspect = vec2(CpViewport.z / max(CpViewport.w, 1.0), 1.0);
        vec2 axis = (CpSunScreen.xy - 0.5);
        float f1 = exp(-dot((texCoord - (0.5 - axis * 0.42)) * aspect,
                           (texCoord - (0.5 - axis * 0.42)) * aspect) * 1150.0);
        float f2 = exp(-dot((texCoord - (0.5 - axis * 0.90)) * aspect,
                           (texCoord - (0.5 - axis * 0.90)) * aspect) * 420.0);
        color += (vec3(1.0, 0.48, 0.18) * f1 + vec3(0.25, 0.48, 0.95) * f2 * 0.45)
                 * CpWeather.x * weather * 0.18;
    }

    // Warm cinematic grade, vibrance and filmic exposure.
    float luma = luminance(color);
    color *= mix(vec3(1.0), vec3(1.085, 1.015, 0.90), CpColor.x);
    color = mix(vec3(luma), color, CpColor.z);
    color *= CpColor.w;
    color = color / (color + vec3(0.72));
    color = pow(max(color, 0.0), vec3(0.91));
    color += (cpHash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}

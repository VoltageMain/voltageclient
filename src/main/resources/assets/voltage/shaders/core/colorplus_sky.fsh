#version 330

in vec2 texCoord;
out vec4 fragColor;
uniform sampler2D DepthSampler;

#moj_import <voltage:colorplus_common.glsl>

void main() {
    if (!cpSkyDepth(texture(DepthSampler, texCoord).r)) discard;

    vec3 ray = cpRay(texCoord);
    vec3 sun = normalize(CpSunDirection.xyz);
    float mu = clamp(dot(ray, sun), -1.0, 1.0);
    float up = clamp(ray.y * 0.5 + 0.5, 0.0, 1.0);
    float horizon = pow(1.0 - abs(ray.y), 4.0);
    float sunset = 1.0 - smoothstep(0.02, 0.42, abs(sun.y));
    float daylight = smoothstep(-0.13, 0.09, sun.y);
    float warmth = CpColor.x;
    float rainFade = 1.0 - CpWeather.y * 0.72;

    vec3 zenith = mix(vec3(0.12, 0.28, 0.57), vec3(0.34, 0.49, 0.72), 1.0 - warmth);
    vec3 horizonDay = mix(vec3(0.91, 0.50, 0.24), vec3(0.70, 0.79, 0.91), 1.0 - sunset * warmth);
    vec3 night = vec3(0.018, 0.027, 0.070);
    vec3 sky = mix(horizonDay, zenith, smoothstep(0.0, 0.72, up));
    sky += vec3(1.00, 0.28, 0.055) * horizon * sunset * warmth * 0.33;
    sky = mix(night, sky, daylight) * mix(0.68, 1.0, rainFade);

    float angularRadius = mix(0.99993, 0.9980, clamp(CpLight.y / 2.5, 0.0, 1.0));
    float disk = smoothstep(angularRadius - 0.0007, angularRadius, mu) * daylight * rainFade;
    float halo = pow(max(mu, 0.0), mix(220.0, 34.0, clamp(CpLight.z / 2.0, 0.0, 1.0)));
    float wideHalo = pow(max(mu, 0.0), 7.0) * sunset;
    sky += vec3(1.0, 0.64, 0.25) * wideHalo * CpLight.z * 0.32 * rainFade;
    sky += vec3(1.0, 0.86, 0.59) * halo * CpLight.z * 1.6 * rainFade;
    sky += vec3(1.0, 0.96, 0.84) * disk * (2.8 + CpLight.z * 2.1);

    sky += (cpHash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
}

layout(std140) uniform ChromaData {
    mat4 CpInvViewProjection;
    vec4 CpPlayer;    // xyz — игрок относительно камеры, w — радиус цветной зоны (блоки)
    vec4 CpParams;    // x — сила обесцвечивания, y — мягкость границы, z — zZeroToOne
    vec4 CpViewport;  // xy — 1/размер кадра, zw — размер кадра
};

bool chSkyDepth(float depth) {
    return CpParams.z > 0.5 ? depth <= 0.001 : depth >= 0.999;
}

float chNdcDepth(float depth) {
    return CpParams.z > 0.5 ? depth : depth * 2.0 - 1.0;
}

#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// Первый проход: из буфера обводки достаём покрытие силуэта и его цвет.
//
// Альфа здесь единственный надёжный признак: буфер очищен в ноль, а силуэт сущности
// закрашивается непрозрачно. Цвет выводим домноженным на покрытие, чтобы размытие работало
// одинаково и по альфе, и по цвету, а в сборке цвет можно было вернуть делением.
void main() {
    vec4 source = texture(InSampler, texCoord);
    float mask = clamp(source.a, 0.0, 1.0);
    fragColor = vec4(source.rgb * mask, mask);
}

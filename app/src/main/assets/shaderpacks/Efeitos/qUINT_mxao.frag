#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
//@name qUINT mxao (aproximado)
// Oclusão de ambiente de verdade também depende do buffer de profundidade. Esta versão escurece pixels
// que são bem mais escuros que a média dos vizinhos (frestas, cantos, sombras de contato), o que dá um
// efeito parecido de "ambient occlusion" sem geometria real.
uniform float Forca; //@param Forca 0.0 1.5 0.5 f "Força"
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void main() {
    vec2 texel = 1.0 / uResolution;
    vec3 c = texture(uSceneTex, vTexCoord).rgb;
    float lC = luma(c);
    float avg = 0.0;
    avg += luma(texture(uSceneTex, vTexCoord + vec2(texel.x * 2.0, 0.0)).rgb);
    avg += luma(texture(uSceneTex, vTexCoord - vec2(texel.x * 2.0, 0.0)).rgb);
    avg += luma(texture(uSceneTex, vTexCoord + vec2(0.0, texel.y * 2.0)).rgb);
    avg += luma(texture(uSceneTex, vTexCoord - vec2(0.0, texel.y * 2.0)).rgb);
    avg *= 0.25;
    float occ = clamp(avg - lC, 0.0, 1.0);
    vec3 outc = c * (1.0 - occ * Forca);
    fragColor = vec4(clamp(outc, 0.0, 1.0), 1.0);
}

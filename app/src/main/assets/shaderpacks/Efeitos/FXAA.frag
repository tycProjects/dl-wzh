#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
//@name FXAA
// Antisserrilhado por pós-processamento: suaviza bordas detectando contraste de luminância entre pixels
// vizinhos (ideia geral do FXAA), sem precisar reprocessar a geometria do jogo.
uniform float Forca; //@param Forca 0.0 1.0 0.85 f "Força"
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void main() {
    vec2 texel = 1.0 / uResolution;
    vec3 colC = texture(uSceneTex, vTexCoord).rgb;
    float lC = luma(colC);
    float lN = luma(texture(uSceneTex, vTexCoord + vec2(0.0,  texel.y)).rgb);
    float lS = luma(texture(uSceneTex, vTexCoord + vec2(0.0, -texel.y)).rgb);
    float lE = luma(texture(uSceneTex, vTexCoord + vec2( texel.x, 0.0)).rgb);
    float lW = luma(texture(uSceneTex, vTexCoord + vec2(-texel.x, 0.0)).rgb);
    float lMin = min(lC, min(min(lN, lS), min(lE, lW)));
    float lMax = max(lC, max(max(lN, lS), max(lE, lW)));
    float range = lMax - lMin;
    if (range < 0.04) { fragColor = vec4(colC, 1.0); return; }

    vec2 dir = vec2(-((lN + lS) - 2.0 * lC), (lE + lW) - 2.0 * lC);
    float dirLen = max(abs(dir.x), abs(dir.y));
    dir = clamp(dir / max(dirLen, 1e-4), -2.0, 2.0) * texel;

    vec3 avg2 = 0.5 * (texture(uSceneTex, vTexCoord + dir * (1.0/3.0 - 0.5)).rgb +
                        texture(uSceneTex, vTexCoord + dir * (2.0/3.0 - 0.5)).rgb);
    vec3 avg4 = avg2 * 0.5 + 0.25 * (texture(uSceneTex, vTexCoord + dir * -0.5).rgb +
                                      texture(uSceneTex, vTexCoord + dir *  0.5).rgb);
    float lAvg4 = luma(avg4);
    vec3 result = (lAvg4 < lMin || lAvg4 > lMax) ? avg2 : avg4;
    fragColor = vec4(mix(colC, result, Forca), 1.0);
}

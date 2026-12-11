#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
//@name SMAA (aproximado)
// Aproximação de SMAA num só passe, sem as texturas de busca/área do algoritmo original (essas texturas
// não vêm com o app). Detecta bordas horizontais/verticais nos vizinhos próximos e mistura ao longo da
// direção da borda. Resultado parecido, não é o SMAA de verdade.
uniform float Forca; //@param Forca 0.0 1.0 0.85 f "Força"
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void main() {
    vec2 texel = 1.0 / uResolution;
    vec3 colC = texture(uSceneTex, vTexCoord).rgb;
    float lC = luma(colC);

    float edgeH = abs(lC - luma(texture(uSceneTex, vTexCoord + vec2(texel.x, 0.0)).rgb)) +
                  abs(lC - luma(texture(uSceneTex, vTexCoord - vec2(texel.x, 0.0)).rgb));
    float edgeV = abs(lC - luma(texture(uSceneTex, vTexCoord + vec2(0.0, texel.y)).rgb)) +
                  abs(lC - luma(texture(uSceneTex, vTexCoord - vec2(0.0, texel.y)).rgb));
    float edge = max(edgeH, edgeV);
    if (edge < 0.05) { fragColor = vec4(colC, 1.0); return; }

    vec3 sum = colC;
    float w = 1.0;
    for (int i = 1; i <= 2; i++) {
        float fi = float(i);
        if (edgeH > edgeV) {
            sum += texture(uSceneTex, vTexCoord + vec2(texel.x * fi, 0.0)).rgb;
            sum += texture(uSceneTex, vTexCoord - vec2(texel.x * fi, 0.0)).rgb;
        } else {
            sum += texture(uSceneTex, vTexCoord + vec2(0.0, texel.y * fi)).rgb;
            sum += texture(uSceneTex, vTexCoord - vec2(0.0, texel.y * fi)).rgb;
        }
        w += 2.0;
    }
    vec3 smoothed = sum / w;
    fragColor = vec4(mix(colC, smoothed, Forca), 1.0);
}

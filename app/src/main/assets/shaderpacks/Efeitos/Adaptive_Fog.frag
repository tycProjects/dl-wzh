#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
//@name Adaptive Fog
// Sem acesso ao buffer de profundidade real do Roblox (um pós-processamento por fora do jogo não tem
// isso), a "distância" usada aqui é só uma estimativa pela posição vertical na tela: perto do horizonte
// (ajustável) entra mais névoa. Funciona bem em cenas abertas; menos em interiores ou câmeras muito altas.
uniform float Forca; //@param Forca 0.0 1.0 0.3 f "Força"
uniform float Horizonte; //@param Horizonte 0.1 0.9 0.55 f "Altura do horizonte"
uniform float CorQuente; //@param CorQuente -1.0 1.0 0.0 f "Névoa fria/quente"
void main() {
    vec3 c = texture(uSceneTex, vTexCoord).rgb;
    float dist = clamp((Horizonte - vTexCoord.y) / max(Horizonte, 0.001), 0.0, 1.0);
    dist = dist * dist;                                   // acumula mais rápido perto do horizonte
    vec3 corNevoa = vec3(0.80 + CorQuente * 0.06, 0.83, 0.90 - CorQuente * 0.08);
    vec3 outc = mix(c, corNevoa, dist * Forca);
    fragColor = vec4(clamp(outc, 0.0, 1.0), 1.0);
}

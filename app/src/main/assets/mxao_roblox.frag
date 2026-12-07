#version 300 es
precision highp float;

// =============================================================================
// VMshader v23 - qUINT_mxao (versao propria) em PASSE SEPARADO, meia resolucao, baseado no
// LAYOUT do Roblox (mapa de profundidade de depth_roblox.frag).
//
// A v22 comparava a luminancia da vizinhanca com a do pixel: isso sujava textura de chao, texto e
// botoes (granulado e manchas pretas). Agora a oclusao vem so da geometria do layout:
//   - CHAO: sombra de contato na base de quem esta em pe nele. Procura (para cima e para os lados,
//     com alcance que encolhe com a distancia) pixels marcados como objeto cuja profundidade e
//     compativel com a do chao ali (o objeto "pisa" naquele ponto).
//   - PERSONAGEM: escurece suavemente perto dos pes (chao embaixo).
//   - Mancha suave (gaussiana) sob os pes do personagem.
//   - Ceu, horizonte e interface nao recebem nada. Sem ruido por pixel: amostras fixas.
// Saida: R = escurecimento / 0.4 (o passe final multiplica a cor por 1 - R * 0.4).
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uDepthTex;      // R = profundidade, G = peso do personagem, A = objeto/ceu/personagem
uniform vec2 uResolution;
uniform float uMxaoStrength;
uniform float uMxaoRadius;        // multiplicador do raio (1.0 = padrao)
uniform float uQuality;           // 1.0 = Full, 0.75 = half, 0.5 = low

const float GROUND_END = 0.4664;

vec4 D(vec2 uv) { return texture(uDepthTex, clamp(uv, vec2(0.002), vec2(0.998))); }

// 1 se o amostra s e um objeto em pe no chao com profundidade dG (e nao o horizonte)
float standsHere(vec4 s, float sy, float dG) {
    float isObj = smoothstep(0.40, 0.70, s.a);
    float compat = 1.0 - smoothstep(0.05, 0.18, abs(s.r - dG));
    float notHorizon = 1.0 - smoothstep(GROUND_END - 0.012, GROUND_END - 0.002, sy);
    return isObj * compat * notHorizon;
}

void main() {
    vec2 uv = vTexCoord;
    float asp = uResolution.x / max(uResolution.y, 1.0);
    float strength = clamp(uMxaoStrength, 0.0, 2.0);
    float R = clamp(uMxaoRadius, 0.3, 3.0);
    int n = uQuality >= 0.90 ? 6 : (uQuality >= 0.62 ? 4 : 3);

    vec4 d0 = D(uv);
    float shade = 0.0;

    if (d0.a < 0.5) {
        // ---- CHAO: sombra de contato na base dos objetos ----
        float dG = d0.r;
        float r = clamp(0.045 * (0.10 / max(dG, 0.10)), 0.008, 0.075) * R;
        float acc = 0.0;
        float wsum = 0.0;
        for (int j = 1; j <= 6; j++) {
            if (j > n) break;
            float f = float(j) / float(n);
            float w = (1.0 - f) * (1.0 - f) + 0.05;
            float rf = r * f;
            vec2 sx = vec2(rf / asp, 0.0);
            vec2 sy = vec2(0.0, rf);
            float o = standsHere(D(uv + sy), uv.y + rf, dG)
                    + 0.7 * standsHere(D(uv + sy * 0.7 + sx * 0.7), uv.y + rf * 0.7, dG)
                    + 0.7 * standsHere(D(uv + sy * 0.7 - sx * 0.7), uv.y + rf * 0.7, dG)
                    + 0.5 * standsHere(D(uv + sx), uv.y, dG)
                    + 0.5 * standsHere(D(uv - sx), uv.y, dG);
            acc += o * w;
            wsum += w * 3.4;
        }
        float ao = clamp(acc / max(wsum, 0.001), 0.0, 1.0);
        shade = ao * 0.60;                                   // 0..0.6 antes de multiplicar pela forca
    } else if (d0.g > 0.3) {
        // ---- PERSONAGEM: escurece perto dos pes ----
        float rr = 0.035 * R;
        float base = 0.0;
        for (int j = 1; j <= 4; j++) {
            float f = float(j) / 4.0;
            vec4 s = D(uv - vec2(0.0, rr * f));
            base += (1.0 - smoothstep(0.40, 0.70, s.a)) * (1.0 - f) * 0.5;
        }
        shade = clamp(base, 0.0, 0.5) * 0.45;
    }

    // mancha suave sob os pes do personagem (centro e tamanho medidos na imagem de referencia)
    vec2 cp = vec2((uv.x - 0.499) * asp / 0.16, (uv.y - 0.150) / 0.045);
    float blob = exp(-dot(cp, cp) * 1.8) * (1.0 - d0.g) * 0.30;

    float total = clamp((shade + blob) * strength, 0.0, 0.4);
    fragColor = vec4(total / 0.4, 0.0, 0.0, 1.0);
}

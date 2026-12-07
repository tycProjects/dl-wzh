#version 300 es
precision highp float;

// =============================================================================
// VMshader v23 - MAPA DE PROFUNDIDADE (passe proprio, meia resolucao).
// Um overlay nao tem o depth buffer do Roblox, entao a profundidade e calculada pela imagem:
//   - chao: perspectiva medida na captura de referencia (d = K / (y0 - y)). Funcao so de y,
//     entao e ESTAVEL (v23: tirei a "pista de textura", que piscava a cada quadro).
//   - ceu: 1.0 (detectado pela cor)
//   - personagem: profundidade fixa no centro. v23: a caixa fixa agora e refinada pela cor: dentro
//     da caixa, o que tem a cor do chao ao lado (mesma linha) conta como CHAO e recebe reflexo.
//   - objetos/arvores: procura a BASE do objeto descendo pela coluna ate a primeira borda forte
//     (v23: transicao suave em vez de corte seco).
// Saida: R = profundidade (0 perto, 1 longe) | G = peso do personagem | A = 1 se for objeto/ceu/personagem, 0 se chao.
// Convencao: vTexCoord.y = 0 na base da tela.
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform vec2 uResolution;

const float DEPTH_VANISH   = 0.4953;
const float DEPTH_K        = 0.0289;
const float GROUND_END     = 0.4664;
const float OBJ_DEPTH_FAR  = 0.43;
const float OBJ_DEPTH_NEAR = 0.125;
const float CHAR_DEPTH     = 0.082;

vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }
float luma601(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float groundDepth(float y) {
    float dy = DEPTH_VANISH - y;
    return dy <= DEPTH_K ? 1.0 : DEPTH_K / dy;
}

// Silhueta do personagem (3a pessoa, centralizado): cabeca + corpo, em unidades de altura.
float charShape(vec2 uv, float halfW, float headR) {
    float asp = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = vec2((uv.x - 0.5) * asp, uv.y);
    float head = length(p - vec2(-0.005 * asp, 0.513)) - headR;
    vec2 q = abs(p - vec2(0.012 * asp, 0.310)) - (vec2(halfW, 0.145) - 0.035);
    float body = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.035;
    return 1.0 - smoothstep(-0.004, 0.012, min(head, body));
}

// Nucleo que e SEMPRE personagem: cabeca + tronco (parte de cima do corpo).
float charCore(vec2 uv) {
    float asp = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = vec2((uv.x - 0.5) * asp, uv.y);
    float head = length(p - vec2(-0.005 * asp, 0.513)) - 0.050;
    vec2 q = abs(p - vec2(0.012 * asp, 0.395)) - (vec2(0.060, 0.065) - 0.030);
    float torso = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.030;
    return 1.0 - smoothstep(-0.004, 0.012, min(head, torso));
}

// Personagem: nucleo fixo (cabeca + tronco) + resto da caixa refinado pela cor.
// Dentro da caixa, o pixel que tem a cor do chao do lado de fora (mesma linha) e CHAO: recebe
// reflexo e nao e tratado como objeto. Assim nao sobra um "buraco" sem reflexo atras/ao lado do
// personagem (pernas, entre os pes, ao lado dos bracos).
float charMask(vec2 uv, vec3 c) {
    float prior = charShape(uv, 0.105, 0.058);
    if (prior < 0.01) return 0.0;
    float asp = uResolution.x / max(uResolution.y, 1.0);
    float off = 0.150 / asp;
    vec3 dL = abs(c - T(vec2(clamp(0.512 - off, 0.01, 0.99), uv.y)));
    vec3 dR = abs(c - T(vec2(clamp(0.512 + off, 0.01, 0.99), uv.y)));
    float diff = min(max(dL.r, max(dL.g, dL.b)), max(dR.r, max(dR.g, dR.b)));
    float notFloor = smoothstep(0.05, 0.12, diff);
    return clamp(max(charCore(uv), prior * notFloor), 0.0, 1.0);
}

float skyRaw(vec3 c) {
    float l = luma601(c);
    float blue = smoothstep(0.0, 0.06, c.b - c.r) * smoothstep(-0.02, 0.05, c.b - c.g * 0.9)
               * smoothstep(0.12, 0.35, l);
    float spread = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    float cloud = smoothstep(0.78, 0.92, l) * (1.0 - smoothstep(0.08, 0.20, spread));
    return max(blue, cloud);
}

// Profundidade de um objeto acima do chao: acha a base descendo pela coluna.
float objectDepth(vec2 uv, vec3 c) {
    float dModel = mix(OBJ_DEPTH_FAR, OBJ_DEPTH_NEAR, smoothstep(0.58, 0.78, uv.y));
    const float OFFS[9] = float[9](0.015, 0.035, 0.065, 0.105, 0.155, 0.215, 0.285, 0.365, 0.455);
    float res = dModel;
    float done = 0.0;
    vec3 prev = c;
    for (int i = 0; i < 9; i++) {
        float ys = uv.y - OFFS[i];
        if (ys < 0.04) break;
        vec3 s = T(vec2(uv.x, ys));
        float isSky = step(0.5, skyRaw(s));                 // ceu entre galhos nao e base
        vec3 dv = s - prev;
        float e = max(abs(dv.r), max(abs(dv.g), abs(dv.b)));
        float hit = (1.0 - done) * (1.0 - isSky) * smoothstep(0.20, 0.34, e);
        float db = clamp(groundDepth(ys), OBJ_DEPTH_NEAR, OBJ_DEPTH_FAR);
        res = mix(res, mix(dModel, db, 0.8), hit);
        done = max(done, hit);
        prev = s;
    }
    return res;
}

void main() {
    vec2 uv = vTexCoord;
    vec3 c = T(uv);

    float above = smoothstep(GROUND_END - 0.01, GROUND_END + 0.01, uv.y);
    float g = groundDepth(uv.y);
    float sky = skyRaw(c) * smoothstep(GROUND_END - 0.02, GROUND_END + 0.05, uv.y);
    float dObj = mix(objectDepth(uv, c), 1.0, sky);
    float d = mix(g, dObj, above);

    float ch = charMask(uv, c);
    d = mix(d, CHAR_DEPTH, ch);
    float occ = max(above, ch);

    fragColor = vec4(clamp(d, 0.0, 1.0), ch, 0.0, occ);
}

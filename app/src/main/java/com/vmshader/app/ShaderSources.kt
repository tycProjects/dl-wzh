package com.vmshader.app

/** Cópias embutidas de shaders/*.frag (usadas se o asset não for encontrado). */
object ShaderSources {
    const val FRAG_MAIN = """#version 300 es
precision highp float;

// =============================================================================
// VMshader v10 - efeitos do PrismShade (passe unico, GLSL ES 3.0).
//
// PORTES FIEIS (mesmos calculos e valores padrao dos .fx do PrismShade):
//   FXAA         NVIDIA FXAA 3.11 (Timothy Lottes), qualidade preset 15, via SweetFX/FXAA.fx
//                COPYRIGHT (C) 2010, 2011 NVIDIA CORPORATION. Software fornecido "AS IS".
//   vibrance     Vibrance - CeeJay.dk (SweetFX)
//   AdaptiveFog  Adaptive Fog - Otis / Infuse Project (OtisFX), bloom por CeeJay.dk
//
// VERSOES PROPRIAS (nao copiadas):
//   qUINT_ssr / qUINT_mxao  (originais: "todos os direitos reservados", Pascal Gilcher)
//   SMAA                    (SMAA real usa 3 passes + texturas; aqui 1 passe, "lite")
//
// PROFUNDIDADE (v18): o PrismShade original le o depth buffer do jogo; um overlay nao tem.
//   Com uHasDepth = 0 a profundidade vem de um MODELO DE LAYOUT calibrado pela captura de
//   referencia (normal | profundidade, 1915x1079): chao em perspectiva, objetos acima do
//   chao, ceu = 1.0 e o personagem no centro. Esse mesmo mapa alimenta:
//     - AdaptiveFog : neblina pela distancia
//     - qUINT_mxao  : raio projetado, fade por distancia, oclusao por profundidade
//     - qUINT_ssr   : raio que sobe pela tela comparando a profundidade do raio com a da cena
//
// Convencao deste projeto: vTexCoord.y = 0 na BASE da tela (chao = y baixo).
// uSceneTex precisa de filtro LINEAR e CLAMP_TO_EDGE.
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uDepthTex;      // opcional: 0 = perto, 1 = longe
uniform float uHasDepth;          // 1 se uDepthTex for valido
uniform vec2 uResolution;         // tamanho de uSceneTex em pixels
uniform float uTime;

// 1.0 = Full (100%), 0.75 = half, 0.5 = low
uniform float uResolutionScale;

uniform bool uEnableSSR;
uniform bool uEnableMXAO;
uniform bool uEnableVibrance;
uniform bool uEnableAdaptiveFog;
uniform bool uEnableFXAA;
uniform bool uEnableSMAA;
uniform bool uEnableBloom;
uniform bool uEnableSharpen;
uniform bool uEnableColorGrading;
uniform bool uEnableTonemap;
uniform bool uEnableVignette;
uniform bool uEnableClarity;
uniform bool uEnableAmbientLight;

uniform float uBrightness;
uniform float uContrast;
uniform float uSaturation;
uniform float uWarmth;
uniform float uSsrStrength;
uniform float uMxaoStrength;
uniform float uMxaoRadius;        // multiplicador do raio (1.0 = padrao)
uniform float uSsrReach;          // alcance do raio do reflexo (fracao da altura)
uniform float uVibranceStrength;  // 1.0 = padrao do PrismShade (Vibrance 0.15)
uniform float uFogStrength;       // 1.0 = padrao do PrismShade
uniform float uOverlayAlpha;      // alpha da janela do overlay (1.0 = sem compensacao)
uniform sampler2D uHorizonTex;    // 1x1: horizonte estimado a cada quadro (ver horizon_estimate.frag)
uniform float uHorizonOn;         // 1 se uHorizonTex for valido
uniform float uOptimized;         // 1 = modo otimizacao (menos passos nos efeitos)

// ---- valores padrao originais ----
const float FXAA_SUBPIX = 0.25;
const float FXAA_EDGE_THRESHOLD = 0.125;
const float FXAA_EDGE_THRESHOLD_MIN = 0.0;
const float VIBRANCE_DEFAULT = 0.15;
const vec3  VIBRANCE_RGB = vec3(1.0, 1.0, 1.0);
const vec3  FOG_COLOR = vec3(0.9, 0.9, 0.9);
const float FOG_MAX = 0.8;
const float FOG_CURVE = 1.5;
const float FOG_START = 0.05;
const float BLOOM_THRESHOLD = 10.25;
const float BLOOM_POWER = 10.0;
const float BLOOM_WIDTH = 0.2;

// ---- calibracao pela captura de referencia (y com origem na BASE da tela) ----
// profundidade do chao medida na imagem: d = K / (y0 - y)  (linear, 0 = camera, 1 = distancia maxima)
const float DEPTH_K        = 0.0289;  // K = 31.2 px / 1079
// Horizonte DINAMICO: sem horizon_estimate usa os valores medidos na imagem de referencia;
// com ele, a linha de fuga acompanha a inclinacao da camera (gVanish = gGroundEnd + K).
float gGroundEnd = 0.4664;          // y0 - K: acima disso o chao ja saturou em 1.0
float gVanish    = 0.4953;          // linha de fuga do chao (y0 = 544.6 px de 1079)
const float OBJ_DEPTH_FAR  = 0.43;    // objetos acima do chao perto do horizonte (arvores longe)
const float OBJ_DEPTH_NEAR = 0.125;   // objetos que chegam ao topo da tela (arvores perto)
const float CHAR_DEPTH     = 0.082;   // profundidade do personagem (mediana medida)
const float FOCAL_Y        = 0.714;   // distancia focal em alturas de tela (FOV vertical ~70 graus)

vec2 texelSize() { return 1.0 / max(uResolution, vec2(1.0)); }
vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }
float luma601(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float fastHash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

// Profundidade do chao em perspectiva (medida na imagem de referencia).
float groundDepth(float y) {
    float dy = gVanish - y;
    return dy <= DEPTH_K ? 1.0 : DEPTH_K / dy;
}

// Silhueta do personagem (camera em 3a pessoa, centralizado): cabeca + corpo, em unidades de altura.
float characterMask(vec2 uv) {
    float asp = uResolution.x / max(uResolution.y, 1.0);
    vec2 p = vec2((uv.x - 0.5) * asp, uv.y);
    float head = length(p - vec2(-0.005 * asp, 0.513)) - 0.058;
    vec2 q = abs(p - vec2(0.012 * asp, 0.310)) - (vec2(0.105, 0.145) - 0.035);
    float body = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.035;
    return 1.0 - smoothstep(-0.004, 0.012, min(head, body));
}

// Ceu: azulado ou nuvem branca e sem saturacao, so acima da linha onde o chao termina.
float skyness(vec3 c, float y) {
    float l = luma601(c);
    float blue = smoothstep(0.0, 0.06, c.b - c.r) * smoothstep(-0.02, 0.05, c.b - c.g * 0.9)
               * smoothstep(0.12, 0.35, l);
    float spread = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    float cloud = smoothstep(0.78, 0.92, l) * (1.0 - smoothstep(0.08, 0.20, spread));
    return max(blue, cloud) * smoothstep(gGroundEnd - 0.02, gGroundEnd + 0.05, y);
}

// Ceu "bruto": mesma deteccao de cor, mas SEM a trava por altura (usada para medir a camera).
float skyRaw(vec3 c) {
    float l = luma601(c);
    float blue = smoothstep(0.0, 0.06, c.b - c.r) * smoothstep(-0.02, 0.05, c.b - c.g * 0.9)
               * smoothstep(0.12, 0.35, l);
    float spread = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    float cloud = smoothstep(0.78, 0.92, l) * (1.0 - smoothstep(0.08, 0.20, spread));
    return max(blue, cloud);
}

// Modelo de layout: chao em perspectiva | objetos / ceu acima | personagem no centro.
float layoutDepth(vec2 uv, vec3 sceneColor) {
    float g = groundDepth(uv.y);
    float obj = mix(OBJ_DEPTH_FAR, OBJ_DEPTH_NEAR, smoothstep(gGroundEnd + 0.11, gGroundEnd + 0.31, uv.y));
    float above = smoothstep(gGroundEnd - 0.01, gGroundEnd + 0.01, uv.y);
    float d = mix(g, mix(obj, 1.0, skyness(sceneColor, uv.y)), above);
    return mix(d, CHAR_DEPTH, characterMask(uv));
}

// 0 = perto, 1 = longe. Usa o depth buffer real se existir; senao o modelo de layout.
float getDepth(vec2 uv, vec3 sceneColor) {
    if (uHasDepth > 0.5) return texture(uDepthTex, uv).r;
    return layoutDepth(uv, sceneColor);
}

// Profundidade de quem pode OCLUIR um raio refletido: objetos, ceu e personagem. O chao fica de fora
// (valor 2.0 = nunca acerta), senao o raio acertaria o proprio chao no primeiro passo.
float occluderDepth(vec2 uv, vec3 sceneColor) {
    if (uHasDepth > 0.5) return texture(uDepthTex, uv).r;
    float obj = mix(OBJ_DEPTH_FAR, OBJ_DEPTH_NEAR, smoothstep(gGroundEnd + 0.11, gGroundEnd + 0.31, uv.y));
    float above = smoothstep(gGroundEnd - 0.01, gGroundEnd + 0.01, uv.y);
    float d = mix(2.0, mix(obj, 1.0, skyness(sceneColor, uv.y)), above);
    return mix(d, CHAR_DEPTH, characterMask(uv));
}

// ---------------------------------------------------------------------------
// FXAA 3.11 (Timothy Lottes / NVIDIA) - preset de qualidade 15
// ---------------------------------------------------------------------------
float FxaaLuma(vec3 rgb) { return sqrt(dot(rgb * rgb, vec3(0.299, 0.587, 0.114))); }

vec3 fxaa311(vec2 posM) {
    const float Q[8] = float[8](1.0, 1.5, 2.0, 2.0, 2.0, 2.0, 4.0, 12.0);
    vec2 rcp = texelSize();

    vec3 rgbM = T(posM);
    float lumaM = FxaaLuma(rgbM);
    float lumaS = FxaaLuma(T(posM + vec2( 0.0,  1.0) * rcp));
    float lumaE = FxaaLuma(T(posM + vec2( 1.0,  0.0) * rcp));
    float lumaN = FxaaLuma(T(posM + vec2( 0.0, -1.0) * rcp));
    float lumaW = FxaaLuma(T(posM + vec2(-1.0,  0.0) * rcp));

    float maxSM = max(lumaS, lumaM);
    float minSM = min(lumaS, lumaM);
    float maxESM = max(lumaE, maxSM);
    float minESM = min(lumaE, minSM);
    float maxWN = max(lumaN, lumaW);
    float minWN = min(lumaN, lumaW);
    float rangeMax = max(maxWN, maxESM);
    float rangeMin = min(minWN, minESM);
    float rangeMaxScaled = rangeMax * FXAA_EDGE_THRESHOLD;
    float range = rangeMax - rangeMin;
    float rangeMaxClamped = max(FXAA_EDGE_THRESHOLD_MIN, rangeMaxScaled);
    if (range < rangeMaxClamped) return rgbM;

    float lumaNW = FxaaLuma(T(posM + vec2(-1.0, -1.0) * rcp));
    float lumaSE = FxaaLuma(T(posM + vec2( 1.0,  1.0) * rcp));
    float lumaNE = FxaaLuma(T(posM + vec2( 1.0, -1.0) * rcp));
    float lumaSW = FxaaLuma(T(posM + vec2(-1.0,  1.0) * rcp));

    float lumaNS = lumaN + lumaS;
    float lumaWE = lumaW + lumaE;
    float subpixRcpRange = 1.0 / range;
    float subpixNSWE = lumaNS + lumaWE;
    float edgeHorz1 = (-2.0 * lumaM) + lumaNS;
    float edgeVert1 = (-2.0 * lumaM) + lumaWE;

    float lumaNESE = lumaNE + lumaSE;
    float lumaNWNE = lumaNW + lumaNE;
    float edgeHorz2 = (-2.0 * lumaE) + lumaNESE;
    float edgeVert2 = (-2.0 * lumaN) + lumaNWNE;

    float lumaNWSW = lumaNW + lumaSW;
    float lumaSWSE = lumaSW + lumaSE;
    float edgeHorz4 = (abs(edgeHorz1) * 2.0) + abs(edgeHorz2);
    float edgeVert4 = (abs(edgeVert1) * 2.0) + abs(edgeVert2);
    float edgeHorz3 = (-2.0 * lumaW) + lumaNWSW;
    float edgeVert3 = (-2.0 * lumaS) + lumaSWSE;
    float edgeHorz = abs(edgeHorz3) + edgeHorz4;
    float edgeVert = abs(edgeVert3) + edgeVert4;

    float subpixNWSWNESE = lumaNWSW + lumaNESE;
    float lengthSign = rcp.x;
    bool horzSpan = edgeHorz >= edgeVert;
    float subpixA = subpixNSWE * 2.0 + subpixNWSWNESE;

    if (!horzSpan) lumaN = lumaW;
    if (!horzSpan) lumaS = lumaE;
    if (horzSpan) lengthSign = rcp.y;
    float subpixB = (subpixA * (1.0 / 12.0)) - lumaM;

    float gradientN = lumaN - lumaM;
    float gradientS = lumaS - lumaM;
    float lumaNN = lumaN + lumaM;
    float lumaSS = lumaS + lumaM;
    bool pairN = abs(gradientN) >= abs(gradientS);
    float gradient = max(abs(gradientN), abs(gradientS));
    if (pairN) lengthSign = -lengthSign;
    float subpixC = clamp(abs(subpixB) * subpixRcpRange, 0.0, 1.0);

    vec2 posB = posM;
    vec2 offNP;
    offNP.x = (!horzSpan) ? 0.0 : rcp.x;
    offNP.y = ( horzSpan) ? 0.0 : rcp.y;
    if (!horzSpan) posB.x += lengthSign * 0.5;
    if ( horzSpan) posB.y += lengthSign * 0.5;

    vec2 posN = posB - offNP * Q[0];
    vec2 posP = posB + offNP * Q[0];
    float subpixD = ((-2.0) * subpixC) + 3.0;
    float lumaEndN = FxaaLuma(T(posN));
    float subpixE = subpixC * subpixC;
    float lumaEndP = FxaaLuma(T(posP));

    if (!pairN) lumaNN = lumaSS;
    float gradientScaled = gradient * 1.0 / 4.0;
    float lumaMM = lumaM - lumaNN * 0.5;
    float subpixF = subpixD * subpixE;
    bool lumaMLTZero = lumaMM < 0.0;

    lumaEndN -= lumaNN * 0.5;
    lumaEndP -= lumaNN * 0.5;
    bool doneN = abs(lumaEndN) >= gradientScaled;
    bool doneP = abs(lumaEndP) >= gradientScaled;
    if (!doneN) posN -= offNP * Q[1];
    bool doneNP = (!doneN) || (!doneP);
    if (!doneP) posP += offNP * Q[1];

    for (int i = 2; i < 8; i++) {
        if (!doneNP) break;
        if (!doneN) lumaEndN = FxaaLuma(T(posN));
        if (!doneP) lumaEndP = FxaaLuma(T(posP));
        if (!doneN) lumaEndN = lumaEndN - lumaNN * 0.5;
        if (!doneP) lumaEndP = lumaEndP - lumaNN * 0.5;
        doneN = abs(lumaEndN) >= gradientScaled;
        doneP = abs(lumaEndP) >= gradientScaled;
        if (!doneN) posN -= offNP * Q[i];
        doneNP = (!doneN) || (!doneP);
        if (!doneP) posP += offNP * Q[i];
    }

    float dstN = posM.x - posN.x;
    float dstP = posP.x - posM.x;
    if (!horzSpan) dstN = posM.y - posN.y;
    if (!horzSpan) dstP = posP.y - posM.y;

    bool goodSpanN = (lumaEndN < 0.0) != lumaMLTZero;
    float spanLength = (dstP + dstN);
    bool goodSpanP = (lumaEndP < 0.0) != lumaMLTZero;
    float spanLengthRcp = 1.0 / spanLength;

    bool directionN = dstN < dstP;
    float dst = min(dstN, dstP);
    bool goodSpan = directionN ? goodSpanN : goodSpanP;
    float subpixG = subpixF * subpixF;
    float pixelOffset = (dst * (-spanLengthRcp)) + 0.5;
    float subpixH = subpixG * FXAA_SUBPIX;

    float pixelOffsetGood = goodSpan ? pixelOffset : 0.0;
    float pixelOffsetSubpix = max(pixelOffsetGood, subpixH);
    if (!horzSpan) posM.x += pixelOffsetSubpix * lengthSign;
    if ( horzSpan) posM.y += pixelOffsetSubpix * lengthSign;
    return T(posM);
}

// ---------------------------------------------------------------------------
// SMAA-lite (1 passe, versao propria)
// ---------------------------------------------------------------------------
vec3 smaaLite(vec2 uv) {
    vec2 t = texelSize();
    vec3 c = T(uv);
    vec3 cL = T(uv + vec2(-t.x, 0.0));
    vec3 cR = T(uv + vec2( t.x, 0.0));
    vec3 cT = T(uv + vec2(0.0,  t.y));
    vec3 cB = T(uv + vec2(0.0, -t.y));
    float l = luma601(c);
    vec4 d = vec4(abs(l - luma601(cL)), abs(l - luma601(cR)), abs(l - luma601(cT)), abs(l - luma601(cB)));
    float mx = max(max(d.x, d.y), max(d.z, d.w));
    if (mx < 0.08) return c;
    vec4 e = step(vec4(0.08), d) * step(vec4(mx * 0.5), d);
    vec3 acc = c + 0.5 * (e.x * cL + e.y * cR + e.z * cT + e.w * cB);
    float w = 1.0 + 0.5 * (e.x + e.y + e.z + e.w);
    return acc / w;
}

// ---------------------------------------------------------------------------
// Vibrance (CeeJay.dk, SweetFX) - fiel
// ---------------------------------------------------------------------------
vec3 applyVibrance(vec3 color) {
    vec3 coefLuma = vec3(0.212656, 0.715158, 0.072186);
    float lum = dot(coefLuma, color);
    float max_color = max(color.r, max(color.g, color.b));
    float min_color = min(color.r, min(color.g, color.b));
    float color_saturation = max_color - min_color;
    vec3 coeffVibrance = VIBRANCE_RGB * (VIBRANCE_DEFAULT * uVibranceStrength);
    return mix(vec3(lum), color, 1.0 + (coeffVibrance * (1.0 - (sign(coeffVibrance) * color_saturation))));
}

// ---------------------------------------------------------------------------
// AdaptiveFog (Otis / Infuse Project; bloom CeeJay.dk) - fiel
// ---------------------------------------------------------------------------
vec3 fogBloom(vec2 texcoord, vec3 color) {
    vec3 blur2 = vec3(0.0);
    float maxDistance = 8.0 * BLOOM_WIDTH;
    vec2 blurtempvalue = texcoord * texelSize() * BLOOM_WIDTH;   // (sic) como no original
    for (int i = 0; i < 5; i++) {
        float bx = 2.5 - float(i);
        float dx = bx * bx * BLOOM_WIDTH;
        for (int j = 0; j < 5; j++) {
            float by = -2.5 + float(j);
            float curDistance = (by * by * BLOOM_WIDTH) + dx;
            vec3 blurtemp = T(texcoord + vec2(bx * blurtempvalue.x, by * blurtempvalue.y));
            blur2 += mix(blurtemp, color, sqrt(curDistance / maxDistance));
        }
    }
    blur2 = blur2 / (25.0 - (BLOOM_POWER - BLOOM_THRESHOLD * 5.0));
    float bloomAmount = dot(color, vec3(0.299, 0.587, 0.114));
    vec3 blurColor = blur2 * (BLOOM_POWER + 4.0);
    return clamp(mix(color, blurColor, bloomAmount), 0.0, 1.0);
}

vec3 applyAdaptiveFog(vec2 uv, vec3 color) {
    vec3 bloom = fogBloom(uv, color);
    // profundidade calibrada pela imagem: o personagem (0.08) e o chao proximo ficam sem neblina
    // sozinhos; o chao some em 1.0 no fim da distancia e o ceu fica em 1.0, como no PrismShade.
    float depth = getDepth(uv, T(uv));
    float fogFactor = clamp(clamp(depth - FOG_START, 0.0, 1.0) * FOG_CURVE, 0.0, FOG_MAX) * uFogStrength;
    fogFactor = clamp(fogFactor, 0.0, 1.0);
    return mix(color, mix(bloom, FOG_COLOR, fogFactor), fogFactor);
}

// ---------------------------------------------------------------------------
// Reflexo no chao (qUINT_ssr, versao propria) - v22
//  1) Profundidade: o horizonte e estimado a cada quadro, entao a profundidade do chao
//     (K / (y0 - y), medida na imagem de referencia) acompanha a camera.
//  2) Para cada pixel de CHAO o raio sobe pela mesma coluna ate achar a BASE de um objeto/parede
//     (borda entre o chao liso e a superficie vertical). O espelho e exato:  y_refletido = 2*base - y,
//     entao o reflexo fica logo ABAIXO de cada coisa. Pixels de objeto nao recebem reflexo.
//  3) O reflexo desce so ate ~a altura do proprio objeto e depois some.
//  4) Camera levantada (horizonte desce) => reflexo some; camera baixa (horizonte sobe) => aparece.
// Qualidade: Full 18 passos | half 12 | low 8   (modo otimizacao: 4 a menos)
// ---------------------------------------------------------------------------
float reflectionPitchVisibility() {
    return smoothstep(0.18, 0.58, gGroundEnd);
}

vec3 softT(vec2 uv) {   // amostra suavizada na horizontal (evita falsas bordas pela textura do chao)
    vec2 o = vec2(texelSize().x * 2.0, 0.0);
    return 0.5 * T(uv) + 0.25 * (T(uv + o) + T(uv - o));
}

vec3 computeFloorReflection(vec2 uv, vec3 baseColor) {
    float below = gGroundEnd - uv.y;                    // distancia abaixo do horizonte
    if (below <= 0.004) return baseColor;               // acima do chao
    float groundMask = 1.0 - characterMask(uv);
    float pitchVis = reflectionPitchVisibility();
    if (groundMask <= 0.01 || pitchVis <= 0.01) return baseColor;

    float dyP = gVanish - uv.y;
    float dG = DEPTH_K / max(dyP, DEPTH_K);             // profundidade do chao aqui (0 perto .. 1 longe)
    float reach = clamp(uSsrReach, 0.05, 0.8);
    int steps = uResolutionScale >= 0.90 ? 18 : (uResolutionScale >= 0.62 ? 12 : 8);
    if (uOptimized > 0.5) steps = max(steps - 4, 6);

    vec3 here = softT(uv);

    // --- 0) este pixel e CHAO? Se logo abaixo ha uma borda forte, ele e parte de um objeto ---
    float edgeBelow = 0.0;
    for (int k = 1; k <= 4; k++) {
        float yb = max(uv.y - 0.007 * float(k), 0.0);
        edgeBelow = max(edgeBelow, length(softT(vec2(uv.x, yb)) - here));
    }
    if (edgeBelow > 0.13) return baseColor;

    // --- 1) sobe pela coluna procurando a base de um objeto (passos fixos + refino binario) ---
    vec3 prevC = here;
    float prevY = uv.y;
    float baseY = -1.0;
    vec3 objC = here;
    for (int i = 1; i <= 18; i++) {
        if (i > steps) break;
        float f = float(i) / float(steps);
        float y = uv.y + reach * f * f;                 // passos curtos perto, longos longe
        if (y > 0.985) break;
        vec3 c = softT(vec2(uv.x, y));
        if (length(c - prevC) > 0.11) {
            // confirma: a superficie continua acima (nao e uma linha fina nem ruido do chao)
            vec3 c2 = softT(vec2(uv.x, min(y + 0.012, 0.99)));
            vec3 c3 = softT(vec2(uv.x, min(y + 0.028, 0.99)));
            if (max(length(c2 - c), length(c3 - c)) < 0.17) {
                // refino: onde, entre prevY e y, a cor deixa de ser a do chao
                float lo = prevY;
                float hi = y;
                for (int b = 0; b < 4; b++) {
                    float mid = 0.5 * (lo + hi);
                    if (length(softT(vec2(uv.x, mid)) - prevC) > 0.07) hi = mid; else lo = mid;
                }
                baseY = 0.5 * (lo + hi);
                objC = c;
                break;
            }
        }
        prevC = c;
        prevY = y;
    }
    if (baseY < 0.0) return baseColor;                  // nada acima neste raio: sem reflexo

    // --- 2) altura do objeto (quanto o reflexo pode descer abaixo da base) ---
    float H = 0.36;
    vec3 pc = objC;
    for (int j = 1; j <= 8; j++) {
        float h = 0.045 * float(j);
        vec3 c = softT(vec2(uv.x, min(baseY + h, 0.995)));
        if (length(c - pc) > 0.16) { H = h - 0.0225; break; }
        pc = c;
    }
    float d = baseY - uv.y;                             // distancia do pixel ate a base
    float ext = clamp(H, 0.03, 0.40);
    float heightFade = 1.0 - smoothstep(0.45 * ext, ext + 0.02, d);
    if (heightFade <= 0.003) return baseColor;

    // --- 3) espelho exato em torno da base ---
    float ys = 2.0 * baseY - uv.y;
    if (ys > 0.995) return baseColor;
    float wobble = sin(uv.x * 40.0 + uTime * 1.7) * 0.0015 * d * 20.0;
    vec2 uvR = vec2(clamp(uv.x + wobble, 0.002, 0.998), ys);

    vec2 texel = texelSize();
    float spread = 1.0 + d * 26.0;                      // quanto mais longe da base, mais borrado
    vec2 lim0 = vec2(0.002);
    vec2 lim1 = vec2(0.998);
    vec3 refl;
    if (uResolutionScale >= 0.90) {
        vec2 o = texel * spread;
        refl = T(uvR) * 0.4
            + (T(clamp(uvR + vec2( o.x, 0.0), lim0, lim1)) + T(clamp(uvR + vec2(-o.x, 0.0), lim0, lim1))
             + T(clamp(uvR + vec2(0.0,  o.y), lim0, lim1)) + T(clamp(uvR + vec2(0.0, -o.y), lim0, lim1))) * 0.15;
    } else if (uResolutionScale >= 0.62) {
        vec2 o = texel * spread * 1.4;
        refl = T(uvR) * 0.5
            + (T(clamp(uvR + vec2( o.x, o.y), lim0, lim1)) + T(clamp(uvR + vec2(-o.x, -o.y), lim0, lim1))) * 0.25;
    } else {
        refl = T(uvR);
    }

    // Fresnel pelo angulo de visada (mais forte perto do horizonte) + visibilidade pela camera
    float sinPhi = dyP / sqrt(dyP * dyP + FOCAL_Y * FOCAL_Y);
    float fres = 0.28 + 0.72 * pow(1.0 - sinPhi, 3.0);
    float distFade = 1.0 - smoothstep(0.55, 1.0, dG);   // a neblina assume la longe
    float skyBase = 1.0 - smoothstep(0.0, 0.03, abs(baseY - gGroundEnd));   // base = horizonte: so ceu
    float k = groundMask * fres * distFade * heightFade * pitchVis * clamp(uSsrStrength, 0.0, 2.0)
            * mix(1.0, 0.35, skyBase);                  // reflexo do ceu bem discreto; objetos em destaque
    refl *= 0.92;

    vec3 highlights = max(refl - vec3(0.5), vec3(0.0));
    vec3 outColor = mix(baseColor, refl, clamp(k * 0.8, 0.0, 0.85)) + highlights * k * 0.2;
    return clamp(outColor, 0.0, 1.0);
}

// ---------------------------------------------------------------------------
// Oclusao ambiente (qUINT_mxao, versao propria) - v18: usa o mapa de profundidade
//  - raio projetado: o raio no mundo vira pixels dividindo pela profundidade (perto = maior)
//  - fade por distancia (como o fade-out do MXAO) e zero no ceu
//  - 12 amostras com rotacao por pixel; vizinho MAIS PERTO que o pixel ocluem (com checagem de
//    alcance, para nao escurecer o fundo longe de um objeto)
//  - um termo de luminancia (so na mesma superficie) traz o detalhe de dobras e cantos
//  - sombra de contato sob o personagem (pes medidos na imagem de referencia)
// ---------------------------------------------------------------------------
vec3 applyFastMXAO(vec2 uv, vec3 col) {
    vec3 scene = T(uv);
    float dC = getDepth(uv, scene);
    float fade = 1.0 - smoothstep(0.35, 0.90, dC);
    float asp = uResolution.x / max(uResolution.y, 1.0);
    float strength = clamp(uMxaoStrength, 0.0, 2.0);

    // sombra de contato do personagem: mancha suave (gaussiana) sob os pes, sem borda dura
    vec2 cp = vec2((uv.x - 0.499) * asp / 0.16, (uv.y - 0.150) / 0.045);
    float contact = exp(-dot(cp, cp) * 1.8) * (1.0 - characterMask(uv));
    float contactShade = contact * 0.30 * strength;

    if (fade <= 0.001) return col * (1.0 - contactShade);

    // Oclusao suave por luminancia, SEM ruido por pixel:
    //   compara a luz da vizinhanca ampla com a luz local (ambas borradas). Cantos e dobras,
    //   mais escuros que o entorno, ganham sombra; a textura fina do chao nao gera granulado.
    float radL = clamp(0.020 / max(dC, 0.15), 0.012, 0.050) * clamp(uMxaoRadius, 0.3, 3.0);
    float radS = 0.0035;
    vec2 sx = vec2(1.0 / asp, 1.0);

    float lumC = luma601(scene);
    float small = lumC;
    for (int i = 0; i < 4; i++) {
        float a = 0.7853982 + float(i) * 1.5707963;
        small += luma601(T(clamp(uv + vec2(cos(a), sin(a)) * sx * radS, 0.002, 0.998)));
    }
    small /= 5.0;

    float large = 0.0;
    float wsum = 0.0;
    for (int i = 0; i < 8; i++) {
        float a = 0.3 + float(i) * 0.7853982;
        float r = (i % 2 == 0) ? radL : radL * 0.55;
        vec3 sc = T(clamp(uv + vec2(cos(a), sin(a)) * sx * r, 0.002, 0.998));
        float w = 1.0 - skyRaw(sc);                  // ceu nao entra (evita halo escuro nas bordas)
        large += luma601(sc) * w;
        wsum += w;
    }
    large = wsum > 0.5 ? large / wsum : small;

    float occ = smoothstep(0.02, 0.22, large - small);
    float shade = occ * 0.40 * strength * fade + contactShade;
    return col * clamp(1.0 - shade, 0.62, 1.0);
}

// ---------------------------------------------------------------------------
// Efeitos extras simples (versoes proprias)
// ---------------------------------------------------------------------------
vec3 applySharpen(vec2 uv, vec3 c) {
    vec2 t = texelSize();
    vec3 blur = 0.25 * (T(uv + vec2(t.x, 0.0)) + T(uv - vec2(t.x, 0.0)) + T(uv + vec2(0.0, t.y)) + T(uv - vec2(0.0, t.y)));
    return c + clamp((c - blur) * 0.7, -0.12, 0.12);
}

vec3 applyClarity(vec2 uv, vec3 c) {
    vec2 t = texelSize() * 6.0;
    vec3 avg = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7853982;
        avg += T(uv + vec2(cos(a), sin(a)) * t);
    }
    avg /= 8.0;
    return c + (c - avg) * 0.45;
}

vec3 applyBloomGlow(vec2 uv, vec3 c) {
    vec2 t = texelSize() * 7.0;
    vec3 glow = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7853982;
        vec3 s = T(uv + vec2(cos(a), sin(a)) * t);
        glow += s * smoothstep(0.65, 1.0, luma601(s));
    }
    return c + glow / 8.0 * 0.9;
}

vec3 applyAmbientLight(vec2 uv, vec3 c) {
    vec2 t = texelSize() * 22.0;
    vec3 light = vec3(0.0);
    for (int i = 0; i < 12; i++) {
        float a = float(i) * 2.3999632;
        float rr = sqrt((float(i) + 0.5) / 12.0);
        vec3 sm = T(uv + vec2(cos(a), sin(a)) * t * rr);
        light += sm * smoothstep(0.35, 0.6, luma601(sm));
    }
    light /= 12.0;
    float shadowMask = 1.0 - smoothstep(0.25, 0.85, luma601(c));
    return c + light * shadowMask * 0.6;
}

vec3 applyTonemap(vec3 c) {
    vec3 x = c * 0.9;
    vec3 mapped = (x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14);
    return mix(c, mapped, 0.65);
}

vec3 applyColorGrading(vec3 c) {
    float l = luma601(c);
    vec3 shadows = vec3(0.94, 1.0, 1.07);
    vec3 highlights = vec3(1.07, 1.0, 0.93);
    return c * mix(shadows, highlights, smoothstep(0.0, 1.0, l));
}

void main() {
    vec2 uv = vTexCoord;
    vec3 color;

    if (uHorizonOn > 0.5) {
        vec4 hz = texelFetch(uHorizonTex, ivec2(0, 0), 0);
        gGroundEnd = clamp((hz.r + hz.g / 255.0) * 2.0 - 0.5, -0.6, 1.5);
        gVanish = gGroundEnd + DEPTH_K;
    }

    if (uEnableFXAA)      color = fxaa311(uv);
    else if (uEnableSMAA) color = smaaLite(uv);
    else                  color = T(uv);

    if (uEnableMXAO)        color = applyFastMXAO(uv, color);
    if (uEnableSSR)         color = computeFloorReflection(uv, color);
    if (uEnableAdaptiveFog) color = applyAdaptiveFog(uv, color);
    if (uEnableVibrance)    color = applyVibrance(color);
    if (uEnableSharpen)     color = applySharpen(uv, color);
    if (uEnableClarity)     color = applyClarity(uv, color);
    if (uEnableAmbientLight) color = applyAmbientLight(uv, color);
    if (uEnableBloom)       color = applyBloomGlow(uv, color);
    if (uEnableTonemap)     color = applyTonemap(color);
    if (uEnableColorGrading) color = applyColorGrading(color);
    if (uEnableVignette)    color *= 1.0 - 0.38 * smoothstep(0.4, 1.0, length(uv - 0.5) * 1.4142);

    color.r += uWarmth * 0.06;
    color.b -= uWarmth * 0.06;
    color = (color - 0.5) * uContrast + 0.5 + uBrightness;

    float luma = luma601(color);
    color = mix(vec3(luma), color, uSaturation);

    color = clamp(color, 0.0, 1.0);
    if (uOverlayAlpha < 0.99) {
        // a janela e mesclada com o jogo por baixo (alpha < 1 deixa o toque passar);
        // desfaz essa mistura para o efeito aparecer com a forca total
        color = clamp((color - (1.0 - uOverlayAlpha) * T(uv)) / uOverlayAlpha, 0.0, 1.0);
    }
    fragColor = vec4(color, 1.0);
}
"""

    const val FRAG_HORIZON = """#version 300 es
precision highp float;

// Estima a ALTURA DO HORIZONTE (0 = base da tela, 1 = topo) a cada quadro, para a profundidade
// acompanhar a camera do Roblox (olhando para cima/baixo). Saida 1x1:
//   R,G = horizonte codificado em 16 bits ((h + 0.5) / 2), B = confianca.
// Metodo: media por linha da diferenca vertical de cor (o horizonte e a borda ceu/chao que
// atravessa a largura toda); fora do alcance usa a cor do ceu em cima/embaixo.
// Suavizado no tempo com o valor do quadro anterior (uPrevTex).

uniform sampler2D uSceneTex;
uniform sampler2D uPrevTex;
uniform float uFirst;       // 1.0 no primeiro quadro
out vec4 o;

vec3 S(vec2 uv) { return texture(uSceneTex, uv).rgb; }

float luma601(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float skyRaw(vec3 c) {
    float l = luma601(c);
    float blue = smoothstep(0.0, 0.06, c.b - c.r) * smoothstep(-0.02, 0.05, c.b - c.g * 0.9)
               * smoothstep(0.12, 0.35, l);
    float spread = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    float cloud = smoothstep(0.78, 0.92, l) * (1.0 - smoothstep(0.08, 0.20, spread));
    return max(blue, cloud);
}

float rowEdge(float u) {
    float acc = 0.0;
    float w = 0.0;
    for (int i = 0; i < 14; i++) {
        float x = (float(i) + 0.5) / 14.0;
        float keep = 1.0 - step(0.40, x) * step(x, 0.60);      // ignora a faixa do personagem
        float e = length(S(vec2(x, min(u + 0.02, 1.0))) - S(vec2(x, max(u - 0.02, 0.0))));
        acc += e * keep;
        w += keep;
    }
    return acc / max(w, 1.0);
}

void main() {
    vec4 pv = texelFetch(uPrevTex, ivec2(0, 0), 0);
    float prev = uFirst > 0.5 ? 0.4664 : (pv.r + pv.g / 255.0) * 2.0 - 0.5;

    const int R = 48;
    float best = 0.0;
    float bestU = 0.5;
    float sum = 0.0;
    for (int r = 0; r < R; r++) {
        float u = 0.07 + 0.86 * (float(r) + 0.5) / float(R);
        float g = rowEdge(u);
        sum += g;
        if (g > best) { best = g; bestU = u; }
    }
    float mean = sum / float(R);
    float du = 0.86 / float(R);
    float gm = rowEdge(bestU - du);
    float gp = rowEdge(bestU + du);
    float cent = (gm * (bestU - du) + best * bestU + gp * (bestU + du)) / max(gm + best + gp, 0.0001);
    float conf = best / (mean + 0.015);

    float sB = 0.0;
    float sT = 0.0;
    for (int i = 0; i < 4; i++) {
        float x = i == 0 ? 0.12 : (i == 1 ? 0.28 : (i == 2 ? 0.72 : 0.88));
        sB += skyRaw(S(vec2(x, 0.06)));
        sT += skyRaw(S(vec2(x, 0.94)));
    }
    sB *= 0.25;
    sT *= 0.25;

    float target = prev;
    float wgt = 0.0;
    if (conf > 1.8 && best > 0.045) { target = cent; wgt = 0.30; }       // horizonte visivel
    else if (sB > 0.6)              { target = -0.15; wgt = 0.25; }      // so ceu: camera olhando para cima
    else if (sT < 0.15)             { target = 1.15; wgt = 0.15; }       // sem ceu: olhando para baixo
    float h = mix(prev, target, wgt);

    float v = clamp((h + 0.5) / 2.0, 0.0, 1.0);
    float r8 = floor(v * 255.0) / 255.0;
    o = vec4(r8, fract(v * 255.0), clamp(conf / 8.0, 0.0, 1.0), 1.0);
}
"""
}

package com.vmshader.app

/** Cópias embutidas dos shaders da pasta shaders/ (usadas se o asset não for encontrado). */
object ShaderSources {
    const val FRAG_MAIN = """#version 300 es
precision highp float;

// =============================================================================
// VMshader v23 - passe FINAL (GLSL ES 3.0). Junta a cena com o reflexo e a oclusao, que agora sao
// calculados em passes separados e em resolucao reduzida (ssr_roblox.frag, mxao_roblox.frag),
// e aplica os demais efeitos.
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
// Convencao deste projeto: vTexCoord.y = 0 na BASE da tela (chao = y baixo).
// uSceneTex precisa de filtro LINEAR e CLAMP_TO_EDGE.
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uDepthTex;      // R = profundidade (0 perto, 1 longe), A = objeto/ceu/personagem
uniform sampler2D uSsrTex;        // reflexo pre-multiplicado (RGB, A = peso), resolucao reduzida
uniform sampler2D uAoTex;         // R = escurecimento / 0.4, resolucao reduzida
uniform vec2 uSsrTexel;           // tamanho de 1 pixel da textura do reflexo (desfoque suave na subida)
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
uniform float uVibranceStrength;  // 1.0 = padrao do PrismShade (Vibrance 0.15)
uniform float uFogStrength;       // 1.0 = padrao do PrismShade
uniform float uOverlayAlpha;      // alpha da janela do overlay (1.0 = sem compensacao)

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

vec2 texelSize() { return 1.0 / max(uResolution, vec2(1.0)); }
vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }
float luma601(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

// 0 = perto, 1 = longe (mapa de profundidade de depth_roblox.frag).
float getDepth(vec2 uv) { return texture(uDepthTex, uv).r; }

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
    float depth = getDepth(uv);
    float fogFactor = clamp(clamp(depth - FOG_START, 0.0, 1.0) * FOG_CURVE, 0.0, FOG_MAX) * uFogStrength;
    fogFactor = clamp(fogFactor, 0.0, 1.0);
    return mix(color, mix(bloom, FOG_COLOR, fogFactor), fogFactor);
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

    if (uEnableFXAA)      color = fxaa311(uv);
    else if (uEnableSMAA) color = smaaLite(uv);
    else                  color = T(uv);

    if (uEnableMXAO) {                       // oclusao: passe proprio (mxao_roblox.frag)
        color *= 1.0 - clamp(texture(uAoTex, uv).r, 0.0, 1.0) * 0.4;
    }
    if (uEnableSSR) {                        // reflexo: passe proprio (ssr_roblox.frag), pre-multiplicado
        // desfoque tent de 5 pontos na textura do reflexo (menor resolucao = pixel maior = mais borrado)
        vec2 sp = uSsrTexel * 1.2;
        vec4 rf = texture(uSsrTex, uv) * 0.4
                + (texture(uSsrTex, uv + vec2(sp.x, 0.0)) + texture(uSsrTex, uv - vec2(sp.x, 0.0))) * 0.2
                + (texture(uSsrTex, uv + vec2(0.0, sp.y)) + texture(uSsrTex, uv - vec2(0.0, sp.y))) * 0.1;
        color = clamp(color * (1.0 - rf.a) + rf.rgb, 0.0, 1.0);
    }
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
        // SEM FANTASMA. O quadro capturado chega alguns ms depois do jogo; mostrar a imagem inteira
        // por cima borra tudo que se mexe. O overlay so existe onde o efeito MUDA a cor (alfa por
        // pixel, pre-multiplicado); onde nada muda ele fica transparente e o jogo ao vivo aparece
        // direto. Onde muda, a cor e compensada pelo alpha da janela (uOverlayAlpha) para o
        // resultado final ser live + (efeito - original).
        // v23: limiar mais baixo (0.006) e rampa mais curta, para efeitos suaves e globais (vibrance)
        // nao ficarem em "manchas" com borda dura.
        vec3 live = T(uv);
        vec3 delta = color - live;
        float chg = max(abs(delta.r), max(abs(delta.g), abs(delta.b)));
        float A = smoothstep(0.006, 0.05, chg);
        vec3 X = clamp(live + delta / (uOverlayAlpha * max(A, 0.001)), 0.0, 1.0);
        fragColor = vec4(X * A, A);
    } else {
        fragColor = vec4(color, 1.0);
    }
}
"""

    const val FRAG_DEPTH = """#version 300 es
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
"""

    const val FRAG_LIFT = """#version 300 es
precision highp float;

// =============================================================================
// VMshader v23 - ESTADO DA CAMERA (1x1 pixel, so roda com o qUINT_ssr ligado).
// Mede "quanto a camera esta levantada" (0 = normal, 1 = bem levantada) UMA vez por quadro e
// suaviza no tempo. Na v22 essa medida era refeita em TODO pixel do reflexo (16 leituras por
// pixel) e sem suavizacao: bastava um piso claro/azulado passar pelos pontos de amostra para o
// reflexo apagar e voltar -> "piscando e sumindo".
// O valor fica em 16 bits (R = parte alta, G = parte baixa) porque a textura e RGBA8.
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uPrevState;

const float XS[4] = float[4](0.16, 0.30, 0.70, 0.84);

vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }

// Ceu AZUL (nuvem branca nao conta aqui: piso branco/neve nao pode apagar o reflexo).
float skyBlue(vec3 c) {
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    return smoothstep(0.06, 0.14, c.b - c.r) * smoothstep(0.0, 0.05, c.b - c.g * 0.9)
         * smoothstep(0.30, 0.50, l);
}

// O modelo supoe o horizonte em y = 0.466. Se aparece ceu ABAIXO dessa linha, o horizonte desceu
// na tela = a camera subiu. Uma coluna so conta se tambem for ceu bem acima do horizonte (y = 0.62):
// piso azul nao vira "ceu".
float measureLift() {
    float lift = 0.0;
    for (int j = 0; j < 4; j++) {
        float y = j == 0 ? 0.42 : (j == 1 ? 0.34 : (j == 2 ? 0.26 : 0.18));
        float w = j == 0 ? 0.35 : (j == 1 ? 0.60 : (j == 2 ? 0.80 : 1.00));
        float s = 0.0;
        for (int k = 0; k < 4; k++) {
            s += skyBlue(T(vec2(XS[k], y))) * skyBlue(T(vec2(XS[k], 0.62)));
        }
        lift = max(lift, smoothstep(0.35, 0.95, s * 0.25) * w);
    }
    return clamp(lift, 0.0, 1.0);
}

void main() {
    vec4 ps = texture(uPrevState, vec2(0.5));
    float prev = clamp(ps.r + ps.g / 255.0, 0.0, 1.0);
    float v = clamp(mix(prev, measureLift(), 0.08), 0.0, 1.0);
    float hi = floor(v * 255.0) / 255.0;
    float lo = fract(v * 255.0);
    fragColor = vec4(hi, lo, 0.0, 1.0);
}
"""

    const val FRAG_SSR = """#version 300 es
precision highp float;

// =============================================================================
// VMshader v23 - qUINT_ssr (versao propria) em PASSE SEPARADO e em RESOLUCAO REDUZIDA.
//
// Por que separado: a "Resolucao" (Full 100% / Half 75% / Low 50%) agora controla de verdade o
// reflexo. O passe roda numa textura menor (Full = 50% da captura, Half = 35%, Low = 25%), entao
// custa bem menos e, ao ser esticada na tela, o reflexo fica naturalmente mais borrado. Quanto
// menor a resolucao, mais passos a menos e mais desfoque.
//
// Geometria (plano do chao, camera a altura c): um pixel de chao a distancia z mostra o ponto Q de
// altura h que esta no raio refletido. Na tela, Q fica em  dyQ = dyP * (1 - 2t)  com
// t = h / (c + 2h) em [0, 1)  (dy = distancia abaixo da linha de fuga) e a profundidade do raio
// vale  dG / (1 - t). O raio sobe pela tela a partir do pixel; o primeiro ponto onde a profundidade
// da cena e menor ou igual a do raio e o acerto (objeto, personagem ou ceu).
//
// Estabilidade (v23): sem ruido por pixel (jitter), "camera levantada" vem do estado suavizado
// (lift_roblox.frag) e o resultado e misturado com o quadro anterior (uHistory).
//
// Saida PRE-MULTIPLICADA: RGB = reflexo * peso + brilho, A = peso. No passe final:
//   cor = cor * (1 - A) + RGB
// =============================================================================

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uDepthTex;      // R = profundidade, A = objeto/ceu/personagem
uniform sampler2D uPrevSsr;       // resultado do quadro anterior (mesma resolucao)
uniform sampler2D uState;         // estado da camera (lift) em 16 bits
uniform vec2 uResolution;         // tamanho de uSceneTex em pixels
uniform float uQuality;           // 1.0 = Full, 0.75 = half, 0.5 = low
uniform float uSsrStrength;
uniform float uSsrReach;
uniform float uHistory;           // 0 = sem historico; 0.5 = mistura metade do quadro anterior

const float DEPTH_VANISH = 0.4953;
const float DEPTH_K      = 0.0289;
const float FOCAL_Y      = 0.714;

vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }

float occluderDepth(vec2 uv) {
    vec4 dm = texture(uDepthTex, uv);
    return dm.a > 0.5 ? dm.r : 2.0;               // chao nunca acerta
}

vec4 traceFloor(vec2 uv) {
    float dyP = DEPTH_VANISH - uv.y;
    if (dyP <= DEPTH_K) return vec4(0.0);          // alem do fim do chao
    float dG = DEPTH_K / dyP;                      // profundidade do chao neste pixel

    // so entra reflexo onde o mapa diz que e CHAO (objeto, tronco, personagem e ceu nunca recebem)
    float groundMask = 1.0 - smoothstep(0.35, 0.65, texture(uDepthTex, uv).a);
    if (groundMask <= 0.01) return vec4(0.0);

    float reach = clamp(uSsrReach, 0.05, 0.8);     // alcance maximo do raio na tela (altura)
    float tMax = min(1.0 - dG, reach / (2.0 * dyP));
    if (tMax <= 0.01) return vec4(0.0);

    // camera levantada: reflexo some (e escurece) conforme o horizonte desce na tela
    vec4 st = texture(uState, vec2(0.5));
    float lift = clamp(st.r + st.g / 255.0, 0.0, 1.0);
    if (lift >= 0.98) return vec4(0.0);
    float liftVis = 1.0 - smoothstep(0.0, 1.0, lift);

    int steps = uQuality >= 0.90 ? 16 : (uQuality >= 0.62 ? 11 : 7);
    float tol = 0.02;
    float hitT = -1.0;
    float prevT = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= steps) break;
        float t = tMax * float(i + 1) / float(steps);
        vec2 uvS = vec2(uv.x, DEPTH_VANISH - dyP * (1.0 - 2.0 * t));
        if (uvS.y > 0.998) break;                  // o raio saiu da tela
        float dRay = dG / (1.0 - t);
        float dScene = occluderDepth(uvS);
        if (dRay >= dScene - tol && dRay - dScene < 0.12 + 0.5 * dScene) { hitT = t; break; }
        prevT = t;
    }
    if (hitT < 0.0) return vec4(0.0);

    // refino binario do acerto (3 passos)
    float lo = prevT;
    float hi = hitT;
    for (int j = 0; j < 3; j++) {
        float mid = 0.5 * (lo + hi);
        vec2 uvM = vec2(uv.x, DEPTH_VANISH - dyP * (1.0 - 2.0 * mid));
        float dR = dG / (1.0 - mid);
        if (dR >= occluderDepth(uvM) - tol) hi = mid; else lo = mid;
    }
    hitT = hi;

    vec2 uvH = vec2(uv.x, DEPTH_VANISH - dyP * (1.0 - 2.0 * hitT));
    float travel = 2.0 * hitT * dyP;               // distancia que o raio andou na tela

    // rugosidade: quanto mais longe o raio andou (e quanto menor a resolucao), mais borrado
    float tier = uQuality >= 0.90 ? 1.0 : (uQuality >= 0.62 ? 1.7 : 2.6);
    vec2 o = (1.0 + travel * 24.0) * tier / max(uResolution, vec2(1.0));
    vec2 lim0 = vec2(0.002);
    vec2 lim1 = vec2(0.998);
    vec3 refl = T(uvH) * 0.28
        + (T(clamp(uvH + vec2( o.x, 0.0), lim0, lim1)) + T(clamp(uvH + vec2(-o.x, 0.0), lim0, lim1))
         + T(clamp(uvH + vec2(0.0,  o.y), lim0, lim1)) + T(clamp(uvH + vec2(0.0, -o.y), lim0, lim1))) * 0.12
        + (T(clamp(uvH + vec2( o.x,  o.y), lim0, lim1)) + T(clamp(uvH + vec2(-o.x,  o.y), lim0, lim1))
         + T(clamp(uvH + vec2( o.x, -o.y), lim0, lim1)) + T(clamp(uvH + vec2(-o.x, -o.y), lim0, lim1))) * 0.06;

    // Fresnel de Schlick pelo angulo de visada (mais forte perto do horizonte, fraco aos pes)
    float sinPhi = dyP / sqrt(dyP * dyP + FOCAL_Y * FOCAL_Y);
    float fres = 0.10 + 0.90 * pow(1.0 - sinPhi, 5.0);
    float distFade  = 1.0 - smoothstep(0.55, 1.0, dG);                 // a neblina assume la longe
    float reachFade = 1.0 - smoothstep(0.55 * reach, reach, travel);
    float edgeFade  = 1.0 - smoothstep(0.90, 0.995, uvH.y);
    float k = groundMask * fres * distFade * reachFade * edgeFade * clamp(uSsrStrength, 0.0, 2.0) * liftVis;
    refl *= (1.0 - lift);                          // quanto mais levantada a camera, mais preto

    float w = clamp(k * 0.55, 0.0, 0.85);
    vec3 highlights = max(refl - vec3(0.5), vec3(0.0)) * k * 0.20;
    return vec4(clamp(refl * w + highlights, 0.0, 1.0), w);
}

void main() {
    vec2 uv = vTexCoord;
    vec4 cur = traceFloor(uv);
    vec4 prev = texture(uPrevSsr, uv);
    fragColor = mix(cur, prev, clamp(uHistory, 0.0, 0.9));
}
"""

    const val FRAG_MXAO = """#version 300 es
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
"""
}

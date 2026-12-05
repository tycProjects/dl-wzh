package com.vmshader.app

/** Cópia embutida de shaders/shader_roblox.frag (usada se o asset não for encontrado). */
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
// PROFUNDIDADE: o PrismShade original le o depth buffer do jogo; um overlay nao tem.
//   Com uHasDepth = 0 a distancia do AdaptiveFog e estimada pela altura na tela.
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
const float HORIZON = 0.56;       // altura do horizonte quando nao ha profundidade

vec2 texelSize() { return 1.0 / max(uResolution, vec2(1.0)); }
vec3 T(vec2 uv) { return texture(uSceneTex, uv).rgb; }
float luma601(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float fastHash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float getDepth(vec2 uv) {
    if (uHasDepth > 0.5) return texture(uDepthTex, uv).r;
    return uv.y >= HORIZON ? 1.0 : 0.85 * pow(uv.y / HORIZON, 1.2);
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
    float depth = getDepth(uv);
    float fogFactor = clamp(clamp(depth - FOG_START, 0.0, 1.0) * FOG_CURVE, 0.0, FOG_MAX) * uFogStrength;
    fogFactor = clamp(fogFactor, 0.0, 1.0);
    return mix(color, mix(bloom, FOG_COLOR, fogFactor), fogFactor);
}

// ---------------------------------------------------------------------------
// Reflexo no chao (qUINT_ssr aproximado, versao propria sem profundidade)
// Para cada pixel do chao, sobe na tela ate achar a base de um objeto; o raio
// refletido continua a mesma distancia acima da base (espelho de verdade).
// Qualidade: Full (1.0) nitido | half (0.75) um pouco borrado | low (0.5) mais borrado
// ---------------------------------------------------------------------------
vec3 computeFloorReflection(vec2 uv, vec3 baseColor) {
    float floorMask = smoothstep(HORIZON + 0.05, HORIZON - 0.25, uv.y);
    if (floorMask <= 0.001) return baseColor;

    const int STEPS = 20;
    float MAX_REACH = max(uSsrReach, 0.05);
    float hitDist = 0.14;
    for (int i = 1; i <= STEPS; i++) {
        float d = MAX_REACH * float(i) / float(STEPS);
        vec2 p = vec2(uv.x, uv.y + d);
        if (p.y > 0.985) break;
        if (length(T(p) - baseColor) > 0.07) { hitDist = d; break; }
    }

    float wave = sin(uv.x * 26.0 + uTime * 2.2) * 0.003 * floorMask;
    vec2 reflUv = vec2(clamp(uv.x + wave, 0.002, 0.998), clamp(uv.y + hitDist * 2.0, 0.002, 0.998));

    vec2 texel = texelSize();
    vec3 reflSample;
    if (uResolutionScale >= 0.90) {
        reflSample = T(reflUv);
    } else if (uResolutionScale >= 0.62) {
        vec2 o = texel * 2.2;
        reflSample = T(reflUv) * 0.40
            + (T(clamp(reflUv + vec2( o.x,  o.y), 0.002, 0.998)) + T(clamp(reflUv + vec2(-o.x,  o.y), 0.002, 0.998))
             + T(clamp(reflUv + vec2( o.x, -o.y), 0.002, 0.998)) + T(clamp(reflUv + vec2(-o.x, -o.y), 0.002, 0.998))) * 0.15;
    } else {
        float jitter = fastHash(gl_FragCoord.xy + fract(uTime));
        vec2 o = texel * (5.5 + jitter * 2.0);
        reflSample = (T(clamp(reflUv + vec2( o.x, 0.0), 0.002, 0.998)) + T(clamp(reflUv + vec2(-o.x, 0.0), 0.002, 0.998))
                    + T(clamp(reflUv + vec2(0.0,  o.y), 0.002, 0.998)) + T(clamp(reflUv + vec2(0.0, -o.y), 0.002, 0.998))
                    + T(clamp(reflUv + vec2( o.x * 0.7,  o.y * 0.7), 0.002, 0.998))
                    + T(clamp(reflUv + vec2(-o.x * 0.7, -o.y * 0.7), 0.002, 0.998))) / 6.0;
    }

    float fade = 1.0 - clamp(hitDist / MAX_REACH, 0.0, 1.0) * 0.85;   // some com a distancia
    float blendAmt = clamp(floorMask * fade * uSsrStrength * 0.92, 0.0, 0.88);
    return mix(baseColor, reflSample * 0.9, blendAmt);
}

// ---------------------------------------------------------------------------
// Oclusao ambiente rapida (versao propria, 4 amostras)
// ---------------------------------------------------------------------------
vec3 applyFastMXAO(vec2 uv, vec3 col) {
    // 12 amostras em dois aneis: vizinhos mais claros que o pixel escurecem cantos e dobras
    vec2 t = texelSize() * mix(2.0, 6.0, clamp(uResolutionScale, 0.5, 1.0)) * max(uMxaoRadius, 0.2);
    float centerLuma = luma601(col);
    float occ = 0.0;
    for (int ring = 1; ring <= 2; ring++) {
        float r = float(ring);
        for (int i = 0; i < 6; i++) {
            float a = float(i) * 1.0471976 + r * 0.5;
            float l = luma601(T(clamp(uv + vec2(cos(a), sin(a)) * t * r, 0.002, 0.998)));
            occ += clamp((l - centerLuma) * 3.2, 0.0, 1.0) / r;
        }
    }
    occ /= 9.0;
    return col * clamp(1.0 - occ * uMxaoStrength * 0.75, 0.35, 1.0);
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

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
"""
}

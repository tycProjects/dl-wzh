#version 300 es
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

#version 300 es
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

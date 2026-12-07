#version 300 es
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

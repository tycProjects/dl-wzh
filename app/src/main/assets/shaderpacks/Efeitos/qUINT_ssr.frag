#version 450
// v42: mesma versão embutida em inject.cpp (mantidas em sincronia). Este arquivo serve pra quem ainda
// quiser olhar/ajustar os parâmetros manualmente pela aba Pastas do VMshader; quem roda de verdade dentro
// do Roblox é a cópia embutida na biblioteca (não depende mais deste arquivo nem do app separado).
layout(set = 0, binding = 0) uniform sampler2D uSceneTex;
layout(push_constant) uniform Params {
    vec2 uResolution;
    float uTime;
    float Forca;    //@param Forca 0.0 1.0 0.45 f "Força"
    float Alcance;  //@param Alcance 0.1 0.7 0.4 f "Altura do reflexo"
    float Brilho;   //@param Brilho 0.0 1.0 0.5 f "Brilho (nitidez do reflexo)"
} u;
layout(location = 0) in vec2 vTexCoord;
layout(location = 0) out vec4 fragColor;
//@name qUINT ssr (aproximado)
// SSR de verdade precisa do buffer de profundidade e das normais da cena, que um pós-processamento por
// fora do jogo não enxerga. Esta versão simula um reflexo de "chão/poça": espelha o que está ACIMA de
// uma linha de horizonte (ajustável) por cima da faixa de baixo da tela, desfocando e apagando conforme
// se afasta do horizonte - como uma poça ou piso polido refletindo o cenário de cima.
void main() {
    vec2 uv = vTexCoord;
    vec3 c = texture(uSceneTex, uv).rgb;

    // janela flutuante dentro do jogo: um paineizinho no canto superior direito (barra de título + corpo
    // com uma barra mostrando a força do qUINT_ssr + bolinha de status). Quem controla de verdade dentro
    // do Roblox são os botões de volume (volume_control_thread em inject.cpp), não esta tela.
    vec2 panelSize = vec2(96.0, 54.0);
    vec2 panelMin = u.uResolution - panelSize - vec2(10.0, 10.0);
    vec2 panelMax = u.uResolution - vec2(10.0, 10.0);
    vec2 p = gl_FragCoord.xy;
    if (p.x >= panelMin.x && p.x <= panelMax.x && p.y >= panelMin.y && p.y <= panelMax.y) {
        vec2 local = p - panelMin;
        vec3 titleBar = vec3(0.16, 0.45, 0.85);
        vec3 body = vec3(0.09, 0.12, 0.18);
        vec3 col = local.y < 14.0 ? titleBar : body;

        float barX0 = 10.0, barX1 = panelSize.x - 10.0, barY0 = 24.0, barY1 = 34.0;
        if (local.x >= barX0 && local.x <= barX1 && local.y >= barY0 && local.y <= barY1) {
            float filled = (local.x - barX0) / (barX1 - barX0);
            vec3 track = vec3(0.25, 0.27, 0.32);
            vec3 fill = mix(vec3(0.75, 0.2, 0.2), vec3(0.25, 0.85, 0.35), u.Forca);
            col = filled <= u.Forca ? fill : track;
        }

        vec2 dotCenter = vec2(panelSize.x - 10.0, 7.0);
        if (length(local - dotCenter) < 4.0) {
            col = u.Forca > 0.001 ? vec3(0.25, 0.85, 0.35) : vec3(0.75, 0.2, 0.2);
        }

        float border = (local.x < 2.0 || local.x > panelSize.x - 2.0 || local.y < 2.0 || local.y > panelSize.y - 2.0) ? 1.0 : 0.0;
        col = mix(col, vec3(1.0), border * 0.5);

        fragColor = vec4(mix(c, col, 0.85), 1.0);
        return;
    }

    float horizonte = 1.0 - u.Alcance;
    float mask = smoothstep(horizonte - 0.015, horizonte, uv.y);
    if (mask <= 0.001 || u.Forca <= 0.001) { fragColor = vec4(c, 1.0); return; }

    float profundidade = clamp((uv.y - horizonte) / max(u.Alcance, 1e-4), 0.0, 1.0);
    vec2 texel = 1.0 / u.uResolution;
    vec2 reflUv = vec2(uv.x, clamp(horizonte - (uv.y - horizonte), 0.0, horizonte));

    float spread = mix(0.5, 6.0, profundidade) * mix(2.0, 0.4, u.Brilho);
    vec3 refl = vec3(0.0);
    float wsum = 0.0;
    for (int i = -2; i <= 2; i++) {
        for (int j = -1; j <= 1; j++) {
            vec2 o = vec2(float(j) * texel.x, float(i) * texel.y) * spread;
            vec2 ruv = clamp(reflUv + o, vec2(0.0), vec2(1.0));
            float w = 1.0 - (abs(float(i)) + abs(float(j))) * 0.12;
            refl += texture(uSceneTex, ruv).rgb * w;
            wsum += w;
        }
    }
    refl /= wsum;
    refl *= mix(0.95, 0.65, profundidade);

    float forcaFinal = u.Forca * mask * mix(1.0, 0.6, profundidade);
    vec3 outc = mix(c, refl, forcaFinal);
    fragColor = vec4(clamp(outc, 0.0, 1.0), 1.0);
}

package com.prismlite.shader

/**
 * Shaders GLSL ES 3.0 (implementações próprias, inspiradas nas técnicas clássicas de
 * SweetFX / qUINT / CShade: sharpen, bloom, AO falso, color grading, vinheta).
 * O overlay só enxerga a imagem final (sem depth buffer), então tudo aqui usa apenas cor.
 */
object ShaderSource {
    val VERT = """
#version 300 es
layout(location = 0) in vec2 aPos;
uniform mat4 uTexMatrix;
out vec2 vUv;
out vec2 vScr;
void main() {
    vScr = aPos * 0.5 + 0.5;
    vUv = (uTexMatrix * vec4(vScr, 0.0, 1.0)).xy;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
""".trimIndent()

    val FRAG = """
#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

uniform samplerExternalOES uTex;
uniform vec2 uTexel;
uniform float uStrength;
uniform float uAmbient, uRadius, uAmbThr;
uniform float uGlow, uGlowThr;
uniform float uDepthCue, uSharpen;
uniform float uExposure, uContrast, uSat, uVib, uWarmth, uVignette;
uniform vec3 uShadowTint, uHighTint;

in vec2 vUv;
in vec2 vScr;
out vec4 fragColor;

float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
vec3 tap(vec2 uv) { return texture(uTex, uv).rgb; }

void main() {
    vec3 orig = tap(vUv);
    vec3 c = orig;

    // 1) Nitidez (unsharp mask de 4 taps, com limite para evitar halos)
    if (uSharpen > 0.0) {
        vec3 blur = 0.25 * (tap(vUv + vec2(uTexel.x, 0.0)) + tap(vUv - vec2(uTexel.x, 0.0))
                          + tap(vUv + vec2(0.0, uTexel.y)) + tap(vUv - vec2(0.0, uTexel.y)));
        c += clamp((c - blur) * uSharpen, -0.12, 0.12);
    }
    float l = luma(c);

    // 2) Coleta em espiral (12 taps): luz para sombras, brilho para glow, média para AO falso
    vec3 amb = vec3(0.0);
    vec3 glw = vec3(0.0);
    float avgL = 0.0;
    const int N = 12;
    float rad = uRadius * 24.0;
    for (int i = 0; i < N; i++) {
        float a = float(i) * 2.3999632;
        float rr = rad * sqrt((float(i) + 0.5) / float(N));
        vec3 s = tap(vUv + vec2(cos(a), sin(a)) * rr * uTexel);
        float sl = luma(s);
        avgL += sl;
        amb += s * smoothstep(uAmbThr, uAmbThr + 0.25, sl);
        glw += s * smoothstep(uGlowThr, 1.0, sl);
    }
    avgL /= float(N);
    amb /= float(N);
    glw /= float(N);

    // 3) Luz ambiente: devolve às sombras a luz que já existe no frame
    float shadowMask = 1.0 - smoothstep(0.25, 0.85, l);
    c += amb * uAmbient * shadowMask * 1.5;

    // 4) Profundidade falsa (AO por contraste local): cantos/dobras mais escuros
    float d = l - avgL;
    c *= clamp(1.0 + (d < 0.0 ? d * uDepthCue * 2.5 : d * uDepthCue * 0.6), 0.5, 1.3);

    // 5) Glow / brilho em superfícies claras (blend screen) - simula reflexo especular
    vec3 g = clamp(glw * uGlow * 2.0, 0.0, 1.0);
    c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - g);

    // 6) Color grading
    c *= exp2(uExposure);
    c = (c - 0.5) * uContrast + 0.5;
    float gl = luma(c);
    c = mix(vec3(gl), c, uSat);
    float mx = max(c.r, max(c.g, c.b));
    float mn = min(c.r, min(c.g, c.b));
    c = mix(vec3(gl), c, 1.0 + uVib * (1.0 - (mx - mn)));
    c.r *= 1.0 + uWarmth * 0.12;
    c.b *= 1.0 - uWarmth * 0.12;
    c *= mix(uShadowTint, uHighTint, smoothstep(0.0, 1.0, luma(c)));

    // 7) Vinheta
    float v = length(vScr - 0.5) * 1.4142;
    c *= 1.0 - uVignette * smoothstep(0.35, 1.0, v);

    fragColor = vec4(clamp(mix(orig, c, uStrength), 0.0, 1.0), 1.0);
}
""".trimIndent()
}

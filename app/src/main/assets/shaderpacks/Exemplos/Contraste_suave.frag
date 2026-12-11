#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
uniform float Forca; //@param 0 1 0.35 f "Força"
uniform float Calor; //@param -0.5 0.5 0.0 f "Calor (frio/quente)"
void main() {
    vec3 c = texture(uSceneTex, vTexCoord).rgb;
    vec3 curva = c * c * (3.0 - 2.0 * c);
    c = mix(c, curva, Forca);
    c.r += Calor * 0.1;
    c.b -= Calor * 0.1;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}

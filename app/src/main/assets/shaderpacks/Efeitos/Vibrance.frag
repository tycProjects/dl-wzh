#version 300 es
precision highp float;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
//@name Vibrance
uniform float Vibrancia; //@param Vibrancia -1.0 1.0 0.35 f "Vibrância"
void main() {
    vec3 c = texture(uSceneTex, vTexCoord).rgb;
    float maxc = max(c.r, max(c.g, c.b));
    float minc = min(c.r, min(c.g, c.b));
    float sat = maxc - minc;                              // quanto mais saturado já está, menos reforça
    float gray = dot(c, vec3(0.299, 0.587, 0.114));
    vec3 outc = mix(vec3(gray), c, 1.0 + Vibrancia * (1.0 - sat));
    fragColor = vec4(clamp(outc, 0.0, 1.0), 1.0);
}

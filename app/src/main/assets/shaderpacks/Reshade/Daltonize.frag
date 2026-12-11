#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
uniform sampler2D uSceneTex;
uniform vec2 uResolution;
uniform float uTime;
in vec2 vTexCoord;
out vec4 fragColor;
#define __RESHADE__ 50900
#define BUFFER_COLOR_BIT_DEPTH 8
#define BUFFER_WIDTH uResolution.x
#define BUFFER_HEIGHT uResolution.y
#define BUFFER_RCP_WIDTH (1.0/uResolution.x)
#define BUFFER_RCP_HEIGHT (1.0/uResolution.y)
#define BUFFER_PIXEL_SIZE (1.0/uResolution)
#define BUFFER_SCREEN_SIZE uResolution
#define BUFFER_ASPECT_RATIO (uResolution.x/uResolution.y)
#define AspectRatio (uResolution.x/uResolution.y)
#define PixelSize (1.0/uResolution)
#define ScreenSize uResolution
#define lerp mix
#define frac fract
#define atan2 atan
#define rsqrt inversesqrt
#define ddx dFdx
#define ddy dFdy
#define mul(a,b) ((b)*(a))
#define mad(a,b,c) ((a)*(b)+(c))
#define fmod(x,y) ((x)-(y)*trunc((x)/(y)))
#define rcp(x) (1.0/(x))
#define log10(x) (log(x)*0.4342944819)
#define tex2D(s,c) texture(s,c)
#define tex2Dlod(s,c) textureLod(s,(c).xy,(c).w)
#define tex2Dbias(s,c) texture(s,(c).xy,(c).w)
#define tex2Dfetch(s,p) texelFetch(s,ivec2(p),0)
#define tex2Doffset(s,c,o) textureOffset(s,c,ivec2(o))
#define sincos(x,s,c) { s = sin(x); c = cos(x); }
float saturate(float x){return clamp(x,0.0,1.0);}
vec2 saturate(vec2 x){return clamp(x,0.0,1.0);}
vec3 saturate(vec3 x){return clamp(x,0.0,1.0);}
vec4 saturate(vec4 x){return clamp(x,0.0,1.0);}
vec2 pow(vec2 a,float b){return pow(a,vec2(b));}
vec3 pow(vec3 a,float b){return pow(a,vec3(b));}
vec4 pow(vec4 a,float b){return pow(a,vec4(b));}
float GetLinearizedDepth(vec2 uv){return 0.0;}   // sem depth buffer do ReShade: opcoes de profundidade nao fazem efeito
//@name Daltonize

//@param Type 0 2 0 i "Type"
uniform float Type;
vec3 PS_DaltonizeFXmain(vec4 vpos, vec2 texcoord) {
	vec3 _vm_input = vec3(tex2D(uSceneTex, texcoord).rgb);

	
	float OnizeL = (17.8824 * _vm_input.r) + (43.5161 * _vm_input.g) + (4.11935 * _vm_input.b);
	float OnizeM = (3.45565 * _vm_input.r) + (27.1554 * _vm_input.g) + (3.86714 * _vm_input.b);
	float OnizeS = (0.0299566 * _vm_input.r) + (0.184309 * _vm_input.g) + (1.46709 * _vm_input.b);
	
	
	float Daltl, Daltm, Dalts;

	if (Type == 0.0) 
	{
		Daltl = 0.0 * OnizeL + 2.02344 * OnizeM + -2.52581 * OnizeS;
		Daltm = 0.0 * OnizeL + 1.0 * OnizeM + 0.0 * OnizeS;
		Dalts = 0.0 * OnizeL + 0.0 * OnizeM + 1.0 * OnizeS;
	}
	else if (Type == 1.0) 
	{
		Daltl = 1.0 * OnizeL + 0.0 * OnizeM + 0.0 * OnizeS;
		Daltm = 0.494207 * OnizeL + 0.0 * OnizeM + 1.24827 * OnizeS;
		Dalts = 0.0 * OnizeL + 0.0 * OnizeM + 1.0 * OnizeS;
	}
	else if (Type == 2.0) 
	{
		Daltl = 1.0 * OnizeL + 0.0 * OnizeM + 0.0 * OnizeS;
		Daltm = 0.0 * OnizeL + 1.0 * OnizeM + 0.0 * OnizeS;
		Dalts = -0.395913 * OnizeL + 0.801109 * OnizeM + 0.0 * OnizeS;
	}
	
	
	vec3 error;
	error.r = (0.0809444479 * Daltl) + (-0.130504409 * Daltm) + (0.116721066 * Dalts);
	error.g = (-0.0102485335 * Daltl) + (0.0540193266 * Daltm) + (-0.113614708 * Dalts);
	error.b = (-0.000365296938 * Daltl) + (-0.00412161469 * Daltm) + (0.693511405 * Dalts);
	
	
	error = (_vm_input - error);
	
	
	vec3 correction;
	correction.r = 0.0; 
	correction.g = (error.r * 0.7) + (error.g * 1.0); 
	correction.b = (error.r * 0.7) + (error.b * 1.0); 
	
	
	correction = _vm_input + correction;
	
	return correction;
}

void main() {
  fragColor = vec4(PS_DaltonizeFXmain(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord), 1.0);
}

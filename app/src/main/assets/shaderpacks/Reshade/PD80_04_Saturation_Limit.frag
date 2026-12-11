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
//@name prod80_04_Saturation_Limiter

//@param saturation_limit 0 1 1 f "Saturation Limit"
vec3 HUEToRGB( in float H )
{
    return saturate( vec3( abs( H * 6.0 - 3.0 ) - 1.0,
                                  2.0 - abs( H * 6.0 - 2.0 ),
                                  2.0 - abs( H * 6.0 - 4.0 )));
}
vec3 RGBToHCV( in vec3 RGB )
{
    
    vec4 P         = vec4(( RGB.g < RGB.b ) ? vec4( RGB.bg, -1.0, 2.0/3.0 ) : vec4( RGB.gb, 0.0, -1.0/3.0 ));
    vec4 Q1        = vec4(( RGB.r < P.x ) ? vec4( P.xyw, RGB.r ) : vec4( RGB.r, P.yzx ));
    float C          = Q1.x - min( Q1.w, Q1.y );
    float H          = abs(( Q1.w - Q1.y ) / ( 6.0 * C + 0.000001 ) + Q1.z );
    return vec3( H, C, Q1.x );
}
vec3 RGBToHSL( in vec3 RGB )
{
    RGB.xyz          = max( RGB.xyz, 0.000001 );
    vec3 HCV       = vec3(RGBToHCV(RGB));
    float L          = HCV.z - HCV.y * 0.5;
    float S          = HCV.y / ( 1.0 - abs( L * 2.0 - 1.0 ) + 0.000001);
    return vec3( HCV.x, S, L );
}
vec3 HSLToRGB( in vec3 HSL )
{
    vec3 RGB       = vec3(HUEToRGB(HSL.x));
    float C          = (1.0 - abs(2.0 * HSL.z - 1.0)) * HSL.y;
    return ( RGB - 0.5 ) * C + HSL.z;
}
#define reference_white     vec3( 0.95047, 1.0, 1.08883 )
#define K_val               float( 24389.0 / 27.0 )
#define E_val               float( 216.0 / 24389.0 )
uniform float saturation_limit;
vec4 PS_Satlimit(vec4 pos, vec2 texcoord) {
		vec3 color = vec3(tex2D( uSceneTex, texcoord ).xyz);
		color.xyz = RGBToHSL( color.xyz );
		color.y = min( color.y, saturation_limit );
        color.xyz = HSLToRGB( color.xyz );
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_Satlimit(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

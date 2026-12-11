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
//@name prod80_04_ColorIsolation

//@param hueMid 0 1 0 f "Hue Selection (Middle)"
//@param hueRange 0 1 0.167 f "Hue Range Selection"
//@param satLimit 0 1 1 f "Saturation Output"
//@param fxcolorMix 0 1 1 f "Mix with Original"
vec3 RGBToHSV(vec3 c)
{
    vec4 K = vec4(vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0));
    vec4 p = vec4(c.g < c.b ? vec4(c.bg, K.wz) : vec4(c.gb, K.xy));
    vec4 q = vec4(c.r < p.x ? vec4(p.xyw, c.r) : vec4(c.r, p.yzx));

    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}
#define reference_white     vec3( 0.95047, 1.0, 1.08883 )
#define K_val               float( 24389.0 / 27.0 )
#define E_val               float( 216.0 / 24389.0 )
uniform float hueMid;
uniform float hueRange;
uniform float satLimit;
uniform float fxcolorMix;
#define LumCoeff vec3(0.212656, 0.715158, 0.072186)
float getLuminance( in vec3 x )
    {
        return dot( x, LumCoeff );
    }
float smootherstep( float x )
    {
        return x * x * x * ( x * ( x * 6.0 - 15.0 ) + 10.0 );
    }
vec4 PS_ColorIso(vec4 pos, vec2 texcoord) {
        vec4 color     = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz        = saturate( color.xyz ); 
        
        float grey       = getLuminance( color.xyz );
        float hue        = RGBToHSV( color.xyz ).x;
        
        float r          = rcp( hueRange );
        vec3 w         = vec3(max( 1.0 - abs(( hue - hueMid        ) * r ), 0.0 ));
        w.y              = max( 1.0 - abs(( hue + 1.0 - hueMid ) * r ), 0.0 );
        w.z              = max( 1.0 - abs(( hue - 1.0 - hueMid ) * r ), 0.0 );
        float weight     = dot( w.xyz, 1.0 );
        
        vec3 newc      = vec3(lerp( grey, color.xyz, smootherstep( weight ) * satLimit ));
        color.xyz        = lerp( color.xyz, newc.xyz, fxcolorMix );

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_ColorIso(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

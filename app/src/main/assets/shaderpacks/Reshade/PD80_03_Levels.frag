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
//@name prod80_03_Levels
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 1 f "Dither Strength"
//@param ig 0.05 10 1 f "Gamma Adjustment"
//@param display_depth_f 0 1 0 b "Show depth texture. The below adjustments only apply to white ar"
//@param depthStart 0 1 0 f "Change Depth Start Plane"
//@param depthEnd 0 1 0.1 f "Change Depth End Plane"
//@param depthCurve 0.05 8 1 f "Depth Curve Adjustment"
//@param igd 0.05 10 1 f "Gamma Adjustment Far"
#define pp 0.0
const vec2 dither_uv = vec2(vec2( BUFFER_WIDTH, BUFFER_HEIGHT ) / 512.0);
vec4 dither( sampler2D tex, vec2 coords, float var, bool enabler, float str, bool motion, float swing )
{
    coords.xy    *= dither_uv.xy;
    vec4 noise  = vec4(tex2D( tex, coords.xy ));
    float mot     = motion ? pp.x + var : 0.0;
    noise         = frac( noise + 0.61803398875 * mot );
    noise         = ( noise * 2.0 - 1.0 ) * swing;
    return ( enabler ) ? noise * ( str / 255.0 ) : vec4( 0.0, 0.0, 0.0, 0.0 );
}
#ifndef LEVELS_USE_DEPTH
#define LEVELS_USE_DEPTH    0 
#endif
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
const vec3 ib = vec3(vec3(0.0, 0.0, 0.0));
const vec3 iw = vec3(vec3(1.0, 1.0, 1.0));
const vec3 ob = vec3(vec3(0.0, 0.0, 0.0));
const vec3 ow = vec3(vec3(1.0, 1.0, 1.0));
uniform float ig;
#if( LEVELS_USE_DEPTH == 1 )
#define display_depth (display_depth_f > 0.5)
uniform float depthStart;
uniform float depthEnd;
uniform float depthCurve;
const vec3 ibd = vec3(vec3(0.0, 0.0, 0.0));
const vec3 iwd = vec3(vec3(1.0, 1.0, 1.0));
const vec3 obd = vec3(vec3(0.0, 0.0, 0.0));
const vec3 owd = vec3(vec3(1.0, 1.0, 1.0));
uniform float igd;
#endif
#define pingpong 0.0
vec3 levels( vec3 color, vec3 blackin, vec3 whitein, float gamma, vec3 outblack, vec3 outwhite )
    {
        vec3 ret       = vec3(saturate( color.xyz - blackin.xyz ) / max( whitein.xyz - blackin.xyz, 0.000001 ));
        ret.xyz          = pow( ret.xyz, gamma );
        ret.xyz          = ret.xyz * saturate( outwhite.xyz - outblack.xyz ) + outblack.xyz;
        return ret;
    }
vec4 PS_Levels(vec4 pos, vec2 texcoord) {
        vec4 color     = vec4(tex2D( uSceneTex, texcoord ));
        
        
        vec4 dnoise      = vec4(dither( samplerRGBNoise, texcoord.xy, 2.0, enable_dither, dither_strength, 1.0, 0.5 ));

        #if( LEVELS_USE_DEPTH == 1 )
        float depth      = GetLinearizedDepth( texcoord ).x;
        depth            = smoothstep( depthStart, depthEnd, depth );
        depth            = pow( depth, depthCurve );
        depth            = saturate( depth + dnoise.w );
        #endif

        color.xyz        = saturate( color.xyz + dnoise.w );
        vec3 dcolor    = vec3(color.xyz);
        color.xyz        = levels( color.xyz,  saturate( ib.xyz + dnoise.xyz ),
                                               saturate( iw.xyz + dnoise.yzx ),
                                               ig, 
                                               saturate( ob.xyz + dnoise.zxy ), 
                                               saturate( ow.xyz + dnoise.wxz ));
        
        #if( LEVELS_USE_DEPTH == 1 )
        dcolor.xyz       = levels( dcolor.xyz, saturate( ibd.xyz + dnoise.xyz ),
                                               saturate( iwd.xyz + dnoise.yzx ),
                                               igd, 
                                               saturate( obd.xyz + dnoise.zxy ), 
                                               saturate( owd.xyz + dnoise.wxz ));
                                               
        color.xyz        = lerp( color.xyz, dcolor.xyz, depth );
        color.xyz        = lerp( color.xyz, depth.xxx, display_depth );
        #endif
        
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_Levels(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

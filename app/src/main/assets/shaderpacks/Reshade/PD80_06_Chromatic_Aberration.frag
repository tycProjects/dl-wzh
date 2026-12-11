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
//@name prod80_06_ChromaticAberration

//@param CA_type 0 1 0 i "Chromatic Aberration Type"
//@param degrees 0 360 135 i "CA Rotation Offset"
//@param CA -150 150 -12 f "CA Global Width"
//@param sampleSTEPS 8 96 24 i "Number of Hues"
//@param CA_strength 0 1 1 f "CA Effect Strength"
//@param show_CA_f 0 1 0 b "CA Show Center / Vignette"
//@param CA_width 0 5 1 f "CA Width"
//@param CA_curve 0.1 12 1 f "CA Curve"
//@param oX -1 1 0 f "CA Center (X)"
//@param oY -1 1 0 f "CA Center (Y)"
//@param CA_shapeX 0.2 6 1 f "CA Shape (X)"
//@param CA_shapeY 0.2 6 1 f "CA Shape (Y)"
//@param enable_depth_int_f 0 1 0 b "Intensity: Enable depth based adjustments. Make sure you have se"
//@param enable_depth_width_f 0 1 0 b "Width: Enable depth based adjustments. Make sure you have setup "
//@param display_depth_f 0 1 0 b "Show depth texture"
//@param depthStart 0 1 0 f "Change Depth Start Plane"
//@param depthEnd 0 1 0.1 f "Change Depth End Plane"
//@param depthCurve 0.05 8 1 f "Depth Curve Adjustment"
#if __RENDERER__ == 0x9000
#ifndef CA_sampleSTEPS
#define CA_sampleSTEPS     24.0  
#endif
#define CA_DX9_MODE        1
#else
#define CA_DX9_MODE        0
#endif
uniform float CA_type;
uniform float degrees;
uniform float CA;
#if CA_DX9_MODE == 0
uniform float sampleSTEPS;
#endif
uniform float CA_strength;
#define show_CA (show_CA_f > 0.5)
const vec3 vignetteColor = vec3(vec3(0.0, 0.0, 0.0));
uniform float CA_width;
uniform float CA_curve;
uniform float oX;
uniform float oY;
uniform float CA_shapeX;
uniform float CA_shapeY;
#define enable_depth_int (enable_depth_int_f > 0.5)
#define enable_depth_width (enable_depth_width_f > 0.5)
#define display_depth (display_depth_f > 0.5)
uniform float depthStart;
uniform float depthEnd;
uniform float depthCurve;
vec3 HUEToRGB( float H )
    {
        return saturate( vec3( abs( H * 6.0 - 3.0 ) - 1.0,
                                 2.0 - abs( H * 6.0 - 2.0 ),
                                 2.0 - abs( H * 6.0 - 4.0 )));
    }
vec4 PS_CA(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(0.0);
        float px          = BUFFER_RCP_WIDTH;
        float py          = BUFFER_RCP_HEIGHT;
        float aspect      = float( BUFFER_WIDTH * BUFFER_RCP_HEIGHT );
        vec3 orig       = vec3(tex2D( uSceneTex, texcoord ).xyz);
        float depth       = GetLinearizedDepth( texcoord ).x;
        depth             = smoothstep( depthStart, depthEnd, depth );
        depth             = pow( depth, depthCurve );
        float CA_width_n  = CA_width;
        if( enable_depth_width )
            CA_width_n    *= depth;

        
        vec2 coords     = vec2(texcoord.xy * 2.0 - vec2( oX + 1.0, oY + 1.0 )); 
        vec2 uv         = vec2(coords.xy);
        coords.xy         /= vec2( CA_shapeX / aspect, CA_shapeY );
        vec2 caintensity= vec2(length( coords.xy ) * CA_width_n);
        caintensity.y     = caintensity.x * caintensity.x + 1.0;
        caintensity.x     = 1.0 - ( 1.0 / ( caintensity.y * caintensity.y ));
        caintensity.x     = pow( caintensity.x, CA_curve );

        float degreesY      = degrees;
        float c           = 0.0;
        float s           = 0.0;
        switch(int( CA_type ))
        {
            
            case 0:
            {
                degreesY      = degrees + 90.0 > 360.0 ? degreesY = degrees + 90.0 - 360.0 : degrees + 90.0;
                c             = cos( radians( degrees )) * uv.x;
                s             = sin( radians( degreesY )) * uv.y;
            }
            break;
            
            case 1:
            {
                c             = cos( radians( degrees ));
                s             = sin( radians( degreesY ));
            }
            break;
            
            case 2:
            {
                degreesY      = degrees + 90.0 > 360.0 ? degreesY = degrees + 90.0 - 360.0 : degrees + 90.0;
                caintensity.x = 1.0;
                c             = cos( radians( degrees )) * uv.x;
                s             = sin( radians( degreesY )) * uv.y;
            }
            break;
            
            case 3:
            {
                caintensity.x = 1.0;
                c             = cos( radians( degrees ));
                s             = sin( radians( degreesY ));
            }
            break;
        }
        
        
        if( enable_depth_int )
            caintensity.x *= depth;

        vec3 huecolor   = vec3(0.0);
        vec3 temp       = vec3(0.0);
#if CA_DX9_MODE == 1
        float o1          = CA_sampleSTEPS - 1.0;
#else
        float o1          = sampleSTEPS - 1.0;
#endif
        float o2          = 0.0;
        vec3 d          = vec3(0.0);

        
        float caWidth     = CA * ( max( BUFFER_WIDTH, BUFFER_HEIGHT ) / 1920.0 ); 

        float offsetX     = px * c * caintensity.x;
        float offsetY     = py * s * caintensity.x;
#if CA_DX9_MODE == 1
        float sampst      = CA_sampleSTEPS;
        for( float i = 0.0; i < CA_sampleSTEPS; i++ )
#else
        float sampst      = sampleSTEPS;
        for( float i = 0.0; i < sampleSTEPS; i++ )
#endif
        {
            huecolor.xyz  = HUEToRGB( i / sampst );
            o2            = lerp( -caWidth, caWidth, i / o1 );
            temp.xyz      = tex2D( uSceneTex, texcoord.xy + vec2( o2 * offsetX, o2 * offsetY )).xyz;
            color.xyz     += temp.xyz * huecolor.xyz;
            d.xyz         += huecolor.xyz;
        }
        
        color.xyz           /= dot( d.xyz, 0.333333 ); 
        color.xyz           = lerp( orig.xyz, color.xyz, CA_strength );
        color.xyz           = lerp( color.xyz, vignetteColor.xyz * caintensity.x + ( 1.0 - caintensity.x ) * color.xyz, show_CA );
        color.xyz           = display_depth ? depth.xxx : color.xyz;
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_CA(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

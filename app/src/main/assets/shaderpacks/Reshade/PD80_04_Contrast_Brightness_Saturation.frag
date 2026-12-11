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
//@name prod80_04_ContrastBrightnessSaturation
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
uniform sampler2D samplerGaussNoise; //@tex pd80_gaussnoise.png
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 1 f "Dither Strength"
//@param tint -1 1 0 f "Tint"
//@param exposureN -4 4 0 f "Exposure"
//@param contrast -1 1.5 0 f "Contrast"
//@param brightness -1 1.5 0 f "Brightness"
//@param saturation -1 1 0 f "Saturation"
//@param vibrance -1 1 0 f "Vibrance"
//@param huemid 0 1 0 f "Color Hue"
//@param huerange 0 1 0.167 f "Hue Range Selection"
//@param sat_custom -2 2 0 f "Custom Saturation Level"
//@param sat_r -2 2 0 f "Red Saturation"
//@param sat_y -2 2 0 f "Yellow Saturation"
//@param sat_g -2 2 0 f "Green Saturation"
//@param sat_a -2 2 0 f "Aqua Saturation"
//@param sat_b -2 2 0 f "Blue Saturation"
//@param sat_p -2 2 0 f "Purple Saturation"
//@param sat_m -2 2 0 f "Magenta Saturation"
//@param enable_depth_f 0 1 0 b "Enable depth based adjustments. Make sure you have setup your de"
//@param display_depth_f 0 1 0 b "Show depth texture"
//@param depthStart 0 1 0 f "Change Depth Start Plane"
//@param depthEnd 0 1 0.1 f "Change Depth End Plane"
//@param depthCurve 0.05 8 1 f "Depth Curve Adjustment"
//@param exposureD -4 4 0 f "Exposure Far"
//@param contrastD -1 1.5 0 f "Contrast Far"
//@param brightnessD -1 1.5 0 f "Brightness Far"
//@param saturationD -1 1 0 f "Saturation Far"
//@param vibranceD -1 1 0 f "Vibrance Far"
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
#define reference_white     vec3( 0.95047, 1.0, 1.08883 )
#define K_val               float( 24389.0 / 27.0 )
#define E_val               float( 216.0 / 24389.0 )
float getAvgColor( vec3 col )
{
    return dot( col.xyz, vec3( 0.333333, 0.333334, 0.333333 ));
}
vec3 ClipColor( vec3 color )
{
    float lum         = getAvgColor( color.xyz );
    float mincol      = min( min( color.x, color.y ), color.z );
    float maxcol      = max( max( color.x, color.y ), color.z );
    color.xyz         = ( mincol < 0.0 ) ? lum + (( color.xyz - lum ) * lum ) / ( lum - mincol ) : color.xyz;
    color.xyz         = ( maxcol > 1.0 ) ? lum + (( color.xyz - lum ) * ( 1.0 - lum )) / ( maxcol - lum ) : color.xyz;
    return color;
}
vec3 blendLuma( vec3 base, vec3 blend )
{
    float lumbase     = getAvgColor( base.xyz );
    float lumblend    = getAvgColor( blend.xyz );
    float ldiff       = lumblend - lumbase;
    vec3 col        = vec3(base.xyz + ldiff);
    return ClipColor( col.xyz );
}
vec3 sl( vec3 c, vec3 b )
{ 
    return b < 0.5 ? ( 2.0 * c * b + c * c * ( 1.0 - 2.0 * b )) :
                      ( sqrt( c ) * ( 2.0 * b - 1.0 ) + 2.0 * c * ( 1.0 - b ));
}
float getLum( in vec3 x )
{
    return dot( x, vec3( 0.212656, 0.715158, 0.072186 ));
}
vec3 exposure( vec3 res, float x )
{
    x = x < 0.0 ? x * 0.333 : x;
    return saturate( res.xyz * ( x * ( 1.0 - res.xyz ) + 1.0 ));
}
vec3 con( vec3 res, float x )
{
    
    vec3 c = vec3(sl( res.xyz, res.xyz ));
    x = ( x < 0.0 ) ? x * 0.5 : x;
    return saturate( lerp( res.xyz, c.xyz, x ));
}
vec3 bri( vec3 res, float x )
{
    
    vec3 c = vec3(1.0 - ( 1.0 - res.xyz ) * ( 1.0 - res.xyz ));
    x = ( x < 0.0 ) ? x * 0.5 : x;
    return saturate( lerp( res.xyz, c.xyz, x ));   
}
vec3 sat( vec3 res, float x )
{
    return saturate( lerp( getLum( res.xyz ), res.xyz, x + 1.0 ));
}
vec3 vib( vec3 res, float x )
{
    vec4 sat = vec4(0.0);
    sat.xy = vec2( min( min( res.x, res.y ), res.z ), max( max( res.x, res.y ), res.z ));
    sat.z = sat.y - sat.x;
    sat.w = getLum( res.xyz );
    return saturate( lerp( sat.w, res.xyz, 1.0 + ( x * ( 1.0 - sat.z ))));
}
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
uniform float tint;
uniform float exposureN;
uniform float contrast;
uniform float brightness;
uniform float saturation;
uniform float vibrance;
uniform float huemid;
uniform float huerange;
uniform float sat_custom;
uniform float sat_r;
uniform float sat_y;
uniform float sat_g;
uniform float sat_a;
uniform float sat_b;
uniform float sat_p;
uniform float sat_m;
#define enable_depth (enable_depth_f > 0.5)
#define display_depth (display_depth_f > 0.5)
uniform float depthStart;
uniform float depthEnd;
uniform float depthCurve;
uniform float exposureD;
uniform float contrastD;
uniform float brightnessD;
uniform float saturationD;
uniform float vibranceD;
float getLuminance( in vec3 x )
    {
        return dot( x, vec3( 0.212656, 0.715158, 0.072186 ));
    }
float curve( float x )
    {
        return x * x * ( 3.0 - 2.0 * x );
    }
vec3 channelsat( vec3 col, float r, float y, float g, float a, float b, float p, float m, float hue )
    {
        float desat        = getLuminance( col.xyz );

        
        
        
        
        
        
        
        

        float weight_r     = curve( max( 1.0 - abs(  hue               * 6.0 ), 0.0 )) +
                             curve( max( 1.0 - abs(( hue - 1.0      ) * 6.0 ), 0.0 ));
        float weight_y     = curve( max( 1.0 - abs(( hue - 0.166667 ) * 6.0 ), 0.0 ));
        float weight_g     = curve( max( 1.0 - abs(( hue - 0.333333 ) * 6.0 ), 0.0 ));
        float weight_a     = curve( max( 1.0 - abs(( hue - 0.5      ) * 6.0 ), 0.0 ));
        float weight_b     = curve( max( 1.0 - abs(( hue - 0.666667 ) * 6.0 ), 0.0 ));
        float weight_p     = curve( max( 1.0 - abs(( hue - 0.75     ) * 6.0 ), 0.0 ));
        float weight_m     = curve( max( 1.0 - abs(( hue - 0.833333 ) * 6.0 ), 0.0 ));

        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + r * weight_r, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + y * weight_y, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + g * weight_g, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + a * weight_a, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + b * weight_b, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + p * weight_p, 0.0, 2.0 ));
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + m * weight_m, 0.0, 2.0 ));

        return saturate( col.xyz );
    }
vec3 customsat( vec3 col, float h, float range, float sat, float hue )
    {
        float desat        = getLuminance( col.xyz );
        float r            = rcp( range );
        vec3 w           = vec3(max( 1.0 - abs(( hue - h        ) * r ), 0.0 ));
        w.y                = max( 1.0 - abs(( hue + 1.0 - h ) * r ), 0.0 );
        w.z                = max( 1.0 - abs(( hue - 1.0 - h ) * r ), 0.0 );
        float weight       = curve( dot( w.xyz, 1.0 )) * sat;
        col.xyz            = lerp( desat, col.xyz, clamp( 1.0 + weight, 0.0, 2.0 ));
        return saturate( col.xyz );
    }
vec4 PS_CBS(vec4 pos, vec2 texcoord) {
        vec4 color     = vec4(tex2D( uSceneTex, texcoord ));
        
        
        vec4 dnoise    = vec4(dither( samplerRGBNoise, texcoord.xy, 6.0, enable_dither, dither_strength, 1.0, 0.5 ));
        color.xyz        = saturate( color.xyz + dnoise.xyz );

        float depth      = GetLinearizedDepth( texcoord ).x;
        depth            = smoothstep( depthStart, depthEnd, depth );
        depth            = pow( depth, depthCurve );
        vec4 dnoise2   = vec4(dither( samplerGaussNoise, texcoord.xy, 0.0, 1.0, 1.0, 0.0, 1.0 ));
        depth            = saturate( depth + dnoise2.x );

        vec3 cold      = vec3(vec3( 0.0,  0.365, 1.0 )); 
        vec3 warm      = vec3(vec3( 0.98, 0.588, 0.0 )); 

        color.xyz        = ( tint < 0.0 ) ? lerp( color.xyz, blendLuma( cold.xyz, color.xyz ), abs( tint )) :
                                             lerp( color.xyz, blendLuma( warm.xyz, color.xyz ), tint );

        vec3 dcolor    = vec3(color.xyz);
        color.xyz        = exposure( color.xyz, exposureN );
        color.xyz        = con( color.xyz, contrast   );
        color.xyz        = bri( color.xyz, brightness );
        color.xyz        = sat( color.xyz, saturation );
        color.xyz        = vib( color.xyz, vibrance   );

        dcolor.xyz       = exposure( dcolor.xyz, exposureD );
        dcolor.xyz       = con( dcolor.xyz, contrastD   );
        dcolor.xyz       = bri( dcolor.xyz, brightnessD );
        dcolor.xyz       = sat( dcolor.xyz, saturationD );
        dcolor.xyz       = vib( dcolor.xyz, vibranceD   );
        
        color.xyz        = lerp( color.xyz, dcolor.xyz, enable_depth * depth ); 

        float chue       = RGBToHSL( color.xyz ).x;
        color.xyz        = channelsat( color.xyz, sat_r, sat_y, sat_g, sat_a, sat_b, sat_p, sat_m, chue );
        color.xyz        = customsat( color.xyz, huemid, huerange, sat_custom, chue );

        color.xyz        = display_depth ? depth.xxx : color.xyz; 

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_CBS(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

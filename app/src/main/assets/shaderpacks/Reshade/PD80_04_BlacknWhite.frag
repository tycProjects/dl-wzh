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
//@name prod80_04_Black_and_White
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 1 f "Dither Strength"
//@param curve_str 1 4 1.5 f "Contrast Smoothness"
//@param show_clip_f 0 1 0 b "Show Clipping Mask"
//@param bw_mode 0 26 13 i "Black & White Conversion"
//@param redchannel -2 3 0.2 f "Custom: Red Weight"
//@param yellowchannel -2 3 0.4 f "Custom: Yellow Weight"
//@param greenchannel -2 3 0.6 f "Custom: Green Weight"
//@param cyanchannel -2 3 0 f "Custom: Cyan Weight"
//@param bluechannel -2 3 -0.6 f "Custom: Blue Weight"
//@param magentachannel -2 3 -0.2 f "Custom: Magenta Weight"
//@param use_tint_f 0 1 0 b "Enable Tinting"
//@param tinthue 0 1 0.083 f "Tint Hue"
//@param tintsat 0 1 0.12 f "Tint Saturation"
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
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
uniform float curve_str;
#define show_clip (show_clip_f > 0.5)
uniform float bw_mode;
uniform float redchannel;
uniform float yellowchannel;
uniform float greenchannel;
uniform float cyanchannel;
uniform float bluechannel;
uniform float magentachannel;
#define use_tint (use_tint_f > 0.5)
uniform float tinthue;
uniform float tintsat;
#define pingpong 0.0
float curve( float x, float k )
    {
        float s = sign( x - 0.5 );
        float o = ( 1.0 + s ) / 2.0;
        return o - 0.5 * s * pow( max( 2.0 * ( o - s * x ), 0.0 ), k );
    }
vec3 ProcessBW( vec3 col, float r, float y, float g, float c, float b, float m )
    {
        vec3 hsl         = vec3(RGBToHSL( col.xyz ));
        
        float lum          = 1.0 - hsl.z;

        
        
        float weight_r     = curve( max( 1.0 - abs(  hsl.x               * 6.0 ), 0.0 ), curve_str ) +
                             curve( max( 1.0 - abs(( hsl.x - 1.0      ) * 6.0 ), 0.0 ), curve_str );
        float weight_y     = curve( max( 1.0 - abs(( hsl.x - 0.166667 ) * 6.0 ), 0.0 ), curve_str );
        float weight_g     = curve( max( 1.0 - abs(( hsl.x - 0.333333 ) * 6.0 ), 0.0 ), curve_str );
        float weight_c     = curve( max( 1.0 - abs(( hsl.x - 0.5      ) * 6.0 ), 0.0 ), curve_str );
        float weight_b     = curve( max( 1.0 - abs(( hsl.x - 0.666667 ) * 6.0 ), 0.0 ), curve_str );
        float weight_m     = curve( max( 1.0 - abs(( hsl.x - 0.833333 ) * 6.0 ), 0.0 ), curve_str );

        
        float sat          = hsl.y * ( 1.0 - hsl.y ) + hsl.y;
        float ret          = hsl.z;
        ret                += ( hsl.z * ( weight_r * r ) * sat * lum );
        ret                += ( hsl.z * ( weight_y * y ) * sat * lum );
        ret                += ( hsl.z * ( weight_g * g ) * sat * lum );
        ret                += ( hsl.z * ( weight_c * c ) * sat * lum );
        ret                += ( hsl.z * ( weight_b * b ) * sat * lum );
        ret                += ( hsl.z * ( weight_m * m ) * sat * lum );

        return saturate( ret );
    }
vec4 PS_BlackandWhite(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz         = saturate( color.xyz );

        
        
        vec4 dnoise      = vec4(dither( samplerRGBNoise, texcoord.xy, 4.0, enable_dither, dither_strength, 1.0, 0.5 ));
        color.xyz          = saturate( color.xyz + dnoise.zyx );
        
        float red;  float yellow; float green;
        float cyan; float blue;   float magenta;
        
        switch(int( bw_mode ))
        {
            case 0: 
            {
                red      = 0.2;
                yellow   = 0.5;
                green    = -0.2;
                cyan     = -0.6;
                blue     = -1.0;
                magenta  = -0.2;
            }
            break;
            case 1: 
            {
                red      = -0.5;
                yellow   = 0.5;
                green    = 1.2;
                cyan     = -0.2;
                blue     = -1.0;
                magenta  = -0.5;
            }
            break;
            case 2: 
            {
                red      = -0.2;
                yellow   = 0.4;
                green    = -0.6;
                cyan     = 0.5;
                blue     = 1.0;
                magenta  = -0.2;
            }
            break;
            case 3: 
            {
                red      = 0.5;
                yellow   = 1.2;
                green    = -0.5;
                cyan     = -1.0;
                blue     = -1.5;
                magenta  = -1.0;
            }
            break;
            case 4: 
            {
                red      = -1.0;
                yellow   = 1.0;
                green    = 1.2;
                cyan     = -0.2;
                blue     = -1.5;
                magenta  = -1.0;
            }
            break;
            case 5: 
            {
                red      = -0.7;
                yellow   = 0.4;
                green    = -1.2;
                cyan     = 0.7;
                blue     = 1.2;
                magenta  = -0.2;
            }
            break;
            case 6: 
            {
                red      = -1.35;
                yellow   = 2.35;
                green    = 1.35;
                cyan     = -1.35;
                blue     = -1.6;
                magenta  = -1.07;
            }
            break;
            case 7: 
            {
                red      = -1.0;
                yellow   = -1.0;
                green    = -1.0;
                cyan     = -1.0;
                blue     = -1.0;
                magenta  = -1.0;
            }
            break;
            case 8: 
            {
                red      = 1.0;
                yellow   = 1.0;
                green    = 1.0;
                cyan     = 1.0;
                blue     = 1.0;
                magenta  = 1.0;
            }
            break;
            case 9: 
            {
                red      = -0.7;
                yellow   = 0.9;
                green    = 0.6;
                cyan     = 0.1;
                blue     = -0.4;
                magenta  = -0.4;
            }
            break;
            case 10: 
            {
                red      = 0.2;
                yellow   = 0.4;
                green    = 0.6;
                cyan     = 0.0;
                blue     = -0.6;
                magenta  = -0.2;
            }
            break;
            case 11: 
            {
                red      = -0.3;
                yellow   = 1.0;
                green    = -0.3;
                cyan     = -0.6;
                blue     = -1.0;
                magenta  = -0.6;
            }
            break;
            case 12: 
            {
                red      = -0.3;
                yellow   = 2.6;
                green    = -0.3;
                cyan     = -1.2;
                blue     = -0.6;
                magenta  = -0.4;
            }
            break;
            case 13: 
            {
                red      = redchannel;
                yellow   = yellowchannel;
                green    = greenchannel;
                cyan     = cyanchannel;
                blue     = bluechannel;
                magenta  = magentachannel;
            }
            break;
            default:
            {
                red      = redchannel;
                yellow   = yellowchannel;
                green    = greenchannel;
                cyan     = cyanchannel;
                blue     = bluechannel;
                magenta  = magentachannel;
            }
            break;
        }
        
        color.xyz         = ProcessBW( color.xyz, red, yellow, green, cyan, blue, magenta );
        
        color.xyz         = lerp( color.xyz, HSLToRGB( vec3( tinthue, tintsat, color.x )), use_tint );
        if( show_clip )
        {
            float h       = 0.98;
            float l       = 0.01;
            color.xyz     = min( min( color.x, color.y ), color.z ) >= h ? lerp( color.xyz, vec3( 1.0, 0.0, 0.0 ), smoothstep( h, 1.0, min( min( color.x, color.y ), color.z ))) : color.xyz;
            color.xyz     = max( max( color.x, color.y ), color.z ) <= l ? lerp( vec3( 0.0, 0.0, 1.0 ), color.xyz, smoothstep( 0.0, l, max( max( color.x, color.y ), color.z ))) : color.xyz;
        }
        color.xyz         = saturate( color.xyz + dnoise.xyz );
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_BlackandWhite(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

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
//@name prod80_03_Color_Space_Curves
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 1 f "Dither Strength"
//@param color_space 0 3 1 i "Color Space"
//@param pos0_shoulder_grey 0 1 0.8 f "Shoulder Position X"
//@param pos1_shoulder_grey 0 1 0.8 f "Shoulder Position Y"
//@param pos0_toe_grey 0 1 0.2 f "Toe Position X"
//@param pos1_toe_grey 0 1 0.2 f "Toe Position Y"
//@param colorsat -1 1 0 f "Saturation"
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
vec3 RGBToHSV(vec3 c)
{
    vec4 K = vec4(vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0));
    vec4 p = vec4(c.g < c.b ? vec4(c.bg, K.wz) : vec4(c.gb, K.xy));
    vec4 q = vec4(c.r < p.x ? vec4(p.xyw, c.r) : vec4(c.r, p.yzx));

    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}
vec3 HSVToRGB(vec3 c)
{
    vec4 K = vec4(vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0));
    vec3 p = vec3(abs(frac(c.xxx + K.xyz) * 6.0 - K.www));
    return c.z * lerp(K.xxx, saturate(p - K.xxx), c.y);
}
#define reference_white     vec3( 0.95047, 1.0, 1.08883 )
#define K_val               float( 24389.0 / 27.0 )
#define E_val               float( 216.0 / 24389.0 )
vec3 pd80_xyz_to_lab( vec3 c )
{
    
    vec3 w       = vec3(max( c / reference_white, 0.0 ));
    vec3 v;
    v.x            = ( w.x >  E_val ) ? pow( w.x, 1.0 / 3.0 ) : ( K_val * w.x + 16.0 ) / 116.0;
    v.y            = ( w.y >  E_val ) ? pow( w.y, 1.0 / 3.0 ) : ( K_val * w.y + 16.0 ) / 116.0;
    v.z            = ( w.z >  E_val ) ? pow( w.z, 1.0 / 3.0 ) : ( K_val * w.z + 16.0 ) / 116.0;
    return vec3( 116.0 * v.y - 16.0,
                   500.0 * ( v.x - v.y ),
                   200.0 * ( v.y - v.z ));
}
vec3 pd80_lab_to_xyz( vec3 c )
{
    vec3 v;
    v.y            = ( c.x + 16.0 ) / 116.0;
    v.x            = c.y / 500.0 + v.y;
    v.z            = v.y - c.z / 200.0;
    return vec3(( v.x * v.x * v.x > E_val ) ? v.x * v.x * v.x : ( 116.0 * v.x - 16.0 ) / K_val,
                  ( c.x > K_val * E_val ) ? v.y * v.y * v.y : c.x / K_val,
                  ( v.z * v.z * v.z > E_val ) ? v.z * v.z * v.z : ( 116.0 * v.z - 16.0 ) / K_val ) *
                  reference_white;
}
vec3 pd80_srgb_to_xyz( vec3 c )
{
    
    
    const mat3 mat = mat3(
    0.4124564, 0.3575761, 0.1804375,
    0.2126729, 0.7151522, 0.0721750,
    0.0193339, 0.1191920, 0.9503041
    );
    return mul( mat, c );
}
vec3 pd80_xyz_to_srgb( vec3 c )
{
    
    
    const mat3 mat = mat3(
    3.2404542,-1.5371385,-0.4985314,
   -0.9692660, 1.8760108, 0.0415560,
    0.0556434,-0.2040259, 1.0572252
    );
    return mul( mat, c );
}
vec3 pd80_srgb_to_lab( vec3 c )
{
    vec3 lab = vec3(pd80_srgb_to_xyz( c ));
    lab        = pd80_xyz_to_lab( lab );
    return lab / vec3( 100.0, 108.0, 108.0 );
}
vec3 pd80_lab_to_srgb( vec3 c )
{
    vec3 rgb = vec3(pd80_lab_to_xyz( c * vec3( 100.0, 108.0, 108.0 )));
    rgb        = pd80_xyz_to_srgb( max( min( rgb, reference_white ), 0.0 ));
    return saturate( rgb );
}
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
uniform float color_space;
uniform float pos0_shoulder_grey;
uniform float pos1_shoulder_grey;
uniform float pos0_toe_grey;
uniform float pos1_toe_grey;
uniform float colorsat;
struct TonemapParams
    {
        vec3 mToe;
        vec2 mMid;
        vec3 mShoulder;
        vec2 mBx;
    };
vec3 Tonemap(const TonemapParams tc, vec3 x)
    {
        vec3 toe = vec3(- tc.mToe.x / (x + tc.mToe.y) + tc.mToe.z);
        vec3 mid = vec3(tc.mMid.x * x + tc.mMid.y);
        vec3 shoulder = vec3(- tc.mShoulder.x / (x + tc.mShoulder.y) + tc.mShoulder.z);
        vec3 result = vec3(( x >= tc.mBx.x ) ? mid : toe);
        result = ( x >= tc.mBx.y ) ? shoulder : result;
        return result;
    }
vec4 setBoundaries( float tx, float ty, float sx, float sy )
    {
        if( tx > sx )
            tx = sx;
        if( ty > sy )
            ty = sy;
        return vec4( tx, ty, sx, sy );
    }
void PrepareTonemapParams(vec2 p1, vec2 p2, vec2 p3, out TonemapParams tc)
    {
        float denom = p2.x - p1.x;
        denom = abs(denom) > 1e-5 ? denom : 1e-5;
        float slope = (p2.y - p1.y) / denom;
        {
            tc.mMid.x = slope;
            tc.mMid.y = p1.y - slope * p1.x;
        }
        {
            float denom = p1.y - slope * p1.x;
            denom = abs(denom) > 1e-5 ? denom : 1e-5;
            tc.mToe.x = slope * p1.x * p1.x * p1.y * p1.y / (denom * denom);
            tc.mToe.y = slope * p1.x * p1.x / denom;
            tc.mToe.z = p1.y * p1.y / denom;
        }
        {
            float denom = slope * (p2.x - p3.x) - p2.y + p3.y;
            denom = abs(denom) > 1e-5 ? denom : 1e-5;
            tc.mShoulder.x = slope * pow(p2.x - p3.x, 2.0) * pow(p2.y - p3.y, 2.0) / (denom * denom);
            tc.mShoulder.y = (slope * p2.x * (p3.x - p2.x) + p3.x * (p2.y - p3.y) ) / denom;
            tc.mShoulder.z = (-p2.y * p2.y + p3.y * (slope * (p2.x - p3.x) + p2.y) ) / denom;
        }
        tc.mBx = vec2(p1.x, p2.x);
    }
vec4 PS_CSCurves(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        
        
        
        vec4 dnoise     = vec4(dither( samplerRGBNoise, texcoord.xy, 1.0, enable_dither, dither_strength, 1.0, 0.5 ));
        color.xyz         = saturate( color.xyz + dnoise.xyz );
        
        
        vec4 grey       = vec4(setBoundaries( pos0_toe_grey, pos1_toe_grey, pos0_shoulder_grey, pos1_shoulder_grey ));
        TonemapParams tc;
        PrepareTonemapParams( grey.xy, grey.zw, vec2( 1.0, 1.0 ), tc );

        
        float rgb_luma    = min( min( color.x, color.y ), color.z );
        float temp_luma   = rgb_luma;
        vec3 rgb_chroma = vec3(color.xyz - rgb_luma);
        rgb_luma          = Tonemap( tc, rgb_luma.xxx ).x;
        rgb_chroma       *= ( colorsat + 1.0 );

        
        vec3 lab_color  = vec3(pd80_srgb_to_lab( color.xyz ));
        lab_color.x       = Tonemap( tc, lab_color.xxx ).x;
        lab_color.yz     *= ( colorsat + 1.0 );
        
        
        vec3 hsl_color  = vec3(RGBToHSL( color.xyz ));
        hsl_color.z       = Tonemap( tc, hsl_color.zzz ).z;
        hsl_color.y      *= ( colorsat + 1.0 );

        
        vec3 hsv_color  = vec3(RGBToHSV( color.xyz ));
        hsv_color.z       = Tonemap( tc, hsv_color.zzz ).z;
        hsv_color.y      *= ( colorsat + 1.0 );

        switch(int( color_space ))
        {
            case 0: { color.xyz = saturate( rgb_chroma.xyz + rgb_luma ); } break;
            case 1: { color.xyz = pd80_lab_to_srgb( lab_color.xyz );     } break;
            case 2: { color.xyz = HSLToRGB( saturate( hsl_color.xyz ));  } break;
            case 3: { color.xyz = HSVToRGB( saturate( hsv_color.xyz ));  } break;
        }

        color.xyz         = saturate( color.xyz + dnoise.wxy );
        return vec4(color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_CSCurves(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

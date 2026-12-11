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
//@name prod80_03_CurvedLevels
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 1 f "Dither Strength"
//@param black_in_grey 0 255 0 f "Grey: Black Point"
//@param white_in_grey 0 255 255 f "Grey: White Point"
//@param pos0_shoulder_grey 0 1 0.75 f "Grey: Shoulder Position X"
//@param pos1_shoulder_grey 0 1 0.75 f "Grey: Shoulder Position Y"
//@param pos0_toe_grey 0 1 0.25 f "Grey: Toe Position X"
//@param pos1_toe_grey 0 1 0.25 f "Grey: Toe Position Y"
//@param black_out_grey 0 255 0 f "Grey: Black Point Offset"
//@param white_out_grey 0 255 255 f "Grey: White Point Offset"
//@param black_in_red 0 255 0 f "Red: Black Point"
//@param white_in_red 0 255 255 f "Red: White Point"
//@param pos0_shoulder_red 0 1 0.75 f "Red: Shoulder Position X"
//@param pos1_shoulder_red 0 1 0.75 f "Red: Shoulder Position Y"
//@param pos0_toe_red 0 1 0.25 f "Red: Toe Position X"
//@param pos1_toe_red 0 1 0.25 f "Red: Toe Position Y"
//@param black_out_red 0 255 0 f "Red: Black Point Offset"
//@param white_out_red 0 255 255 f "Red: White Point Offset"
//@param black_in_green 0 255 0 f "Green: Black Point"
//@param white_in_green 0 255 255 f "Green: White Point"
//@param pos0_shoulder_green 0 1 0.75 f "Green: Shoulder Position X"
//@param pos1_shoulder_green 0 1 0.75 f "Green: Shoulder Position Y"
//@param pos0_toe_green 0 1 0.25 f "Green: Toe Position X"
//@param pos1_toe_green 0 1 0.25 f "Green: Toe Position Y"
//@param black_out_green 0 255 0 f "Green: Black Point Offset"
//@param white_out_green 0 255 255 f "Green: White Point Offset"
//@param black_in_blue 0 255 0 f "Blue: Black Point"
//@param white_in_blue 0 255 255 f "Blue: White Point"
//@param pos0_shoulder_blue 0 1 0.75 f "Blue: Shoulder Position X"
//@param pos1_shoulder_blue 0 1 0.75 f "Blue: Shoulder Position Y"
//@param pos0_toe_blue 0 1 0.25 f "Blue: Toe Position X"
//@param pos1_toe_blue 0 1 0.25 f "Blue: Toe Position Y"
//@param black_out_blue 0 255 0 f "Blue: Black Point Offset"
//@param white_out_blue 0 255 255 f "Blue: White Point Offset"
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
#ifndef CURVEDCONTRASTS_ENABLE_RGB
#define CURVEDCONTRASTS_ENABLE_RGB      0
#endif
#ifndef CURVEDCONTRASTS_VISUALIZE
#define CURVEDCONTRASTS_VISUALIZE       0 
#endif
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
uniform float black_in_grey;
uniform float white_in_grey;
uniform float pos0_shoulder_grey;
uniform float pos1_shoulder_grey;
uniform float pos0_toe_grey;
uniform float pos1_toe_grey;
uniform float black_out_grey;
uniform float white_out_grey;
#if( CURVEDCONTRASTS_ENABLE_RGB )
uniform float black_in_red;
uniform float white_in_red;
uniform float pos0_shoulder_red;
uniform float pos1_shoulder_red;
uniform float pos0_toe_red;
uniform float pos1_toe_red;
uniform float black_out_red;
uniform float white_out_red;
uniform float black_in_green;
uniform float white_in_green;
uniform float pos0_shoulder_green;
uniform float pos1_shoulder_green;
uniform float pos0_toe_green;
uniform float pos1_toe_green;
uniform float black_out_green;
uniform float white_out_green;
uniform float black_in_blue;
uniform float white_in_blue;
uniform float pos0_shoulder_blue;
uniform float pos1_shoulder_blue;
uniform float pos0_toe_blue;
uniform float pos1_toe_blue;
uniform float black_out_blue;
uniform float white_out_blue;
#endif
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
float blackwhiteIN( float c, float b, float w )
    {
        return saturate( c - b )/max( w - b, 0.000001 );
    }
float blackwhiteOUT( float c, float b, float w )
    {
        return c * saturate( w - b ) + b;
    }
vec3 blackwhiteIN( vec3 c, float b, float w )
    {
        return saturate( c.xyz - b )/max( w - b, 0.000001 );
    }
vec3 blackwhiteOUT( vec3 c, float b, float w )
    {
        return c.xyz * saturate( w - b ) + b;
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
vec4 PS_CurvedLevels(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        vec2 coords     = vec2(vec2(( texcoord.x - 0.75 ) * 4.0, ( 1.0 - texcoord.y ) * 4.0 )); 
        
        
        vec4 dnoise      = vec4(dither( samplerRGBNoise, texcoord.xy, 1.0, enable_dither, dither_strength, 1.0, 0.5 ));
        color.xyz          = saturate( color.xyz + dnoise.yzx );

        #if( CURVEDCONTRASTS_VISUALIZE == 1 )
        float def_bi        = 0.0;
        float def_wi        = 255.0;
        float def_toe0    = 0.25;
        float def_toe1    = 0.25;
        float def_sho0    = 0.75;
        float def_sho1    = 0.75;
        float def_bo        = 0.0;
        float def_wo        = 255.0;
        vec3 showcurve  = vec3(0.0);
        #endif

        TonemapParams tc;

        
        float bigr        = saturate( black_in_grey/255.0 + dnoise.w );
        float wigr        = saturate( white_in_grey/255.0 + dnoise.w );
        float bogr        = saturate( black_out_grey/255.0 + dnoise.w );
        float wogr        = saturate( white_out_grey/255.0 + dnoise.w );

        vec4 grey       = vec4(setBoundaries( pos0_toe_grey, pos1_toe_grey, pos0_shoulder_grey, pos1_shoulder_grey ));
        PrepareTonemapParams( grey.xy, grey.zw, vec2( 1.0, 1.0 ), tc );
        color.xyz         = blackwhiteIN( color.xyz, bigr, wigr );
        color.xyz         = Tonemap( tc, color.xyz );
        color.xyz         = blackwhiteOUT( color.xyz, bogr, wogr );
        
#if( CURVEDCONTRASTS_VISUALIZE )
            
            vec4 bandwidth      = vec4(vec4( 0.002, 0.002, 0.0002, 0.0002 ));
            bandwidth.y           *= ( BUFFER_WIDTH * BUFFER_RCP_HEIGHT );
            bandwidth.w           *= ( BUFFER_WIDTH * BUFFER_RCP_HEIGHT );
            if( texcoord.x > 0.75 - bandwidth.x && texcoord.x < 0.75 && 1.0 - texcoord.y < 0.25 )
                color.xyz         = vec3( 0.7, 0.7, 0.7 );
            if( 1.0 - texcoord.y > 0.25 && 1.0 - texcoord.y < 0.25 + bandwidth.y && texcoord.x > 0.75 - bandwidth.x )
                color.xyz         = vec3( 0.7, 0.7, 0.7 );
            if( texcoord.x > 0.875 - bandwidth.z && texcoord.x < 0.875 + bandwidth.z && 1.0 - texcoord.y < 0.25 )
                color.xyz         = vec3( 1.4, 1.4, 1.4 );
            if( 1.0 - texcoord.y > 0.125 - bandwidth.w && 1.0 - texcoord.y < 0.125 + bandwidth.w && texcoord.x > 0.75 )
                color.xyz         = vec3( 1.4, 1.4, 1.4 );
            if( texcoord.x > 0.75 && texcoord.y > 0.75 )
            {
                color.xyz         *= 0.5;
                color.xyz         = lerp( vec3( 0.7, 0.7, 0.7 ), color.xyz, smoothstep( 0.0, 10.0 * BUFFER_RCP_HEIGHT, abs( coords.y - coords.x )));
                showcurve.xyz     = blackwhiteIN( coords.xxx, black_in_grey/255.0, white_in_grey/255.0 );
                showcurve.xyz     = Tonemap( tc, showcurve.xyz );
                showcurve.xyz     = blackwhiteOUT( showcurve.xyz, black_out_grey/255.0, white_out_grey/255.0 );
                color.xyz         = lerp( vec3( 1.0, 1.0, 1.0 ), color.xyz, smoothstep( 0.0, 20.0 * BUFFER_RCP_HEIGHT, abs( coords.y - showcurve.x )));
            }     
#endif
#if( CURVEDCONTRASTS_ENABLE_RGB )
        
        float bir         = saturate( black_in_red/255.0 + dnoise.x );
        float wir         = saturate( white_in_red/255.0 + dnoise.x );
        float bor         = saturate( black_out_red/255.0 + dnoise.x );
        float wor         = saturate( white_out_red/255.0 + dnoise.x );

        vec4 red        = vec4(setBoundaries( pos0_toe_red, pos1_toe_red, pos0_shoulder_red, pos1_shoulder_red ));
        PrepareTonemapParams( red.xy, red.zw, vec2( 1.0, 1.0 ), tc );
        color.x           = blackwhiteIN( color.x, bir, wir );
        color.x           = Tonemap( tc, color.xxx ).x;
        color.x           = blackwhiteOUT( color.x, bor, wor );
#if( CURVEDCONTRASTS_VISUALIZE )
        if( any( vec4( def_toe0 - pos0_toe_red, def_toe1 - pos1_toe_red, def_sho0 - pos0_shoulder_red, def_sho1 - pos1_shoulder_red )) ||
            any( vec4(   def_bi - black_in_red, def_wi - white_in_red, def_bo - black_out_red, def_wo - white_out_red )))
        {
            if( texcoord.x > 0.75 && texcoord.y > 0.75 )
            {
                showcurve.x       = blackwhiteIN( showcurve.xxx, black_in_red/255.0, white_in_red/255.0 ).x;
                showcurve.x       = Tonemap( tc, showcurve.xxx ).x;
                showcurve.x       = blackwhiteOUT( showcurve.xxx, black_out_red/255.0, white_out_red/255.0 ).x;
                color.xyz         = lerp( vec3( 1.0, 0.0, 0.0 ), color.xyz, smoothstep( 0.0, 20.0 * BUFFER_RCP_HEIGHT, abs( coords.y - showcurve.x )));
            }
        }
#endif
        
        float big         = saturate( black_in_green/255.0 + dnoise.y );
        float wig         = saturate( white_in_green/255.0 + dnoise.y );
        float bog         = saturate( black_out_green/255.0 + dnoise.y );
        float wog         = saturate( white_out_green/255.0 + dnoise.y );

        vec4 green      = vec4(setBoundaries( pos0_toe_green, pos1_toe_green, pos0_shoulder_green, pos1_shoulder_green ));
        PrepareTonemapParams( green.xy, green.zw, vec2( 1.0, 1.0 ), tc );
        color.y           = blackwhiteIN( color.y, big, wig );
        color.y           = Tonemap( tc, color.yyy ).y;
        color.y           = blackwhiteOUT( color.y, bog, wog );
#if( CURVEDCONTRASTS_VISUALIZE )
        if( any( vec4( def_toe0 - pos0_toe_green, def_toe1 - pos1_toe_green, def_sho0 - pos0_shoulder_green, def_sho1 - pos1_shoulder_green )) ||
            any( vec4(   def_bi - black_in_green, def_wi - white_in_green, def_bo - black_out_green, def_wo - white_out_green )))
        {
            if( texcoord.x > 0.75 && texcoord.y > 0.75 )
            {
                showcurve.y       = blackwhiteIN( showcurve.yyy, black_in_green/255.0, white_in_green/255.0 ).y;
                showcurve.y       = Tonemap( tc, showcurve.yyy ).y;
                showcurve.y       = blackwhiteOUT( showcurve.yyy, black_out_green/255.0, white_out_green/255.0 ).y;
                color.xyz         = lerp( vec3( 0.0, 1.0, 0.0 ), color.xyz, smoothstep( 0.0, 20.0 * BUFFER_RCP_HEIGHT, abs( coords.y - showcurve.y )));
            }
        }
#endif
        
        float bib         = saturate( black_in_blue/255.0 + dnoise.z );
        float wib         = saturate( white_in_blue/255.0 + dnoise.z );
        float bob         = saturate( black_out_blue/255.0 + dnoise.z );
        float wob         = saturate( white_out_blue/255.0 + dnoise.z );

        vec4 blue       = vec4(setBoundaries( pos0_toe_blue, pos1_toe_blue, pos0_shoulder_blue, pos1_shoulder_blue ));
        PrepareTonemapParams( blue.xy, blue.zw, vec2( 1.0, 1.0 ), tc );
        color.z           = blackwhiteIN( color.z, bib, wib );
        color.z           = Tonemap( tc, color.zzz ).z;
        color.z           = blackwhiteOUT( color.z, bob, wob );
#if( CURVEDCONTRASTS_VISUALIZE )
        if( any( vec4( def_toe0 - pos0_toe_blue, def_toe1 - pos1_toe_blue, def_sho0 - pos0_shoulder_blue, def_sho1 - pos1_shoulder_blue )) ||
            any( vec4(   def_bi - black_in_blue, def_wi - white_in_blue, def_bo - black_out_blue, def_wo - white_out_blue )))
        {
            if( texcoord.x > 0.75 && texcoord.y > 0.75 )
            {
                showcurve.z       = blackwhiteIN( showcurve.zzz, black_in_blue/255.0, white_in_blue/255.0 ).z;
                showcurve.z       = Tonemap( tc, showcurve.zzz ).z;
                showcurve.z       = blackwhiteOUT( showcurve.zzz, black_out_blue/255.0, white_out_blue/255.0 ).z;
                color.xyz         = lerp( vec3( 0.0, 0.0, 1.0 ), color.xyz, smoothstep( 0.0, 20.0 * BUFFER_RCP_HEIGHT, abs( coords.y - showcurve.z )));
            }
        }
#endif
#endif
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_CurvedLevels(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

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
//@name prod80_03_Shadows_Midtones_Highlights
uniform sampler2D samplerRGBNoise; //@tex pd80_bluenoise_rgba.png
//@param luma_mode 0 4 2 i "Luma Mode"
//@param separation_mode 0 1 0 i "Luma Separation Mode"
//@param enable_dither_f 0 1 1 b "Enable Dithering"
//@param dither_strength 0 10 2 f "Dither Strength"
//@param exposure_s -4 4 0 f "Exposure"
//@param contrast_s -1 1.5 0 f "Contrast"
//@param brightness_s -1 1.5 0 f "Brightness"
//@param blendmode_s 0 1 0 i "Blendmode"
//@param opacity_s 0 1 0 f "Opacity"
//@param tint_s -1 1 0 f "Tint"
//@param saturation_s -1 1 0 f "Saturation"
//@param vibrance_s -1 1 0 f "Vibrance"
//@param exposure_m -4 4 0 f "Exposure"
//@param contrast_m -1 1.5 0 f "Contrast"
//@param brightness_m -1 1.5 0 f "Brightness"
//@param blendmode_m 0 1 0 i "Blendmode"
//@param opacity_m 0 1 0 f "Opacity"
//@param tint_m -1 1 0 f "Tint"
//@param saturation_m -1 1 0 f "Saturation"
//@param vibrance_m -1 1 0 f "Vibrance"
//@param exposure_h -4 4 0 f "Exposure"
//@param contrast_h -1 1.5 0 f "Contrast"
//@param brightness_h -1 1.5 0 f "Brightness"
//@param blendmode_h 0 1 0 i "Blendmode"
//@param opacity_h 0 1 0 f "Opacity"
//@param tint_h -1 1 0 f "Tint"
//@param saturation_h -1 1 0 f "Saturation"
//@param vibrance_h -1 1 0 f "Vibrance"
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
vec3 blendColor( vec3 base, vec3 blend, vec3 lum )
{
    float minbase     = min( min( base.x, base.y ), base.z );
    float maxbase     = max( max( base.x, base.y ), base.z );
    float satbase     = maxbase - minbase;
    float minblend    = min( min( blend.x, blend.y ), blend.z );
    float maxblend    = max( max( blend.x, blend.y ), blend.z );
    float satblend    = maxblend - minblend;
    vec3 color      = vec3(( satbase > 0.0 ) ? ( base.xyz - minbase ) * satblend / satbase : 0.0);
    return blendLuma( color.xyz, lum.xyz );
}
vec3 darken(vec3 c, vec3 b)       { return min(c,b);}
vec3 multiply(vec3 c, vec3 b) 	{ return c*b;}
vec3 linearburn(vec3 c, vec3 b) 	{ return max(c+b-1.0,0.0);}
vec3 colorburn(vec3 c, vec3 b)    { return b<=0.0 ? b:saturate(1.0-((1.0-c)/b)); }
vec3 lighten(vec3 c, vec3 b) 		{ return max(b,c);}
vec3 screen(vec3 c, vec3 b) 		{ return 1.0-(1.0-c)*(1.0-b);}
vec3 colordodge(vec3 c, vec3 b) 	{ return b>=1.0 ? b:saturate(c/(1.0-b));}
vec3 lineardodge(vec3 c, vec3 b) 	{ return min(c+b,1.0);}
vec3 overlay(vec3 c, vec3 b) 		{ return c<0.5 ? 2.0*c*b:(1.0-2.0*(1.0-c)*(1.0-b));}
vec3 softlight(vec3 c, vec3 b) 	{ return b<0.5 ? (2.0*c*b+c*c*(1.0-2.0*b)):(sqrt(c)*(2.0*b-1.0)+2.0*c*(1.0-b));}
vec3 vividlight(vec3 c, vec3 b) 	{ return b<0.5 ? colorburn(c,(2.0*b)):colordodge(c,(2.0*(b-0.5)));}
vec3 linearlight(vec3 c, vec3 b) 	{ return b<0.5 ? linearburn(c,(2.0*b)):lineardodge(c,(2.0*(b-0.5)));}
vec3 pinlight(vec3 c, vec3 b) 	{ return b<0.5 ? darken(c,(2.0*b)):lighten(c, (2.0*(b-0.5)));}
vec3 hardmix(vec3 c, vec3 b)      { return vividlight(c,b)<0.5 ? vec3(0.0,0.0,0.0):vec3(1.0,1.0,1.0);}
vec3 reflect(vec3 c, vec3 b)      { return b>=1.0 ? b:saturate(c*c/(1.0-b));}
vec3 glow(vec3 c, vec3 b)         { return reflect(b,c);}
vec3 blendhue(vec3 c, vec3 b)         { return blendColor(b,c,c);}
vec3 blendsaturation(vec3 c, vec3 b)  { return blendColor(c,b,c);}
vec3 blendcolor(vec3 c, vec3 b)       { return blendLuma(b,c);}
vec3 blendluminosity(vec3 c, vec3 b)  { return blendLuma(c,b);}
vec3 blendmode( vec3 c, vec3 b, float mode, float o )
{
    vec3 ret;
    switch(int( mode ))
    {
        case 0:  
        { ret.xyz = b.xyz; } break;
        case 1:  
        { ret.xyz = darken( c, b ); } break;
        case 2:  
        { ret.xyz = multiply( c, b ); } break;
        case 3:  
        { ret.xyz = linearburn( c, b ); } break;
        case 4:  
        { ret.xyz = colorburn( c, b ); } break;
        case 5:  
        { ret.xyz = lighten( c, b ); } break;
        case 6:  
        { ret.xyz = screen( c, b ); } break;
        case 7:  
        { ret.xyz = colordodge( c, b ); } break;
        case 8:  
        { ret.xyz = lineardodge( c, b ); } break;
        case 9:  
        { ret.xyz = overlay( c, b ); } break;
        case 10:  
        { ret.xyz = softlight( c, b ); } break;
        case 11: 
        { ret.xyz = vividlight( c, b ); } break;
        case 12: 
        { ret.xyz = linearlight( c, b ); } break;
        case 13: 
        { ret.xyz = pinlight( c, b ); } break;
        case 14: 
        { ret.xyz = hardmix( c, b ); } break;
        case 15: 
        { ret.xyz = reflect( c, b ); } break;
        case 16: 
        { ret.xyz = glow( c, b ); } break;
        case 17: 
        { ret.xyz = blendhue( c, b ); } break;
        case 18: 
        { ret.xyz = blendsaturation( c, b ); } break;
        case 19: 
        { ret.xyz = blendcolor( c, b ); } break;
        case 20: 
        { ret.xyz = blendluminosity( c, b ); } break;
    }
    return saturate( lerp( c.xyz, ret.xyz, o ));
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
uniform float luma_mode;
uniform float separation_mode;
#define enable_dither (enable_dither_f > 0.5)
uniform float dither_strength;
uniform float exposure_s;
uniform float contrast_s;
uniform float brightness_s;
const vec3 blendcolor_s = vec3(vec3( 0.0,  0.365, 1.0 ));
uniform float blendmode_s;
uniform float opacity_s;
uniform float tint_s;
uniform float saturation_s;
uniform float vibrance_s;
uniform float exposure_m;
uniform float contrast_m;
uniform float brightness_m;
const vec3 blendcolor_m = vec3(vec3( 0.98, 0.588, 0.0 ));
uniform float blendmode_m;
uniform float opacity_m;
uniform float tint_m;
uniform float saturation_m;
uniform float vibrance_m;
uniform float exposure_h;
uniform float contrast_h;
uniform float brightness_h;
const vec3 blendcolor_h = vec3(vec3( 1.0, 1.0, 1.0 ));
uniform float blendmode_h;
uniform float opacity_h;
uniform float tint_h;
uniform float saturation_h;
uniform float vibrance_h;
#define pingpong 0.0
float getLuminance( in vec3 x )
    {
        return dot( x, vec3( 0.212656, 0.715158, 0.072186 ));
    }
float curve( float x )
    {
        return x * x * x * ( x * ( x * 6.0 - 15.0 ) + 10.0 );
    }
vec4 PS_SMH(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz         = saturate( color.xyz );

        
        
        vec4 dnoise      = vec4(dither( samplerRGBNoise, texcoord.xy, 3.0, enable_dither, dither_strength, 1.0, 0.5 ));
        color.xyz          = saturate( color.xyz + dnoise.xyz );

        float pLuma       = 0.0;
        switch(int( luma_mode ))
        {
            case 0: 
            {
                pLuma     = dot( color.xyz, vec3( 0.333333, 0.333334, 0.333333 ));
            }
            break;
            case 1: 
            {
                pLuma     = getLuminance( color.xyz );
            }
            break;
            case 2: 
            {
                pLuma     = max( max( color.x, color.y ), color.z );
            }
            break;
        }
        
        float weight_s; float weight_h; float weight_m;

        switch(int( separation_mode ))
        {
             

            case 0:
            {
                weight_s  = curve( max( 1.0 - pLuma * 2.0, 0.0 ));
                weight_h  = curve( max(( pLuma - 0.5 ) * 2.0, 0.0 ));
                weight_m  = saturate( 1.0 - weight_s - weight_h );
            } break;

             

            case 1:
            {
                weight_s  = pow( 1.0 - pLuma, 4.0 );
                weight_h  = pow( pLuma, 4.0 );
                weight_m  = saturate( 1.0 - weight_s - weight_h );
            } break;
        }

        vec3 cold       = vec3(vec3( 0.0,  0.365, 1.0 )); 
        vec3 warm       = vec3(vec3( 0.98, 0.588, 0.0 )); 
        
        
        color.xyz        = exposure( color.xyz, exposure_s * weight_s );
        color.xyz        = con( color.xyz, contrast_s * weight_s );
        color.xyz        = bri( color.xyz, brightness_s * weight_s );
        color.xyz        = blendmode( color.xyz, blendcolor_s.xyz, blendmode_s, opacity_s * weight_s );
        if( tint_s < 0.0 )
            color.xyz    = lerp( color.xyz, softlight( color.xyz, cold.xyz ), abs( tint_s * weight_s ));
        else
            color.xyz    = lerp( color.xyz, softlight( color.xyz, warm.xyz ), tint_s * weight_s );
        color.xyz        = sat( color.xyz, saturation_s * weight_s );
        color.xyz        = vib( color.xyz, vibrance_s   * weight_s );

        
        color.xyz        = exposure( color.xyz, exposure_m * weight_m );
        color.xyz        = con( color.xyz, contrast_m   * weight_m );
        color.xyz        = bri( color.xyz, brightness_m * weight_m );
        color.xyz        = blendmode( color.xyz, blendcolor_m.xyz, blendmode_m, opacity_m * weight_m );
        if( tint_m < 0.0 )
            color.xyz    = lerp( color.xyz, softlight( color.xyz, cold.xyz ), abs( tint_m * weight_m ));
        else
            color.xyz    = lerp( color.xyz, softlight( color.xyz, warm.xyz ), tint_m * weight_m );
        color.xyz        = sat( color.xyz, saturation_m * weight_m );
        color.xyz        = vib( color.xyz, vibrance_m   * weight_m );

        
        color.xyz        = exposure( color.xyz, exposure_h * weight_h );
        color.xyz        = con( color.xyz, contrast_h   * weight_h );
        color.xyz        = bri( color.xyz, brightness_h * weight_h );
        color.xyz        = blendmode( color.xyz, blendcolor_h.xyz, blendmode_h, opacity_h * weight_h );
        if( tint_h < 0.0 )
            color.xyz    = lerp( color.xyz, softlight( color.xyz, cold.xyz ), abs( tint_h * weight_h ));
        else
            color.xyz    = lerp( color.xyz, softlight( color.xyz, warm.xyz ), tint_h * weight_h );
        color.xyz        = sat( color.xyz, saturation_h * weight_h );
        color.xyz        = vib( color.xyz, vibrance_h   * weight_h );

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_SMH(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

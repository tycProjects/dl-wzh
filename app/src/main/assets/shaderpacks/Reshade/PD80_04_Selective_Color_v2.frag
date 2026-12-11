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
//@name prod80_04_SelectiveColor_v2

//@param corr_method 0 2 1 i "Correction Method"
//@param r_adj_cya -1 1 0 f "Cyan"
//@param r_adj_mag -1 1 0 f "Magenta"
//@param r_adj_yel -1 1 0 f "Yellow"
//@param r_adj_bla -1 1 0 f "Black"
//@param r_adj_sat -1 1 0 f "Saturation"
//@param r_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param r_adj_lig -1 1 0 f "Lightness"
//@param o_adj_cya -1 1 0 f "Cyan"
//@param o_adj_mag -1 1 0 f "Magenta"
//@param o_adj_yel -1 1 0 f "Yellow"
//@param o_adj_bla -1 1 0 f "Black"
//@param o_adj_sat -1 1 0 f "Saturation"
//@param o_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param o_adj_lig -1 1 0 f "Lightness"
//@param y_adj_cya -1 1 0 f "Cyan"
//@param y_adj_mag -1 1 0 f "Magenta"
//@param y_adj_yel -1 1 0 f "Yellow"
//@param y_adj_bla -1 1 0 f "Black"
//@param y_adj_sat -1 1 0 f "Saturation"
//@param y_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param y_adj_lig -1 1 0 f "Lightness"
//@param yg_adj_cya -1 1 0 f "Cyan"
//@param yg_adj_mag -1 1 0 f "Magenta"
//@param yg_adj_yel -1 1 0 f "Yellow"
//@param yg_adj_bla -1 1 0 f "Black"
//@param yg_adj_sat -1 1 0 f "Saturation"
//@param yg_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param yg_adj_lig -1 1 0 f "Lightness"
//@param g_adj_cya -1 1 0 f "Cyan"
//@param g_adj_mag -1 1 0 f "Magenta"
//@param g_adj_yel -1 1 0 f "Yellow"
//@param g_adj_bla -1 1 0 f "Black"
//@param g_adj_sat -1 1 0 f "Saturation"
//@param g_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param g_adj_lig -1 1 0 f "Lightness"
//@param gc_adj_cya -1 1 0 f "Cyan"
//@param gc_adj_mag -1 1 0 f "Magenta"
//@param gc_adj_yel -1 1 0 f "Yellow"
//@param gc_adj_bla -1 1 0 f "Black"
//@param gc_adj_sat -1 1 0 f "Saturation"
//@param gc_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param gc_adj_lig -1 1 0 f "Lightness"
//@param c_adj_cya -1 1 0 f "Cyan"
//@param c_adj_mag -1 1 0 f "Magenta"
//@param c_adj_yel -1 1 0 f "Yellow"
//@param c_adj_bla -1 1 0 f "Black"
//@param c_adj_sat -1 1 0 f "Saturation"
//@param c_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param c_adj_lig -1 1 0 f "Lightness"
//@param cb_adj_cya -1 1 0 f "Cyan"
//@param cb_adj_mag -1 1 0 f "Magenta"
//@param cb_adj_yel -1 1 0 f "Yellow"
//@param cb_adj_bla -1 1 0 f "Black"
//@param cb_adj_sat -1 1 0 f "Saturation"
//@param cb_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param cb_adj_lig -1 1 0 f "Lightness"
//@param b_adj_cya -1 1 0 f "Cyan"
//@param b_adj_mag -1 1 0 f "Magenta"
//@param b_adj_yel -1 1 0 f "Yellow"
//@param b_adj_bla -1 1 0 f "Black"
//@param b_adj_sat -1 1 0 f "Saturation"
//@param b_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param b_adj_lig -1 1 0 f "Lightness"
//@param bm_adj_cya -1 1 0 f "Cyan"
//@param bm_adj_mag -1 1 0 f "Magenta"
//@param bm_adj_yel -1 1 0 f "Yellow"
//@param bm_adj_bla -1 1 0 f "Black"
//@param bm_adj_sat -1 1 0 f "Saturation"
//@param bm_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param bm_adj_lig -1 1 0 f "Lightness"
//@param m_adj_cya -1 1 0 f "Cyan"
//@param m_adj_mag -1 1 0 f "Magenta"
//@param m_adj_yel -1 1 0 f "Yellow"
//@param m_adj_bla -1 1 0 f "Black"
//@param m_adj_sat -1 1 0 f "Saturation"
//@param m_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param m_adj_lig -1 1 0 f "Lightness"
//@param mr_adj_cya -1 1 0 f "Cyan"
//@param mr_adj_mag -1 1 0 f "Magenta"
//@param mr_adj_yel -1 1 0 f "Yellow"
//@param mr_adj_bla -1 1 0 f "Black"
//@param mr_adj_sat -1 1 0 f "Saturation"
//@param mr_adj_lig_curve -1 1 0 f "Lightness Curve"
//@param mr_adj_lig -1 1 0 f "Lightness"
//@param w_adj_cya -1 1 0 f "Cyan"
//@param w_adj_mag -1 1 0 f "Magenta"
//@param w_adj_yel -1 1 0 f "Yellow"
//@param w_adj_bla -1 1 0 f "Black"
//@param w_adj_sat -1 1 0 f "Saturation"
//@param n_adj_cya -1 1 0 f "Cyan"
//@param n_adj_mag -1 1 0 f "Magenta"
//@param n_adj_yel -1 1 0 f "Yellow"
//@param n_adj_bla -1 1 0 f "Black"
//@param n_adj_sat -1 1 0 f "Saturation"
//@param bk_adj_cya -1 1 0 f "Cyan"
//@param bk_adj_mag -1 1 0 f "Magenta"
//@param bk_adj_yel -1 1 0 f "Yellow"
//@param bk_adj_bla -1 1 0 f "Black"
//@param bk_adj_sat -1 1 0 f "Saturation"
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
uniform float corr_method;
uniform float r_adj_cya;
uniform float r_adj_mag;
uniform float r_adj_yel;
uniform float r_adj_bla;
uniform float r_adj_sat;
uniform float r_adj_lig_curve;
uniform float r_adj_lig;
uniform float o_adj_cya;
uniform float o_adj_mag;
uniform float o_adj_yel;
uniform float o_adj_bla;
uniform float o_adj_sat;
uniform float o_adj_lig_curve;
uniform float o_adj_lig;
uniform float y_adj_cya;
uniform float y_adj_mag;
uniform float y_adj_yel;
uniform float y_adj_bla;
uniform float y_adj_sat;
uniform float y_adj_lig_curve;
uniform float y_adj_lig;
uniform float yg_adj_cya;
uniform float yg_adj_mag;
uniform float yg_adj_yel;
uniform float yg_adj_bla;
uniform float yg_adj_sat;
uniform float yg_adj_lig_curve;
uniform float yg_adj_lig;
uniform float g_adj_cya;
uniform float g_adj_mag;
uniform float g_adj_yel;
uniform float g_adj_bla;
uniform float g_adj_sat;
uniform float g_adj_lig_curve;
uniform float g_adj_lig;
uniform float gc_adj_cya;
uniform float gc_adj_mag;
uniform float gc_adj_yel;
uniform float gc_adj_bla;
uniform float gc_adj_sat;
uniform float gc_adj_lig_curve;
uniform float gc_adj_lig;
uniform float c_adj_cya;
uniform float c_adj_mag;
uniform float c_adj_yel;
uniform float c_adj_bla;
uniform float c_adj_sat;
uniform float c_adj_lig_curve;
uniform float c_adj_lig;
uniform float cb_adj_cya;
uniform float cb_adj_mag;
uniform float cb_adj_yel;
uniform float cb_adj_bla;
uniform float cb_adj_sat;
uniform float cb_adj_lig_curve;
uniform float cb_adj_lig;
uniform float b_adj_cya;
uniform float b_adj_mag;
uniform float b_adj_yel;
uniform float b_adj_bla;
uniform float b_adj_sat;
uniform float b_adj_lig_curve;
uniform float b_adj_lig;
uniform float bm_adj_cya;
uniform float bm_adj_mag;
uniform float bm_adj_yel;
uniform float bm_adj_bla;
uniform float bm_adj_sat;
uniform float bm_adj_lig_curve;
uniform float bm_adj_lig;
uniform float m_adj_cya;
uniform float m_adj_mag;
uniform float m_adj_yel;
uniform float m_adj_bla;
uniform float m_adj_sat;
uniform float m_adj_lig_curve;
uniform float m_adj_lig;
uniform float mr_adj_cya;
uniform float mr_adj_mag;
uniform float mr_adj_yel;
uniform float mr_adj_bla;
uniform float mr_adj_sat;
uniform float mr_adj_lig_curve;
uniform float mr_adj_lig;
uniform float w_adj_cya;
uniform float w_adj_mag;
uniform float w_adj_yel;
uniform float w_adj_bla;
uniform float w_adj_sat;
uniform float n_adj_cya;
uniform float n_adj_mag;
uniform float n_adj_yel;
uniform float n_adj_bla;
uniform float n_adj_sat;
uniform float bk_adj_cya;
uniform float bk_adj_mag;
uniform float bk_adj_yel;
uniform float bk_adj_bla;
uniform float bk_adj_sat;
float mid( vec3 c )
    {
        float sum = c.x + c.y + c.z;
        float mn = min( min( c.x, c.y ), c.z );
        float mx = max( max( c.x, c.y ), c.z );
        return sum - mn - mx;
    }
float brightness_curve( float x, float k )
    {
        float s = sign( x - 0.5 );
        float o = ( 1.0 + s ) / 2.0;
        return o - 0.5 * s * pow( max( 2.0 * ( o - s * x ), 0.0 ), k );
    }
float curve( float x )
    {
        return x * x * ( 3.0 - 2.0 * x );
    }
float _vm_smooth( float x )
    {
        return x * x * x * ( x * ( x * 6.0 - 15.0 ) + 10.0 );
    }
float adjustcolor( float scale, float colorvalue, float adjust, float bk, float method )
    {
         

        return clamp((( -1.0 - adjust ) * bk - adjust ) * ( 1.0 - colorvalue * method ), -colorvalue, 1.0 - colorvalue) * scale;
    }
vec4 PS_SelectiveColor(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));

        
        color.xyz         = saturate( color.xyz );

        
        float min_value   = min( min( color.x, color.y ), color.z );
        float max_value   = max( max( color.x, color.y ), color.z );
        float mid_value   = mid( color.xyz );
        float scalar      = max_value - min_value;
        float alt_scalar  = ( mid_value - min_value ) / 2.0;
        float cmy_scalar  = scalar / 2.0;
        
        
        vec3 hsl        = vec3(RGBToHSL( color.xyz ).x);

        
        float sWhites     = _vm_smooth( min_value );
        float sBlacks     = 1.0 - _vm_smooth( max_value );
        float sNeutrals   = 1.0 - _vm_smooth( max_value - min_value );

        
        float sw_r        = curve( max( 1.0 - abs(  hsl.x                   * 6.0 ), 0.0 )) +
                            curve( max( 1.0 - abs(( hsl.x - 1.0          ) * 6.0 ), 0.0 ));
        float sw_o        = curve( max( 1.0 - abs(( hsl.x - 1.0  / 12.0 ) * 6.0 ), 0.0 )) +
                            curve( max( 1.0 - abs(( hsl.x - 13.0 / 12.0 ) * 6.0 ), 0.0 ));
        float sw_y        = curve( max( 1.0 - abs(( hsl.x - 2.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_yg       = curve( max( 1.0 - abs(( hsl.x - 3.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_g        = curve( max( 1.0 - abs(( hsl.x - 4.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_gc       = curve( max( 1.0 - abs(( hsl.x - 5.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_c        = curve( max( 1.0 - abs(( hsl.x - 6.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_cb       = curve( max( 1.0 - abs(( hsl.x - 7.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_b        = curve( max( 1.0 - abs(( hsl.x - 8.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_bm       = curve( max( 1.0 - abs(( hsl.x - 9.0  / 12.0 ) * 6.0 ), 0.0 ));
        float sw_m        = curve( max( 1.0 - abs(( hsl.x - 10.0 / 12.0 ) * 6.0 ), 0.0 ));
        float sw_mr       = curve( max( 1.0 - abs(( hsl.x - 11.0 / 12.0 ) * 6.0 ), 0.0 )) +
                            curve( max( 1.0 - abs(( hsl.x + 1.0  / 12.0 ) * 6.0 ), 0.0 ));

        float w_r         = sw_r  * scalar;
        float w_o         = sw_o  * alt_scalar;
        float w_y         = sw_y  * cmy_scalar;
        float w_yg        = sw_yg * alt_scalar;
        float w_g         = sw_g  * scalar;
        float w_gc        = sw_gc * alt_scalar;
        float w_c         = sw_c  * cmy_scalar;
        float w_cb        = sw_cb * alt_scalar;
        float w_b         = sw_b  * scalar;
        float w_bm        = sw_bm * alt_scalar;
        float w_m         = sw_m  * cmy_scalar;
        float w_mr        = sw_mr * alt_scalar;

        
        
        color.x           = color.x + adjustcolor( w_r, color.x, r_adj_cya, r_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_r, color.y, r_adj_mag, r_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_r, color.z, r_adj_yel, r_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_o, color.x, o_adj_cya, o_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_o, color.y, o_adj_mag, o_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_o, color.z, o_adj_yel, o_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_y, color.x, y_adj_cya, y_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_y, color.y, y_adj_mag, y_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_y, color.z, y_adj_yel, y_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_yg, color.x, yg_adj_cya, yg_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_yg, color.y, yg_adj_mag, yg_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_yg, color.z, yg_adj_yel, yg_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_g, color.x, g_adj_cya, g_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_g, color.y, g_adj_mag, g_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_g, color.z, g_adj_yel, g_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_gc, color.x, gc_adj_cya, gc_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_gc, color.y, gc_adj_mag, gc_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_gc, color.z, gc_adj_yel, gc_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_c, color.x, c_adj_cya, c_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_c, color.y, c_adj_mag, c_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_c, color.z, c_adj_yel, c_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_cb, color.x, cb_adj_cya, cb_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_cb, color.y, cb_adj_mag, cb_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_cb, color.z, cb_adj_yel, cb_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_b, color.x, b_adj_cya, b_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_b, color.y, b_adj_mag, b_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_b, color.z, b_adj_yel, b_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_bm, color.x, bm_adj_cya, bm_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_bm, color.y, bm_adj_mag, bm_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_bm, color.z, bm_adj_yel, bm_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_m, color.x, m_adj_cya, m_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_m, color.y, m_adj_mag, m_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_m, color.z, m_adj_yel, m_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( w_mr, color.x, mr_adj_cya, mr_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( w_mr, color.y, mr_adj_mag, mr_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( w_mr, color.z, mr_adj_yel, mr_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( sWhites, color.x, w_adj_cya, w_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( sWhites, color.y, w_adj_mag, w_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( sWhites, color.z, w_adj_yel, w_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( sBlacks, color.x, bk_adj_cya, bk_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( sBlacks, color.y, bk_adj_mag, bk_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( sBlacks, color.z, bk_adj_yel, bk_adj_bla, corr_method );
        
        color.x           = color.x + adjustcolor( sNeutrals, color.x, n_adj_cya, n_adj_bla, corr_method );
        color.y           = color.y + adjustcolor( sNeutrals, color.y, n_adj_mag, n_adj_bla, corr_method );
        color.z           = color.z + adjustcolor( sNeutrals, color.z, n_adj_yel, n_adj_bla, corr_method );

        
        
        float curr_sat    = 0.0;
        
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( r_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_r * r_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_r * r_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( o_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_o * o_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_o * o_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( y_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_y * y_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_y * y_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( yg_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_yg * yg_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_yg * yg_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( g_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_g * g_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_g * g_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( gc_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_gc * gc_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_gc * gc_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( c_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_c * c_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_c * c_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( cb_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_cb * cb_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_cb * cb_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( b_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_b * b_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_b * b_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( bm_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_bm * bm_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_bm * bm_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( m_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_m * m_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_m * m_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( mr_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_mr * mr_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sw_mr * mr_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( w_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sWhites * w_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sWhites * w_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( bk_adj_sat > 0.0 ) ? saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sBlacks * bk_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sBlacks * bk_adj_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        color.xyz         = ( n_adj_sat > 0.0 ) ?  saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sNeutrals * n_adj_sat * ( 1.0 - curr_sat ))) :
                                                    saturate( lerp( dot( color.xyz, 0.333333 ), color.xyz, 1.0 + sNeutrals * n_adj_sat ));

        
        vec3 temp       = vec3(0.0);

        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + r_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( r_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_r * _vm_smooth( curr_sat ));
        
		curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + o_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( o_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_o * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + y_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( y_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_y * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + yg_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( yg_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_yg * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + g_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( g_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_g * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + gc_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( gc_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_gc * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + c_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( c_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_c * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + cb_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( cb_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_cb * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + b_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( b_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_b * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + bm_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( bm_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_bm * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + m_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( m_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_m * _vm_smooth( curr_sat ));
        
        curr_sat          = max( max( color.x, color.y ), color.z ) - min( min( color.x, color.y ), color.z );
        temp.xyz          = RGBToHSL( color.xyz );
        temp.z            = saturate( temp.z * ( 1.0 + mr_adj_lig ));
        temp.z            = brightness_curve( temp.z, max( mr_adj_lig_curve, 0.001 ) + 1.0 );                                                   
        color.xyz         = lerp( color.xyz, HSLToRGB( temp.xyz ), sw_mr * _vm_smooth( curr_sat ));

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_SelectiveColor(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

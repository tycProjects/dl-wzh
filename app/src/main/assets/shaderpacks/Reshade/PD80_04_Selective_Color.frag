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
//@name prod80_04_SelectiveColor

//@param corr_method 0 2 1 i "Correction Method"
//@param corr_method2 0 2 1 i "Correction Method Saturation"
//@param r_adj_cya -1 1 0 f "Cyan"
//@param r_adj_mag -1 1 0 f "Magenta"
//@param r_adj_yel -1 1 0 f "Yellow"
//@param r_adj_bla -1 1 0 f "Black"
//@param r_adj_sat -1 1 0 f "Saturation"
//@param r_adj_vib -1 1 0 f "Vibrance"
//@param y_adj_cya -1 1 0 f "Cyan"
//@param y_adj_mag -1 1 0 f "Magenta"
//@param y_adj_yel -1 1 0 f "Yellow"
//@param y_adj_bla -1 1 0 f "Black"
//@param y_adj_sat -1 1 0 f "Saturation"
//@param y_adj_vib -1 1 0 f "Vibrance"
//@param g_adj_cya -1 1 0 f "Cyan"
//@param g_adj_mag -1 1 0 f "Magenta"
//@param g_adj_yel -1 1 0 f "Yellow"
//@param g_adj_bla -1 1 0 f "Black"
//@param g_adj_sat -1 1 0 f "Saturation"
//@param g_adj_vib -1 1 0 f "Vibrance"
//@param c_adj_cya -1 1 0 f "Cyan"
//@param c_adj_mag -1 1 0 f "Magenta"
//@param c_adj_yel -1 1 0 f "Yellow"
//@param c_adj_bla -1 1 0 f "Black"
//@param c_adj_sat -1 1 0 f "Saturation"
//@param c_adj_vib -1 1 0 f "Vibrance"
//@param b_adj_cya -1 1 0 f "Cyan"
//@param b_adj_mag -1 1 0 f "Magenta"
//@param b_adj_yel -1 1 0 f "Yellow"
//@param b_adj_bla -1 1 0 f "Black"
//@param b_adj_sat -1 1 0 f "Saturation"
//@param b_adj_vib -1 1 0 f "Vibrance"
//@param m_adj_cya -1 1 0 f "Cyan"
//@param m_adj_mag -1 1 0 f "Magenta"
//@param m_adj_yel -1 1 0 f "Yellow"
//@param m_adj_bla -1 1 0 f "Black"
//@param m_adj_sat -1 1 0 f "Saturation"
//@param m_adj_vib -1 1 0 f "Vibrance"
//@param w_adj_cya -1 1 0 f "Cyan"
//@param w_adj_mag -1 1 0 f "Magenta"
//@param w_adj_yel -1 1 0 f "Yellow"
//@param w_adj_bla -1 1 0 f "Black"
//@param w_adj_sat -1 1 0 f "Saturation"
//@param w_adj_vib -1 1 0 f "Vibrance"
//@param n_adj_cya -1 1 0 f "Cyan"
//@param n_adj_mag -1 1 0 f "Magenta"
//@param n_adj_yel -1 1 0 f "Yellow"
//@param n_adj_bla -1 1 0 f "Black"
//@param n_adj_sat -1 1 0 f "Saturation"
//@param n_adj_vib -1 1 0 f "Vibrance"
//@param bk_adj_cya -1 1 0 f "Cyan"
//@param bk_adj_mag -1 1 0 f "Magenta"
//@param bk_adj_yel -1 1 0 f "Yellow"
//@param bk_adj_bla -1 1 0 f "Black"
//@param bk_adj_sat -1 1 0 f "Saturation"
//@param bk_adj_vib -1 1 0 f "Vibrance"
float getLum( in vec3 x )
{
    return dot( x, vec3( 0.212656, 0.715158, 0.072186 ));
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
uniform float corr_method;
uniform float corr_method2;
uniform float r_adj_cya;
uniform float r_adj_mag;
uniform float r_adj_yel;
uniform float r_adj_bla;
uniform float r_adj_sat;
uniform float r_adj_vib;
uniform float y_adj_cya;
uniform float y_adj_mag;
uniform float y_adj_yel;
uniform float y_adj_bla;
uniform float y_adj_sat;
uniform float y_adj_vib;
uniform float g_adj_cya;
uniform float g_adj_mag;
uniform float g_adj_yel;
uniform float g_adj_bla;
uniform float g_adj_sat;
uniform float g_adj_vib;
uniform float c_adj_cya;
uniform float c_adj_mag;
uniform float c_adj_yel;
uniform float c_adj_bla;
uniform float c_adj_sat;
uniform float c_adj_vib;
uniform float b_adj_cya;
uniform float b_adj_mag;
uniform float b_adj_yel;
uniform float b_adj_bla;
uniform float b_adj_sat;
uniform float b_adj_vib;
uniform float m_adj_cya;
uniform float m_adj_mag;
uniform float m_adj_yel;
uniform float m_adj_bla;
uniform float m_adj_sat;
uniform float m_adj_vib;
uniform float w_adj_cya;
uniform float w_adj_mag;
uniform float w_adj_yel;
uniform float w_adj_bla;
uniform float w_adj_sat;
uniform float w_adj_vib;
uniform float n_adj_cya;
uniform float n_adj_mag;
uniform float n_adj_yel;
uniform float n_adj_bla;
uniform float n_adj_sat;
uniform float n_adj_vib;
uniform float bk_adj_cya;
uniform float bk_adj_mag;
uniform float bk_adj_yel;
uniform float bk_adj_bla;
uniform float bk_adj_sat;
uniform float bk_adj_vib;
float mid( vec3 c )
    {
        float sum = c.x + c.y + c.z;
        float mn = min( min( c.x, c.y ), c.z );
        float mx = max( max( c.x, c.y ), c.z );
        return sum - mn - mx;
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
        
        
        vec3 orig       = vec3(color.xyz);

        
        float sRGB        = max_value - mid_value;
        float sCMY        = mid_value - min_value;
        float sNeutrals   = 1.0 - ( abs( max_value - 0.5 ) + abs( min_value - 0.5 ));
        float sWhites     = ( min_value - 0.5 ) * 2.0;
        float sBlacks     = ( 0.5 - max_value ) * 2.0;

         

        
        
        float r_d_m       = orig.x - orig.z;
        float r_d_y       = orig.x - orig.y;
        
        float y_d         = mid_value - orig.z;
        
        float g_d_y       = orig.y - orig.x;
        float g_d_c       = orig.y - orig.z;
        
        float c_d         = mid_value - orig.x;
        
        float b_d_c       = orig.z - orig.y;
        float b_d_m       = orig.z - orig.x;
        
        float m_d         = mid_value - orig.y;
        
        float r_delta     = 1.0;
        float y_delta     = 1.0;
        float g_delta     = 1.0;
        float c_delta     = 1.0;
        float b_delta     = 1.0;
        float m_delta     = 1.0;

        if( corr_method2 ) 
        {
            r_delta       = min( r_d_m, r_d_y );
            y_delta       = y_d;
            g_delta       = min( g_d_y, g_d_c );
            c_delta       = c_d;
            b_delta       = min( b_d_c, b_d_m );
            m_delta       = m_d;
        } 

        
        if( max_value == orig.x )
        {
            color.x       = color.x + adjustcolor( sRGB, color.x, r_adj_cya, r_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sRGB, color.y, r_adj_mag, r_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sRGB, color.z, r_adj_yel, r_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, r_adj_sat * r_delta );
            color.xyz     = vib( color.xyz, r_adj_vib * r_delta );
        }

        if( min_value == orig.z )
        {
            color.x       = color.x + adjustcolor( sCMY, color.x, y_adj_cya, y_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sCMY, color.y, y_adj_mag, y_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sCMY, color.z, y_adj_yel, y_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, y_adj_sat * y_delta );
            color.xyz     = vib( color.xyz, y_adj_vib * y_delta );
        }

        if( max_value == orig.y )
        {
            color.x       = color.x + adjustcolor( sRGB, color.x, g_adj_cya, g_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sRGB, color.y, g_adj_mag, g_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sRGB, color.z, g_adj_yel, g_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, g_adj_sat * g_delta );
            color.xyz     = vib( color.xyz, g_adj_vib * g_delta );
        }

        if( min_value == orig.x )
        {
            color.x       = color.x + adjustcolor( sCMY, color.x, c_adj_cya, c_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sCMY, color.y, c_adj_mag, c_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sCMY, color.z, c_adj_yel, c_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, c_adj_sat * c_delta );
            color.xyz     = vib( color.xyz, c_adj_vib * c_delta );
        }

        if( max_value == orig.z )
        {
            color.x       = color.x + adjustcolor( sRGB, color.x, b_adj_cya, b_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sRGB, color.y, b_adj_mag, b_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sRGB, color.z, b_adj_yel, b_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, b_adj_sat * b_delta );
            color.xyz     = vib( color.xyz, b_adj_vib * b_delta );
        }

        if( min_value == orig.y )
        {
            color.x       = color.x + adjustcolor( sCMY, color.x, m_adj_cya, m_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sCMY, color.y, m_adj_mag, m_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sCMY, color.z, m_adj_yel, m_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, m_adj_sat * m_delta );
            color.xyz     = vib( color.xyz, m_adj_vib * m_delta );
        }

        if( min_value >= 0.5 )
        {
            color.x       = color.x + adjustcolor( sWhites, color.x, w_adj_cya, w_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sWhites, color.y, w_adj_mag, w_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sWhites, color.z, w_adj_yel, w_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, w_adj_sat * smoothstep( 0.5, 1.0, min_value ));
            color.xyz     = vib( color.xyz, w_adj_vib * smoothstep( 0.5, 1.0, min_value ));
        }

        if( max_value > 0.0 && min_value < 1.0 )
        {
            color.x       = color.x + adjustcolor( sNeutrals, color.x, n_adj_cya, n_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sNeutrals, color.y, n_adj_mag, n_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sNeutrals, color.z, n_adj_yel, n_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, n_adj_sat );
            color.xyz     = vib( color.xyz, n_adj_vib );
        }

        if( max_value < 0.5 )
        {
            color.x       = color.x + adjustcolor( sBlacks, color.x, bk_adj_cya, bk_adj_bla, corr_method );
            color.y       = color.y + adjustcolor( sBlacks, color.y, bk_adj_mag, bk_adj_bla, corr_method );
            color.z       = color.z + adjustcolor( sBlacks, color.z, bk_adj_yel, bk_adj_bla, corr_method );
            color.xyz     = sat( color.xyz, bk_adj_sat * smoothstep( 0.5, 0.0, max_value ));
            color.xyz     = vib( color.xyz, bk_adj_vib * smoothstep( 0.5, 0.0, max_value ));
        }

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_SelectiveColor(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

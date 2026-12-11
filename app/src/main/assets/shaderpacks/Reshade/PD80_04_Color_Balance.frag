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
//@name prod80_04_ColorBalance

//@param preserve_luma_f 0 1 1 b "Preserve Luminosity"
//@param separation_mode 0 1 0 i "Luma Separation Mode"
//@param s_RedShift -1 1 0 f "Cyan <--> Red"
//@param s_GreenShift -1 1 0 f "Magenta <--> Green"
//@param s_BlueShift -1 1 0 f "Yellow <--> Blue"
//@param m_RedShift -1 1 0 f "Cyan <--> Red"
//@param m_GreenShift -1 1 0 f "Magenta <--> Green"
//@param m_BlueShift -1 1 0 f "Yellow <--> Blue"
//@param h_RedShift -1 1 0 f "Cyan <--> Red"
//@param h_GreenShift -1 1 0 f "Magenta <--> Green"
//@param h_BlueShift -1 1 0 f "Yellow <--> Blue"
#define preserve_luma (preserve_luma_f > 0.5)
uniform float separation_mode;
uniform float s_RedShift;
uniform float s_GreenShift;
uniform float s_BlueShift;
uniform float m_RedShift;
uniform float m_GreenShift;
uniform float m_BlueShift;
uniform float h_RedShift;
uniform float h_GreenShift;
uniform float h_BlueShift;
#define ES_RGB   vec3( 1.0 - vec3( 0.299, 0.587, 0.114 ))
#define ES_CMY   vec3( dot( ES_RGB.yz, 0.5 ), dot( ES_RGB.xz, 0.5 ), dot( ES_RGB.xy, 0.5 ))
vec3 curve( vec3 x )
    {
        return x * x * ( 3.0 - 2.0 * x );
    }
vec3 ColorBalance( vec3 c, vec3 shadows, vec3 midtones, vec3 highlights )
    {
        
        float luma = dot( c.xyz, vec3( 0.333333, 0.333334, 0.333333 ));
        
        
        vec3 dist_s; vec3 dist_h;

        switch(int( separation_mode ))
        {
             

            case 0:
            {
                dist_s.xyz  = curve( max( 1.0 - c.xyz * 2.0, 0.0 ));
                dist_h.xyz  = curve( max(( c.xyz - 0.5 ) * 2.0, 0.0 ));
            } break;

             

            case 1:
            {
                dist_s.xyz  = pow( 1.0 - c.xyz, 4.0 );
                dist_h.xyz  = pow( c.xyz, 4.0 );
            } break;
        }

        
        
        vec3 s_rgb = vec3(1.0);
        vec3 m_rgb = vec3(1.0);
        vec3 h_rgb = vec3(1.0);

        if( preserve_luma )
        {
            s_rgb    = shadows > 0.0     ? ES_RGB * shadows      : ES_CMY * abs( shadows );
            m_rgb    = midtones > 0.0    ? ES_RGB * midtones     : ES_CMY * abs( midtones );
            h_rgb    = highlights > 0.0  ? ES_RGB * highlights   : ES_CMY * abs( highlights );
        }
        vec3 mids  = vec3(saturate( 1.0 - dist_s.xyz - dist_h.xyz ));
        vec3 highs = vec3(dist_h.xyz * ( highlights.xyz * h_rgb.xyz * ( 1.0 - luma )));
        vec3 newc  = vec3(c.xyz * ( dist_s.xyz * shadows.xyz * s_rgb.xyz + mids.xyz * midtones.xyz * m_rgb.xyz ) * ( 1.0 - c.xyz ) + highs.xyz);
        return saturate( c.xyz + newc.xyz );
    }
vec4 PS_ColorBalance(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz         = saturate( color.xyz );
        color.xyz         = ColorBalance( color.xyz, vec3( s_RedShift, s_GreenShift, s_BlueShift ), 
                                                     vec3( m_RedShift, m_GreenShift, m_BlueShift ),
                                                     vec3( h_RedShift, h_GreenShift, h_BlueShift ));
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_ColorBalance(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

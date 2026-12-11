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
//@name prod80_04_Technicolor

//@param Saturation2 1 2 1.5 f "Saturation Adjustment"
//@param enable3strip_f 0 1 0 b "Enable Technicolor 3 strip"
//@param Brightness 0.5 1.5 1 f "Brightness Adjustment"
//@param Saturation 0 1.5 1 f "Saturation Adjustment"
//@param Strength 0 1 1 f "Effect Strength"
const vec3 Red2strip = vec3(vec3(1.0, 0.098, 0.0));
const vec3 Cyan2strip = vec3(vec3(0.0, 0.988, 1.0));
const vec3 colorKey = vec3(vec3(1.0, 1.0, 1.0));
uniform float Saturation2;
#define enable3strip (enable3strip_f > 0.5)
const vec3 ColorStrength = vec3(vec3(0.2, 0.2, 0.2));
uniform float Brightness;
uniform float Saturation;
uniform float Strength;
float getLuminance( in vec3 x )
    {
        return dot( x, vec3( 0.212656, 0.715158, 0.072186 ));
    }
mat3 QuaternionToMatrix( vec4 quat )
    {
        vec3 cross = vec3(quat.yzx * quat.zxy);
        vec3 square= vec3(quat.xyz * quat.xyz);
        vec3 wimag = vec3(quat.w * quat.xyz);

        square = square.xyz + square.yzx;

        vec3 diag = vec3(0.5 - square);
        vec3 a = vec3((cross + wimag));
        vec3 b = vec3((cross - wimag));

        return mat3(
        2.0 * vec3(diag.x, b.z, a.y),
        2.0 * vec3(a.z, diag.y, b.x),
        2.0 * vec3(b.y, a.x, diag.z));
    }
vec4 PS_Technicolor(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz         = saturate( color.xyz );
        vec3 root3      = vec3(0.57735);
        vec3 keyC       = vec3(0.0);
        float half_angle  = 0.0;
        vec4 rot_quat   = vec4(0.0);
        mat3 rot_Mat;
        float HueAdj      = 0.52; 
        vec3 orig       = vec3(color.xyz);
        float negR        = 1.0 - color.x;
        float negG        = 1.0 - color.y;
        vec3 newR       = vec3(1.0 - negR * Cyan2strip);
        vec3 newC       = vec3(1.0 - negG * Red2strip);
        half_angle        = 0.5 * radians( 180.0 ); 
        rot_quat          = vec4(( root3 * sin( half_angle )), cos( half_angle ));
        rot_Mat           = QuaternionToMatrix( rot_quat );     
        vec3 key        = vec3(colorKey.xyz);  
        key.xyz           = mul( rot_Mat, key.xyz );   
        key.xyz           = max( color.yyy, key.xyz );
        color.xyz         = newR.xyz * newC.xyz * key.xyz; 
        
        half_angle        = 0.5 * radians( HueAdj * 360.0 ); 
        rot_quat          = vec4(( root3 * sin( half_angle )), cos( half_angle ));
        rot_Mat           = QuaternionToMatrix( rot_quat );     
        color.xyz         = mul( rot_Mat, color.xyz );  
        
        color.xyz         = lerp( getLuminance( color.xyz ), color.xyz, Saturation2 );

        if( enable3strip ) {
            vec3 temp    = vec3(1.0 - orig.xyz);
            vec3 target  = vec3(temp.grg);
            vec3 target2 = vec3(temp.bbr);
            vec3 temp2   = vec3(orig.xyz * target.xyz);
            temp2.xyz      *= target2.xyz;
            temp.xyz       = temp2.xyz * ColorStrength;
            temp2.xyz      *= Brightness;
            target.xyz     = temp.yxy;
            target2.xyz    = temp.zzx;
            temp.xyz       = orig.xyz - target.xyz;
            temp.xyz       += temp2.xyz;
            temp2.xyz      = temp.xyz - target2.xyz;
            color.xyz      = lerp( orig.xyz, temp2.xyz, Strength );
            color.xyz      = lerp( getLuminance( color.xyz ), color.xyz, Saturation);
        }

        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_Technicolor(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

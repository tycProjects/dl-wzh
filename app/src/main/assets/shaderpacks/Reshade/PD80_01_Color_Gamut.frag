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
//@name prod80_01_Color_Gamut

//@param colorgamut 0 15 0 i "Color Gamut Selection"
uniform float colorgamut;
const mat3 sRGB_To_XYZ = mat3(
    0.4124564,  0.3575761,  0.1804375,
    0.2126729,  0.7151522,  0.0721750,
    0.0193339,  0.1191920,  0.9503041);
const mat3 XYZ_To_sRGB = mat3(
    3.2404542, -1.5371385, -0.4985314,
   -0.9692660,  1.8760108,  0.0415560,
    0.0556434, -0.2040259,  1.0572252);
const mat3 XYZ_To_AdobeRGB = mat3(
    2.0413690, -0.5649464, -0.3446944,
   -0.9692660,  1.8760108,  0.0415560,
    0.0134474, -0.1183897,  1.0154096);
const mat3 XYZ_To_AppleRGB = mat3(
    2.9515373, -1.2894116, -0.4738445,
   -1.0851093,  1.9908566,  0.0372026,
    0.0854934, -0.2694964,  1.0912975);
const mat3 XYZ_To_BestRGB = mat3(
    1.7552599, -0.4836786, -0.2530000,
   -0.5441336,  1.5068789,  0.0215528,
    0.0063467, -0.0175761,  1.2256959);
const mat3 XYZ_To_BetaRGB = mat3(
    1.6832270, -0.4282363, -0.2360185,
   -0.7710229,  1.7065571,  0.0446900,
    0.0400013, -0.0885376,  1.2723640);
const mat3 XYZ_To_BruceRGB = mat3(
    2.7454669, -1.1358136, -0.4350269,
   -0.9692660,  1.8760108,  0.0415560,
    0.0112723, -0.1139754,  1.0132541);
const mat3 XYZ_To_CIERGB = mat3(
    2.3706743, -0.9000405, -0.4706338,
   -0.5138850,  1.4253036,  0.0885814,
    0.0052982, -0.0146949,  1.0093968);
const mat3 XYZ_To_ColorMatch = mat3(
    2.6422874, -1.2234270, -0.3930143,
   -1.1119763,  2.0590183,  0.0159614,
    0.0821699, -0.2807254,  1.4559877);
const mat3 XYZ_To_Don = mat3(
    1.7603902, -0.4881198, -0.2536126,
   -0.7126288,  1.6527432,  0.0416715,
    0.0078207, -0.0347411,  1.2447743);
const mat3 XYZ_To_ECI = mat3(
    1.7827618, -0.4969847, -0.2690101,
   -0.9593623,  1.9477962, -0.0275807,
    0.0859317, -0.1744674,  1.3228273);
const mat3 XYZ_To_EktaSpacePS5 = mat3(
    2.0043819, -0.7304844, -0.2450052,
   -0.7110285,  1.6202126,  0.0792227,
    0.0381263, -0.0868780,  1.2725438);
const mat3 XYZ_To_NTSC = mat3(
    1.9099961, -0.5324542, -0.2882091,
   -0.9846663,  1.9991710, -0.0283082,
    0.0583056, -0.1183781,  0.8975535);
const mat3 XYZ_To_PALSECAM = mat3(
    3.0628971, -1.3931791, -0.4757517,
   -0.9692660,  1.8760108,  0.0415560,
    0.0678775, -0.2288548,  1.0693490);
const mat3 XYZ_To_ProPhoto = mat3(
    1.3459433, -0.2556075, -0.0511118,
   -0.5445989,  1.5081673,  0.0205351,
    0.0000000,  0.0000000,  1.2118128);
const mat3 XYZ_To_SMPTEC = mat3(
    3.5053960, -1.7394894, -0.5439640,
   -1.0690722,  1.9778245,  0.0351722,
    0.0563200, -0.1970226,  1.0502026);
const mat3 XYZ_To_WideGamutRGB = mat3(
    1.4628067, -0.1840623, -0.2743606,
   -0.5217933,  1.4472381,  0.0677227,
    0.0349342, -0.0968930,  1.2884099);
const mat3 D65_To_D50 = mat3(
    1.0478112,  0.0228866, -0.0501270,
    0.0295424,  0.9904844, -0.0170491,
   -0.0092345,  0.0150436,  0.7521316);
const mat3 D65_To_E = mat3(
    1.0502616,  0.0270757, -0.0232523,
    0.0390650,  0.9729502, -0.0092579,
   -0.0024047,  0.0026446,  0.918087);
const mat3 D65_To_C = mat3(
    1.0097785,  0.0070419,  0.0127971,
    0.0123113,  0.9847094,  0.0032962,
    0.0038284, -0.0072331,  1.0891639);
vec3 LinearTosRGB( vec3 color )
    {
        vec3 x = vec3(color * 12.92);
        vec3 y = vec3(1.055 * pow(saturate(color), 1.0 / 2.4) - 0.055);

        vec3 clr = vec3(color);
        clr.r = color.r < 0.0031308 ? x.r : y.r;
        clr.g = color.g < 0.0031308 ? x.g : y.g;
        clr.b = color.b < 0.0031308 ? x.b : y.b;

        return clr;
    }
vec3 SRGBToLinear( vec3 color )
    {
        vec3 x = vec3(color / 12.92);
        vec3 y = vec3(pow(max((color + 0.055) / 1.055, 0.0), 2.4));

        vec3 clr = vec3(color);
        clr.r = color.r <= 0.04045 ? x.r : y.r;
        clr.g = color.g <= 0.04045 ? x.g : y.g;
        clr.b = color.b <= 0.04045 ? x.b : y.b;

        return clr;
    }
vec4 PS_ColorConversion(vec4 pos, vec2 texcoord) {
        vec4 color      = vec4(tex2D( uSceneTex, texcoord ));
        color.xyz         = SRGBToLinear( color.xyz );
        color.xyz         = mul( sRGB_To_XYZ, color.xyz );
        mat3 gamut;
        switch(int( colorgamut ))
        {
            case 0:  { gamut = XYZ_To_sRGB;         } break;
            case 1:  { gamut = XYZ_To_AdobeRGB;     } break;
            case 2:  { gamut = XYZ_To_AppleRGB;     } break;
            case 3:  { gamut = XYZ_To_BestRGB;      } break;
            case 4:  { gamut = XYZ_To_BetaRGB;      } break;
            case 5:  { gamut = XYZ_To_BruceRGB;     } break;
            case 6:  { gamut = XYZ_To_CIERGB;       } break;
            case 7:  { gamut = XYZ_To_ColorMatch;   } break;
            case 8:  { gamut = XYZ_To_Don;          } break;
            case 9:  { gamut = XYZ_To_ECI;          } break;
            case 10: { gamut = XYZ_To_EktaSpacePS5; } break;
            case 11: { gamut = XYZ_To_NTSC;         } break;
            case 12: { gamut = XYZ_To_PALSECAM;     } break;
            case 13: { gamut = XYZ_To_ProPhoto;     } break;
            case 14: { gamut = XYZ_To_SMPTEC;       } break;
            case 15: { gamut = XYZ_To_WideGamutRGB; } break;
        }
        mat3 refwhitemat = mat3(
            1.0, 0.0, 0.0,
            0.0, 1.0, 0.0,
            0.0, 0.0, 1.0);
        if( colorgamut == 3.0  ) refwhitemat = D65_To_D50;
        if( colorgamut == 4.0  ) refwhitemat = D65_To_D50;
        if( colorgamut == 6.0  ) refwhitemat = D65_To_E;
        if( colorgamut == 7.0  ) refwhitemat = D65_To_D50;
        if( colorgamut == 8.0  ) refwhitemat = D65_To_D50;
        if( colorgamut == 9.0  ) refwhitemat = D65_To_D50;
        if( colorgamut == 10.0 ) refwhitemat = D65_To_D50;
        if( colorgamut == 11.0 ) refwhitemat = D65_To_C;
        if( colorgamut == 13.0 ) refwhitemat = D65_To_D50;
        if( colorgamut == 15.0 ) refwhitemat = D65_To_D50;
        color.xyz         = mul( gamut, mul( refwhitemat, color.xyz ));
        color.xyz         = LinearTosRGB( color.xyz );
        return vec4( color.xyz, 1.0 );
    }

void main() {
  fragColor = vec4(PS_ColorConversion(vec4(vTexCoord * uResolution, 0.0, 1.0), vTexCoord).rgb, 1.0);
}

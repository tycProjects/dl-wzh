package com.example.media

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.CutoutBgMode
import com.example.model.VideoClip
import kotlin.math.abs

@OptIn(UnstableApi::class)
class ProClipShaderEffect(
    private val opacity: Float,
    private val brightness: Float,
    private val contrast: Float,
    private val saturation: Float,
    private val vignette: Float,
    private val isFlippedH: Boolean,
    private val chromaKeyEnabled: Boolean,
    private val chromaKeyColorArgb: Long,
    private val chromaKeySimilarity: Float,
    private val chromaKeySmoothness: Float,
    private val cutoutEnabled: Boolean,
    private val cutoutSensitivity: Float,
    private val bgMode: CutoutBgMode,
    private val bgColor1Argb: Long,
    private val bgColor2Argb: Long
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ProClipShaderProgram(
            useHdr = useHdr,
            opacity = opacity,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            vignette = vignette,
            isFlippedH = isFlippedH,
            chromaKeyEnabled = chromaKeyEnabled,
            chromaKeyColorArgb = chromaKeyColorArgb,
            chromaKeySimilarity = chromaKeySimilarity,
            chromaKeySmoothness = chromaKeySmoothness,
            cutoutEnabled = cutoutEnabled,
            cutoutSensitivity = cutoutSensitivity,
            bgMode = bgMode,
            bgColor1Argb = bgColor1Argb,
            bgColor2Argb = bgColor2Argb
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return opacity >= 0.999f &&
            abs(brightness) < 0.005f &&
            abs(contrast - 1f) < 0.005f &&
            abs(saturation - 1f) < 0.005f &&
            vignette < 0.005f &&
            !isFlippedH &&
            !chromaKeyEnabled &&
            !cutoutEnabled
    }

    companion object {
        fun fromClip(
            clip: VideoClip,
            canvasBgColorArgb: Long,
            canvasBgSecondaryArgb: Long
        ): ProClipShaderEffect? {
            // For static images, CharacterCutoutProcessor already bakes cutout/chroma into activeRenderPath.
            val applyVideoChroma = !clip.isImage && clip.chromaKeyEnabled
            val applyVideoCutout = !clip.isImage && clip.cutoutEnabled

            val bg1 = if (applyVideoChroma || applyVideoCutout) {
                clip.cutoutBgColorArgb
            } else {
                canvasBgColorArgb
            }
            val bg2 = if (applyVideoChroma || applyVideoCutout) {
                clip.cutoutBgSecondaryColorArgb
            } else {
                canvasBgSecondaryArgb
            }

            val effect = ProClipShaderEffect(
                opacity = clip.opacity.coerceIn(0f, 1f),
                brightness = clip.brightness.coerceIn(-0.5f, 0.5f),
                contrast = clip.contrast.coerceIn(0.4f, 1.8f),
                saturation = clip.saturation.coerceIn(0f, 2f),
                vignette = clip.vignette.coerceIn(0f, 1f),
                isFlippedH = clip.isFlippedH,
                chromaKeyEnabled = applyVideoChroma,
                chromaKeyColorArgb = clip.chromaKeyColorArgb,
                chromaKeySimilarity = clip.chromaKeySimilarity,
                chromaKeySmoothness = clip.chromaKeySmoothness,
                cutoutEnabled = applyVideoCutout,
                cutoutSensitivity = clip.cutoutSensitivity,
                bgMode = clip.cutoutBgMode,
                bgColor1Argb = bg1,
                bgColor2Argb = bg2
            )
            return if (effect.isNoOp(1, 1)) null else effect
        }
    }
}

@OptIn(UnstableApi::class)
private class ProClipShaderProgram(
    useHdr: Boolean,
    private val opacity: Float,
    private val brightness: Float,
    private val contrast: Float,
    private val saturation: Float,
    private val vignette: Float,
    private val isFlippedH: Boolean,
    private val chromaKeyEnabled: Boolean,
    private val chromaKeyColorArgb: Long,
    private val chromaKeySimilarity: Float,
    private val chromaKeySmoothness: Float,
    private val cutoutEnabled: Boolean,
    private val cutoutSensitivity: Float,
    private val bgMode: CutoutBgMode,
    private val bgColor1Argb: Long,
    private val bgColor2Argb: Long
) : BaseGlShaderProgram(useHdr, 1) {

    private var glProgram: GlProgram? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        if (glProgram == null) {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        }
        return Size(inputWidth.coerceAtLeast(2), inputHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatUniform("uOpacity", opacity)
            program.setFloatUniform("uBrightness", brightness)
            program.setFloatUniform("uContrast", contrast)
            program.setFloatUniform("uSaturation", saturation)
            program.setFloatUniform("uVignette", vignette)
            program.setIntUniform("uFlipH", if (isFlippedH) 1 else 0)
            program.setIntUniform("uChromaEnabled", if (chromaKeyEnabled) 1 else 0)
            program.setFloatsUniform("uKeyColor", argbToRgbVec(chromaKeyColorArgb))
            program.setFloatUniform("uSimilarity", chromaKeySimilarity.coerceIn(0.05f, 0.75f))
            program.setFloatUniform("uSmoothness", chromaKeySmoothness.coerceIn(0.02f, 0.45f))
            program.setIntUniform("uCutoutEnabled", if (cutoutEnabled) 1 else 0)
            program.setFloatUniform("uCutoutSensitivity", cutoutSensitivity.coerceIn(0.1f, 0.9f))
            program.setIntUniform(
                "uUseGradientBg",
                if (bgMode == CutoutBgMode.GRADIENT) 1 else 0
            )
            program.setIntUniform(
                "uUseBlurBg",
                if (bgMode == CutoutBgMode.BLUR) 1 else 0
            )
            program.setFloatsUniform("uBgColor1", argbToRgbVec(bgColor1Argb))
            program.setFloatsUniform("uBgColor2", argbToRgbVec(bgColor2Argb))

            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program.bindAttributesAndUniforms()
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (_: Exception) {
            // Avoid crashing playback thread if GL context resets during transition
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    private fun argbToRgbVec(argb: Long): FloatArray {
        val c = argb.toInt()
        return floatArrayOf(
            Color.red(c) / 255f,
            Color.green(c) / 255f,
            Color.blue(c) / 255f
        )
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;

            uniform float uOpacity;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uVignette;
            uniform int uFlipH;

            uniform int uChromaEnabled;
            uniform vec3 uKeyColor;
            uniform float uSimilarity;
            uniform float uSmoothness;

            uniform int uCutoutEnabled;
            uniform float uCutoutSensitivity;
            uniform int uUseGradientBg;
            uniform int uUseBlurBg;
            uniform vec3 uBgColor1;
            uniform vec3 uBgColor2;

            vec2 rgbToCbCr(vec3 c) {
                float cb = -0.168736 * c.r - 0.331264 * c.g + 0.5 * c.b;
                float cr =  0.5      * c.r - 0.418688 * c.g - 0.081312 * c.b;
                return vec2(cb, cr);
            }

            vec3 sampleSoftBlur(vec2 uv) {
                float o = 0.012;
                vec3 sum = texture2D(uTexSampler, uv).rgb * 0.28;
                sum += texture2D(uTexSampler, clamp(uv + vec2( o,  0.0), 0.0, 1.0)).rgb * 0.18;
                sum += texture2D(uTexSampler, clamp(uv + vec2(-o,  0.0), 0.0, 1.0)).rgb * 0.18;
                sum += texture2D(uTexSampler, clamp(uv + vec2( 0.0,  o), 0.0, 1.0)).rgb * 0.18;
                sum += texture2D(uTexSampler, clamp(uv + vec2( 0.0, -o), 0.0, 1.0)).rgb * 0.18;
                return sum * 0.78;
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                if (uFlipH == 1) {
                    uv.x = 1.0 - uv.x;
                }
                vec4 src = texture2D(uTexSampler, uv);
                vec3 rgb = src.rgb;

                // Brightness, Contrast & Saturation
                rgb = (rgb - 0.5) * uContrast + 0.5 + uBrightness;
                float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(luma), rgb, uSaturation);
                rgb = clamp(rgb, 0.0, 1.0);

                // Vignette
                if (uVignette > 0.005) {
                    float dist = distance(vTexSamplingCoord, vec2(0.5, 0.5));
                    float vig = smoothstep(0.82, 0.25, dist);
                    rgb *= mix(1.0, vig, uVignette * 0.85);
                }

                // Replacement background color
                vec3 bg = (uUseGradientBg == 1)
                    ? mix(uBgColor1, uBgColor2, clamp(vTexSamplingCoord.y, 0.0, 1.0))
                    : uBgColor1;
                if (uUseBlurBg == 1) {
                    bg = sampleSoftBlur(uv);
                }

                float matte = 1.0;

                // Chroma Key in CbCr + luminance weighted space
                if (uChromaEnabled == 1) {
                    vec2 srcChroma = rgbToCbCr(src.rgb);
                    vec2 keyChroma = rgbToCbCr(uKeyColor);
                    float chromaDist = distance(srcChroma, keyChroma);
                    float fullDist = distance(src.rgb, uKeyColor) * 0.45 + chromaDist * 0.95;
                    matte = smoothstep(uSimilarity, uSimilarity + uSmoothness, fullDist);
                    // Green/color spill suppression along edges
                    if (matte > 0.05 && matte < 0.98) {
                        float edgeWeight = (1.0 - matte) * 0.55;
                        rgb = mix(rgb, vec3(luma), edgeWeight);
                    }
                }

                // Smart Video Character Cutout (border-sampled background subtraction + center focus)
                if (uCutoutEnabled == 1) {
                    vec3 topL = texture2D(uTexSampler, vec2(0.06, 0.08)).rgb;
                    vec3 topR = texture2D(uTexSampler, vec2(0.94, 0.08)).rgb;
                    vec3 midL = texture2D(uTexSampler, vec2(0.05, 0.42)).rgb;
                    vec3 midR = texture2D(uTexSampler, vec2(0.95, 0.42)).rgb;
                    float dMin = min(
                        min(distance(src.rgb, topL), distance(src.rgb, topR)),
                        min(distance(src.rgb, midL), distance(src.rgb, midR))
                    );
                    vec2 centerDiff = (vTexSamplingCoord - vec2(0.5, 0.52)) * vec2(1.15, 0.85);
                    float centerMask = 1.0 - smoothstep(0.28, 0.65, length(centerDiff));
                    float score = dMin + centerMask * (0.28 * (1.0 - uCutoutSensitivity));
                    float thresh = 0.14 + uCutoutSensitivity * 0.28;
                    float autoMatte = smoothstep(thresh, thresh + 0.14, score);
                    matte = min(matte, autoMatte);
                }

                rgb = mix(bg, rgb, matte);

                // Clip Opacity against canvas background
                vec3 canvasBg = (uUseGradientBg == 1)
                    ? mix(uBgColor1, uBgColor2, clamp(vTexSamplingCoord.y, 0.0, 1.0))
                    : uBgColor1;
                rgb = mix(canvasBg, rgb, clamp(uOpacity, 0.0, 1.0));

                gl_FragColor = vec4(rgb, src.a);
            }
        """
    }
}

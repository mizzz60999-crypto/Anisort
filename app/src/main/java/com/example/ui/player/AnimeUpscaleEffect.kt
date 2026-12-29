package com.example.ui.player

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Thread-safe live state read inside GLSL drawFrame() on every rendered frame.
 * Lets Split-Screen Compare toggle instantaneously (zero player stop/reprepare,
 * zero black flash, zero rebuffer) whenever an upscaler pipeline is active.
 */
class UpscaleRuntimeState(
    splitCompare: Boolean = false,
    splitPosition: Float = 0.5f
) {
    @Volatile
    var splitCompare: Boolean = splitCompare

    @Volatile
    var splitPosition: Float = splitPosition.coerceIn(0.10f, 0.90f)
}

/**
 * Multi-pass Anime4K-style GPU super-resolution pipeline for Media3 ExoPlayer.
 *
 * IMPORTANT: Media3 requires ExoPlayer.setVideoEffects(...) to be called BEFORE prepare().
 * Changing modes mid-playback requires stop() -> setVideoEffects() -> setMediaItem() -> prepare().
 *
 * Pipeline stages:
 *  1) Pass 1 (ANIME_HD & ULTRA): 9-tap color-aware bilateral cel-denoise to remove
 *     480p/720p MPEG mosquito noise & blocking while keeping dark ink contours sharp.
 *  2) Pass 2 (all active modes): True output resolution upscaling (e.g. 480p -> 960p/1080p,
 *     720p -> 1080p/1440p) via 16-tap Catmull-Rom bicubic + Anime4K-style directional
 *     PushGrad line thinning, dark ink restoration, and cel contrast/vibrance polish.
 *  3) Pass 3 (all active modes): 9-tap FidelityFX-inspired CAS at full upscaled output
 *     resolution + high-visibility glowing white/cyan Split-Screen Compare divider.
 */
enum class AnimeUpscaleMode(
    val label: String,
    val subtitle: String,
    val scaleFactor: Float,
    val maxOutputDim: Int,
    val denoiseStrength: Float,
    val lineDarken: Float,
    val lineThin: Float,
    val sharpness: Float,
    val vibrance: Float,
    val contrast: Float
) {
    OFF(
        label = "Off",
        subtitle = "Original video output",
        scaleFactor = 1.0f,
        maxOutputDim = 0,
        denoiseStrength = 0f,
        lineDarken = 0f,
        lineThin = 0f,
        sharpness = 0f,
        vibrance = 1.0f,
        contrast = 1.0f
    ),
    CRISP(
        label = "Crisp HD",
        subtitle = "1.25× Catmull-Rom + 9-tap CAS & ink boost",
        scaleFactor = 1.25f,
        maxOutputDim = 1920,
        denoiseStrength = 0f,
        lineDarken = 0.28f,
        lineThin = 0.24f,
        sharpness = 0.92f,
        vibrance = 1.07f,
        contrast = 1.03f
    ),
    ANIME_HD(
        label = "Anime HD",
        subtitle = "True 1080p • Denoise + Bicubic + Line Thinning",
        scaleFactor = 2.0f,
        maxOutputDim = 1920,
        denoiseStrength = 0.62f,
        lineDarken = 0.50f,
        lineThin = 0.46f,
        sharpness = 1.28f,
        vibrance = 1.13f,
        contrast = 1.07f
    ),
    ULTRA(
        label = "Anime4K Max",
        subtitle = "True 1080p/2K • Full 3-pass PushGrad + Ink Restore",
        scaleFactor = 2.0f,
        maxOutputDim = 2560,
        denoiseStrength = 0.85f,
        lineDarken = 0.72f,
        lineThin = 0.64f,
        sharpness = 1.55f,
        vibrance = 1.18f,
        contrast = 1.10f
    );

    val passCount: Int
        get() = when (this) {
            OFF -> 0
            CRISP -> 2
            ANIME_HD, ULTRA -> 3
        }
}

/**
 * Builds the chained Media3 [GlEffect] list for the requested [mode].
 * Uses live [runtimeState] so Split-Screen Compare updates instantaneously on the next frame.
 */
@UnstableApi
fun buildUpscaleEffects(
    mode: AnimeUpscaleMode,
    runtimeState: UpscaleRuntimeState
): List<GlEffect> = when (mode) {
    AnimeUpscaleMode.OFF -> emptyList()
    AnimeUpscaleMode.CRISP -> listOf(
        AnimeSuperResEffect(mode, runtimeState),
        AnimeFinalCasEffect(mode, runtimeState)
    )
    AnimeUpscaleMode.ANIME_HD,
    AnimeUpscaleMode.ULTRA -> listOf(
        AnimeDenoiseEffect(mode, runtimeState),
        AnimeSuperResEffect(mode, runtimeState),
        AnimeFinalCasEffect(mode, runtimeState)
    )
}

/**
 * Convenience overload preserved for simple callers and unit tests.
 */
@UnstableApi
fun buildUpscaleEffects(
    mode: AnimeUpscaleMode,
    splitCompare: Boolean = false
): List<GlEffect> = buildUpscaleEffects(
    mode = mode,
    runtimeState = UpscaleRuntimeState(splitCompare = splitCompare)
)

/**
 * Entry-point wrapper retained for API compatibility and unit testing.
 */
@UnstableApi
class AnimeUpscaleEffect(
    val mode: AnimeUpscaleMode,
    val splitCompare: Boolean = false
) : GlEffect {
    private val runtimeState = UpscaleRuntimeState(splitCompare = splitCompare)

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeSuperResShaderProgram(mode, runtimeState, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return mode == AnimeUpscaleMode.OFF
    }

    companion object {
        /**
         * Computes the aspect-preserving, even-dimensioned upscaled output [Size].
         * Never downscales inputs whose largest dimension already exceeds the mode cap.
         */
        fun computeTargetSize(
            inputWidth: Int,
            inputHeight: Int,
            mode: AnimeUpscaleMode,
            maxGpuTextureSize: Int = Int.MAX_VALUE
        ): Size {
            val safeW = inputWidth.coerceAtLeast(2)
            val safeH = inputHeight.coerceAtLeast(2)
            if (mode == AnimeUpscaleMode.OFF || mode.scaleFactor <= 1.0f || mode.maxOutputDim <= 0) {
                return Size(safeW, safeH)
            }

            val effectiveCap = min(mode.maxOutputDim, maxGpuTextureSize.coerceAtLeast(safeW).coerceAtLeast(safeH))
            val longestIn = max(safeW, safeH)
            if (longestIn >= effectiveCap) {
                return Size(safeW, safeH)
            }

            val allowedScale = min(mode.scaleFactor, effectiveCap.toFloat() / longestIn.toFloat())
            val outW = roundToEven((safeW * allowedScale).roundToInt()).coerceIn(safeW, effectiveCap)
            val outH = roundToEven((safeH * allowedScale).roundToInt()).coerceIn(safeH, effectiveCap)
            return Size(outW, outH)
        }

        private fun roundToEven(value: Int): Int {
            val v = value.coerceAtLeast(2)
            return if (v % 2 == 0) v else v + 1
        }
    }
}

private const val SHARED_VERTEX_SHADER = """
    attribute vec4 aFramePosition;
    uniform mat4 uTransformationMatrix;
    uniform mat4 uTexTransformationMatrix;
    varying vec2 vTexSamplingCoord;
    void main() {
        gl_Position = uTransformationMatrix * aFramePosition;
        vec4 texCoord = vec4(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
        vTexSamplingCoord = (uTexTransformationMatrix * texCoord).xy;
    }
"""

private fun queryMaxTextureSize(): Int {
    val maxTex = IntArray(1)
    return runCatching {
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0)
        if (maxTex[0] >= 1024) maxTex[0] else 2048
    }.getOrDefault(2048)
}

private fun createConfiguredGlProgram(fragmentShader: String): GlProgram {
    val program = GlProgram(SHARED_VERTEX_SHADER, fragmentShader)
    program.setBufferAttribute(
        "aFramePosition",
        GlUtil.getNormalizedCoordinateBounds(),
        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
    )
    val identity = GlUtil.create4x4IdentityMatrix()
    program.setFloatsUniform("uTransformationMatrix", identity)
    program.setFloatsUniform("uTexTransformationMatrix", identity)
    return program
}

// =====================================================================
// Pass 1: Edge-Preserving Bilateral Cel-Denoise + Deblock (native res)
// =====================================================================
@UnstableApi
private class AnimeDenoiseEffect(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeDenoiseShaderProgram(mode, runtimeState, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return mode == AnimeUpscaleMode.OFF || mode.denoiseStrength <= 0f
    }
}

@UnstableApi
private class AnimeDenoiseShaderProgram(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState,
    private val isHdr: Boolean
) : BaseGlShaderProgram(isHdr, /* inputTexturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var texelW = 1f / 1280f
    private var texelH = 1f / 720f

    init {
        try {
            glProgram = createConfiguredGlProgram(DENOISE_FRAGMENT_SHADER)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelW = 1f / inputWidth.coerceAtLeast(1)
        texelH = 1f / inputHeight.coerceAtLeast(1)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uTexelSize", floatArrayOf(texelW, texelH))
            program.setFloatUniform("uStrength", mode.denoiseStrength)
            program.setFloatUniform("uSplitEnabled", if (runtimeState.splitCompare) 1.0f else 0.0f)
            program.setFloatUniform("uSplitPos", runtimeState.splitPosition.coerceIn(0.10f, 0.90f))
            program.setFloatUniform("uClampMax", if (isHdr) 100.0f else 1.0f)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        // 9-tap color-aware bilateral filter tailored for flat cel-shaded anime regions.
        // Uses clean if/else (no early return) for maximum mobile GPU driver compatibility.
        private const val DENOISE_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uStrength;
            uniform float uSplitEnabled;
            uniform float uSplitPos;
            uniform float uClampMax;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec3 center = texture2D(uTexSampler, uv).rgb;
                vec3 result = center;

                if (uSplitEnabled <= 0.5 || uv.x >= uSplitPos) {
                    float invSigma = mix(28.0, 12.0, uStrength);
                    float lc = luma(center);
                    vec3 sum = center * 1.25;
                    float weightSum = 1.25;

                    vec3 s; float d; float w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x, -uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma) * 0.72;
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(0.0, -uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma);
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, -uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma) * 0.72;
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma);
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma);
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x, uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma) * 0.72;
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma);
                    sum += s * w; weightSum += w;

                    s = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, uTexelSize.y), 0.0, 1.0)).rgb;
                    d = length(s - center) + abs(luma(s) - lc) * 0.65;
                    w = exp(-d * invSigma) * 0.72;
                    sum += s * w; weightSum += w;

                    result = clamp(mix(center, sum / weightSum, uStrength), 0.0, uClampMax);
                }

                gl_FragColor = vec4(result, 1.0);
            }
        """
    }
}

// =====================================================================
// Pass 2: True Upscaling — 16-tap Catmull-Rom Bicubic + Anime4K
//         Directional PushGrad Line Thinning + Dark Ink Restore
// =====================================================================
@UnstableApi
private class AnimeSuperResEffect(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeSuperResShaderProgram(mode, runtimeState, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return mode == AnimeUpscaleMode.OFF
    }
}

@UnstableApi
private class AnimeSuperResShaderProgram(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState,
    private val isHdr: Boolean
) : BaseGlShaderProgram(isHdr, /* inputTexturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var inputW = 1280f
    private var inputH = 720f
    private var inTexelW = 1f / 1280f
    private var inTexelH = 1f / 720f
    private var outTexelW = 1f / 1920f
    private var outTexelH = 1f / 1080f

    init {
        try {
            glProgram = createConfiguredGlProgram(SUPER_RES_FRAGMENT_SHADER)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val safeW = inputWidth.coerceAtLeast(2)
        val safeH = inputHeight.coerceAtLeast(2)
        val maxTex = queryMaxTextureSize()
        val target = AnimeUpscaleEffect.computeTargetSize(safeW, safeH, mode, maxTex)

        inputW = safeW.toFloat()
        inputH = safeH.toFloat()
        inTexelW = 1f / inputW
        inTexelH = 1f / inputH
        outTexelW = 1f / target.width.coerceAtLeast(1)
        outTexelH = 1f / target.height.coerceAtLeast(1)
        return target
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uInputSize", floatArrayOf(inputW, inputH))
            program.setFloatsUniform("uInputTexelSize", floatArrayOf(inTexelW, inTexelH))
            program.setFloatsUniform("uOutputTexelSize", floatArrayOf(outTexelW, outTexelH))
            program.setFloatUniform("uLineDarken", mode.lineDarken)
            program.setFloatUniform("uLineThin", mode.lineThin)
            program.setFloatUniform("uVibrance", mode.vibrance)
            program.setFloatUniform("uContrast", mode.contrast)
            program.setFloatUniform("uSplitEnabled", if (runtimeState.splitCompare) 1.0f else 0.0f)
            program.setFloatUniform("uSplitPos", runtimeState.splitPosition.coerceIn(0.10f, 0.90f))
            program.setFloatUniform("uClampMax", if (isHdr) 100.0f else 1.0f)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        // 16-tap Catmull-Rom bicubic super-resolution with anti-ringing clamp,
        // stronger input-grid-aware PushGrad line thinning, dark ink restoration,
        // and clean if/else branching for universal mobile GPU compatibility.
        private const val SUPER_RES_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform vec2 uInputSize;
            uniform vec2 uInputTexelSize;
            uniform vec2 uOutputTexelSize;
            uniform float uLineDarken;
            uniform float uLineThin;
            uniform float uVibrance;
            uniform float uContrast;
            uniform float uSplitEnabled;
            uniform float uSplitPos;
            uniform float uClampMax;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            vec3 sampleClamped(vec2 uv) {
                return texture2D(uTexSampler, clamp(uv, 0.0, 1.0)).rgb;
            }

            vec4 catmullRomWeights(float t) {
                float t2 = t * t;
                float t3 = t2 * t;
                return vec4(
                    -0.5 * t + t2 - 0.5 * t3,
                    1.0 - 2.5 * t2 + 1.5 * t3,
                    0.5 * t + 2.0 * t2 - 1.5 * t3,
                    -0.5 * t2 + 0.5 * t3
                );
            }

            vec3 sampleCatmullRom(vec2 uv) {
                vec2 texPos = uv * uInputSize - 0.5;
                vec2 f = fract(texPos);
                vec2 baseUv = (floor(texPos) + 0.5) * uInputTexelSize;

                vec4 wx = catmullRomWeights(f.x);
                vec4 wy = catmullRomWeights(f.y);

                vec3 row0 = sampleClamped(baseUv + vec2(-1.0, -1.0) * uInputTexelSize) * wx.x
                          + sampleClamped(baseUv + vec2( 0.0, -1.0) * uInputTexelSize) * wx.y
                          + sampleClamped(baseUv + vec2( 1.0, -1.0) * uInputTexelSize) * wx.z
                          + sampleClamped(baseUv + vec2( 2.0, -1.0) * uInputTexelSize) * wx.w;

                vec3 p11 = sampleClamped(baseUv);
                vec3 p21 = sampleClamped(baseUv + vec2(1.0, 0.0) * uInputTexelSize);
                vec3 row1 = sampleClamped(baseUv + vec2(-1.0,  0.0) * uInputTexelSize) * wx.x
                          + p11 * wx.y
                          + p21 * wx.z
                          + sampleClamped(baseUv + vec2( 2.0,  0.0) * uInputTexelSize) * wx.w;

                vec3 p12 = sampleClamped(baseUv + vec2(0.0, 1.0) * uInputTexelSize);
                vec3 p22 = sampleClamped(baseUv + vec2(1.0, 1.0) * uInputTexelSize);
                vec3 row2 = sampleClamped(baseUv + vec2(-1.0,  1.0) * uInputTexelSize) * wx.x
                          + p12 * wx.y
                          + p22 * wx.z
                          + sampleClamped(baseUv + vec2( 2.0,  1.0) * uInputTexelSize) * wx.w;

                vec3 row3 = sampleClamped(baseUv + vec2(-1.0,  2.0) * uInputTexelSize) * wx.x
                          + sampleClamped(baseUv + vec2( 0.0,  2.0) * uInputTexelSize) * wx.y
                          + sampleClamped(baseUv + vec2( 1.0,  2.0) * uInputTexelSize) * wx.z
                          + sampleClamped(baseUv + vec2( 2.0,  2.0) * uInputTexelSize) * wx.w;

                vec3 cubic = row0 * wy.x + row1 * wy.y + row2 * wy.z + row3 * wy.w;
                vec3 nMin = min(min(p11, p21), min(p12, p22));
                vec3 nMax = max(max(p11, p21), max(p12, p22));
                return clamp(cubic, nMin * 0.92, nMax * 1.08);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec3 result = sampleClamped(uv);

                if (uSplitEnabled <= 0.5 || uv.x >= uSplitPos) {
                    vec3 base = sampleCatmullRom(uv);

                    // Luminance gradient across input texels for true blurry-line tightening
                    vec2 dx = vec2(uInputTexelSize.x, 0.0);
                    vec2 dy = vec2(0.0, uInputTexelSize.y);
                    float lN = luma(sampleClamped(uv - dy));
                    float lS = luma(sampleClamped(uv + dy));
                    float lW = luma(sampleClamped(uv - dx));
                    float lE = luma(sampleClamped(uv + dx));
                    float lC = luma(base);

                    float gx = lE - lW;
                    float gy = lS - lN;
                    float gradMag = sqrt(gx * gx + gy * gy);

                    vec3 color = base;
                    if (gradMag > 0.020) {
                        vec2 pushDir = vec2(gx, gy) / (gradMag + 0.0001);
                        // Reach across blurry 480p/720p line transition zone (input-aware stride)
                        vec2 stepUv = mix(uOutputTexelSize, uInputTexelSize, 0.72) * 1.15;
                        vec3 darker = sampleClamped(uv - pushDir * stepUv);
                        vec3 brighter = sampleClamped(uv + pushDir * stepUv);

                        float edgeStrength = clamp(gradMag * 2.8, 0.0, 1.0);
                        float localAvg = (lN + lS + lW + lE) * 0.25;
                        float darkDip = clamp((localAvg - lC) * 4.2, 0.0, 1.0);

                        float dToDark = abs(lC - luma(darker));
                        float dToBright = abs(lC - luma(brighter));
                        vec3 snapped = (dToDark < dToBright) ? darker : brighter;
                        color = mix(base, snapped, edgeStrength * uLineThin);

                        // Crisp ink line darkening on detected anime contours
                        float inkFactor = max(darkDip, edgeStrength * 0.45);
                        color -= vec3(inkFactor * (0.045 + gradMag * 0.30) * uLineDarken);
                    }

                    // Cel-shading contrast & vibrance pop (avoids clipping saturated hues)
                    color = (color - 0.5) * uContrast + 0.5;
                    float avgL = luma(color);
                    float sat = max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b));
                    float vibMix = (uVibrance - 1.0) * (1.0 - sat * 0.50);
                    color = mix(vec3(avgL), color, 1.0 + vibMix);

                    result = clamp(color, 0.0, uClampMax);
                }

                gl_FragColor = vec4(result, 1.0);
            }
        """
    }
}

// =====================================================================
// Pass 3: High-Res 9-Tap FidelityFX-Inspired CAS + Split-Compare Line
// =====================================================================
@UnstableApi
private class AnimeFinalCasEffect(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeFinalCasShaderProgram(mode, runtimeState, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return mode == AnimeUpscaleMode.OFF
    }
}

@UnstableApi
private class AnimeFinalCasShaderProgram(
    private val mode: AnimeUpscaleMode,
    private val runtimeState: UpscaleRuntimeState,
    private val isHdr: Boolean
) : BaseGlShaderProgram(isHdr, /* inputTexturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var texelW = 1f / 1920f
    private var texelH = 1f / 1080f

    init {
        try {
            glProgram = createConfiguredGlProgram(CAS_FRAGMENT_SHADER)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelW = 1f / inputWidth.coerceAtLeast(1)
        texelH = 1f / inputHeight.coerceAtLeast(1)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uTexelSize", floatArrayOf(texelW, texelH))
            program.setFloatUniform("uSharpness", mode.sharpness)
            program.setFloatUniform("uSplitEnabled", if (runtimeState.splitCompare) 1.0f else 0.0f)
            program.setFloatUniform("uSplitPos", runtimeState.splitPosition.coerceIn(0.10f, 0.90f))
            program.setFloatUniform("uClampMax", if (isHdr) 100.0f else 1.0f)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        // 9-tap FidelityFX-inspired CAS at full upscaled HD/2K output resolution
        // + unmistakable glowing white/cyan vertical divider when Split Compare is ON.
        private const val CAS_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uSharpness;
            uniform float uSplitEnabled;
            uniform float uSplitPos;
            uniform float uClampMax;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec3 c = texture2D(uTexSampler, uv).rgb;
                vec3 result = c;

                if (uSplitEnabled > 0.5 && uv.x < uSplitPos) {
                    result = c;
                } else {
                    vec3 n  = texture2D(uTexSampler, clamp(uv + vec2( 0.0, -uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 s  = texture2D(uTexSampler, clamp(uv + vec2( 0.0,  uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 w  = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x,  0.0), 0.0, 1.0)).rgb;
                    vec3 e  = texture2D(uTexSampler, clamp(uv + vec2( uTexelSize.x,  0.0), 0.0, 1.0)).rgb;

                    vec3 nw = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x, -uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 ne = texture2D(uTexSampler, clamp(uv + vec2( uTexelSize.x, -uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 sw = texture2D(uTexSampler, clamp(uv + vec2(-uTexelSize.x,  uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 se = texture2D(uTexSampler, clamp(uv + vec2( uTexelSize.x,  uTexelSize.y), 0.0, 1.0)).rgb;

                    vec3 blurCross = (n + s + w + e) * 0.25;
                    vec3 blurDiag  = (nw + ne + sw + se) * 0.25;
                    vec3 blur = blurCross * 0.65 + blurDiag * 0.35;

                    vec3 minCross = min(c, min(min(n, s), min(w, e)));
                    vec3 maxCross = max(c, max(max(n, s), max(w, e)));
                    vec3 minAll = min(minCross, min(min(nw, ne), min(sw, se)));
                    vec3 maxAll = max(maxCross, max(max(nw, ne), max(sw, se)));
                    vec3 softMin = (minCross + minAll) * 0.5;
                    vec3 softMax = (maxCross + maxAll) * 0.5;

                    float localContrast = luma(softMax - softMin);
                    float adapt = clamp(1.0 - localContrast * 0.85, 0.32, 1.0);
                    float noiseGate = smoothstep(0.006, 0.028, localContrast);
                    vec3 sharp = c + (c - blur) * (uSharpness * adapt * noiseGate);

                    result = clamp(clamp(sharp, softMin * 0.94, softMax * 1.06), 0.0, uClampMax);
                }

                // High-visibility vertical white core + cyan glow line on top of split edge
                if (uSplitEnabled > 0.5) {
                    float dist = abs(uv.x - uSplitPos);
                    if (dist < uTexelSize.x * 2.2) {
                        result = vec3(1.0, 1.0, 1.0);
                    } else if (dist < uTexelSize.x * 4.8) {
                        result = mix(result, vec3(0.18, 0.82, 1.0), 0.82);
                    }
                }

                gl_FragColor = vec4(result, 1.0);
            }
        """
    }
}

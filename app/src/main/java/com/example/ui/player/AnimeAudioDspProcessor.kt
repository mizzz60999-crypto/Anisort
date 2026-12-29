package com.example.ui.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class AudioModePreset(val label: String, val privacyDesc: String, val spatialDesc: String) {
    BALANCED("Balanced", "Trim bass & focus voices forward", "Subtle wide stereo stage"),
    STRONG("Theater", "Tight mono voice focus & deep bass cut", "Full 360° room depth & air"),
    EXTREME("Max", "Ultra-quiet room leak with crisp dialogue", "Ultra-wide binaural Haas 360°")
}

/**
 * Lightweight real-time PCM DSP AudioProcessor plugged directly into ExoPlayer's AudioSink.
 * Runs in pure float math over 16-bit PCM buffers so Privacy Switch and 360° Spatial Sound
 * produce a genuine, noticeable acoustic difference on every Android device (even when vendor
 * Equalizer / Virtualizer effects are weak or ignored).
 */
@UnstableApi
class AnimeAudioDspProcessor : BaseAudioProcessor() {

    @Volatile var privacyEnabled: Boolean = false
    @Volatile var spatialEnabled: Boolean = false
    @Volatile var preset: AudioModePreset = AudioModePreset.STRONG
    @Volatile var activeEarbudProfile: EarbudProfile = EarbudProfile.STANDARD

    private var sampleRate: Int = 48_000
    private var channelCount: Int = 2

    // Biquad high-pass filter state (per channel L/R) for Privacy bass cut
    private var hpX1L = 0f; private var hpX2L = 0f; private var hpY1L = 0f; private var hpY2L = 0f
    private var hpX1R = 0f; private var hpX2R = 0f; private var hpY1R = 0f; private var hpY2R = 0f

    // Biquad peaking EQ state (per channel L/R) for Privacy vocal presence
    private var pkX1L = 0f; private var pkX2L = 0f; private var pkY1L = 0f; private var pkY2L = 0f
    private var pkX1R = 0f; private var pkX2R = 0f; private var pkY1R = 0f; private var pkY2R = 0f

    // 3-band Biquad EQ state (per channel L/R) for Earbud acoustic compensation
    private var ebLoX1L = 0f; private var ebLoX2L = 0f; private var ebLoY1L = 0f; private var ebLoY2L = 0f
    private var ebLoX1R = 0f; private var ebLoX2R = 0f; private var ebLoY1R = 0f; private var ebLoY2R = 0f
    private var ebMdX1L = 0f; private var ebMdX2L = 0f; private var ebMdY1L = 0f; private var ebMdY2L = 0f
    private var ebMdX1R = 0f; private var ebMdX2R = 0f; private var ebMdY1R = 0f; private var ebMdY2R = 0f
    private var ebHiX1L = 0f; private var ebHiX2L = 0f; private var ebHiY1L = 0f; private var ebHiY2L = 0f
    private var ebHiX1R = 0f; private var ebHiX2R = 0f; private var ebHiY1R = 0f; private var ebHiY2R = 0f

    // Haas precedence micro-delay circular buffers for 360° Spatial Sound
    private var delayL = FloatArray(1)
    private var delayR = FloatArray(1)
    private var delayWriteIdx = 0
    private var lpCrossL = 0f
    private var lpCrossR = 0f

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount < 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        channelCount = inputAudioFormat.channelCount
        val maxDelaySamples = (sampleRate * 0.035f).toInt().coerceAtLeast(64)
        delayL = FloatArray(maxDelaySamples)
        delayR = FloatArray(maxDelaySamples)
        resetFilters()
        return inputAudioFormat
    }

    override fun onFlush() {
        resetFilters()
    }

    override fun onReset() {
        resetFilters()
    }

    private fun resetFilters() {
        hpX1L = 0f; hpX2L = 0f; hpY1L = 0f; hpY2L = 0f
        hpX1R = 0f; hpX2R = 0f; hpY1R = 0f; hpY2R = 0f
        pkX1L = 0f; pkX2L = 0f; pkY1L = 0f; pkY2L = 0f
        pkX1R = 0f; pkX2R = 0f; pkY1R = 0f; pkY2R = 0f
        ebLoX1L = 0f; ebLoX2L = 0f; ebLoY1L = 0f; ebLoY2L = 0f
        ebLoX1R = 0f; ebLoX2R = 0f; ebLoY1R = 0f; ebLoY2R = 0f
        ebMdX1L = 0f; ebMdX2L = 0f; ebMdY1L = 0f; ebMdY2L = 0f
        ebMdX1R = 0f; ebMdX2R = 0f; ebMdY1R = 0f; ebMdY2R = 0f
        ebHiX1L = 0f; ebHiX2L = 0f; ebHiY1L = 0f; ebHiY2L = 0f
        ebHiX1R = 0f; ebHiX2R = 0f; ebHiY1R = 0f; ebHiY2R = 0f
        delayL.fill(0f)
        delayR.fill(0f)
        delayWriteIdx = 0
        lpCrossL = 0f
        lpCrossR = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outBuffer = replaceOutputBuffer(remaining)
        val privacy = privacyEnabled
        val spatial = spatialEnabled && !privacy
        val activePreset = preset
        val earbud = if (activeEarbudProfile.hasEqAdjustment) activeEarbudProfile else null

        if (!privacy && !spatial && earbud == null) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        outBuffer.order(ByteOrder.LITTLE_ENDIAN)

        if (channelCount == 2) {
            processStereo(inputBuffer, outBuffer, privacy, spatial, activePreset, earbud)
        } else {
            processOtherChannels(inputBuffer, outBuffer, privacy, activePreset, earbud)
        }
        outBuffer.flip()
    }

    private fun processStereo(
        input: ByteBuffer,
        output: ByteBuffer,
        privacy: Boolean,
        spatial: Boolean,
        activePreset: AudioModePreset,
        earbud: EarbudProfile?
    ) {
        val sr = sampleRate.toFloat()

        // Privacy coefficients
        val hpFreq = when (activePreset) {
            AudioModePreset.BALANCED -> 170f
            AudioModePreset.STRONG -> 240f
            AudioModePreset.EXTREME -> 320f
        }
        val hp = if (privacy) computeHighPass(hpFreq, sr, 0.707f) else null
        val vocalGainDb = when (activePreset) {
            AudioModePreset.BALANCED -> 3.0f
            AudioModePreset.STRONG -> 4.6f
            AudioModePreset.EXTREME -> 6.0f
        }
        val pk = if (privacy) computePeak(2100f, sr, 1.05f, vocalGainDb) else null
        val sideCollapse = when (activePreset) {
            AudioModePreset.BALANCED -> 0.35f
            AudioModePreset.STRONG -> 0.16f
            AudioModePreset.EXTREME -> 0.04f
        }

        // 360° Spatial coefficients
        val sideBoost = when (activePreset) {
            AudioModePreset.BALANCED -> 1.42f
            AudioModePreset.STRONG -> 1.72f
            AudioModePreset.EXTREME -> 2.02f
        }
        val haasMs = when (activePreset) {
            AudioModePreset.BALANCED -> 10f
            AudioModePreset.STRONG -> 16f
            AudioModePreset.EXTREME -> 22f
        }
        val haasMix = when (activePreset) {
            AudioModePreset.BALANCED -> 0.14f
            AudioModePreset.STRONG -> 0.22f
            AudioModePreset.EXTREME -> 0.30f
        }
        // Earbud 3-band EQ coefficients (skip positive bass lift while Privacy mode is active)
        val ebLo = earbud?.let { eb ->
            val db = if (privacy && eb.lowShelfDb > 0f) 0f else eb.lowShelfDb
            if (db != 0f) computeLowShelf(eb.lowShelfHz, sr, db) else null
        }
        val ebMd = earbud?.let { eb ->
            if (eb.midPeakDb != 0f) computePeak(eb.midPeakHz, sr, eb.midPeakQ, eb.midPeakDb) else null
        }
        val ebHi = earbud?.let { eb ->
            if (eb.highShelfDb != 0f) computeHighShelf(eb.highShelfHz, sr, eb.highShelfDb) else null
        }

        val bufLen = delayL.size
        val delaySamples = (sr * haasMs / 1000f).toInt().coerceIn(1, bufLen - 1)
        val crossLpAlpha = 0.22f

        while (input.remaining() >= 4) {
            var l = input.short / 32768f
            var r = input.short / 32768f

            // Apply earbud acoustic tuning first so Privacy/Spatial stack cleanly on balanced tone
            if (ebLo != null) {
                val yL = ebLo.b0 * l + ebLo.b1 * ebLoX1L + ebLo.b2 * ebLoX2L - ebLo.a1 * ebLoY1L - ebLo.a2 * ebLoY2L
                ebLoX2L = ebLoX1L; ebLoX1L = l; ebLoY2L = ebLoY1L; ebLoY1L = yL; l = yL
                val yR = ebLo.b0 * r + ebLo.b1 * ebLoX1R + ebLo.b2 * ebLoX2R - ebLo.a1 * ebLoY1R - ebLo.a2 * ebLoY2R
                ebLoX2R = ebLoX1R; ebLoX1R = r; ebLoY2R = ebLoY1R; ebLoY1R = yR; r = yR
            }
            if (ebMd != null) {
                val yL = ebMd.b0 * l + ebMd.b1 * ebMdX1L + ebMd.b2 * ebMdX2L - ebMd.a1 * ebMdY1L - ebMd.a2 * ebMdY2L
                ebMdX2L = ebMdX1L; ebMdX1L = l; ebMdY2L = ebMdY1L; ebMdY1L = yL; l = yL
                val yR = ebMd.b0 * r + ebMd.b1 * ebMdX1R + ebMd.b2 * ebMdX2R - ebMd.a1 * ebMdY1R - ebMd.a2 * ebMdY2R
                ebMdX2R = ebMdX1R; ebMdX1R = r; ebMdY2R = ebMdY1R; ebMdY1R = yR; r = yR
            }
            if (ebHi != null) {
                val yL = ebHi.b0 * l + ebHi.b1 * ebHiX1L + ebHi.b2 * ebHiX2L - ebHi.a1 * ebHiY1L - ebHi.a2 * ebHiY2L
                ebHiX2L = ebHiX1L; ebHiX1L = l; ebHiY2L = ebHiY1L; ebHiY1L = yL; l = yL
                val yR = ebHi.b0 * r + ebHi.b1 * ebHiX1R + ebHi.b2 * ebHiX2R - ebHi.a1 * ebHiY1R - ebHi.a2 * ebHiY2R
                ebHiX2R = ebHiX1R; ebHiX1R = r; ebHiY2R = ebHiY1R; ebHiY1R = yR; r = yR
            }

            if (privacy && hp != null && pk != null) {
                // Narrow stereo image toward forward center
                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f * sideCollapse
                l = mid + side
                r = mid - side

                // Biquad high-pass removes booming sub-bass room leakage
                val hL = hp.b0 * l + hp.b1 * hpX1L + hp.b2 * hpX2L - hp.a1 * hpY1L - hp.a2 * hpY2L
                hpX2L = hpX1L; hpX1L = l; hpY2L = hpY1L; hpY1L = hL
                l = hL

                val hR = hp.b0 * r + hp.b1 * hpX1R + hp.b2 * hpX2R - hp.a1 * hpY1R - hp.a2 * hpY2R
                hpX2R = hpX1R; hpX1R = r; hpY2R = hpY1R; hpY1R = hR
                r = hR

                // Vocal presence peaking EQ keeps dialogue clear even at lower volume
                val pL = pk.b0 * l + pk.b1 * pkX1L + pk.b2 * pkX2L - pk.a1 * pkY1L - pk.a2 * pkY2L
                pkX2L = pkX1L; pkX1L = l; pkY2L = pkY1L; pkY1L = pL
                l = pL

                val pR = pk.b0 * r + pk.b1 * pkX1R + pk.b2 * pkX2R - pk.a1 * pkY1R - pk.a2 * pkY2R
                pkX2R = pkX1R; pkX1R = r; pkY2R = pkY1R; pkY1R = pR
                r = pR
            } else if (spatial) {
                // Mid/Side widening creates broad panoramic stage
                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f * sideBoost
                val wideL = mid + side
                val wideR = mid - side

                // Haas precedence micro-delay with gentle low-pass crossfeed reflection
                val readIdx = (delayWriteIdx - delaySamples + bufLen) % bufLen
                val delayedR = delayR[readIdx]
                val delayedL = delayL[readIdx]

                lpCrossL += crossLpAlpha * (delayedR - lpCrossL)
                lpCrossR += crossLpAlpha * (delayedL - lpCrossR)

                delayL[delayWriteIdx] = wideL
                delayR[delayWriteIdx] = wideR
                delayWriteIdx = (delayWriteIdx + 1) % bufLen

                // Blend direct widened signal with subtle opposite-phase room reflection
                l = wideL + lpCrossL * haasMix - lpCrossR * (haasMix * 0.35f)
                r = wideR + lpCrossR * haasMix - lpCrossL * (haasMix * 0.35f)
            }

            output.putShort(softLimitToShort(l))
            output.putShort(softLimitToShort(r))
        }
    }

    private fun processOtherChannels(
        input: ByteBuffer,
        output: ByteBuffer,
        privacy: Boolean,
        activePreset: AudioModePreset,
        earbud: EarbudProfile?
    ) {
        if (!privacy && earbud == null) {
            output.put(input)
            return
        }
        val sr = sampleRate.toFloat()
        val hpFreq = when (activePreset) {
            AudioModePreset.BALANCED -> 170f
            AudioModePreset.STRONG -> 240f
            AudioModePreset.EXTREME -> 320f
        }
        val hp = if (privacy) computeHighPass(hpFreq, sr, 0.707f) else null
        val ebMd = earbud?.let { eb ->
            if (eb.midPeakDb != 0f) computePeak(eb.midPeakHz, sr, eb.midPeakQ, eb.midPeakDb) else null
        }
        while (input.remaining() >= 2) {
            var s = input.short / 32768f
            if (ebMd != null) {
                val y = ebMd.b0 * s + ebMd.b1 * ebMdX1L + ebMd.b2 * ebMdX2L - ebMd.a1 * ebMdY1L - ebMd.a2 * ebMdY2L
                ebMdX2L = ebMdX1L; ebMdX1L = s; ebMdY2L = ebMdY1L; ebMdY1L = y; s = y
            }
            if (hp != null) {
                val h = hp.b0 * s + hp.b1 * hpX1L + hp.b2 * hpX2L - hp.a1 * hpY1L - hp.a2 * hpY2L
                hpX2L = hpX1L; hpX1L = s; hpY2L = hpY1L; hpY1L = h; s = h
            }
            output.putShort(softLimitToShort(s))
        }
    }

    companion object {
        private data class Biquad(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float)

        private fun computeHighPass(freqHz: Float, sampleRate: Float, q: Float): Biquad {
            val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
            val sinW = sin(omega.toDouble()).toFloat()
            val cosW = cos(omega.toDouble()).toFloat()
            val alpha = sinW / (2f * q)
            val a0 = 1f + alpha
            return Biquad(
                b0 = ((1f + cosW) / 2f) / a0,
                b1 = (-(1f + cosW)) / a0,
                b2 = ((1f + cosW) / 2f) / a0,
                a1 = (-2f * cosW) / a0,
                a2 = (1f - alpha) / a0
            )
        }

        private fun computePeak(freqHz: Float, sampleRate: Float, q: Float, gainDb: Float): Biquad {
            val a = 10.0.pow((gainDb / 40.0)).toFloat()
            val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
            val sinW = sin(omega.toDouble()).toFloat()
            val cosW = cos(omega.toDouble()).toFloat()
            val alpha = sinW / (2f * q)
            val a0 = 1f + alpha / a
            return Biquad(
                b0 = (1f + alpha * a) / a0,
                b1 = (-2f * cosW) / a0,
                b2 = (1f - alpha * a) / a0,
                a1 = (-2f * cosW) / a0,
                a2 = (1f - alpha / a) / a0
            )
        }

        private fun computeLowShelf(freqHz: Float, sampleRate: Float, gainDb: Float): Biquad {
            val a = 10.0.pow((gainDb / 40.0)).toFloat()
            val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
            val sinW = sin(omega.toDouble()).toFloat()
            val cosW = cos(omega.toDouble()).toFloat()
            val alpha = sinW / 2f * sqrt(2f) // Butterworth shelf slope S=1
            val twoSqrtAAlpha = 2f * sqrt(a) * alpha
            val a0 = (a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha
            return Biquad(
                b0 = (a * ((a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha)) / a0,
                b1 = (2f * a * ((a - 1f) - (a + 1f) * cosW)) / a0,
                b2 = (a * ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha)) / a0,
                a1 = (-2f * ((a - 1f) + (a + 1f) * cosW)) / a0,
                a2 = ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha) / a0
            )
        }

        private fun computeHighShelf(freqHz: Float, sampleRate: Float, gainDb: Float): Biquad {
            val a = 10.0.pow((gainDb / 40.0)).toFloat()
            val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
            val sinW = sin(omega.toDouble()).toFloat()
            val cosW = cos(omega.toDouble()).toFloat()
            val alpha = sinW / 2f * sqrt(2f)
            val twoSqrtAAlpha = 2f * sqrt(a) * alpha
            val a0 = (a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha
            return Biquad(
                b0 = (a * ((a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha)) / a0,
                b1 = (-2f * a * ((a - 1f) + (a + 1f) * cosW)) / a0,
                b2 = (a * ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha)) / a0,
                a1 = (2f * ((a - 1f) - (a + 1f) * cosW)) / a0,
                a2 = ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha) / a0
            )
        }

        fun softLimitToShort(sample: Float): Short {
            val limited = if (sample > 0.92f || sample < -0.92f) {
                tanh(sample.toDouble()).toFloat()
            } else {
                sample
            }
            return (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }

        /** Quick helper used by unit tests to confirm energy calculation for DSP verification. */
        fun rms(samples: ShortArray): Double {
            if (samples.isEmpty()) return 0.0
            var sum = 0.0
            for (s in samples) {
                val n = s / 32768.0
                sum += n * n
            }
            return sqrt(sum / samples.size)
        }
    }
}

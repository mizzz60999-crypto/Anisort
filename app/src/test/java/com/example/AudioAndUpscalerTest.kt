package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.ui.player.AnimeAudioDspProcessor
import com.example.ui.player.AnimeUpscaleEffect
import com.example.ui.player.AnimeUpscaleMode
import com.example.ui.player.AudioModePreset
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class AudioAndUpscalerTest {

    private fun buildStereoPcmBuffer(
        sampleRate: Int,
        frames: Int,
        leftFn: (Double) -> Double,
        rightFn: (Double) -> Double
    ): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate.toDouble()
            val l = (leftFn(t).coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            val r = (rightFn(t).coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            buf.putShort(l)
            buf.putShort(r)
        }
        buf.flip()
        return buf
    }

    private fun readStereoShorts(buf: ByteBuffer): Pair<ShortArray, ShortArray> {
        val order = buf.order(ByteOrder.LITTLE_ENDIAN)
        val frames = order.remaining() / 4
        val left = ShortArray(frames)
        val right = ShortArray(frames)
        for (i in 0 until frames) {
            left[i] = order.short
            right[i] = order.short
        }
        return left to right
    }

    private fun sideRms(left: ShortArray, right: ShortArray): Double {
        val side = ShortArray(left.size) { idx ->
            ((left[idx].toInt() - right[idx].toInt()) / 2).toShort()
        }
        return AnimeAudioDspProcessor.rms(side)
    }

    @Test
    fun privacyMode_cutsLowBassAndCollapsesStereoSide() {
        val sr = 48_000
        val frames = 4_800
        val processor = AnimeAudioDspProcessor().apply {
            privacyEnabled = true
            spatialEnabled = false
            preset = AudioModePreset.EXTREME
        }
        val fmt = AudioProcessor.AudioFormat(sr, 2, C.ENCODING_PCM_16BIT)
        val outFmt = processor.configure(fmt)
        assertEquals(fmt, outFmt)
        processor.flush()

        val input = buildStereoPcmBuffer(
            sampleRate = sr,
            frames = frames,
            leftFn = { t -> 0.6 * sin(2.0 * PI * 75.0 * t) + 0.25 * sin(2.0 * PI * 1200.0 * t) },
            rightFn = { t -> 0.6 * sin(2.0 * PI * 75.0 * t) - 0.25 * sin(2.0 * PI * 1200.0 * t) }
        )
        val inCopy = input.duplicate()
        val (inL, inR) = readStereoShorts(inCopy)
        val inSideRms = sideRms(inL, inR)

        processor.queueInput(input)
        val out = processor.output
        val (outL, outR) = readStereoShorts(out)
        val outSideRms = sideRms(outL, outR)

        assertTrue("Expected Privacy mode to collapse stereo side energy (in=$inSideRms, out=$outSideRms)", outSideRms < inSideRms * 0.25)

        // Check pure 75 Hz sub-bass attenuation
        processor.flush()
        val bassIn = buildStereoPcmBuffer(
            sampleRate = sr,
            frames = frames,
            leftFn = { t -> 0.55 * sin(2.0 * PI * 75.0 * t) },
            rightFn = { t -> 0.55 * sin(2.0 * PI * 75.0 * t) }
        )
        val bassInRms = AnimeAudioDspProcessor.rms(readStereoShorts(bassIn.duplicate()).first)
        processor.queueInput(bassIn)
        val bassOut = readStereoShorts(processor.output).first
        // Skip initial transient window
        val steadyOut = bassOut.copyOfRange(1200, bassOut.size)
        val bassOutRms = AnimeAudioDspProcessor.rms(steadyOut)
        assertTrue("Expected strong 75Hz bass cut in Privacy mode (in=$bassInRms, out=$bassOutRms)", bassOutRms < bassInRms * 0.35)
    }

    @Test
    fun spatialMode_widensStereoSideWithoutOverflow() {
        val sr = 48_000
        val frames = 4_800
        val processor = AnimeAudioDspProcessor().apply {
            privacyEnabled = false
            spatialEnabled = true
            preset = AudioModePreset.STRONG
        }
        processor.configure(AudioProcessor.AudioFormat(sr, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        val input = buildStereoPcmBuffer(
            sampleRate = sr,
            frames = frames,
            leftFn = { t -> 0.35 * sin(2.0 * PI * 440.0 * t) + 0.15 * sin(2.0 * PI * 900.0 * t) },
            rightFn = { t -> 0.35 * sin(2.0 * PI * 440.0 * t) - 0.15 * sin(2.0 * PI * 900.0 * t) }
        )
        val (inL, inR) = readStereoShorts(input.duplicate())
        val inSideRms = sideRms(inL, inR)

        processor.queueInput(input)
        val (outL, outR) = readStereoShorts(processor.output)
        val outSideRms = sideRms(outL, outR)

        assertTrue("Expected Spatial 360 mode to widen stereo side (in=$inSideRms, out=$outSideRms)", outSideRms > inSideRms * 1.35)
        assertTrue("Expected no NaN/wraparound spikes", outL.all { abs(it.toInt()) <= 32767 } && outR.all { abs(it.toInt()) <= 32767 })
    }

    @Test
    fun bypassMode_preservesInputSamplesExactly() {
        val processor = AnimeAudioDspProcessor().apply {
            privacyEnabled = false
            spatialEnabled = false
        }
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        val input = buildStereoPcmBuffer(
            sampleRate = 48_000,
            frames = 256,
            leftFn = { t -> 0.4 * sin(2.0 * PI * 440.0 * t) },
            rightFn = { t -> 0.3 * sin(2.0 * PI * 880.0 * t) }
        )
        val (inL, inR) = readStereoShorts(input.duplicate())
        processor.queueInput(input)
        val (outL, outR) = readStereoShorts(processor.output)

        assertTrue(inL.contentEquals(outL))
        assertTrue(inR.contentEquals(outR))
    }

    @Test
    fun softLimitToShort_clampsExtremeValuesGracefully() {
        val high = AnimeAudioDspProcessor.softLimitToShort(8.5f)
        val low = AnimeAudioDspProcessor.softLimitToShort(-8.5f)
        val zero = AnimeAudioDspProcessor.softLimitToShort(0f)

        assertTrue(high in 32000..32767)
        assertTrue(low in -32768..-32000)
        assertEquals(0.toShort(), zero)
    }

    @Test
    fun upscaleEffect_reportsNoOpOnlyForOffMode() {
        assertTrue(AnimeUpscaleEffect(AnimeUpscaleMode.OFF).isNoOp(1280, 720))
        assertFalse(AnimeUpscaleEffect(AnimeUpscaleMode.CRISP).isNoOp(1280, 720))
        assertFalse(AnimeUpscaleEffect(AnimeUpscaleMode.ANIME_HD).isNoOp(1280, 720))
        assertFalse(AnimeUpscaleEffect(AnimeUpscaleMode.ULTRA).isNoOp(1280, 720))

        assertTrue(AnimeUpscaleMode.OFF.sharpness < AnimeUpscaleMode.CRISP.sharpness)
        assertTrue(AnimeUpscaleMode.CRISP.sharpness < AnimeUpscaleMode.ANIME_HD.sharpness)
        assertTrue(AnimeUpscaleMode.ANIME_HD.sharpness < AnimeUpscaleMode.ULTRA.sharpness)
    }
}

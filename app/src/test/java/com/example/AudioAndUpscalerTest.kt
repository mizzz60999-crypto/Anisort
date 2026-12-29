package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.ui.player.AnimeAudioDspProcessor
import com.example.ui.player.AnimeUpscaleEffect
import com.example.ui.player.AnimeUpscaleMode
import com.example.ui.player.AudioModePreset
import com.example.ui.player.EarbudProfile
import com.example.ui.player.UpscaleRuntimeState
import com.example.ui.player.buildUpscaleEffects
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

    @Test
    fun upscaleEffects_chainMatchesExpectedPassCounts() {
        assertEquals(0, buildUpscaleEffects(AnimeUpscaleMode.OFF).size)
        assertEquals(2, buildUpscaleEffects(AnimeUpscaleMode.CRISP).size)
        assertEquals(3, buildUpscaleEffects(AnimeUpscaleMode.ANIME_HD).size)
        assertEquals(3, buildUpscaleEffects(AnimeUpscaleMode.ULTRA).size)
        assertEquals(3, buildUpscaleEffects(AnimeUpscaleMode.ULTRA, splitCompare = true).size)

        assertEquals(0, AnimeUpscaleMode.OFF.passCount)
        assertEquals(2, AnimeUpscaleMode.CRISP.passCount)
        assertEquals(3, AnimeUpscaleMode.ANIME_HD.passCount)
        assertEquals(3, AnimeUpscaleMode.ULTRA.passCount)
    }

    @Test
    fun computeTargetSize_upscales480pAnd720pWithEvenAspectAndNeverDownscales4k() {
        // OFF keeps original resolution
        val off480 = AnimeUpscaleEffect.computeTargetSize(854, 480, AnimeUpscaleMode.OFF)
        assertEquals(854, off480.width)
        assertEquals(480, off480.height)

        // CRISP 480p -> 1.25x even resolution
        val crisp480 = AnimeUpscaleEffect.computeTargetSize(854, 480, AnimeUpscaleMode.CRISP)
        assertEquals(1068, crisp480.width)
        assertEquals(600, crisp480.height)
        assertTrue(crisp480.width % 2 == 0 && crisp480.height % 2 == 0)

        // ANIME_HD 480p -> 2.0x (1708x960)
        val hd480 = AnimeUpscaleEffect.computeTargetSize(854, 480, AnimeUpscaleMode.ANIME_HD)
        assertEquals(1708, hd480.width)
        assertEquals(960, hd480.height)

        // ANIME_HD 720p -> capped cleanly at 1920x1080
        val hd720 = AnimeUpscaleEffect.computeTargetSize(1280, 720, AnimeUpscaleMode.ANIME_HD)
        assertEquals(1920, hd720.width)
        assertEquals(1080, hd720.height)

        // ULTRA 720p -> full 2.0x 1440p (2560x1440)
        val ultra720 = AnimeUpscaleEffect.computeTargetSize(1280, 720, AnimeUpscaleMode.ULTRA)
        assertEquals(2560, ultra720.width)
        assertEquals(1440, ultra720.height)

        // Never downscales 4K input
        val ultra4k = AnimeUpscaleEffect.computeTargetSize(3840, 2160, AnimeUpscaleMode.ULTRA)
        assertEquals(3840, ultra4k.width)
        assertEquals(2160, ultra4k.height)

        // Portrait video respects longest edge cap & even dims
        val portrait = AnimeUpscaleEffect.computeTargetSize(480, 854, AnimeUpscaleMode.ANIME_HD)
        assertEquals(960, portrait.width)
        assertEquals(1708, portrait.height)
        assertTrue(portrait.width % 2 == 0 && portrait.height % 2 == 0)
    }

    @Test
    fun upscaleRuntimeState_updatesSplitCompareAndClampsPosition() {
        val state = UpscaleRuntimeState(splitCompare = false, splitPosition = 0.5f)
        assertFalse(state.splitCompare)
        assertEquals(0.5f, state.splitPosition, 0.0001f)

        state.splitCompare = true
        assertTrue(state.splitCompare)

        val effects = buildUpscaleEffects(AnimeUpscaleMode.ANIME_HD, state)
        assertEquals(3, effects.size)

        val lowState = UpscaleRuntimeState(splitCompare = true, splitPosition = -1f)
        assertEquals(0.10f, lowState.splitPosition, 0.0001f)

        val highState = UpscaleRuntimeState(splitCompare = true, splitPosition = 2f)
        assertEquals(0.90f, highState.splitPosition, 0.0001f)
    }

    @Test
    fun earbudProfile_matchesCommonMarketEarbudsAccurately() {
        assertEquals(EarbudProfile.ORAIMO_SPACEBUDS_LITE, EarbudProfile.matchDeviceName("oraimo SpaceBuds Lite"))
        assertEquals(EarbudProfile.ORAIMO_SPACEBUDS_LITE, EarbudProfile.matchDeviceName("ORAIMO OTW-323"))
        assertEquals(EarbudProfile.ORAIMO_FREEPODS, EarbudProfile.matchDeviceName("oraimo FreePods 4"))
        assertEquals(EarbudProfile.APPLE_AIRPODS, EarbudProfile.matchDeviceName("AirPods Pro"))
        assertEquals(EarbudProfile.SAMSUNG_GALAXY_BUDS, EarbudProfile.matchDeviceName("Galaxy Buds2 Pro"))
        assertEquals(EarbudProfile.REDMI_BUDS, EarbudProfile.matchDeviceName("Redmi Buds 5"))
        assertEquals(EarbudProfile.SOUNDCORE_ANKER, EarbudProfile.matchDeviceName("Soundcore R50i"))
        assertEquals(EarbudProfile.JBL_TUNE, EarbudProfile.matchDeviceName("JBL Tune 230NC"))
        assertEquals(EarbudProfile.SONY_WF, EarbudProfile.matchDeviceName("WF-1000XM5"))
        assertEquals(EarbudProfile.ONEPLUS_REALME_OPPO, EarbudProfile.matchDeviceName("OnePlus Nord Buds 2"))
        assertEquals(EarbudProfile.ONEPLUS_REALME_OPPO, EarbudProfile.matchDeviceName("realme Buds T300"))
        assertEquals(EarbudProfile.WIRED_GENERIC, EarbudProfile.matchDeviceName("", isWired = true))
        assertEquals(EarbudProfile.STANDARD, EarbudProfile.matchDeviceName("Unknown TV", isWired = false))
    }

    @Test
    fun earbudProfile_resolveActiveRespectsAutoAndOverride() {
        assertEquals(
            EarbudProfile.ORAIMO_SPACEBUDS_LITE,
            EarbudProfile.resolveActive(EarbudProfile.AUTO, EarbudProfile.ORAIMO_SPACEBUDS_LITE)
        )
        assertEquals(
            EarbudProfile.APPLE_AIRPODS,
            EarbudProfile.resolveActive(EarbudProfile.APPLE_AIRPODS, EarbudProfile.ORAIMO_SPACEBUDS_LITE)
        )
        assertEquals(
            EarbudProfile.STANDARD,
            EarbudProfile.resolveActive(EarbudProfile.AUTO, EarbudProfile.AUTO)
        )
    }

    @Test
    fun spaceBudsLiteEq_trimsBassAndBoostsVocalPresence() {
        val sr = 48_000
        val frames = 4_800
        val processor = AnimeAudioDspProcessor().apply {
            privacyEnabled = false
            spatialEnabled = false
            activeEarbudProfile = EarbudProfile.ORAIMO_SPACEBUDS_LITE
        }
        processor.configure(AudioProcessor.AudioFormat(sr, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        // Measure 60 Hz bass attenuation
        val bassIn = buildStereoPcmBuffer(
            sampleRate = sr,
            frames = frames,
            leftFn = { t -> 0.45 * sin(2.0 * PI * 60.0 * t) },
            rightFn = { t -> 0.45 * sin(2.0 * PI * 60.0 * t) }
        )
        val bassInRms = AnimeAudioDspProcessor.rms(readStereoShorts(bassIn.duplicate()).first)
        processor.queueInput(bassIn)
        val bassOut = readStereoShorts(processor.output).first
        val bassOutRms = AnimeAudioDspProcessor.rms(bassOut.copyOfRange(1200, bassOut.size))
        assertTrue("Expected SpaceBuds Lite profile to tighten 60Hz bass (in=$bassInRms, out=$bassOutRms)", bassOutRms < bassInRms * 0.90)

        // Measure 2.4 kHz vocal clarity boost
        processor.flush()
        val vocalIn = buildStereoPcmBuffer(
            sampleRate = sr,
            frames = frames,
            leftFn = { t -> 0.30 * sin(2.0 * PI * 2400.0 * t) },
            rightFn = { t -> 0.30 * sin(2.0 * PI * 2400.0 * t) }
        )
        val vocalInRms = AnimeAudioDspProcessor.rms(readStereoShorts(vocalIn.duplicate()).first)
        processor.queueInput(vocalIn)
        val vocalOut = readStereoShorts(processor.output).first
        val vocalOutRms = AnimeAudioDspProcessor.rms(vocalOut.copyOfRange(1200, vocalOut.size))
        assertTrue("Expected SpaceBuds Lite profile to boost 2.4kHz vocals (in=$vocalInRms, out=$vocalOutRms)", vocalOutRms > vocalInRms * 1.25)
    }
}

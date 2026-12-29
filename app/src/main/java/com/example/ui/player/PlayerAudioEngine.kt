package com.example.ui.player

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/**
 * Manages per-session audio effects for AnimePlayerScreen:
 * - Volume boost up to 200% via LoudnessEnhancer
 * - Privacy Focus Switch: trims booming sub-bass, clarifies vocal mids, disables surround widening
 *   so sound projects cleanly toward the listener with less room leakage.
 * - 360° Spatial Sound: enables Virtualizer widening and balanced spatial EQ
 *   (best experienced with headphones or stereo speakers).
 */
@OptIn(UnstableApi::class)
class PlayerAudioEngine(context: Context) {

    private var boundSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var bassBoost: BassBoost? = null

    val isSystemSpatializerAvailable: Boolean = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.spatializer?.isAvailable == true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    fun apply(
        sessionId: Int,
        boostPercent: Int,
        privacyFocus: Boolean,
        spatial3d: Boolean,
        preset: AudioModePreset = AudioModePreset.STRONG
    ) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        ensureAttached(sessionId)

        // 1. Volume boost (100%..200%)
        runCatching {
            val clamped = boostPercent.coerceIn(100, 200)
            loudnessEnhancer?.let { le ->
                if (clamped <= 100) {
                    le.enabled = false
                } else {
                    le.setTargetGain((clamped - 100) * 15)
                    le.enabled = true
                }
            }
        }

        // 2. Equalizer shaping for Privacy Focus vs 360° Spatial (stronger curve per preset)
        val strengthFactor = when (preset) {
            AudioModePreset.BALANCED -> 0.72f
            AudioModePreset.STRONG -> 0.90f
            AudioModePreset.EXTREME -> 1.0f
        }
        runCatching {
            val eq = equalizer ?: return@runCatching
            if (!privacyFocus && !spatial3d) {
                eq.enabled = false
                return@runCatching
            }
            val bands = eq.numberOfBands
            val range = eq.bandLevelRange
            if (bands <= 0 || range == null || range.size < 2) return@runCatching
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            for (i in 0 until bands) {
                val centerFreqHz = eq.getCenterFreq(i.toShort()) / 1000
                val targetMb = when {
                    privacyFocus -> when {
                        centerFreqHz < 190 -> (minMb * 0.92f * strengthFactor).toInt() // deep sub-bass cut
                        centerFreqHz < 420 -> (minMb * 0.52f * strengthFactor).toInt()
                        centerFreqHz in 800..3800 -> (maxMb * 0.62f * strengthFactor).toInt() // crisp forward dialogue
                        else -> (minMb * 0.25f * strengthFactor).toInt()
                    }
                    spatial3d -> when {
                        centerFreqHz < 110 -> (maxMb * 0.36f * strengthFactor).toInt() // warm cinematic body
                        centerFreqHz in 260..1400 -> (minMb * 0.12f * strengthFactor).toInt() // light scoop for depth
                        centerFreqHz >= 3800 -> (maxMb * 0.48f * strengthFactor).toInt() // airy 360° shimmer
                        else -> (maxMb * 0.22f * strengthFactor).toInt()
                    }
                    else -> 0
                }.coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(i.toShort(), targetMb)
            }
            eq.enabled = true
        }

        // 3. BassBoost (strictly off in Privacy Focus, scaled warmth in 360° Spatial)
        runCatching {
            bassBoost?.let { bb ->
                when {
                    privacyFocus -> {
                        if (bb.strengthSupported) bb.setStrength(0)
                        bb.enabled = false
                    }
                    spatial3d && bb.strengthSupported -> {
                        val bbStrength = (420f * strengthFactor).toInt().coerceIn(0, 1000).toShort()
                        bb.setStrength(bbStrength)
                        bb.enabled = true
                    }
                    else -> {
                        bb.enabled = false
                    }
                }
            }
        }

        // 4. Virtualizer for 360° spatial sound stage
        runCatching {
            virtualizer?.let { virt ->
                if (spatial3d && !privacyFocus) {
                    if (virt.strengthSupported) {
                        val virtStrength = when (preset) {
                            AudioModePreset.BALANCED -> 720
                            AudioModePreset.STRONG -> 920
                            AudioModePreset.EXTREME -> 1000
                        }.toShort()
                        virt.setStrength(virtStrength)
                    }
                    virt.enabled = true
                } else {
                    if (virt.strengthSupported) {
                        virt.setStrength(0)
                    }
                    virt.enabled = false
                }
            }
        }
    }

    private fun ensureAttached(sessionId: Int) {
        if (boundSessionId == sessionId) return
        release()
        boundSessionId = sessionId
        loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
    }

    fun release() {
        runCatching { loudnessEnhancer?.release() }
        runCatching { equalizer?.release() }
        runCatching { virtualizer?.release() }
        runCatching { bassBoost?.release() }
        loudnessEnhancer = null
        equalizer = null
        virtualizer = null
        bassBoost = null
        boundSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}

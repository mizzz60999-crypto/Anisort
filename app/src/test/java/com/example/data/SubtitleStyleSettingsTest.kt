package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SubtitleStyleSettingsTest {

    @Test
    fun roundTripJsonPreservesAllFields() {
        val original = SubtitleStyleSettings(
            respectEmbeddedStyles = true,
            fontSizeSp = 28f,
            fontFamily = SubtitleFontFamily.MONOSPACE,
            isBold = false,
            isItalic = true,
            allCaps = true,
            textColorArgb = 0xFFFFE042L,
            textOpacity = 0.85f,
            edgeStyle = SubtitleEdgeStyle.GLOW,
            outlineColorArgb = 0xFF288CFFL,
            outlineWidthDp = 4.0f,
            shadowBlurDp = 12f,
            shadowOffsetDp = 2.5f,
            bgColorArgb = 0xFF0E1D3BL,
            bgOpacity = 0.65f,
            bgCornerRadiusDp = 14f,
            bgPaddingHorizontalDp = 18f,
            bgPaddingVerticalDp = 9f,
            bottomPaddingPercent = 0.22f,
            horizontalMarginDp = 32f,
            letterSpacingSp = 1.2f,
            lineHeightMultiplier = 1.5f,
            alignment = SubtitleAlignment.LEFT,
            fadeAnimation = false,
            subtitleDelayMs = -1500L
        )

        val parsed = SubtitleStyleSettings.fromJson(original.toJson())
        assertEquals(original, parsed)
    }

    @Test
    fun clampedBoundsOutOfRangeValues() {
        val extreme = SubtitleStyleSettings(
            fontSizeSp = 200f,
            textOpacity = 0.05f,
            outlineWidthDp = 40f,
            bgOpacity = 5f,
            bottomPaddingPercent = 0.9f,
            subtitleDelayMs = 99_000L
        ).clamped()

        assertEquals(48f, extreme.fontSizeSp)
        assertEquals(0.3f, extreme.textOpacity)
        assertEquals(6f, extreme.outlineWidthDp)
        assertEquals(1f, extreme.bgOpacity)
        assertEquals(0.38f, extreme.bottomPaddingPercent)
        assertEquals(10_000L, extreme.subtitleDelayMs)
    }

    @Test
    fun invalidJsonFallsBackToDefaults() {
        val fallback = SubtitleStyleSettings.fromJson("{not valid json")
        assertEquals(SubtitleStyleSettings(), fallback)
        assertTrue(SubtitlePresets.all.size >= 5)
    }
}

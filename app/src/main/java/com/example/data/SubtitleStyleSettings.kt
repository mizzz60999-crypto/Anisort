package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import android.graphics.Typeface
import org.json.JSONObject

enum class SubtitleFontFamily(val label: String) {
    SANS_SERIF("Sans"),
    SERIF("Serif"),
    MONOSPACE("Mono"),
    CONDENSED("Condensed"),
    CURSIVE("Casual");

    fun toComposeFontFamily(): FontFamily = when (this) {
        SANS_SERIF -> FontFamily.SansSerif
        SERIF -> FontFamily.Serif
        MONOSPACE -> FontFamily.Monospace
        CONDENSED -> FontFamily.SansSerif
        CURSIVE -> FontFamily.Cursive
    }

    fun toTypeface(bold: Boolean, italic: Boolean): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val base = when (this) {
            SANS_SERIF -> Typeface.SANS_SERIF
            SERIF -> Typeface.SERIF
            MONOSPACE -> Typeface.MONOSPACE
            CONDENSED -> Typeface.create("sans-serif-condensed", style)
            CURSIVE -> Typeface.create("casual", style)
        }
        return if (this == CONDENSED || this == CURSIVE) base else Typeface.create(base, style)
    }
}

enum class SubtitleEdgeStyle(val label: String) {
    NONE("None"),
    OUTLINE("Outline"),
    DROP_SHADOW("Shadow"),
    GLOW("Glow"),
    RAISED("Raised"),
    DEPRESSED("Depressed")
}

enum class SubtitleAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class SubtitleStyleSettings(
    val respectEmbeddedStyles: Boolean = false,
    val fontSizeSp: Float = 22f,
    val fontFamily: SubtitleFontFamily = SubtitleFontFamily.SANS_SERIF,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val allCaps: Boolean = false,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val textOpacity: Float = 1.0f,
    val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
    val outlineColorArgb: Long = 0xFF000000L,
    val outlineWidthDp: Float = 2.5f,
    val shadowBlurDp: Float = 5f,
    val shadowOffsetDp: Float = 1.5f,
    val bgColorArgb: Long = 0xFF000000L,
    val bgOpacity: Float = 0.0f,
    val bgCornerRadiusDp: Float = 8f,
    val bgPaddingHorizontalDp: Float = 12f,
    val bgPaddingVerticalDp: Float = 5f,
    val bottomPaddingPercent: Float = 0.08f,
    val horizontalMarginDp: Float = 20f,
    val letterSpacingSp: Float = 0.0f,
    val lineHeightMultiplier: Float = 1.25f,
    val alignment: SubtitleAlignment = SubtitleAlignment.CENTER,
    val fadeAnimation: Boolean = true,
    val subtitleDelayMs: Long = 0L
) {
    fun clamped(): SubtitleStyleSettings = copy(
        fontSizeSp = fontSizeSp.coerceIn(12f, 48f),
        textOpacity = textOpacity.coerceIn(0.3f, 1.0f),
        outlineWidthDp = outlineWidthDp.coerceIn(0f, 6f),
        shadowBlurDp = shadowBlurDp.coerceIn(0f, 16f),
        shadowOffsetDp = shadowOffsetDp.coerceIn(0f, 6f),
        bgOpacity = bgOpacity.coerceIn(0f, 1.0f),
        bgCornerRadiusDp = bgCornerRadiusDp.coerceIn(0f, 24f),
        bgPaddingHorizontalDp = bgPaddingHorizontalDp.coerceIn(4f, 28f),
        bgPaddingVerticalDp = bgPaddingVerticalDp.coerceIn(2f, 18f),
        bottomPaddingPercent = bottomPaddingPercent.coerceIn(0f, 0.38f),
        horizontalMarginDp = horizontalMarginDp.coerceIn(0f, 48f),
        letterSpacingSp = letterSpacingSp.coerceIn(-1f, 4f),
        lineHeightMultiplier = lineHeightMultiplier.coerceIn(1.0f, 2.0f),
        subtitleDelayMs = subtitleDelayMs.coerceIn(-10_000L, 10_000L)
    )

    fun toJson(): String = JSONObject().apply {
        put("respectEmbeddedStyles", respectEmbeddedStyles)
        put("fontSizeSp", fontSizeSp.toDouble())
        put("fontFamily", fontFamily.name)
        put("isBold", isBold)
        put("isItalic", isItalic)
        put("allCaps", allCaps)
        put("textColorArgb", textColorArgb)
        put("textOpacity", textOpacity.toDouble())
        put("edgeStyle", edgeStyle.name)
        put("outlineColorArgb", outlineColorArgb)
        put("outlineWidthDp", outlineWidthDp.toDouble())
        put("shadowBlurDp", shadowBlurDp.toDouble())
        put("shadowOffsetDp", shadowOffsetDp.toDouble())
        put("bgColorArgb", bgColorArgb)
        put("bgOpacity", bgOpacity.toDouble())
        put("bgCornerRadiusDp", bgCornerRadiusDp.toDouble())
        put("bgPaddingHorizontalDp", bgPaddingHorizontalDp.toDouble())
        put("bgPaddingVerticalDp", bgPaddingVerticalDp.toDouble())
        put("bottomPaddingPercent", bottomPaddingPercent.toDouble())
        put("horizontalMarginDp", horizontalMarginDp.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("lineHeightMultiplier", lineHeightMultiplier.toDouble())
        put("alignment", alignment.name)
        put("fadeAnimation", fadeAnimation)
        put("subtitleDelayMs", subtitleDelayMs)
    }.toString()

    companion object {
        fun fromJson(raw: String?): SubtitleStyleSettings {
            if (raw.isNullOrBlank()) return SubtitleStyleSettings()
            return runCatching {
                val o = JSONObject(raw)
                SubtitleStyleSettings(
                    respectEmbeddedStyles = o.optBoolean("respectEmbeddedStyles", false),
                    fontSizeSp = o.optDouble("fontSizeSp", 22.0).toFloat(),
                    fontFamily = o.optString("fontFamily").let { name ->
                        runCatching { SubtitleFontFamily.valueOf(name) }.getOrDefault(SubtitleFontFamily.SANS_SERIF)
                    },
                    isBold = o.optBoolean("isBold", true),
                    isItalic = o.optBoolean("isItalic", false),
                    allCaps = o.optBoolean("allCaps", false),
                    textColorArgb = o.optLong("textColorArgb", 0xFFFFFFFFL),
                    textOpacity = o.optDouble("textOpacity", 1.0).toFloat(),
                    edgeStyle = o.optString("edgeStyle").let { name ->
                        runCatching { SubtitleEdgeStyle.valueOf(name) }.getOrDefault(SubtitleEdgeStyle.OUTLINE)
                    },
                    outlineColorArgb = o.optLong("outlineColorArgb", 0xFF000000L),
                    outlineWidthDp = o.optDouble("outlineWidthDp", 2.5).toFloat(),
                    shadowBlurDp = o.optDouble("shadowBlurDp", 5.0).toFloat(),
                    shadowOffsetDp = o.optDouble("shadowOffsetDp", 1.5).toFloat(),
                    bgColorArgb = o.optLong("bgColorArgb", 0xFF000000L),
                    bgOpacity = o.optDouble("bgOpacity", 0.0).toFloat(),
                    bgCornerRadiusDp = o.optDouble("bgCornerRadiusDp", 8.0).toFloat(),
                    bgPaddingHorizontalDp = o.optDouble("bgPaddingHorizontalDp", 12.0).toFloat(),
                    bgPaddingVerticalDp = o.optDouble("bgPaddingVerticalDp", 5.0).toFloat(),
                    bottomPaddingPercent = o.optDouble("bottomPaddingPercent", 0.08).toFloat(),
                    horizontalMarginDp = o.optDouble("horizontalMarginDp", 20.0).toFloat(),
                    letterSpacingSp = o.optDouble("letterSpacingSp", 0.0).toFloat(),
                    lineHeightMultiplier = o.optDouble("lineHeightMultiplier", 1.25).toFloat(),
                    alignment = o.optString("alignment").let { name ->
                        runCatching { SubtitleAlignment.valueOf(name) }.getOrDefault(SubtitleAlignment.CENTER)
                    },
                    fadeAnimation = o.optBoolean("fadeAnimation", true),
                    subtitleDelayMs = o.optLong("subtitleDelayMs", 0L)
                ).clamped()
            }.getOrDefault(SubtitleStyleSettings())
        }
    }
}

data class SubtitlePreset(
    val id: String,
    val name: String,
    val style: SubtitleStyleSettings
)

object SubtitlePresets {
    val all: List<SubtitlePreset> = listOf(
        SubtitlePreset(
            id = "classic_white",
            name = "Classic",
            style = SubtitleStyleSettings(
                fontSizeSp = 22f,
                fontFamily = SubtitleFontFamily.SANS_SERIF,
                isBold = true,
                textColorArgb = 0xFFFFFFFFL,
                edgeStyle = SubtitleEdgeStyle.OUTLINE,
                outlineColorArgb = 0xFF000000L,
                outlineWidthDp = 2.6f,
                bgOpacity = 0f
            )
        ),
        SubtitlePreset(
            id = "fansub_gold",
            name = "Fansub Gold",
            style = SubtitleStyleSettings(
                fontSizeSp = 23f,
                fontFamily = SubtitleFontFamily.CONDENSED,
                isBold = true,
                textColorArgb = 0xFFFFE042L,
                edgeStyle = SubtitleEdgeStyle.OUTLINE,
                outlineColorArgb = 0xFF000000L,
                outlineWidthDp = 3.2f,
                bgOpacity = 0f
            )
        ),
        SubtitlePreset(
            id = "cinema_box",
            name = "Cinema Box",
            style = SubtitleStyleSettings(
                fontSizeSp = 20f,
                fontFamily = SubtitleFontFamily.SANS_SERIF,
                isBold = false,
                textColorArgb = 0xFFF5F5F5L,
                edgeStyle = SubtitleEdgeStyle.NONE,
                bgColorArgb = 0xFF090B10L,
                bgOpacity = 0.72f,
                bgCornerRadiusDp = 10f,
                bgPaddingHorizontalDp = 14f,
                bgPaddingVerticalDp = 6f
            )
        ),
        SubtitlePreset(
            id = "minimal_shadow",
            name = "Soft Shadow",
            style = SubtitleStyleSettings(
                fontSizeSp = 21f,
                fontFamily = SubtitleFontFamily.SANS_SERIF,
                isBold = true,
                textColorArgb = 0xFFFAFAFAL,
                edgeStyle = SubtitleEdgeStyle.DROP_SHADOW,
                outlineColorArgb = 0xFF000000L,
                shadowBlurDp = 9f,
                shadowOffsetDp = 2.0f,
                bgOpacity = 0f
            )
        ),
        SubtitlePreset(
            id = "high_contrast",
            name = "High Contrast",
            style = SubtitleStyleSettings(
                fontSizeSp = 24f,
                fontFamily = SubtitleFontFamily.SANS_SERIF,
                isBold = true,
                textColorArgb = 0xFF00F0FFL,
                edgeStyle = SubtitleEdgeStyle.OUTLINE,
                outlineColorArgb = 0xFF000000L,
                outlineWidthDp = 2.5f,
                bgColorArgb = 0xFF000000L,
                bgOpacity = 0.88f,
                bgCornerRadiusDp = 4f
            )
        ),
        SubtitlePreset(
            id = "ice_neon",
            name = "Neon Glow",
            style = SubtitleStyleSettings(
                fontSizeSp = 22f,
                fontFamily = SubtitleFontFamily.SANS_SERIF,
                isBold = true,
                textColorArgb = 0xFFEAF7FFL,
                edgeStyle = SubtitleEdgeStyle.GLOW,
                outlineColorArgb = 0xFF288CFFL,
                shadowBlurDp = 12f,
                shadowOffsetDp = 0f,
                bgOpacity = 0f
            )
        )
    )
}

object SubtitleColorSwatches {
    val textColors: List<Long> = listOf(
        0xFFFFFFFFL, // Pure White
        0xFFFFF4D6L, // Warm Cream
        0xFFFFE042L, // Anime Gold
        0xFFFFB347L, // Amber
        0xFF5CE1E6L, // Cyan
        0xFF7CF5A6L, // Mint
        0xFFFF9EC4L, // Sakura Pink
        0xFFC9B6FFL, // Lavender
        0xFFFF7A7AL, // Coral Red
        0xFFD0D5DDL  // Soft Silver
    )

    val outlineColors: List<Long> = listOf(
        0xFF000000L, // Pure Black
        0xFF1E222BL, // Charcoal
        0xFF0A1D42L, // Deep Navy
        0xFF3E0A16L, // Dark Crimson
        0xFF288CFFL, // Electric Blue
        0xFF7B2CBFL, // Deep Violet
        0xFF0B3B2EL, // Forest
        0xFFFFFFFFL  // White
    )

    val bgColors: List<Long> = listOf(
        0xFF000000L, // Black
        0xFF0D1119L, // Obsidian
        0xFF1A1F2CL, // Slate
        0xFF0E1D3BL, // Midnight Blue
        0xFF251238L, // Deep Purple
        0xFF2D1E14L, // Espresso
        0xFFFFFFFFL  // White
    )
}

fun argbLongToComposeColor(argb: Long, opacity: Float = 1f): Color {
    val base = Color(argb.toInt())
    return base.copy(alpha = (base.alpha * opacity).coerceIn(0f, 1f))
}

fun argbLongToAndroidColor(argb: Long, opacity: Float = 1f): Int {
    val a = (opacity.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
    val rgb = argb.toInt() and 0x00FFFFFF
    return (a shl 24) or rgb
}

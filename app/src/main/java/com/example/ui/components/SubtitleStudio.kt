package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SubtitleAlignment
import com.example.data.SubtitleColorSwatches
import com.example.data.SubtitleEdgeStyle
import com.example.data.SubtitleFontFamily
import com.example.data.SubtitlePresets
import com.example.data.SubtitleStyleSettings
import com.example.data.argbLongToComposeColor
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalCustomizationConfig
import kotlin.math.roundToInt

@Composable
fun SubtitleCueBox(
    lines: List<String>,
    style: SubtitleStyleSettings,
    scaleFactor: Float = 1f,
    modifier: Modifier = Modifier
) {
    val cleanLines = remember(lines, style.allCaps) {
        lines.map { raw ->
            val trimmed = raw.trim()
            if (style.allCaps) trimmed.uppercase() else trimmed
        }.filter { it.isNotEmpty() }
    }
    if (cleanLines.isEmpty()) return

    val density = LocalDensity.current
    val textColor = argbLongToComposeColor(style.textColorArgb, style.textOpacity)
    val outlineColor = argbLongToComposeColor(style.outlineColorArgb, style.textOpacity)
    val bgColor = if (style.bgOpacity > 0.01f) {
        argbLongToComposeColor(style.bgColorArgb, style.bgOpacity)
    } else {
        Color.Transparent
    }

    val fontSize = (style.fontSizeSp * scaleFactor).sp
    val lineHeight = (style.fontSizeSp * style.lineHeightMultiplier * scaleFactor).sp
    val letterSpacing = (style.letterSpacingSp * scaleFactor).sp
    val fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Normal
    val fontStyle = if (style.isItalic) FontStyle.Italic else FontStyle.Normal
    val fontFamily = style.fontFamily.toComposeFontFamily()
    val textAlign = when (style.alignment) {
        SubtitleAlignment.LEFT -> TextAlign.Start
        SubtitleAlignment.CENTER -> TextAlign.Center
        SubtitleAlignment.RIGHT -> TextAlign.End
    }

    val outlinePx = with(density) { (style.outlineWidthDp * scaleFactor * 2f).dp.toPx() }
    val blurPx = with(density) { (style.shadowBlurDp * scaleFactor).dp.toPx() }
    val offsetPx = with(density) { (style.shadowOffsetDp * scaleFactor).dp.toPx() }

    val baseTextStyle = TextStyle(
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        fontWeight = fontWeight,
        fontStyle = fontStyle,
        fontFamily = fontFamily,
        textAlign = textAlign
    )

    val combinedText = remember(cleanLines) { cleanLines.joinToString("\n") }

    val boxModifier = if (style.bgOpacity > 0.01f) {
        modifier
            .background(
                color = bgColor,
                shape = RoundedCornerShape((style.bgCornerRadiusDp * scaleFactor).dp)
            )
            .padding(
                horizontal = (style.bgPaddingHorizontalDp * scaleFactor).dp,
                vertical = (style.bgPaddingVerticalDp * scaleFactor).dp
            )
    } else {
        modifier
    }

    Box(modifier = boxModifier) {
        when (style.edgeStyle) {
            SubtitleEdgeStyle.NONE -> {
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(color = textColor)
                )
            }

            SubtitleEdgeStyle.OUTLINE -> {
                if (outlinePx > 0.5f) {
                    Text(
                        text = combinedText,
                        style = baseTextStyle.copy(
                            color = outlineColor,
                            drawStyle = Stroke(
                                width = outlinePx,
                                join = StrokeJoin.Round,
                                cap = StrokeCap.Round
                            )
                        )
                    )
                }
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(color = textColor)
                )
            }

            SubtitleEdgeStyle.DROP_SHADOW -> {
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(
                        color = textColor,
                        shadow = Shadow(
                            color = outlineColor,
                            offset = Offset(offsetPx, offsetPx),
                            blurRadius = blurPx.coerceAtLeast(1f)
                        )
                    )
                )
            }

            SubtitleEdgeStyle.GLOW -> {
                val glowStrokePx = with(density) { (2.0f * scaleFactor).dp.toPx() }
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(
                        color = outlineColor.copy(alpha = (outlineColor.alpha * 0.85f).coerceIn(0f, 1f)),
                        drawStyle = Stroke(
                            width = glowStrokePx,
                            join = StrokeJoin.Round,
                            cap = StrokeCap.Round
                        ),
                        shadow = Shadow(
                            color = outlineColor,
                            offset = Offset.Zero,
                            blurRadius = blurPx.coerceAtLeast(6f)
                        )
                    )
                )
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(
                        color = textColor,
                        shadow = Shadow(
                            color = outlineColor.copy(alpha = 0.7f),
                            offset = Offset.Zero,
                            blurRadius = (blurPx * 0.6f).coerceAtLeast(3f)
                        )
                    )
                )
            }

            SubtitleEdgeStyle.RAISED -> {
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(
                        color = textColor,
                        shadow = Shadow(
                            color = outlineColor,
                            offset = Offset(offsetPx.coerceAtLeast(2f), offsetPx.coerceAtLeast(2f)),
                            blurRadius = 1.5f
                        )
                    )
                )
            }

            SubtitleEdgeStyle.DEPRESSED -> {
                val d = offsetPx.coerceAtLeast(2f)
                Text(
                    text = combinedText,
                    style = baseTextStyle.copy(
                        color = textColor,
                        shadow = Shadow(
                            color = outlineColor,
                            offset = Offset(-d, -d),
                            blurRadius = 1.5f
                        )
                    )
                )
            }
        }
    }
}

@Composable
fun SubtitleOverlay(
    cueLines: List<String>,
    style: SubtitleStyleSettings,
    modifier: Modifier = Modifier
) {
    val alignment = when (style.alignment) {
        SubtitleAlignment.LEFT -> Alignment.BottomStart
        SubtitleAlignment.CENTER -> Alignment.BottomCenter
        SubtitleAlignment.RIGHT -> Alignment.BottomEnd
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = style.horizontalMarginDp.dp),
        contentAlignment = alignment
    ) {
        val bottomOffset = maxHeight * style.bottomPaddingPercent
        val content: @Composable (List<String>) -> Unit = { lines ->
            Box(modifier = Modifier.padding(bottom = bottomOffset)) {
                SubtitleCueBox(lines = lines, style = style)
            }
        }

        if (style.fadeAnimation) {
            AnimatedContent(
                targetState = cueLines,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "subtitle_fade"
            ) { lines ->
                if (lines.isNotEmpty()) {
                    content(lines)
                }
            }
        } else if (cueLines.isNotEmpty()) {
            content(cueLines)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubtitleStudioSheet(
    style: SubtitleStyleSettings,
    showSyncControls: Boolean = true,
    onStyleChange: (SubtitleStyleSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LocalCustomizationConfig.current.solidSurfaceLow,
        modifier = Modifier.testTag("subtitle_studio_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Subtitles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.player_sub_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = { onStyleChange(SubtitleStyleSettings()) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("subtitle_reset_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            // Live anime preview stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0E1B3A),
                                Color(0xFF282046),
                                Color(0xFF5D3A58),
                                Color(0xFF1A1826)
                            )
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = when (style.alignment) {
                    SubtitleAlignment.LEFT -> Alignment.BottomStart
                    SubtitleAlignment.CENTER -> Alignment.BottomCenter
                    SubtitleAlignment.RIGHT -> Alignment.BottomEnd
                }
            ) {
                Text(
                    text = if (style.respectEmbeddedStyles) "PREVIEW • EMBEDDED ASS ON" else "LIVE PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Box(modifier = Modifier.padding(bottom = (style.bottomPaddingPercent * 60f).dp)) {
                    SubtitleCueBox(
                        lines = listOf("We'll meet again under the stars,", "just like we promised."),
                        style = style,
                        scaleFactor = 0.78f
                    )
                }
            }

            // Quick presets row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubtitlePresets.all.forEach { preset ->
                    val isMatch = style.textColorArgb == preset.style.textColorArgb &&
                        style.edgeStyle == preset.style.edgeStyle &&
                        style.bgOpacity == preset.style.bgOpacity &&
                        style.fontFamily == preset.style.fontFamily
                    FilterChip(
                        selected = isMatch,
                        onClick = {
                            onStyleChange(
                                preset.style.copy(
                                    bottomPaddingPercent = style.bottomPaddingPercent,
                                    horizontalMarginDp = style.horizontalMarginDp,
                                    subtitleDelayMs = style.subtitleDelayMs,
                                    alignment = style.alignment,
                                    fadeAnimation = style.fadeAnimation,
                                    respectEmbeddedStyles = false
                                )
                            )
                        },
                        label = { Text(preset.name) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("sub_preset_${preset.id}")
                    )
                }
            }

            val tabs = listOf("Text", "Outline", "Layout")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        modifier = Modifier.testTag("sub_tab_$idx")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> TextFontControls(style = style, onStyleChange = onStyleChange)
                    1 -> OutlineBoxControls(style = style, onStyleChange = onStyleChange)
                    2 -> LayoutSyncControls(
                        style = style,
                        showSyncControls = showSyncControls,
                        onStyleChange = onStyleChange
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextFontControls(
    style: SubtitleStyleSettings,
    onStyleChange: (SubtitleStyleSettings) -> Unit
) {
    SettingToggleRow(
        title = "Use embedded ASS / fansub styling",
        subtitle = "Turn off to force your custom fonts, colors & box everywhere",
        checked = style.respectEmbeddedStyles,
        onCheckedChange = { onStyleChange(style.copy(respectEmbeddedStyles = it)) },
        testTag = "sub_respect_embedded_toggle"
    )

    StudioSliderRow(
        label = "Font size",
        valueText = "${style.fontSizeSp.roundToInt()} sp",
        value = style.fontSizeSp,
        range = 12f..48f,
        onValueChange = { onStyleChange(style.copy(fontSizeSp = it)) }
    )

    Text(
        text = "Font family",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SubtitleFontFamily.entries.forEach { family ->
            FilterChip(
                selected = style.fontFamily == family,
                onClick = { onStyleChange(style.copy(fontFamily = family)) },
                label = {
                    Text(
                        text = family.label,
                        fontFamily = family.toComposeFontFamily()
                    )
                }
            )
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = style.isBold,
            onClick = { onStyleChange(style.copy(isBold = !style.isBold)) },
            label = { Text("Bold", fontWeight = FontWeight.Bold) }
        )
        FilterChip(
            selected = style.isItalic,
            onClick = { onStyleChange(style.copy(isItalic = !style.isItalic)) },
            label = { Text("Italic", fontStyle = FontStyle.Italic) }
        )
        FilterChip(
            selected = style.allCaps,
            onClick = { onStyleChange(style.copy(allCaps = !style.allCaps)) },
            label = { Text("ALL CAPS") }
        )
        FilterChip(
            selected = style.fadeAnimation,
            onClick = { onStyleChange(style.copy(fadeAnimation = !style.fadeAnimation)) },
            label = { Text("Smooth Fade") }
        )
    }

    ColorSwatchRow(
        label = "Text color",
        swatches = SubtitleColorSwatches.textColors,
        selectedArgb = style.textColorArgb,
        onSelect = { onStyleChange(style.copy(textColorArgb = it)) }
    )

    StudioSliderRow(
        label = "Text opacity",
        valueText = "${(style.textOpacity * 100).roundToInt()}%",
        value = style.textOpacity,
        range = 0.3f..1.0f,
        onValueChange = { onStyleChange(style.copy(textOpacity = it)) }
    )

    StudioSliderRow(
        label = "Letter spacing",
        valueText = "${"%.1f".format(style.letterSpacingSp)} sp",
        value = style.letterSpacingSp,
        range = -1f..4f,
        onValueChange = { onStyleChange(style.copy(letterSpacingSp = it)) }
    )

    StudioSliderRow(
        label = "Line height",
        valueText = "${"%.2f".format(style.lineHeightMultiplier)}x",
        value = style.lineHeightMultiplier,
        range = 1.0f..2.0f,
        onValueChange = { onStyleChange(style.copy(lineHeightMultiplier = it)) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutlineBoxControls(
    style: SubtitleStyleSettings,
    onStyleChange: (SubtitleStyleSettings) -> Unit
) {
    Text(
        text = "Edge style",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SubtitleEdgeStyle.entries.forEach { edge ->
            FilterChip(
                selected = style.edgeStyle == edge,
                onClick = { onStyleChange(style.copy(edgeStyle = edge)) },
                label = { Text(edge.label) }
            )
        }
    }

    if (style.edgeStyle != SubtitleEdgeStyle.NONE) {
        ColorSwatchRow(
            label = if (style.edgeStyle == SubtitleEdgeStyle.GLOW) "Glow color" else "Outline / shadow color",
            swatches = SubtitleColorSwatches.outlineColors,
            selectedArgb = style.outlineColorArgb,
            onSelect = { onStyleChange(style.copy(outlineColorArgb = it)) }
        )
    }

    if (style.edgeStyle == SubtitleEdgeStyle.OUTLINE) {
        StudioSliderRow(
            label = "Outline thickness",
            valueText = "${"%.1f".format(style.outlineWidthDp)} dp",
            value = style.outlineWidthDp,
            range = 0f..6f,
            onValueChange = { onStyleChange(style.copy(outlineWidthDp = it)) }
        )
    }

    if (style.edgeStyle == SubtitleEdgeStyle.DROP_SHADOW || style.edgeStyle == SubtitleEdgeStyle.GLOW) {
        StudioSliderRow(
            label = if (style.edgeStyle == SubtitleEdgeStyle.GLOW) "Glow radius" else "Shadow blur",
            valueText = "${style.shadowBlurDp.roundToInt()} dp",
            value = style.shadowBlurDp,
            range = 0f..16f,
            onValueChange = { onStyleChange(style.copy(shadowBlurDp = it)) }
        )
    }

    if (style.edgeStyle == SubtitleEdgeStyle.DROP_SHADOW ||
        style.edgeStyle == SubtitleEdgeStyle.RAISED ||
        style.edgeStyle == SubtitleEdgeStyle.DEPRESSED
    ) {
        StudioSliderRow(
            label = "Shadow offset",
            valueText = "${"%.1f".format(style.shadowOffsetDp)} dp",
            value = style.shadowOffsetDp,
            range = 0f..6f,
            onValueChange = { onStyleChange(style.copy(shadowOffsetDp = it)) }
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

    ColorSwatchRow(
        label = "Background box color",
        swatches = SubtitleColorSwatches.bgColors,
        selectedArgb = style.bgColorArgb,
        onSelect = { onStyleChange(style.copy(bgColorArgb = it)) }
    )

    StudioSliderRow(
        label = "Background opacity",
        valueText = "${(style.bgOpacity * 100).roundToInt()}%",
        value = style.bgOpacity,
        range = 0f..1f,
        onValueChange = { onStyleChange(style.copy(bgOpacity = it)) }
    )

    if (style.bgOpacity > 0.01f) {
        StudioSliderRow(
            label = "Box corner radius",
            valueText = "${style.bgCornerRadiusDp.roundToInt()} dp",
            value = style.bgCornerRadiusDp,
            range = 0f..24f,
            onValueChange = { onStyleChange(style.copy(bgCornerRadiusDp = it)) }
        )
        StudioSliderRow(
            label = "Horizontal padding",
            valueText = "${style.bgPaddingHorizontalDp.roundToInt()} dp",
            value = style.bgPaddingHorizontalDp,
            range = 4f..28f,
            onValueChange = { onStyleChange(style.copy(bgPaddingHorizontalDp = it)) }
        )
        StudioSliderRow(
            label = "Vertical padding",
            valueText = "${style.bgPaddingVerticalDp.roundToInt()} dp",
            value = style.bgPaddingVerticalDp,
            range = 2f..18f,
            onValueChange = { onStyleChange(style.copy(bgPaddingVerticalDp = it)) }
        )
    }
}

@Composable
private fun LayoutSyncControls(
    style: SubtitleStyleSettings,
    showSyncControls: Boolean,
    onStyleChange: (SubtitleStyleSettings) -> Unit
) {
    Text(
        text = "Text alignment",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SubtitleAlignment.entries.forEach { align ->
            FilterChip(
                selected = style.alignment == align,
                onClick = { onStyleChange(style.copy(alignment = align)) },
                label = { Text(align.label) }
            )
        }
    }

    StudioSliderRow(
        label = "Vertical position (height)",
        valueText = "${(style.bottomPaddingPercent * 100).roundToInt()}%",
        value = style.bottomPaddingPercent,
        range = 0f..0.38f,
        onValueChange = { onStyleChange(style.copy(bottomPaddingPercent = it)) }
    )

    StudioSliderRow(
        label = "Side margin",
        valueText = "${style.horizontalMarginDp.roundToInt()} dp",
        value = style.horizontalMarginDp,
        range = 0f..48f,
        onValueChange = { onStyleChange(style.copy(horizontalMarginDp = it)) }
    )

    if (showSyncControls) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val delaySec = style.subtitleDelayMs / 1000f
        StudioSliderRow(
            label = "Subtitle sync delay",
            valueText = "${if (delaySec > 0) "+" else ""}${"%.1f".format(delaySec)}s",
            value = delaySec,
            range = -10f..10f,
            onValueChange = {
                val snappedMs = ((it * 10f).roundToInt() * 100L).coerceIn(-10_000L, 10_000L)
                onStyleChange(style.copy(subtitleDelayMs = snappedMs))
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onStyleChange(style.copy(subtitleDelayMs = (style.subtitleDelayMs - 500L).coerceAtLeast(-10_000L)))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sub_delay_minus")
            ) { Text("-0.5s") }
            OutlinedButton(
                onClick = { onStyleChange(style.copy(subtitleDelayMs = 0L)) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sub_delay_reset")
            ) { Text("0.0s") }
            OutlinedButton(
                onClick = {
                    onStyleChange(style.copy(subtitleDelayMs = (style.subtitleDelayMs + 500L).coerceAtMost(10_000L)))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sub_delay_plus")
            ) { Text("+0.5s") }
        }
        Text(
            text = "Negative values show subtitles earlier. Positive values delay them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    swatches: List<Long>,
    selectedArgb: Long,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            swatches.forEach { argb ->
                val isSelected = selectedArgb == argb
                val color = Color(argb.toInt())
                val isLight = (color.red * 0.299f + color.green * 0.587f + color.blue * 0.114f) > 0.65f
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(argb) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected color",
                                tint = if (isLight) Color.Black else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

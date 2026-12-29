package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parser.ConfidenceLevel
import com.example.parser.FileCategory
import com.example.parser.MatchSource
import com.example.parser.ParsedToken
import com.example.parser.ParserSamples
import com.example.ui.MainUiState
import com.example.ui.components.AnimePosterThumbnail
import com.example.ui.components.MatchSourceBadge
import com.example.ui.components.MetadataPill
import com.example.ui.components.tokenColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParserLabScreen(
    uiState: MainUiState,
    onInputChange: (String) -> Unit,
    onLookupMal: () -> Unit,
    onSaveAliasRule: (pattern: String, canonicalTitle: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val parsed = uiState.parserOutput
    var showAliasDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Parser Lab",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Test filenames offline or match live on MyAnimeList",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "input") {
                OutlinedTextField(
                    value = uiState.parserInput,
                    onValueChange = onInputChange,
                    label = { Text("Paste or type filename") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (uiState.parserInput.isNotEmpty()) {
                            IconButton(
                                onClick = { onInputChange("") },
                                modifier = Modifier.testTag("clear_parser_input")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear filename")
                            }
                        }
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parser_filename_input")
                )
            }

            item(key = "result_hero") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimePosterThumbnail(
                                imageUrl = parsed.posterUrl,
                                contentDescription = "${parsed.seriesTitle} cover art",
                                width = 82.dp,
                                height = 116.dp,
                                score = parsed.malScore
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MatchSourceBadge(source = parsed.matchSource)
                                    ConfidenceGaugeCompact(
                                        score = parsed.confidenceScore,
                                        level = parsed.confidenceLevel
                                    )
                                }
                                Text(
                                    text = parsed.seriesTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (parsed.category == FileCategory.IGNORED) {
                                        parsed.ignoreReason ?: "Ignored"
                                    } else {
                                        listOfNotNull(
                                            parsed.seasonDisplay,
                                            parsed.episodeDisplay,
                                            parsed.part?.let { "Part $it" },
                                            parsed.year?.toString()
                                        ).joinToString(" • ")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (parsed.malEpisodes != null || parsed.malType != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        parsed.malType?.let {
                                            MetadataPill(
                                                text = it,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        parsed.malEpisodes?.let {
                                            MetadataPill(
                                                text = "$it eps",
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.parserMalStatus != null) {
                            val isMalHit = parsed.matchSource == MatchSource.MAL_ONLINE ||
                                parsed.posterUrl != null
                            Surface(
                                color = if (isMalHit) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isMalHit) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isMalHit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = uiState.parserMalStatus,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMalHit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (parsed.category != FileCategory.IGNORED) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.FolderOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Destination path",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = parsed.formatDestinationPath(
                                            uiState.settings.folderStructure,
                                            uiState.settings.namingTemplate
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = onLookupMal,
                                enabled = !uiState.isLookingUpMal && uiState.parserInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("parser_lookup_mal_button")
                            ) {
                                if (uiState.isLookingUpMal) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (uiState.isLookingUpMal) "Looking up…" else "Lookup MAL")
                            }
                            TextButton(
                                onClick = { showAliasDialog = true },
                                modifier = Modifier.testTag("parser_save_alias_button")
                            ) {
                                Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save Rule")
                            }
                        }
                    }
                }
            }

            if (parsed.tokens.isNotEmpty()) {
                item(key = "tokens") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Extracted tokens",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                parsed.tokens.forEach { token ->
                                    TokenBadge(token)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "details_grid") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Structured metadata",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MetadataRow("Raw title", parsed.rawTitle)
                        parsed.translatedFrom?.let {
                            MetadataRow("Translated from", it)
                        }
                        MetadataRow("Canonical series", parsed.seriesTitle)
                        MetadataRow("Media type", parsed.malType ?: parsed.mediaKind.displayLabel)
                        parsed.malScore?.let {
                            MetadataRow("MAL score", String.format(Locale.US, "★ %.2f / 10", it))
                        }
                        parsed.malEpisodes?.let {
                            MetadataRow("MAL episodes", "$it episodes")
                        }
                        val seasonTokenSource = parsed.tokens
                            .firstOrNull { it.type == com.example.parser.TokenType.SEASON }
                            ?.rawText
                        MetadataRow(
                            "Season",
                            when {
                                parsed.seasonDisplay != null && parsed.seasonDefaulted -> "${parsed.seasonDisplay} (default)"
                                parsed.seasonDisplay != null && seasonTokenSource in setOf("MyAnimeList", "AniList", "Kitsu") ->
                                    "${parsed.seasonDisplay} ($seasonTokenSource)"
                                parsed.seasonDisplay != null -> parsed.seasonDisplay ?: "—"
                                else -> "—"
                            }
                        )
                        MetadataRow("Episode", parsed.episodeDisplay)
                        MetadataRow("Release group", parsed.releaseGroup ?: "—")
                        MetadataRow("Quality / Source", listOfNotNull(parsed.resolution, parsed.source).joinToString(" ").ifBlank { "—" })
                        MetadataRow("Codec / Depth", listOfNotNull(parsed.codec, parsed.bitDepth).joinToString(" ").ifBlank { "—" })
                        MetadataRow("Audio", parsed.audio ?: "—")
                        MetadataRow("CRC32 Hash", parsed.crcHash ?: "—")
                    }
                }
            }

            item(key = "presets_header") {
                Text(
                    text = "Try messy sample filenames",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item(key = "presets") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ParserSamples.samples.forEachIndexed { index, sample ->
                        val active = uiState.parserInput == sample
                        Surface(
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onInputChange(sample) }
                                .testTag("sample_preset_$index")
                        ) {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            item(key = "bottom_pad") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showAliasDialog) {
        var aliasPattern by remember { mutableStateOf(parsed.rawTitle) }
        var aliasTarget by remember { mutableStateOf(parsed.seriesTitle) }
        AlertDialog(
            onDismissRequest = { showAliasDialog = false },
            title = { Text("Add alias rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Map messy or romaji names to one consistent folder name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = aliasPattern,
                        onValueChange = { aliasPattern = it },
                        label = { Text("Filename title / alias") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = aliasTarget,
                        onValueChange = { aliasTarget = it },
                        label = { Text("Target series folder") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAliasRule(aliasPattern, aliasTarget)
                        showAliasDialog = false
                    },
                    enabled = aliasPattern.isNotBlank() && aliasTarget.isNotBlank()
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAliasDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ConfidenceGaugeCompact(
    score: Int,
    level: ConfidenceLevel
) {
    val activeColor = when (level) {
        ConfidenceLevel.HIGH -> MaterialTheme.colorScheme.tertiary
        ConfidenceLevel.MEDIUM -> AmberWarning
        ConfidenceLevel.LOW -> MaterialTheme.colorScheme.error
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = (score.coerceIn(0, 100) / 100f) * 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "$score%",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = activeColor
        )
    }
}

@Composable
private fun TokenBadge(token: ParsedToken) {
    val accent = tokenColor(token.type)
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = token.type.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Text(
                text = token.value,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

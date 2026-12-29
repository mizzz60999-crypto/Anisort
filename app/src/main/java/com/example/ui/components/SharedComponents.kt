package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.parser.ConfidenceLevel
import com.example.parser.MediaKind
import com.example.parser.ParsedAnimeFile
import com.example.parser.TokenType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalCustomizationConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups >= 2) {
        String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    } else {
        String.format(Locale.US, "%.0f %s", value, units[digitGroups])
    }
}

fun formatRelativeTimestamp(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}

@Composable
fun HeroBannerHeader(
    sourceLabel: String,
    destLabel: String,
    hasSourceAccess: Boolean,
    hasDestAccess: Boolean,
    onPickSource: () -> Unit,
    onPickDest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_banner_1798362737823)
    } else {
        null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                RoundedCornerShape(22.dp)
            )
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        AsyncImage(
            model = R.drawable.img_hero_banner_1798362737823,
            contentDescription = stringResource(R.string.cd_hero_banner),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.28f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "AnimeSort",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.hero_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolderSlotChip(
                    label = if (hasSourceAccess && sourceLabel.isNotBlank()) sourceLabel else "Downloads",
                    connected = hasSourceAccess,
                    onClick = onPickSource,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_source_chip")
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(14.dp)
                    )
                }
                FolderSlotChip(
                    label = if (hasDestAccess && destLabel.isNotBlank()) destLabel else "Anime Folder",
                    connected = hasDestAccess,
                    onClick = onPickDest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_dest_chip")
                )
            }
        }
    }
}

@Composable
private fun FolderSlotChip(
    label: String,
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (connected) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
    }
    val border = if (connected) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .border(1.dp, border, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (connected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
            )
            Icon(
                imageVector = if (connected) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                contentDescription = null,
                tint = if (connected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AnimePosterThumbnail(
    imageUrl: String?,
    contentDescription: String,
    width: androidx.compose.ui.unit.Dp = 54.dp,
    height: androidx.compose.ui.unit.Dp = 76.dp,
    score: Double? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
        if (score != null && score > 0.0) {
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                shape = RoundedCornerShape(topEnd = 6.dp),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(
                    text = String.format(Locale.US, "★ %.1f", score),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = AmberWarning,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun MatchSourceBadge(
    source: com.example.parser.MatchSource,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (source) {
        com.example.parser.MatchSource.MAL_ONLINE ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        com.example.parser.MatchSource.EXISTING_FOLDER ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        com.example.parser.MatchSource.USER_ALIAS, com.example.parser.MatchSource.MANUAL ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        com.example.parser.MatchSource.TRANSLATED ->
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f) to MaterialTheme.colorScheme.tertiary
        com.example.parser.MatchSource.BUILTIN_ALIAS ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f) to MaterialTheme.colorScheme.secondary
        com.example.parser.MatchSource.PARSED ->
            MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    MetadataPill(
        text = source.label,
        containerColor = bg,
        contentColor = fg,
        monospace = false,
        modifier = modifier
    )
}

@Composable
fun ConfidenceBadge(
    level: ConfidenceLevel,
    score: Int,
    modifier: Modifier = Modifier
) {
    val (tint, container, icon) = when (level) {
        ConfidenceLevel.HIGH -> Triple(
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            Icons.Filled.CheckCircle
        )
        ConfidenceLevel.MEDIUM -> Triple(
            AmberWarning,
            AmberWarning.copy(alpha = 0.16f),
            Icons.Filled.WarningAmber
        )
        ConfidenceLevel.LOW -> Triple(
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            Icons.Filled.HelpOutline
        )
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "${level.label} confidence",
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "$score%",
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

@Composable
fun MetadataPill(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    monospace: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = if (monospace) {
                MaterialTheme.typography.labelSmall
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun tokenColor(type: TokenType): Color = when (type) {
    TokenType.TITLE -> MaterialTheme.colorScheme.primary
    TokenType.SEASON, TokenType.PART -> MaterialTheme.colorScheme.secondary
    TokenType.EPISODE, TokenType.VERSION -> MaterialTheme.colorScheme.tertiary
    TokenType.MEDIA_KIND -> MaterialTheme.colorScheme.primary
    TokenType.RELEASE_GROUP -> AmberWarning
    TokenType.RESOLUTION, TokenType.SOURCE -> MaterialTheme.colorScheme.secondary
    TokenType.CODEC, TokenType.BIT_DEPTH, TokenType.AUDIO -> MaterialTheme.colorScheme.onSurfaceVariant
    TokenType.SUBTITLE_LANG -> MaterialTheme.colorScheme.tertiary
    TokenType.YEAR -> AmberWarning
    TokenType.TRANSLATED -> MaterialTheme.colorScheme.tertiary
    TokenType.CRC, TokenType.FLAG, TokenType.EXTENSION -> MaterialTheme.colorScheme.outline
}

@Composable
fun ConfidenceDot(level: ConfidenceLevel) {
    val color = when (level) {
        ConfidenceLevel.HIGH -> MaterialTheme.colorScheme.tertiary
        ConfidenceLevel.MEDIUM -> AmberWarning
        ConfidenceLevel.LOW -> MaterialTheme.colorScheme.error
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditParsedSheet(
    parsed: ParsedAnimeFile,
    onDismiss: () -> Unit,
    onSave: (seriesTitle: String, season: Int?, episode: Int?, kind: MediaKind, saveAsAlias: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(parsed) { mutableStateOf(parsed.seriesTitle) }
    var seasonText by remember(parsed) { mutableStateOf(parsed.season?.toString().orEmpty()) }
    var episodeText by remember(parsed) { mutableStateOf(parsed.episode?.toString().orEmpty()) }
    var selectedKind by remember(parsed) { mutableStateOf(parsed.mediaKind) }
    var saveAlias by remember(parsed) { mutableStateOf(parsed.rawTitle.lowercase() != parsed.seriesTitle.lowercase()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LocalCustomizationConfig.current.solidSurfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Refine parsed match",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = parsed.originalFilename,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Series folder title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_series_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = seasonText,
                    onValueChange = { s -> seasonText = s.filter { it.isDigit() }.take(2) },
                    label = { Text("Season") },
                    placeholder = { Text("1") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_season_input")
                )
                OutlinedTextField(
                    value = episodeText,
                    onValueChange = { e -> episodeText = e.filter { it.isDigit() }.take(4) },
                    label = { Text("Episode") },
                    placeholder = { Text("01") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_episode_input")
                )
            }
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(MediaKind.EPISODE, MediaKind.MOVIE, MediaKind.OVA, MediaKind.SPECIAL, MediaKind.ONA).forEach { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { selectedKind = kind },
                        label = { Text(kind.displayLabel) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = saveAlias,
                    onCheckedChange = { saveAlias = it },
                    modifier = Modifier.testTag("save_alias_checkbox")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Remember as alias rule",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Future \"${parsed.rawTitle}\" downloads will auto-sort here",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        onSave(
                            title,
                            seasonText.toIntOrNull(),
                            episodeText.toIntOrNull(),
                            selectedKind,
                            saveAlias
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("save_parsed_edit_button")
                ) {
                    Text("Apply Changes")
                }
            }
        }
    }
}

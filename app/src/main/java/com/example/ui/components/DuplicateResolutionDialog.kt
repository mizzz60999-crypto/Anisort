package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ScannedInboxItem
import com.example.parser.DuplicateMatch
import com.example.parser.DuplicateQualityComparison
import com.example.ui.DuplicateAction
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuplicateResolutionDialog(
    duplicates: List<Pair<ScannedInboxItem, DuplicateMatch>>,
    onConfirm: (Map<String, DuplicateAction>) -> Unit,
    onDismiss: () -> Unit
) {
    val selections = remember(duplicates) {
        mutableStateMapOf<String, DuplicateAction>().apply {
            duplicates.forEach { (item, match) ->
                put(
                    item.id,
                    when (match.comparison) {
                        DuplicateQualityComparison.UPGRADE -> DuplicateAction.REPLACE
                        DuplicateQualityComparison.SAME, DuplicateQualityComparison.LOWER -> DuplicateAction.SKIP
                    }
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = AmberWarning
                )
                Text(
                    text = "Duplicates found (${duplicates.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Some selected episodes already exist in your Anime library. Choose whether to skip, keep both, or replace with the new copy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val upgradeCount = duplicates.count { it.second.comparison == DuplicateQualityComparison.UPGRADE }
                val nonUpgradeCount = duplicates.size - upgradeCount
                val replaceSelected = selections.values.count { it == DuplicateAction.REPLACE }
                val keepBothSelected = selections.values.count { it == DuplicateAction.KEEP_BOTH }
                val skipSelected = selections.values.count { it == DuplicateAction.SKIP }

                // Quick apply-all actions with clear counts so Smart Upgrade vs Replace All is unmistakable
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = { duplicates.forEach { (item, _) -> selections[item.id] = DuplicateAction.SKIP } },
                        modifier = Modifier.testTag("dup_all_skip")
                    ) {
                        Text("Skip All (${duplicates.size})")
                    }
                    TextButton(
                        onClick = {
                            duplicates.forEach { (item, match) ->
                                selections[item.id] = if (match.comparison == DuplicateQualityComparison.UPGRADE) {
                                    DuplicateAction.REPLACE
                                } else {
                                    DuplicateAction.SKIP
                                }
                            }
                        },
                        modifier = Modifier.testTag("dup_smart_upgrade")
                    ) {
                        Text("Smart Upgrade ($upgradeCount↑, $nonUpgradeCount skip)")
                    }
                    TextButton(
                        onClick = { duplicates.forEach { (item, _) -> selections[item.id] = DuplicateAction.REPLACE } },
                        modifier = Modifier.testTag("dup_all_replace")
                    ) {
                        Text("Replace All (${duplicates.size})")
                    }
                }

                Text(
                    text = "$replaceSelected replace • $keepBothSelected keep both • $skipSelected skip",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("dup_summary_text")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(duplicates, key = { it.first.id }) { (item, match) ->
                        val isUpgrade = match.comparison == DuplicateQualityComparison.UPGRADE
                        val selectedAction = selections[item.id] ?: DuplicateAction.SKIP
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isUpgrade) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${item.parsed.seriesTitle} • ${item.parsed.episodeDisplay}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    when (match.comparison) {
                                        DuplicateQualityComparison.UPGRADE -> Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Filled.ArrowUpward,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Text(
                                                    text = "UPGRADE",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                        }
                                        DuplicateQualityComparison.LOWER -> Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "LOWER",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        DuplicateQualityComparison.SAME -> Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "SAME",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val existingDesc = buildString {
                                    append("Library: ")
                                    append(match.existingResolution ?: "Unknown res")
                                    append(" • ")
                                    if (match.existingEpisode.sizeBytes <= 0L) {
                                        append("0 B (empty)")
                                    } else {
                                        append(formatBytes(match.existingEpisode.sizeBytes))
                                    }
                                }
                                val incomingDesc = buildString {
                                    append("New: ")
                                    append(match.incomingResolution ?: "Unknown res")
                                    append(" • ")
                                    append(formatBytes(item.rawFile.sizeBytes))
                                }
                                Text(
                                    text = "$existingDesc\n$incomingDesc",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    DuplicateAction.entries.forEach { action ->
                                        FilterChip(
                                            selected = selectedAction == action,
                                            onClick = { selections[item.id] = action },
                                            label = { Text(action.label) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (action == DuplicateAction.REPLACE && isUpgrade) {
                                                    MaterialTheme.colorScheme.tertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                },
                                                selectedLabelColor = if (action == DuplicateAction.REPLACE && isUpgrade) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                }
                                            ),
                                            modifier = Modifier.testTag("dup_action_${action.name.lowercase()}_${item.rawFile.name.hashCode()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selections.toMap()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("dup_confirm_sort_button")
            ) {
                Text("Continue Sort")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dup_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

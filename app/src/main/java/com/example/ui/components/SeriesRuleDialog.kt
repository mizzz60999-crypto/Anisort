package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SeriesRuleEntity
import com.example.parser.AnimeAliasDictionary

@Composable
fun SeriesRuleDialog(
    seriesName: String,
    existingRule: SeriesRuleEntity?,
    onSave: (SeriesRuleEntity) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var keepOriginalTitle by remember(existingRule) {
        mutableStateOf(existingRule?.keepOriginalTitle ?: false)
    }
    var forcedSeasonText by remember(existingRule) {
        mutableStateOf(existingRule?.forcedSeason?.toString() ?: "")
    }
    var ignoredGroupsText by remember(existingRule) {
        mutableStateOf(existingRule?.ignoredGroups ?: "")
    }
    var autoSortSilently by remember(existingRule) {
        mutableStateOf(existingRule?.autoSortSilently ?: false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.series_rule_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = seriesName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RuleToggleItem(
                    title = "Keep original filename title",
                    subtitle = "Skip online English renaming for this show",
                    checked = keepOriginalTitle,
                    onCheckedChange = { keepOriginalTitle = it },
                    testTag = "series_rule_keep_original"
                )
                RuleToggleItem(
                    title = "Always silent auto-sort",
                    subtitle = "Sort new episodes automatically even in Confirm mode",
                    checked = autoSortSilently,
                    onCheckedChange = { autoSortSilently = it },
                    testTag = "series_rule_silent_sort"
                )
                OutlinedTextField(
                    value = forcedSeasonText,
                    onValueChange = { raw -> forcedSeasonText = raw.filter { it.isDigit() }.take(2) },
                    label = { Text("Force season number (optional)") },
                    placeholder = { Text("e.g. 2") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("series_rule_forced_season")
                )
                OutlinedTextField(
                    value = ignoredGroupsText,
                    onValueChange = { ignoredGroupsText = it },
                    label = { Text("Ignore release groups (optional)") },
                    placeholder = { Text("e.g. BadSub, Mini") },
                    supportingText = { Text("Comma-separated group tags to skip") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("series_rule_ignored_groups")
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existingRule != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(existingRule.seriesKey)
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("series_rule_delete_button")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val key = existingRule?.seriesKey ?: AnimeAliasDictionary.normalizeKey(seriesName)
                    val parsedSeason = forcedSeasonText.toIntOrNull()?.takeIf { it > 0 }
                    onSave(
                        SeriesRuleEntity(
                            seriesKey = key,
                            seriesName = seriesName,
                            keepOriginalTitle = keepOriginalTitle,
                            forcedSeason = parsedSeason,
                            ignoredGroups = ignoredGroupsText.trim(),
                            autoSortSilently = autoSortSilently,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("series_rule_save_button")
            ) {
                Text("Save Rule")
            }
        }
    )
}

@Composable
private fun RuleToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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

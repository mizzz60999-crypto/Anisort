package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Tracks
import com.example.R
import com.example.data.LibraryEpisode
import com.example.data.PlaybackPositionEntity
import com.example.parser.LibraryStatsCalculator
import com.example.ui.player.AnimeUpscaleMode
import com.example.ui.player.AudioModePreset
import com.example.ui.player.DetectedAudioDevice
import com.example.ui.player.EarbudProfile
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalCustomizationConfig
import kotlin.math.roundToInt

data class PlayerSelectableTrack(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class PlayerMediaInfo(
    val videoCodec: String = "—",
    val resolution: String = "—",
    val frameRate: String = "—",
    val audioCodec: String = "—",
    val audioChannels: String = "—",
    val fileSizeBytes: Long = 0L,
    val subtitleCount: Int = 0
)

enum class PlayerAspectMode(val label: String) {
    FIT("Fit"),
    ZOOM("Crop"),
    FILL("Stretch"),
    FIXED_16_9("16:9"),
    FIXED_4_3("4:3")
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_15("15m", 15),
    MIN_30("30m", 30),
    MIN_45("45m", 45),
    MIN_60("60m", 60),
    END_OF_EPISODE("End of Ep", -1)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerTracksSheet(
    audioTracks: List<PlayerSelectableTrack>,
    subtitleTracks: List<PlayerSelectableTrack>,
    subtitlesDisabled: Boolean,
    audioBoostPercent: Int,
    privacyFocusEnabled: Boolean = false,
    spatial3dEnabled: Boolean = false,
    audioModePreset: AudioModePreset = AudioModePreset.STRONG,
    selectedEarbudProfile: EarbudProfile = EarbudProfile.AUTO,
    detectedAudioDevice: DetectedAudioDevice = DetectedAudioDevice.PHONE_SPEAKER,
    upscaleMode: AnimeUpscaleMode = AnimeUpscaleMode.OFF,
    upscaleCompareSplit: Boolean = false,
    isSystemSpatializerAvailable: Boolean = false,
    onDisableSubtitles: () -> Unit,
    onSelectSubtitle: (PlayerSelectableTrack) -> Unit,
    onSelectAudio: (PlayerSelectableTrack) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onOpenSubtitleStudio: () -> Unit,
    onAudioBoostChange: (Int) -> Unit,
    onPrivacyFocusChange: (Boolean) -> Unit = {},
    onSpatial3dChange: (Boolean) -> Unit = {},
    onAudioModePresetChange: (AudioModePreset) -> Unit = {},
    onEarbudProfileChange: (EarbudProfile) -> Unit = {},
    onUpscaleModeChange: (AnimeUpscaleMode) -> Unit = {},
    onUpscaleCompareSplitChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val customConfig = LocalCustomizationConfig.current
    var boostDraft by remember { mutableFloatStateOf(audioBoostPercent.toFloat()) }
    var isDraggingBoost by remember { mutableStateOf(false) }
    LaunchedEffect(audioBoostPercent) {
        if (!isDraggingBoost) boostDraft = audioBoostPercent.toFloat()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = customConfig.solidSurfaceLow,
        modifier = Modifier.testTag("player_tracks_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.player_tracks_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLoadExternalSubtitle()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_load_sub_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Load Sub", maxLines = 1)
                }
                Button(
                    onClick = {
                        onDismiss()
                        onOpenSubtitleStudio()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_open_sub_studio_button")
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Customize", maxLines = 1)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Subtitles, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Subtitles",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            PlayerTrackRow(
                label = "Off",
                selected = subtitlesDisabled,
                onClick = {
                    onDisableSubtitles()
                    onDismiss()
                }
            )
            if (subtitleTracks.isEmpty()) {
                Text(
                    text = "No subtitle tracks detected yet. Tap \"Load Sub\" to attach an .srt, .ass, or .vtt file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                subtitleTracks.forEach { track ->
                    PlayerTrackRow(
                        label = track.label,
                        selected = !subtitlesDisabled && track.isSelected,
                        onClick = {
                            onSelectSubtitle(track)
                            onDismiss()
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Audio",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (audioTracks.isEmpty()) {
                Text(
                    text = "Default audio stream active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                audioTracks.forEach { track ->
                    PlayerTrackRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = {
                            onSelectAudio(track)
                            onDismiss()
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.player_volume_boost),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${boostDraft.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = if (boostDraft.roundToInt() > 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = boostDraft.coerceIn(100f, 200f),
                    onValueChange = {
                        isDraggingBoost = true
                        boostDraft = it
                    },
                    onValueChangeFinished = {
                        isDraggingBoost = false
                        onAudioBoostChange(boostDraft.roundToInt().coerceIn(100, 200))
                    },
                    valueRange = 100f..200f,
                    modifier = Modifier.testTag("player_volume_boost_slider")
                )
                Text(
                    text = "Boost quiet anime downloads up to 200% (just like VLC).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            AudioFocusModesCard(
                privacyFocusEnabled = privacyFocusEnabled,
                spatial3dEnabled = spatial3dEnabled,
                audioModePreset = audioModePreset,
                isSystemSpatializerAvailable = isSystemSpatializerAvailable,
                onPrivacyFocusChange = onPrivacyFocusChange,
                onSpatial3dChange = onSpatial3dChange,
                onAudioModePresetChange = onAudioModePresetChange
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            EarbudTuningCard(
                selectedProfile = selectedEarbudProfile,
                detectedDevice = detectedAudioDevice,
                onSelectProfile = onEarbudProfileChange
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            VideoUpscalerCard(
                upscaleMode = upscaleMode,
                splitCompare = upscaleCompareSplit,
                onUpscaleModeChange = onUpscaleModeChange,
                onSplitCompareChange = onUpscaleCompareSplitChange
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioFocusModesCard(
    privacyFocusEnabled: Boolean,
    spatial3dEnabled: Boolean,
    audioModePreset: AudioModePreset = AudioModePreset.STRONG,
    isSystemSpatializerAvailable: Boolean,
    onPrivacyFocusChange: (Boolean) -> Unit,
    onSpatial3dChange: (Boolean) -> Unit,
    onAudioModePresetChange: (AudioModePreset) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Audio Engine Modes (PCM DSP)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.secondary
        )
        Surface(
            color = if (privacyFocusEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onPrivacyFocusChange(!privacyFocusEnabled) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Privacy Switch",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (privacyFocusEnabled) audioModePreset.privacyDesc
                        else "Real-time high-pass bass cut, mono center collapse & forward voice EQ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = privacyFocusEnabled,
                    onCheckedChange = onPrivacyFocusChange,
                    modifier = Modifier.testTag("player_privacy_switch")
                )
            }
        }
        Surface(
            color = if (spatial3dEnabled) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f)
            else MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSpatial3dChange(!spatial3dEnabled) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "360° Spatial Sound",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (spatial3dEnabled) {
                            "${audioModePreset.spatialDesc}${if (isSystemSpatializerAvailable) " • HW spatializer ready" else ""}"
                        } else {
                            "Mid/Side stereo widening + Haas micro-delay crossfeed. Best with headphones."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = spatial3dEnabled,
                    onCheckedChange = onSpatial3dChange,
                    modifier = Modifier.testTag("player_spatial_3d_switch")
                )
            }
        }
        if (privacyFocusEnabled || spatial3dEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Strength:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AudioModePreset.entries.forEach { p ->
                        FilterChip(
                            selected = audioModePreset == p,
                            onClick = { onAudioModePresetChange(p) },
                            label = { Text(p.label, maxLines = 1) },
                            modifier = Modifier.testTag("audio_preset_${p.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoUpscalerCard(
    upscaleMode: AnimeUpscaleMode,
    splitCompare: Boolean = false,
    onUpscaleModeChange: (AnimeUpscaleMode) -> Unit,
    onSplitCompareChange: (Boolean) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoFixHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "GPU Video Upscaler (Anime4K)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (upscaleMode != AnimeUpscaleMode.OFF) {
                Text(
                    text = "${upscaleMode.passCount}-pass",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimeUpscaleMode.entries.forEach { mode ->
                FilterChip(
                    selected = upscaleMode == mode,
                    onClick = { onUpscaleModeChange(mode) },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier.testTag("upscale_mode_${mode.name.lowercase()}")
                )
            }
        }
        if (upscaleMode != AnimeUpscaleMode.OFF) {
            Surface(
                color = if (splitCompare) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSplitCompareChange(!splitCompare) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Split-Screen Compare",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Left: Original video • Right: ${upscaleMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = splitCompare,
                        onCheckedChange = onSplitCompareChange,
                        modifier = Modifier.testTag("upscale_split_compare_switch")
                    )
                }
            }
        }
        Text(
            text = if (upscaleMode == AnimeUpscaleMode.OFF) {
                "${upscaleMode.subtitle} • Multi-pass GPU super-resolution ready for 480p & 720p."
            } else {
                "${upscaleMode.subtitle} • Actually upscales output resolution with Catmull-Rom bicubic, line thinning & 9-tap CAS."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EarbudTuningCard(
    selectedProfile: EarbudProfile,
    detectedDevice: DetectedAudioDevice,
    onSelectProfile: (EarbudProfile) -> Unit
) {
    val activeProfile = EarbudProfile.resolveActive(selectedProfile, detectedDevice.matchedProfile)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Earbuds Tuning",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Surface(
                color = if (detectedDevice.isHeadphoneOrEarbud) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = detectedDevice.deviceName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (detectedDevice.isHeadphoneOrEarbud) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EarbudProfile.entries.forEach { profile ->
                FilterChip(
                    selected = selectedProfile == profile,
                    onClick = { onSelectProfile(profile) },
                    label = { Text(profile.shortLabel, maxLines = 1) },
                    modifier = Modifier.testTag("earbud_profile_${profile.name.lowercase()}")
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (selectedProfile == EarbudProfile.AUTO) {
                        "Auto → ${activeProfile.displayName}"
                    } else {
                        activeProfile.displayName
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = activeProfile.eqSummary(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = activeProfile.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPlaylistSheet(
    seriesName: String,
    playlist: List<LibraryEpisode>,
    currentIndex: Int,
    watchedKeys: Set<String>,
    playbackPositions: Map<String, PlaybackPositionEntity>,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalCustomizationConfig.current.solidSurfaceLow,
        modifier = Modifier.testTag("player_playlist_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${stringResource(R.string.player_playlist_title)} • ${playlist.size}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(playlist, key = { idx, ep -> "${idx}_${ep.uri}" }) { idx, ep ->
                    val isCurrent = idx == currentIndex
                    val key = LibraryStatsCalculator.buildWatchedKey(seriesName, ep.name)
                    val isWatched = key in watchedKeys
                    val saved = playbackPositions[key]
                    val progress = if (!isWatched && saved != null && saved.durationMs > 0L && saved.positionMs >= 3_000L) {
                        (saved.positionMs.toFloat() / saved.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else null
                    Surface(
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectIndex(idx)
                                onDismiss()
                            }
                            .testTag("playlist_item_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCurrent) Icons.Filled.PlayArrow else if (isWatched) Icons.Filled.CheckCircle else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        isWatched -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = ep.name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerSpeedSheet(
    speed: Float,
    skipOpSeconds: Int,
    autoPlayNext: Boolean,
    onSpeedChange: (Float) -> Unit,
    onSkipOpChange: (Int) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val speedPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    val skipOptions = listOf(30, 60, 85, 90, 120)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalCustomizationConfig.current.solidSurfaceLow,
        modifier = Modifier.testTag("player_speed_sheet")
    ) {
        val speedDraftState = remember { mutableFloatStateOf(speed.coerceIn(0.25f, 3.0f)) }
        var speedDraft by speedDraftState
        var isDraggingSpeed by remember { mutableStateOf(false) }
        LaunchedEffect(speed) {
            if (!isDraggingSpeed) speedDraft = speed.coerceIn(0.25f, 3.0f)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_speed_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${"%.2f".format(speedDraft)}x",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Slider(
                value = speedDraft,
                onValueChange = { raw ->
                    isDraggingSpeed = true
                    speedDraft = ((raw * 20f).roundToInt() / 20f).coerceIn(0.25f, 3.0f)
                },
                onValueChangeFinished = {
                    isDraggingSpeed = false
                    onSpeedChange(speedDraft)
                },
                valueRange = 0.25f..3.0f,
                modifier = Modifier.testTag("player_speed_slider")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                speedPresets.forEach { spd ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - spd) < 0.01f,
                        onClick = { onSpeedChange(spd) },
                        label = { Text("${spd}x") },
                        modifier = Modifier.testTag("speed_option_$spd")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "Skip OP / Intro jump",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                skipOptions.forEach { sec ->
                    FilterChip(
                        selected = skipOpSeconds == sec,
                        onClick = { onSkipOpChange(sec) },
                        label = { Text("+${sec}s") }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAutoPlayNextChange(!autoPlayNext) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_auto_play_next),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Countdown 5s when an episode finishes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoPlayNext,
                        onCheckedChange = onAutoPlayNextChange,
                        modifier = Modifier.testTag("player_autoplay_next_switch")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerMoreSheet(
    aspectMode: PlayerAspectMode,
    selectedSleepOption: SleepTimerOption,
    sleepTimerRemainingLabel: String?,
    loopStartMs: Long?,
    loopEndMs: Long?,
    mediaInfo: PlayerMediaInfo,
    onSelectAspect: (PlayerAspectMode) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onOpenSubtitleStudio: () -> Unit,
    onOpenExternally: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalCustomizationConfig.current.solidSurfaceLow,
        modifier = Modifier.testTag("player_more_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.player_more_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Aspect Ratio",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.secondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlayerAspectMode.entries.forEach { mode ->
                    FilterChip(
                        selected = aspectMode == mode,
                        onClick = { onSelectAspect(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.player_ab_loop_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (loopStartMs != null || loopEndMs != null) {
                    Text(
                        text = "${loopStartMs?.let(::formatPlayerMs) ?: "—"} → ${loopEndMs?.let(::formatPlayerMs) ?: "—"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSetLoopA,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_set_loop_a")
                ) { Text("Set A") }
                OutlinedButton(
                    onClick = onSetLoopB,
                    enabled = loopStartMs != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_set_loop_b")
                ) { Text("Set B") }
                OutlinedButton(
                    onClick = onClearLoop,
                    enabled = loopStartMs != null || loopEndMs != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_clear_loop")
                ) { Text("Clear") }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.player_sleep_timer_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (sleepTimerRemainingLabel != null) {
                    Text(
                        text = sleepTimerRemainingLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SleepTimerOption.entries.forEach { opt ->
                    FilterChip(
                        selected = selectedSleepOption == opt,
                        onClick = { onSelectSleepTimer(opt) },
                        label = { Text(opt.label) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.player_media_info_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MediaInfoRow("Resolution", mediaInfo.resolution)
                    MediaInfoRow("Frame Rate", mediaInfo.frameRate)
                    MediaInfoRow("Video Codec", mediaInfo.videoCodec)
                    MediaInfoRow("Audio", "${mediaInfo.audioCodec} (${mediaInfo.audioChannels})")
                    MediaInfoRow("File Size", formatBytes(mediaInfo.fileSizeBytes))
                    MediaInfoRow("Subtitles", "${mediaInfo.subtitleCount} track${if (mediaInfo.subtitleCount == 1) "" else "s"}")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSubtitleStudio()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sub Style", maxLines = 1)
                }
                Button(
                    onClick = {
                        onDismiss()
                        onOpenExternally()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("External", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MediaInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlayerTrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

fun formatPlayerMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

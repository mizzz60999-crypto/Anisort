package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.provider.OpenableColumns
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.LibraryEpisode
import com.example.data.PlaybackPositionEntity
import com.example.data.SkipInterval
import com.example.data.SubtitleEdgeStyle
import com.example.data.SubtitleStyleSettings
import com.example.data.VideoPlaybackPrefsEntity
import com.example.data.argbLongToAndroidColor
import com.example.parser.AnimeFilenameParser
import com.example.parser.EpisodeAnalyzer
import com.example.parser.LibraryStatsCalculator
import com.example.ui.components.PlayerAspectMode
import com.example.ui.components.PlayerMediaInfo
import com.example.ui.components.PlayerMoreSheet
import com.example.ui.components.PlayerPlaylistSheet
import com.example.ui.components.PlayerSelectableTrack
import com.example.ui.components.PlayerSpeedSheet
import com.example.ui.components.PlayerTracksSheet
import com.example.ui.components.SleepTimerOption
import com.example.ui.components.SubtitleOverlay
import com.example.ui.components.SubtitleStudioSheet
import com.example.ui.components.formatPlayerMs
import com.example.ui.player.AnimeAudioDspProcessor
import com.example.ui.player.AnimeUpscaleMode
import com.example.ui.player.UpscaleRuntimeState
import com.example.ui.player.buildUpscaleEffects
import com.example.ui.player.AudioModePreset
import com.example.ui.player.DetectedAudioDevice
import com.example.ui.player.EarbudDeviceDetector
import com.example.ui.player.EarbudProfile
import com.example.ui.player.PlayerAudioEngine
import com.example.ui.player.WatchedGuard
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class PlayerLaunchRequest(
    val seriesName: String,
    val playlist: List<LibraryEpisode>,
    val startIndex: Int,
    val allFolderFiles: List<LibraryEpisode>
)

private enum class ActiveDragGesture {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SCRUB
}

@OptIn(UnstableApi::class)
private class OffsetTextRenderer(
    private val delegate: Renderer,
    private val getOffsetUs: () -> Long
) : Renderer by delegate {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        val shifted = (positionUs - getOffsetUs()).coerceAtLeast(0L)
        delegate.render(shifted, elapsedRealtimeUs)
    }

    override fun resetPosition(positionUs: Long) {
        val shifted = (positionUs - getOffsetUs()).coerceAtLeast(0L)
        delegate.resetPosition(shifted)
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AnimePlayerScreen(
    request: PlayerLaunchRequest,
    watchedKeys: Set<String>,
    playbackPositions: Map<String, PlaybackPositionEntity> = emptyMap(),
    subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
    skipOpSeconds: Int = 85,
    autoPlayNext: Boolean = true,
    onUpdateSubtitleStyle: (SubtitleStyleSettings) -> Unit = {},
    onUpdateSkipOpSeconds: (Int) -> Unit = {},
    onUpdateAutoPlayNext: (Boolean) -> Unit = {},
    getSavedPositionMs: suspend (seriesName: String, fileName: String) -> Long,
    getVideoPrefs: suspend (seriesName: String, fileName: String) -> VideoPlaybackPrefsEntity? = { _, _ -> null },
    onSaveVideoPrefs: (VideoPlaybackPrefsEntity) -> Unit = {},
    getSkipTimes: suspend (seriesName: String, fileName: String, episodeLengthSec: Double) -> SkipInterval? = { _, _, _ -> null },
    onSavePosition: (seriesName: String, fileName: String, positionMs: Long, durationMs: Long) -> Unit,
    onMarkWatched: (seriesName: String, fileName: String) -> Unit,
    onToggleWatched: (seriesName: String, fileName: String) -> Unit,
    onCleanupOnExit: () -> Unit = {},
    onClose: () -> Unit,
    onOpenExternally: (LibraryEpisode) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxMusicVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val latestStyle by rememberUpdatedState(subtitleStyle)
    val latestSkipOpSeconds by rememberUpdatedState(skipOpSeconds)
    val latestAutoPlayNext by rememberUpdatedState(autoPlayNext)

    var currentIndex by remember(request) {
        mutableIntStateOf(request.startIndex.coerceIn(0, (request.playlist.size - 1).coerceAtLeast(0)))
    }
    val currentEpisode = request.playlist.getOrNull(currentIndex) ?: run {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderValue by remember { mutableFloatStateOf(0f) }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(PlayerAspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isHoldSpeedActive by remember { mutableStateOf(false) }
    var audioBoostPercent by remember { mutableIntStateOf(100) }
    var privacyFocusEnabled by remember { mutableStateOf(false) }
    var spatial3dEnabled by remember { mutableStateOf(false) }
    var audioModePreset by remember { mutableStateOf(AudioModePreset.STRONG) }
    var selectedEarbudProfile by remember { mutableStateOf(EarbudProfile.AUTO) }
    var detectedAudioDevice by remember { mutableStateOf(EarbudDeviceDetector.detectCurrentOutput(context)) }
    var upscaleMode by remember { mutableStateOf(AnimeUpscaleMode.OFF) }
    var lastAppliedUpscaleMode by remember { mutableStateOf(AnimeUpscaleMode.OFF) }
    var upscaleCompareSplit by remember { mutableStateOf(false) }
    val upscaleRuntimeState = remember { UpscaleRuntimeState() }
    var hasAppliedUpscaleOnce by remember { mutableStateOf(false) }
    var hasCustomBrightness by remember { mutableStateOf(false) }
    var activeSkipInterval by remember { mutableStateOf<SkipInterval?>(null) }
    var skipOpDismissedForEp by remember { mutableStateOf<String?>(null) }
    var skipFetchedForEp by remember { mutableStateOf<String?>(null) }

    // Sheets
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showSubtitleStudio by remember { mutableStateOf(false) }

    // Subtitle cues & extra loaded external subtitle configs
    var currentCueLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var hasBitmapCues by remember { mutableStateOf(false) }
    var manualSubsByEpisode by remember { mutableStateOf<Map<String, List<MediaItem.SubtitleConfiguration>>>(emptyMap()) }

    // Tracks & media stats
    var audioTracks by remember { mutableStateOf<List<PlayerSelectableTrack>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<PlayerSelectableTrack>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var mediaInfo by remember { mutableStateOf(PlayerMediaInfo()) }

    // Resume / feedback / auto-next / loop / sleep timer
    var resumeBannerMs by remember { mutableStateOf<Long?>(null) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackDir by remember { mutableIntStateOf(0) } // -1 left, 1 right, 0 center
    var aspectFeedbackText by remember { mutableStateOf<String?>(null) }
    var autoMarkedEpisodes by remember(request) { mutableStateOf<Set<String>>(emptySet()) }
    var autoPlayCountdownSec by remember { mutableStateOf<Int?>(null) }
    var autoPlayCancelled by remember { mutableStateOf(false) }
    var loopStartMs by remember { mutableStateOf<Long?>(null) }
    var loopEndMs by remember { mutableStateOf<Long?>(null) }
    var sleepTimerEndEpochMs by remember { mutableStateOf<Long?>(null) }
    var sleepAtEndOfEpisode by remember { mutableStateOf(false) }
    var sleepRemainingLabel by remember { mutableStateOf<String?>(null) }
    var statusToastText by remember { mutableStateOf<String?>(null) }

    // Gesture HUD state
    var brightnessFraction by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        mutableFloatStateOf(if (current in 0f..1f) current else 0.5f)
    }
    var volumeFraction by remember {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf((current.toFloat() / maxMusicVolume.toFloat()).coerceIn(0f, 1f))
    }
    var activeHudGesture by remember { mutableStateOf(ActiveDragGesture.NONE) }
    var hudScrubTargetMs by remember { mutableLongStateOf(0L) }
    var hudScrubDeltaMs by remember { mutableLongStateOf(0L) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val audioEngine = remember(context) { PlayerAudioEngine(context) }
    val audioDspProcessor = remember { AnimeAudioDspProcessor() }
    var naturalAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var selectedSleepOption by remember { mutableStateOf(SleepTimerOption.OFF) }
    var lastSyncedDelayMs by remember { mutableLongStateOf(subtitleStyle.subtitleDelayMs) }

    val exoPlayer = remember(context) {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? {
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioDspProcessor))
                    .build()
            }

            override fun buildTextRenderers(
                ctx: Context,
                output: TextOutput,
                outputLooper: android.os.Looper,
                extensionRendererMode: Int,
                out: java.util.ArrayList<Renderer>
            ) {
                val tempOut = java.util.ArrayList<Renderer>()
                super.buildTextRenderers(ctx, output, outputLooper, extensionRendererMode, tempOut)
                tempOut.forEach { renderer ->
                    out.add(OffsetTextRenderer(renderer) { latestStyle.subtitleDelayMs * 1000L })
                }
            }
        }.setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory)
            .build()
            .apply { playWhenReady = true }
    }

    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)

    fun showTransientToast(msg: String) {
        statusToastText = msg
    }

    fun applyAudioEffects() {
        val activeEarbud = EarbudProfile.resolveActive(selectedEarbudProfile, detectedAudioDevice.matchedProfile)
        audioDspProcessor.privacyEnabled = privacyFocusEnabled
        audioDspProcessor.spatialEnabled = spatial3dEnabled && !privacyFocusEnabled
        audioDspProcessor.preset = audioModePreset
        audioDspProcessor.activeEarbudProfile = activeEarbud
        audioEngine.apply(
            sessionId = exoPlayer.audioSessionId,
            boostPercent = audioBoostPercent,
            privacyFocus = privacyFocusEnabled,
            spatial3d = spatial3dEnabled,
            preset = audioModePreset
        )
    }

    // Live permission-free Bluetooth / BLE / USB-C / wired earbud detection
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                val updated = EarbudDeviceDetector.detectCurrentOutput(context)
                val changed = updated != detectedAudioDevice
                detectedAudioDevice = updated
                val resolved = EarbudProfile.resolveActive(selectedEarbudProfile, updated.matchedProfile)
                audioDspProcessor.activeEarbudProfile = resolved
                if (changed && updated.isHeadphoneOrEarbud && selectedEarbudProfile == EarbudProfile.AUTO) {
                    showTransientToast(
                        if (resolved != EarbudProfile.STANDARD) "Earbuds tuned: ${resolved.displayName}"
                        else "Connected: ${updated.deviceName}"
                    )
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                val updated = EarbudDeviceDetector.detectCurrentOutput(context)
                detectedAudioDevice = updated
                audioDspProcessor.activeEarbudProfile =
                    EarbudProfile.resolveActive(selectedEarbudProfile, updated.matchedProfile)
            }
        }
        val mainHandler = Handler(Looper.getMainLooper())
        audioManager.registerAudioDeviceCallback(callback, mainHandler)
        onDispose {
            runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
        }
    }

    fun applyUpscalePipeline(newMode: AnimeUpscaleMode) {
        upscaleRuntimeState.splitCompare = upscaleCompareSplit
        val wasPlaying = exoPlayer.playWhenReady
        val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val curItem = exoPlayer.currentMediaItem
        val hadActivePipeline = hasAppliedUpscaleOnce
        if (newMode != AnimeUpscaleMode.OFF) {
            hasAppliedUpscaleOnce = true
        }
        runCatching {
            val effects = buildUpscaleEffects(newMode, upscaleRuntimeState)
            if (curItem != null && exoPlayer.playbackState != Player.STATE_IDLE) {
                exoPlayer.stop()
                exoPlayer.setVideoEffects(effects)
                exoPlayer.setMediaItem(curItem, savedPos)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = wasPlaying
            } else if (newMode != AnimeUpscaleMode.OFF || hadActivePipeline) {
                exoPlayer.setVideoEffects(effects)
            }
        }.onFailure { err ->
            android.util.Log.e("AnimeUpscale", "Failed to apply upscaler mode $newMode", err)
            upscaleMode = AnimeUpscaleMode.OFF
            lastAppliedUpscaleMode = AnimeUpscaleMode.OFF
            upscaleCompareSplit = false
            upscaleRuntimeState.splitCompare = false
            showTransientToast("GPU Upscaler unavailable on this decoder")
        }
    }

    // Mode change requires stop() -> setVideoEffects() -> prepare() in Media3 1.6.x
    LaunchedEffect(upscaleMode) {
        if (upscaleMode == lastAppliedUpscaleMode) return@LaunchedEffect
        lastAppliedUpscaleMode = upscaleMode
        applyUpscalePipeline(upscaleMode)
    }

    // Split-Screen Compare updates a @Volatile GL flag instantaneously (zero rebuffer)
    LaunchedEffect(upscaleCompareSplit) {
        upscaleRuntimeState.splitCompare = upscaleCompareSplit
        if (upscaleMode != AnimeUpscaleMode.OFF && !exoPlayer.isPlaying && exoPlayer.playbackState != Player.STATE_IDLE) {
            exoPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    fun persistVideoPrefs() {
        val epKey = LibraryStatsCalculator.buildWatchedKey(request.seriesName, currentEpisode.name)
        onSaveVideoPrefs(
            VideoPlaybackPrefsEntity(
                episodeKey = epKey,
                volumeBoostPercent = audioBoostPercent,
                brightnessLevel = if (hasCustomBrightness) brightnessFraction else -1f,
                playbackSpeed = playbackSpeed,
                aspectRatioMode = aspectMode.name,
                subtitleDelayMs = latestStyle.subtitleDelayMs,
                privacyFocusEnabled = privacyFocusEnabled,
                spatial3dEnabled = spatial3dEnabled
            )
        )
    }

    fun applyBoostPercent(percent: Int) {
        audioBoostPercent = percent.coerceIn(100, 200)
        applyAudioEffects()
        persistVideoPrefs()
    }

    fun refreshTracksAndInfo() {
        val tracks = exoPlayer.currentTracks
        val audio = mutableListOf<PlayerSelectableTrack>()
        val subs = mutableListOf<PlayerSelectableTrack>()
        var anySubSelected = false
        var vCodec = "—"
        var resolution = "—"
        var fps = "—"
        var aCodec = "—"
        var aChannels = "—"

        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i)) {
                            val fmt = group.getTrackFormat(i)
                            vCodec = fmt.codecs?.uppercase()
                                ?: fmt.sampleMimeType?.substringAfter('/')?.uppercase()
                                ?: "—"
                            if (fmt.width > 0 && fmt.height > 0) resolution = "${fmt.width}×${fmt.height}"
                            if (fmt.frameRate > 0f) fps = "${"%.2f".format(fmt.frameRate)} fps"
                            break
                        }
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val label = formatTrackLabel(fmt.label, fmt.language, "Audio ${audio.size + 1}")
                        val sel = group.isTrackSelected(i)
                        if (sel) {
                            aCodec = fmt.sampleMimeType?.substringAfter('/')?.uppercase() ?: "—"
                            aChannels = when (fmt.channelCount) {
                                1 -> "Mono"
                                2 -> "Stereo"
                                6 -> "5.1"
                                8 -> "7.1"
                                else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else "—"
                            }
                        }
                        audio += PlayerSelectableTrack(label, group, i, sel)
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val label = formatTrackLabel(fmt.label, fmt.language, "Subtitle ${subs.size + 1}")
                        val sel = group.isTrackSelected(i)
                        if (sel) anySubSelected = true
                        subs += PlayerSelectableTrack(label, group, i, sel)
                    }
                }
            }
        }
        audioTracks = audio
        subtitleTracks = subs
        subtitlesDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            (subs.isNotEmpty() && !anySubSelected)
        mediaInfo = PlayerMediaInfo(
            videoCodec = vCodec,
            resolution = resolution,
            frameRate = fps,
            audioCodec = aCodec,
            audioChannels = aChannels,
            fileSizeBytes = currentEpisode.sizeBytes,
            subtitleCount = subs.size
        )
    }

    fun persistCurrentPosition() {
        val pos = exoPlayer.currentPosition
        val dur = exoPlayer.duration
        if (dur > 0L) {
            onSavePosition(request.seriesName, currentEpisode.name, pos, dur)
        }
    }

    fun closePlayer() {
        persistCurrentPosition()
        persistVideoPrefs()
        onClose()
    }

    fun buildMediaItemForCurrent(extraSubs: List<MediaItem.SubtitleConfiguration> = emptyList()): MediaItem {
        val companionSubs = findCompanionSubtitles(currentEpisode, request.allFolderFiles)
        val mergedSubs = (companionSubs + extraSubs).distinctBy { it.uri }
        val builder = MediaItem.Builder()
            .setUri(currentEpisode.uri)
            .setMimeType(currentEpisode.mimeType.takeIf { it.startsWith("video/") })
        if (mergedSubs.isNotEmpty()) {
            builder.setSubtitleConfigurations(mergedSubs)
        }
        return builder.build()
    }

    val loadSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val docName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "External Subtitle"
        val ext = docName.substringAfterLast('.', "").lowercase()
        val mime = when (ext) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "vtt" -> MimeTypes.TEXT_VTT
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val config = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLabel(docName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val key = currentEpisode.uri.toString()
        val updatedList = (manualSubsByEpisode[key].orEmpty() + config).distinctBy { it.uri }
        manualSubsByEpisode = manualSubsByEpisode + (key to updatedList)

        val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = exoPlayer.playWhenReady
        exoPlayer.setMediaItem(buildMediaItemForCurrent(updatedList), resumePos)
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
        showTransientToast("Loaded subtitle: $docName")
    }

    BackHandler { closePlayer() }

    // Manage immersive system bars & restore orientation + brightness on exit
    DisposableEffect(activity, view) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = originalBrightness
                win.attributes = attrs
            }
        }
    }

    // Load current episode + companion subtitles + saved resume position
    LaunchedEffect(currentIndex, request) {
        errorMessage = null
        isEnded = false
        isBuffering = true
        positionMs = 0L
        durationMs = 0L
        currentCueLines = emptyList()
        hasBitmapCues = false
        loopStartMs = null
        loopEndMs = null
        autoPlayCountdownSec = null
        autoPlayCancelled = false
        resumeBannerMs = null
        activeSkipInterval = null
        skipOpDismissedForEp = null
        skipFetchedForEp = null

        // Restore per-video saved playback details (volume boost, brightness, speed, aspect, audio modes)
        val savedPrefs = getVideoPrefs(request.seriesName, currentEpisode.name)
        if (savedPrefs != null) {
            audioBoostPercent = savedPrefs.volumeBoostPercent.coerceIn(100, 200)
            privacyFocusEnabled = savedPrefs.privacyFocusEnabled
            spatial3dEnabled = savedPrefs.spatial3dEnabled && !savedPrefs.privacyFocusEnabled
            playbackSpeed = savedPrefs.playbackSpeed.coerceIn(0.25f, 3.0f)
            aspectMode = runCatching { PlayerAspectMode.valueOf(savedPrefs.aspectRatioMode) }
                .getOrDefault(PlayerAspectMode.FIT)
            if (savedPrefs.brightnessLevel in 0.02f..1f) {
                hasCustomBrightness = true
                brightnessFraction = savedPrefs.brightnessLevel
                activity?.window?.let { win ->
                    val attrs = win.attributes
                    attrs.screenBrightness = savedPrefs.brightnessLevel
                    win.attributes = attrs
                }
            } else {
                hasCustomBrightness = false
            }
            if (savedPrefs.subtitleDelayMs != latestStyle.subtitleDelayMs) {
                onUpdateSubtitleStyle(latestStyle.copy(subtitleDelayMs = savedPrefs.subtitleDelayMs))
            }
        } else {
            audioBoostPercent = 100
            privacyFocusEnabled = false
            spatial3dEnabled = false
            hasCustomBrightness = false
            playbackSpeed = 1.0f
            aspectMode = PlayerAspectMode.FIT
        }
        applyAudioEffects()

        val extraSubs = manualSubsByEpisode[currentEpisode.uri.toString()].orEmpty()
        val savedPos = getSavedPositionMs(request.seriesName, currentEpisode.name)
        val item = buildMediaItemForCurrent(extraSubs)
        if (savedPos >= 5_000L) {
            exoPlayer.setMediaItem(item, savedPos)
            resumeBannerMs = savedPos
        } else {
            exoPlayer.setMediaItem(item, 0L)
        }
        // Media3 requires setVideoEffects() BEFORE prepare()
        if (upscaleMode != AnimeUpscaleMode.OFF || hasAppliedUpscaleOnce) {
            upscaleRuntimeState.splitCompare = upscaleCompareSplit
            exoPlayer.setVideoEffects(buildUpscaleEffects(upscaleMode, upscaleRuntimeState))
            lastAppliedUpscaleMode = upscaleMode
        }
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // ExoPlayer listener + lifecycle + release
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0 && videoSize.width > 0) {
                    naturalAspectRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                applyAudioEffects()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    durationMs = dur
                    refreshTracksAndInfo()
                    applyAudioEffects()
                    if (dur >= 30_000L && skipFetchedForEp != currentEpisode.name) {
                        skipFetchedForEp = currentEpisode.name
                        scope.launch {
                            activeSkipInterval = getSkipTimes(request.seriesName, currentEpisode.name, dur / 1000.0)
                        }
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    onSavePosition(request.seriesName, currentEpisode.name, 0L, dur)
                    if (WatchedGuard.shouldMarkWatchedOnEnd(dur) && currentEpisode.name !in autoMarkedEpisodes) {
                        autoMarkedEpisodes = autoMarkedEpisodes + currentEpisode.name
                        onMarkWatched(request.seriesName, currentEpisode.name)
                    }
                    if (sleepAtEndOfEpisode) {
                        sleepAtEndOfEpisode = false
                        sleepTimerEndEpochMs = null
                        sleepRemainingLabel = null
                        selectedSleepOption = SleepTimerOption.OFF
                        showTransientToast("Sleep timer paused playback")
                    } else if (latestAutoPlayNext && currentIndex < request.playlist.lastIndex && !autoPlayCancelled) {
                        autoPlayCountdownSec = 5
                    }
                    showControls = true
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracksAndInfo()
            }

            override fun onCues(cueGroup: CueGroup) {
                var bitmapDetected = false
                val textLines = buildList {
                    for (cue in cueGroup.cues) {
                        if (cue.bitmap != null) bitmapDetected = true
                        val txt = cue.text?.toString()?.trim()
                        if (!txt.isNullOrEmpty()) add(txt)
                    }
                }
                hasBitmapCues = bitmapDetected
                currentCueLines = textLines
            }

            override fun onPlayerError(error: PlaybackException) {
                val isEffectsError = error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED ||
                    generateSequence(error.cause) { it.cause }.any {
                        it.javaClass.name.contains("VideoFrameProcessing", ignoreCase = true) ||
                            it.javaClass.name.contains("GlUtil", ignoreCase = true)
                    }
                if (upscaleMode != AnimeUpscaleMode.OFF && isEffectsError) {
                    val reason = error.cause?.message ?: error.errorCodeName
                    android.util.Log.e("AnimeUpscale", "Video effects pipeline failed: $reason", error)
                    upscaleCompareSplit = false
                    upscaleRuntimeState.splitCompare = false
                    upscaleMode = AnimeUpscaleMode.OFF
                    lastAppliedUpscaleMode = AnimeUpscaleMode.OFF
                    val curItem = exoPlayer.currentMediaItem
                    val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val wasPlaying = exoPlayer.playWhenReady
                    runCatching {
                        exoPlayer.stop()
                        exoPlayer.setVideoEffects(emptyList())
                        if (curItem != null) {
                            exoPlayer.setMediaItem(curItem, savedPos)
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = wasPlaying
                        }
                    }
                    showTransientToast("Upscaler disabled: GPU shader error ($reason)")
                    return
                }
                isBuffering = false
                errorMessage = "This video format couldn't be played by the built-in player. Try opening it in an external player like VLC or MX Player."
                showControls = true
            }
        }
        exoPlayer.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                persistCurrentPosition()
                persistVideoPrefs()
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            persistCurrentPosition()
            persistVideoPrefs()
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            audioEngine.release()
            exoPlayer.release()
            onCleanupOnExit()
        }
    }

    // Periodic progress ticker + A-B Loop + Sleep Timer + auto-save + auto-mark watched at 85%
    LaunchedEffect(exoPlayer, currentIndex, loopStartMs, loopEndMs, sleepTimerEndEpochMs, sleepAtEndOfEpisode) {
        var tick = 0
        while (true) {
            if (!isSeeking) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                positionMs = pos
                if (dur > 0L) {
                    durationMs = dur
                    val startA = loopStartMs
                    val endB = loopEndMs
                    if (startA != null && endB != null && endB > startA + 500L && pos >= endB) {
                        exoPlayer.seekTo(startA)
                        positionMs = startA
                    }
                    val readyOrPlaying = exoPlayer.isPlaying || exoPlayer.playbackState == Player.STATE_READY
                    if (WatchedGuard.shouldAutoMarkWatched(pos, dur, readyOrPlaying, isSeeking) &&
                        currentEpisode.name !in autoMarkedEpisodes
                    ) {
                        autoMarkedEpisodes = autoMarkedEpisodes + currentEpisode.name
                        onMarkWatched(request.seriesName, currentEpisode.name)
                    }
                    if (tick % 10 == 0 && exoPlayer.isPlaying) {
                        onSavePosition(request.seriesName, currentEpisode.name, pos, dur)
                    }
                }
            }
            sleepTimerEndEpochMs?.let { endEpoch ->
                val remMs = endEpoch - System.currentTimeMillis()
                if (remMs <= 0L) {
                    sleepTimerEndEpochMs = null
                    sleepRemainingLabel = null
                    selectedSleepOption = SleepTimerOption.OFF
                    exoPlayer.pause()
                    showControls = true
                    showTransientToast("Sleep timer paused playback")
                } else {
                    val remSec = (remMs / 1000L).coerceAtLeast(1L)
                    sleepRemainingLabel = "${remSec / 60}:${"%02d".format(remSec % 60)}"
                }
            } ?: run {
                sleepRemainingLabel = if (sleepAtEndOfEpisode) "End of Ep" else null
            }
            tick++
            delay(300L)
        }
    }

    // Auto-play next episode countdown
    LaunchedEffect(autoPlayCountdownSec) {
        val sec = autoPlayCountdownSec ?: return@LaunchedEffect
        if (sec <= 0) {
            autoPlayCountdownSec = null
            if (currentIndex < request.playlist.lastIndex) {
                persistCurrentPosition()
                currentIndex++
            }
        } else {
            delay(1000L)
            autoPlayCountdownSec = sec - 1
        }
    }

    val anySheetOpen = showTracksSheet || showSpeedSheet || showPlaylistSheet || showMoreSheet || showSubtitleStudio

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(showControls, isPlaying, isLocked, anySheetOpen, errorMessage, activeHudGesture) {
        if (showControls && isPlaying && !isLocked && !anySheetOpen && errorMessage == null && activeHudGesture == ActiveDragGesture.NONE) {
            delay(4_000L)
            showControls = false
        }
    }

    // Auto-clear transient pills
    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(900L)
            seekFeedbackText = null
        }
    }
    LaunchedEffect(aspectFeedbackText) {
        if (aspectFeedbackText != null) {
            delay(1200L)
            aspectFeedbackText = null
        }
    }
    LaunchedEffect(statusToastText) {
        if (statusToastText != null) {
            delay(2200L)
            statusToastText = null
        }
    }
    LaunchedEffect(resumeBannerMs) {
        if (resumeBannerMs != null) {
            delay(5000L)
            resumeBannerMs = null
        }
    }

    // Sync SubtitleView styling whenever subtitleStyle or hasBitmapCues changes
    val useNativeSubtitleView = subtitleStyle.respectEmbeddedStyles || hasBitmapCues
    LaunchedEffect(playerViewRef, subtitleStyle, useNativeSubtitleView) {
        playerViewRef?.subtitleView?.let { sv ->
            sv.visibility = if (useNativeSubtitleView) View.VISIBLE else View.GONE
            if (useNativeSubtitleView) {
                val fg = argbLongToAndroidColor(subtitleStyle.textColorArgb, subtitleStyle.textOpacity)
                val bg = argbLongToAndroidColor(subtitleStyle.bgColorArgb, subtitleStyle.bgOpacity)
                val edgeColor = argbLongToAndroidColor(subtitleStyle.outlineColorArgb, subtitleStyle.textOpacity)
                val edgeType = when (subtitleStyle.edgeStyle) {
                    SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
                    SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                    SubtitleEdgeStyle.DROP_SHADOW, SubtitleEdgeStyle.GLOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                    SubtitleEdgeStyle.RAISED -> CaptionStyleCompat.EDGE_TYPE_RAISED
                    SubtitleEdgeStyle.DEPRESSED -> CaptionStyleCompat.EDGE_TYPE_DEPRESSED
                }
                val typeface = subtitleStyle.fontFamily.toTypeface(subtitleStyle.isBold, subtitleStyle.isItalic)
                sv.setStyle(
                    CaptionStyleCompat(
                        fg,
                        bg,
                        AndroidColor.TRANSPARENT,
                        edgeType,
                        edgeColor,
                        typeface
                    )
                )
                sv.setApplyEmbeddedStyles(subtitleStyle.respectEmbeddedStyles)
                sv.setApplyEmbeddedFontSizes(subtitleStyle.respectEmbeddedStyles)
                sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleStyle.fontSizeSp)
                sv.setBottomPaddingFraction(subtitleStyle.bottomPaddingPercent)
            }
        }
    }

    // Snap subtitle renderer cleanly when sync delay changes mid-playback
    LaunchedEffect(subtitleStyle.subtitleDelayMs) {
        if (subtitleStyle.subtitleDelayMs == lastSyncedDelayMs) return@LaunchedEffect
        delay(250L)
        lastSyncedDelayMs = subtitleStyle.subtitleDelayMs
        if (!isSeeking && exoPlayer.playbackState == Player.STATE_READY) {
            exoPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    val isWatched = remember(watchedKeys, request.seriesName, currentEpisode.name) {
        LibraryStatsCalculator.buildWatchedKey(request.seriesName, currentEpisode.name) in watchedKeys
    }
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex < request.playlist.lastIndex
    val nearEnd = durationMs > 0L && (isEnded || (durationMs - positionMs) <= 90_000L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("anime_player_root")
    ) {
        // Video surface with custom aspect ratio support
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    playerViewRef = this
                }
            },
            update = { pv ->
                val targetResize = when (aspectMode) {
                    PlayerAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    PlayerAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    PlayerAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    PlayerAspectMode.FIXED_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                    PlayerAspectMode.FIXED_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                }
                pv.resizeMode = targetResize
                val contentFrame = pv.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                when (aspectMode) {
                    PlayerAspectMode.FIXED_16_9 -> contentFrame?.setAspectRatio(16f / 9f)
                    PlayerAspectMode.FIXED_4_3 -> contentFrame?.setAspectRatio(4f / 3f)
                    else -> if (naturalAspectRatio > 0f) contentFrame?.setAspectRatio(naturalAspectRatio)
                }
                if (pv.player !== exoPlayer) pv.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // High-customization Compose subtitle renderer (active when not using embedded ASS/bitmap rendering)
        if (!useNativeSubtitleView && !subtitlesDisabled) {
            SubtitleOverlay(
                cueLines = currentCueLines,
                style = subtitleStyle,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Unified VLC-class gesture layer (tap, cumulative double-tap seek, hold-to-2x, brightness, volume, horizontal scrub)
        val doubleTapAccum = remember { intArrayOf(0, 0) } // [direction (-1/1), totalSeconds]
        val lastTapAtMs = remember { longArrayOf(0L) }
        val lastTapX = remember { floatArrayOf(0f) }
        val tapJobRef = remember { arrayOfNulls<Job>(1) }
        val clearHudJobRef = remember { arrayOfNulls<Job>(1) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(exoPlayer, activity, maxMusicVolume) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val heightPx = size.height.toFloat().coerceAtLeast(1f)
                        var dragMode = ActiveDragGesture.NONE
                        var longPressActive = false
                        var startBrightness = brightnessFraction
                        var startVolume = volumeFraction
                        val startMediaPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val durMs = exoPlayer.duration.coerceAtLeast(0L)

                        val longPressJob = scope.launch {
                            delay(430L)
                            if (!latestIsLocked && dragMode == ActiveDragGesture.NONE && exoPlayer.isPlaying) {
                                longPressActive = true
                                isHoldSpeedActive = true
                                exoPlayer.setPlaybackSpeed(2.0f)
                            }
                        }

                        var released = false
                        var totalMoved = false
                        while (!released) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                released = true
                                longPressJob.cancel()
                                if (longPressActive) {
                                    isHoldSpeedActive = false
                                    exoPlayer.setPlaybackSpeed(latestPlaybackSpeed)
                                } else if (dragMode == ActiveDragGesture.SCRUB) {
                                    exoPlayer.seekTo(hudScrubTargetMs)
                                    positionMs = hudScrubTargetMs
                                    activeHudGesture = ActiveDragGesture.NONE
                                } else if (dragMode != ActiveDragGesture.NONE) {
                                    clearHudJobRef[0]?.cancel()
                                    clearHudJobRef[0] = scope.launch {
                                        delay(650L)
                                        activeHudGesture = ActiveDragGesture.NONE
                                    }
                                } else if (!totalMoved) {
                                    // Handle single vs cumulative double-tap
                                    val now = System.currentTimeMillis()
                                    val isLeft = startPos.x < widthPx / 2f
                                    val dir = if (isLeft) -1 else 1
                                    val sameSide = abs(startPos.x - lastTapX[0]) < widthPx * 0.45f
                                    if (!latestIsLocked && now - lastTapAtMs[0] < 320L && sameSide) {
                                        tapJobRef[0]?.cancel()
                                        if (doubleTapAccum[0] == dir) {
                                            doubleTapAccum[1] += 10
                                        } else {
                                            doubleTapAccum[0] = dir
                                            doubleTapAccum[1] = 10
                                        }
                                        val deltaMs = dir * 10_000L
                                        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        seekFeedbackDir = dir
                                        seekFeedbackText = "${if (dir < 0) "-" else "+"}${doubleTapAccum[1]}s"
                                    } else {
                                        doubleTapAccum[0] = 0
                                        doubleTapAccum[1] = 0
                                        tapJobRef[0]?.cancel()
                                        tapJobRef[0] = scope.launch {
                                            delay(260L)
                                            showControls = !showControls
                                        }
                                    }
                                    lastTapAtMs[0] = now
                                    lastTapX[0] = startPos.x
                                }
                            } else {
                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                if (!totalMoved && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                    totalMoved = true
                                    longPressJob.cancel()
                                    if (!latestIsLocked && !longPressActive) {
                                        dragMode = if (abs(dx) > abs(dy) * 1.15f && durMs > 0L) {
                                            ActiveDragGesture.SCRUB
                                        } else if (startPos.x < widthPx / 2f) {
                                            startBrightness = brightnessFraction
                                            ActiveDragGesture.BRIGHTNESS
                                        } else {
                                            startVolume = volumeFraction
                                            ActiveDragGesture.VOLUME
                                        }
                                        clearHudJobRef[0]?.cancel()
                                        activeHudGesture = dragMode
                                    }
                                }
                                if (dragMode != ActiveDragGesture.NONE) {
                                    change.consume()
                                    when (dragMode) {
                                        ActiveDragGesture.BRIGHTNESS -> {
                                            val delta = (-dy / (heightPx * 0.72f))
                                            val next = (startBrightness + delta).coerceIn(0.02f, 1f)
                                            brightnessFraction = next
                                            hasCustomBrightness = true
                                            activity?.window?.let { win ->
                                                val attrs = win.attributes
                                                attrs.screenBrightness = next
                                                win.attributes = attrs
                                            }
                                            persistVideoPrefs()
                                        }

                                        ActiveDragGesture.VOLUME -> {
                                            val delta = (-dy / (heightPx * 0.72f))
                                            val next = (startVolume + delta).coerceIn(0f, 1f)
                                            volumeFraction = next
                                            val targetStep = (next * maxMusicVolume).roundToInt().coerceIn(0, maxMusicVolume)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                        }

                                        ActiveDragGesture.SCRUB -> {
                                            val deltaMs = ((dx / widthPx) * 120_000f).toLong() // full width = ±2 min
                                            val target = (startMediaPosMs + deltaMs).coerceIn(0L, durMs)
                                            hudScrubTargetMs = target
                                            hudScrubDeltaMs = target - startMediaPosMs
                                        }

                                        ActiveDragGesture.NONE -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
        )

        // Hold-to-2x top speed pill
        AnimatedVisibility(
            visible = isHoldSpeedActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 18.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.FastForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "2.0x Speed",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
        }

        // Left / Right vertical HUD bar for Brightness & Volume
        AnimatedVisibility(
            visible = activeHudGesture == ActiveDragGesture.BRIGHTNESS,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            VerticalHudMeter(
                fraction = brightnessFraction,
                label = "${(brightnessFraction * 100).roundToInt()}%",
                icon = Icons.Filled.BrightnessHigh
            )
        }
        AnimatedVisibility(
            visible = activeHudGesture == ActiveDragGesture.VOLUME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            VerticalHudMeter(
                fraction = volumeFraction,
                label = "${(volumeFraction * 100).roundToInt()}%",
                icon = if (volumeFraction <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
            )
        }

        // Horizontal Scrub Preview pill
        AnimatedVisibility(
            visible = activeHudGesture == ActiveDragGesture.SCRUB,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.80f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formatPlayerMs(hudScrubTargetMs),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    val sign = if (hudScrubDeltaMs >= 0) "+" else "-"
                    Text(
                        text = "[$sign${formatPlayerMs(abs(hudScrubDeltaMs))}]",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Directional double-tap / button seek feedback pill (-10s left, +10s right, OP center)
        val seekAlign = when (seekFeedbackDir) {
            -1 -> Alignment.CenterStart
            1 -> Alignment.CenterEnd
            else -> Alignment.Center
        }
        val seekPadMod = when (seekFeedbackDir) {
            -1 -> Modifier.padding(start = 44.dp)
            1 -> Modifier.padding(end = 44.dp)
            else -> Modifier
        }
        AnimatedVisibility(
            visible = seekFeedbackText != null && activeHudGesture == ActiveDragGesture.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(seekAlign)
                .then(seekPadMod)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.74f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag(
                    when (seekFeedbackDir) {
                        -1 -> "seek_feedback_left"
                        1 -> "seek_feedback_right"
                        else -> "seek_feedback_center"
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (seekFeedbackDir < 0) {
                        Icon(Icons.Filled.Replay10, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Text(
                        text = seekFeedbackText.orEmpty(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    if (seekFeedbackDir > 0) {
                        Icon(Icons.Filled.Forward10, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        // Aspect ratio / transient status pill
        val topPillText = aspectFeedbackText ?: statusToastText
        AnimatedVisibility(
            visible = topPillText != null && !isHoldSpeedActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 66.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = topPillText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Resume toast banner with "Start over" action
        AnimatedVisibility(
            visible = resumeBannerMs != null && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, bottom = if (showControls && !isLocked) 136.dp else 28.dp)
        ) {
            Surface(
                color = Color(0xFF141926).copy(alpha = 0.90f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Resumed at ${formatPlayerMs(resumeBannerMs ?: 0L)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = Color.White
                    )
                    TextButton(
                        onClick = {
                            exoPlayer.seekTo(0L)
                            positionMs = 0L
                            resumeBannerMs = null
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Start over", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Loading spinner
        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
            )
        }

        // Split-screen compare label pill (Original | Upscaled)
        AnimatedVisibility(
            visible = upscaleCompareSplit && upscaleMode != AnimeUpscaleMode.OFF && !isLocked && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = if (showControls) 64.dp else 14.dp)
        ) {
            Surface(
                color = Color(0xFF0E131D).copy(alpha = 0.85f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        upscaleCompareSplit = false
                        showTransientToast("Split Compare OFF")
                    }
                    .testTag("upscale_split_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Original",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Text(
                        text = "|",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = upscaleMode.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Playback error card with external fallback
        errorMessage?.let { msg ->
            Surface(
                color = Color(0xFF141822).copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Playback error",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { closePlayer() },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Close", color = Color.White)
                        }
                        Button(
                            onClick = {
                                onOpenExternally(currentEpisode)
                                closePlayer()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("player_error_open_external")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.player_open_external))
                        }
                    }
                }
            }
        }

        // Floating unlock button when locked
        AnimatedVisibility(
            visible = isLocked && showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier.testTag("player_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.cd_player_lock),
                        tint = Color.White
                    )
                }
            }
        }

        // Skip OP / Skip ED floating button — ALWAYS visible inside theme window EVEN when locked!
        val posSec = positionMs / 1000.0
        val skipSnap = activeSkipInterval
        val opStart = skipSnap?.opStartSec
        val opEnd = skipSnap?.opEndSec
        val edStart = skipSnap?.edStartSec
        val edEnd = skipSnap?.edEndSec
        val inDetectedOp = skipSnap?.hasOp == true && opStart != null && opEnd != null &&
            posSec >= (opStart - 2.0) && posSec < (opEnd - 1.0)
        val inDetectedEd = skipSnap?.hasEd == true && edStart != null && edEnd != null &&
            posSec >= (edStart - 2.0) && posSec < (edEnd - 1.0)
        val showFallbackOpInLocked = isLocked && skipSnap?.hasOp != true &&
            durationMs >= 180_000L && posSec in 0.0..180.0 && skipOpDismissedForEp != currentEpisode.name
        val showSkipThemeButton = errorMessage == null && (inDetectedOp || inDetectedEd || showFallbackOpInLocked)
        AnimatedVisibility(
            visible = showSkipThemeButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    end = 18.dp,
                    bottom = if (showControls && !isLocked) 136.dp else 32.dp
                )
        ) {
            Button(
                onClick = {
                    val targetMs = when {
                        inDetectedOp && opEnd != null -> (opEnd * 1000.0).toLong()
                        inDetectedEd && edEnd != null -> (edEnd * 1000.0).toLong()
                        else -> (exoPlayer.currentPosition + latestSkipOpSeconds * 1000L)
                    }.coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                    exoPlayer.seekTo(targetMs)
                    positionMs = targetMs
                    seekFeedbackDir = 0
                    seekFeedbackText = when {
                        inDetectedOp && opEnd != null -> "Skipped OP"
                        inDetectedEd && edEnd != null -> "Skipped ED"
                        else -> "+${latestSkipOpSeconds}s OP"
                    }
                    if (showFallbackOpInLocked) skipOpDismissedForEp = currentEpisode.name
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("player_floating_skip_op_button")
            ) {
                Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        inDetectedOp -> "Skip OP"
                        inDetectedEd -> "Skip ED"
                        else -> "Skip OP +${latestSkipOpSeconds}s"
                    }
                )
            }
        }

        // Full overlay controls
        AnimatedVisibility(
            visible = showControls && !isLocked && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Black.copy(alpha = 0.16f),
                                Color.Black.copy(alpha = 0.22f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { closePlayer() },
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.seriesName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentEpisode.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (audioBoostPercent > 100) {
                                HudMiniTag("$audioBoostPercent%")
                            }
                            if (privacyFocusEnabled) {
                                HudMiniTag("PRIVACY")
                            } else if (spatial3dEnabled) {
                                HudMiniTag("360°")
                            }
                            if (loopStartMs != null && loopEndMs != null) {
                                HudMiniTag("A–B")
                            }
                            sleepRemainingLabel?.let { lbl ->
                                HudMiniTag(lbl)
                            }
                        }
                    }
                    if (request.playlist.size > 1) {
                        IconButton(
                            onClick = { showPlaylistSheet = true },
                            modifier = Modifier.testTag("player_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = stringResource(R.string.player_playlist_title),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val modes = PlayerAspectMode.entries
                            aspectMode = modes[(modes.indexOf(aspectMode) + 1) % modes.size]
                            aspectFeedbackText = aspectMode.label
                            persistVideoPrefs()
                        },
                        modifier = Modifier.testTag("player_resize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AspectRatio,
                            contentDescription = stringResource(R.string.cd_player_resize),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            isLandscape = !isLandscape
                            activity?.requestedOrientation = if (isLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                        },
                        modifier = Modifier.testTag("player_rotate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = stringResource(R.string.cd_player_rotate),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            refreshTracksAndInfo()
                            showMoreSheet = true
                        },
                        modifier = Modifier.testTag("player_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.player_more_title),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { isLocked = true },
                        modifier = Modifier.testTag("player_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = stringResource(R.string.cd_player_lock),
                            tint = Color.White
                        )
                    }
                }

                // Center playback controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (hasPrev) {
                                persistCurrentPosition()
                                currentIndex--
                            }
                        },
                        enabled = hasPrev,
                        modifier = Modifier.testTag("player_prev_episode")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous episode",
                            tint = if (hasPrev) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            positionMs = target
                            seekFeedbackDir = -1
                            seekFeedbackText = "-10s"
                        },
                        modifier = Modifier.testTag("player_rewind_10")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = stringResource(R.string.cd_player_rewind),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (isEnded) {
                                    autoPlayCountdownSec = null
                                    exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                } else if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    exoPlayer.play()
                                }
                            }
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying && !isEnded) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.cd_player_play_pause),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                            positionMs = target
                            seekFeedbackDir = 1
                            seekFeedbackText = "+10s"
                        },
                        modifier = Modifier.testTag("player_forward_10")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = stringResource(R.string.cd_player_forward),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (hasNext) {
                                persistCurrentPosition()
                                currentIndex++
                            }
                        },
                        enabled = hasNext,
                        modifier = Modifier.testTag("player_next_episode")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.player_next_episode),
                            tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Bottom scrubber & scrollable quick action bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatPlayerMs(if (isSeeking) seekSliderValue.toLong() else positionMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = Color.White
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            Slider(
                                value = if (isSeeking) seekSliderValue else positionMs.toFloat().coerceAtMost(durationMs.coerceAtLeast(1L).toFloat()),
                                onValueChange = {
                                    isSeeking = true
                                    seekSliderValue = it
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo(seekSliderValue.toLong())
                                    positionMs = seekSliderValue.toLong()
                                    isSeeking = false
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_seek_slider")
                            )
                            // Visual A–B loop marker dots
                            if (durationMs > 0L && (loopStartMs != null || loopEndMs != null)) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .align(Alignment.Center)
                                        .padding(horizontal = 10.dp)
                                ) {
                                    val durF = durationMs.toFloat()
                                    loopStartMs?.let { a ->
                                        val x = (a / durF).coerceIn(0f, 1f) * size.width
                                        drawCircle(color = Color(0xFFFFE042), radius = 5.dp.toPx(), center = Offset(x, size.height / 2f))
                                    }
                                    loopEndMs?.let { b ->
                                        val x = (b / durF).coerceIn(0f, 1f) * size.width
                                        drawCircle(color = Color(0xFF5CE1E6), radius = 5.dp.toPx(), center = Offset(x, size.height / 2f))
                                    }
                                }
                            }
                        }
                        Text(
                            text = if (showRemainingTime && durationMs > 0L) {
                                "-${formatPlayerMs((durationMs - positionMs).coerceAtLeast(0L))}"
                            } else {
                                formatPlayerMs(durationMs)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showRemainingTime = !showRemainingTime }
                                .padding(horizontal = 4.dp, vertical = 14.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudActionPill(
                            icon = Icons.Filled.FastForward,
                            label = if (activeSkipInterval?.hasOp == true) "Skip OP" else "Skip OP +${latestSkipOpSeconds}s",
                            onClick = {
                                val sk = activeSkipInterval
                                val opEndSec = sk?.opEndSec
                                val jumpedOp = sk?.hasOp == true && opEndSec != null && positionMs / 1000.0 < opEndSec
                                val target = if (jumpedOp && opEndSec != null) {
                                    (opEndSec * 1000.0).toLong()
                                } else {
                                    exoPlayer.currentPosition + latestSkipOpSeconds * 1000L
                                }.coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                                positionMs = target
                                seekFeedbackDir = 0
                                seekFeedbackText = if (jumpedOp) "Skipped OP" else "+${latestSkipOpSeconds}s OP"
                            },
                            testTag = "player_skip_op_button"
                        )
                        HudActionPill(
                            icon = Icons.Filled.Speed,
                            label = "${"%.2f".format(playbackSpeed).trimEnd('0').trimEnd('.')}x",
                            onClick = { showSpeedSheet = true },
                            testTag = "player_speed_button"
                        )
                        HudActionPill(
                            icon = Icons.Filled.Subtitles,
                            label = "Tracks",
                            onClick = {
                                refreshTracksAndInfo()
                                showTracksSheet = true
                            },
                            testTag = "player_tracks_button"
                        )
                        HudActionPill(
                            icon = Icons.Filled.AutoFixHigh,
                            label = if (upscaleMode == AnimeUpscaleMode.OFF) "Upscale" else upscaleMode.label,
                            onClick = {
                                val modes = AnimeUpscaleMode.entries
                                val next = modes[(modes.indexOf(upscaleMode) + 1) % modes.size]
                                upscaleMode = next
                                showTransientToast(
                                    if (next == AnimeUpscaleMode.OFF) "Upscaler OFF"
                                    else "Upscaler: ${next.label}"
                                )
                            },
                            testTag = "player_upscale_button"
                        )
                        HudActionPill(
                            icon = Icons.Filled.Palette,
                            label = "Sub Style",
                            onClick = { showSubtitleStudio = true },
                            testTag = "player_sub_style_button"
                        )
                        IconButton(
                            onClick = { onToggleWatched(request.seriesName, currentEpisode.name) },
                            modifier = Modifier.testTag("player_toggle_watched_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = stringResource(R.string.cd_toggle_watched),
                                tint = if (isWatched) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }
        }

        // Auto-Play Next Episode countdown pill
        AnimatedVisibility(
            visible = autoPlayCountdownSec != null && hasNext && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 16.dp, bottom = if (showControls && !isLocked) 132.dp else 24.dp)
        ) {
            Surface(
                color = Color(0xFF141822).copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Next in ${autoPlayCountdownSec ?: 0}s",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                        color = Color.White
                    )
                    TextButton(
                        onClick = {
                            autoPlayCancelled = true
                            autoPlayCountdownSec = null
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                    }
                    Button(
                        onClick = {
                            autoPlayCountdownSec = null
                            persistCurrentPosition()
                            currentIndex++
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Play Now")
                    }
                }
            }
        }

        // Floating Next Episode button near the end (when not in countdown)
        AnimatedVisibility(
            visible = nearEnd && hasNext && autoPlayCountdownSec == null && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 16.dp, bottom = if (showControls && !isLocked) 132.dp else 24.dp)
        ) {
            Button(
                onClick = {
                    persistCurrentPosition()
                    currentIndex++
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("player_up_next_button")
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_next_episode))
            }
        }
    }

    if (showTracksSheet) {
        PlayerTracksSheet(
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            subtitlesDisabled = subtitlesDisabled,
            audioBoostPercent = audioBoostPercent,
            privacyFocusEnabled = privacyFocusEnabled,
            spatial3dEnabled = spatial3dEnabled,
            audioModePreset = audioModePreset,
            selectedEarbudProfile = selectedEarbudProfile,
            detectedAudioDevice = detectedAudioDevice,
            upscaleMode = upscaleMode,
            upscaleCompareSplit = upscaleCompareSplit,
            isSystemSpatializerAvailable = audioEngine.isSystemSpatializerAvailable,
            onDisableSubtitles = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                subtitlesDisabled = true
                currentCueLines = emptyList()
                refreshTracksAndInfo()
            },
            onSelectSubtitle = { track ->
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.trackIndex))
                    .build()
                subtitlesDisabled = false
                refreshTracksAndInfo()
            },
            onSelectAudio = { track ->
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.trackIndex))
                    .build()
                refreshTracksAndInfo()
            },
            onLoadExternalSubtitle = {
                loadSubtitleLauncher.launch(arrayOf("*/*"))
            },
            onOpenSubtitleStudio = { showSubtitleStudio = true },
            onAudioBoostChange = { applyBoostPercent(it) },
            onPrivacyFocusChange = { enabled ->
                privacyFocusEnabled = enabled
                if (enabled) spatial3dEnabled = false
                applyAudioEffects()
                persistVideoPrefs()
                showTransientToast(if (enabled) "Privacy Switch ON (${audioModePreset.label})" else "Privacy Switch OFF")
            },
            onSpatial3dChange = { enabled ->
                spatial3dEnabled = enabled
                if (enabled) privacyFocusEnabled = false
                applyAudioEffects()
                persistVideoPrefs()
                showTransientToast(if (enabled) "360° Spatial Sound ON (${audioModePreset.label})" else "360° Spatial Sound OFF")
            },
            onAudioModePresetChange = { newPreset ->
                audioModePreset = newPreset
                applyAudioEffects()
                showTransientToast("Audio strength: ${newPreset.label}")
            },
            onEarbudProfileChange = { profile ->
                selectedEarbudProfile = profile
                applyAudioEffects()
                val active = EarbudProfile.resolveActive(profile, detectedAudioDevice.matchedProfile)
                showTransientToast(
                    if (profile == EarbudProfile.AUTO) "Earbuds: Auto (${active.shortLabel})"
                    else "Earbuds: ${profile.displayName}"
                )
            },
            onUpscaleModeChange = { newMode ->
                upscaleMode = newMode
                showTransientToast(
                    if (newMode == AnimeUpscaleMode.OFF) "Upscaler OFF"
                    else "Upscaler: ${newMode.label} (${newMode.passCount}-pass)"
                )
            },
            onUpscaleCompareSplitChange = { enabled ->
                upscaleCompareSplit = enabled
                showTransientToast(if (enabled) "Split Compare ON" else "Split Compare OFF")
            },
            onDismiss = { showTracksSheet = false }
        )
    }

    if (showSubtitleStudio) {
        SubtitleStudioSheet(
            style = subtitleStyle,
            showSyncControls = true,
            onStyleChange = onUpdateSubtitleStyle,
            onDismiss = { showSubtitleStudio = false }
        )
    }

    if (showPlaylistSheet) {
        PlayerPlaylistSheet(
            seriesName = request.seriesName,
            playlist = request.playlist,
            currentIndex = currentIndex,
            watchedKeys = watchedKeys,
            playbackPositions = playbackPositions,
            onSelectIndex = { idx ->
                if (idx != currentIndex) {
                    persistCurrentPosition()
                    currentIndex = idx
                }
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }

    if (showSpeedSheet) {
        PlayerSpeedSheet(
            speed = playbackSpeed,
            skipOpSeconds = skipOpSeconds,
            autoPlayNext = autoPlayNext,
            onSpeedChange = { spd ->
                playbackSpeed = spd
                exoPlayer.setPlaybackSpeed(spd)
                persistVideoPrefs()
            },
            onSkipOpChange = onUpdateSkipOpSeconds,
            onAutoPlayNextChange = onUpdateAutoPlayNext,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showMoreSheet) {
        PlayerMoreSheet(
            aspectMode = aspectMode,
            selectedSleepOption = selectedSleepOption,
            sleepTimerRemainingLabel = sleepRemainingLabel,
            loopStartMs = loopStartMs,
            loopEndMs = loopEndMs,
            mediaInfo = mediaInfo,
            onSelectAspect = { mode ->
                aspectMode = mode
                aspectFeedbackText = mode.label
                persistVideoPrefs()
            },
            onSelectSleepTimer = { option ->
                selectedSleepOption = option
                when (option) {
                    SleepTimerOption.OFF -> {
                        sleepTimerEndEpochMs = null
                        sleepAtEndOfEpisode = false
                        sleepRemainingLabel = null
                        showTransientToast("Sleep timer off")
                    }

                    SleepTimerOption.END_OF_EPISODE -> {
                        sleepTimerEndEpochMs = null
                        sleepAtEndOfEpisode = true
                        sleepRemainingLabel = "End of Ep"
                        showTransientToast("Will pause after this episode")
                    }

                    else -> {
                        val mins = option.minutes ?: return@PlayerMoreSheet
                        sleepAtEndOfEpisode = false
                        sleepTimerEndEpochMs = System.currentTimeMillis() + mins * 60_000L
                        showTransientToast("Sleep timer set for ${option.label}")
                    }
                }
            },
            onSetLoopA = {
                val now = exoPlayer.currentPosition.coerceAtLeast(0L)
                loopStartMs = now
                val currentEnd = loopEndMs
                if (currentEnd != null && currentEnd <= now) loopEndMs = null
                showTransientToast("Loop A set at ${formatPlayerMs(now)}")
            },
            onSetLoopB = {
                val start = loopStartMs ?: return@PlayerMoreSheet
                val now = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (now > start + 500L) {
                    loopEndMs = now
                    showTransientToast("Looping ${formatPlayerMs(start)} → ${formatPlayerMs(now)}")
                } else {
                    showTransientToast("Move past point A first")
                }
            },
            onClearLoop = {
                loopStartMs = null
                loopEndMs = null
                showTransientToast("A–B loop cleared")
            },
            onOpenSubtitleStudio = { showSubtitleStudio = true },
            onOpenExternally = {
                persistCurrentPosition()
                onOpenExternally(currentEpisode)
            },
            onDismiss = { showMoreSheet = false }
        )
    }
}

@Composable
private fun VerticalHudMeter(
    fraction: Float,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .width(34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudMiniTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

private fun findCompanionSubtitles(
    video: LibraryEpisode,
    allFolderFiles: List<LibraryEpisode>
): List<MediaItem.SubtitleConfiguration> {
    val videoStem = video.name.substringBeforeLast('.').lowercase()
    val videoParsed = AnimeFilenameParser.parse(video.name)
    return allFolderFiles.mapNotNull { candidate ->
        val ext = candidate.name.substringAfterLast('.', "").lowercase()
        if (ext !in AnimeFilenameParser.SUBTITLE_EXTENSIONS) return@mapNotNull null
        val subStem = candidate.name.substringBeforeLast('.').lowercase()
        val matchesByStem = subStem == videoStem || subStem.startsWith("$videoStem.")
        val matchesByParser = if (!matchesByStem) {
            val subParsed = AnimeFilenameParser.parse(candidate.name)
            EpisodeAnalyzer.isMatchingSubtitle(video.name, candidate.name, videoParsed, subParsed)
        } else true
        if (!matchesByStem && !matchesByParser) return@mapNotNull null

        val mime = when (ext) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "vtt" -> MimeTypes.TEXT_VTT
            else -> return@mapNotNull null
        }
        val lang = AnimeFilenameParser.parse(candidate.name).subtitleLanguage
        MediaItem.SubtitleConfiguration.Builder(candidate.uri)
            .setMimeType(mime)
            .setLabel(candidate.name)
            .apply {
                if (!lang.isNullOrBlank()) setLanguage(lang)
            }
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }
}

private fun formatTrackLabel(label: String?, language: String?, fallback: String): String {
    val cleanLabel = label?.takeIf { it.isNotBlank() }
    val cleanLang = language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
    return when {
        cleanLabel != null && cleanLang != null -> "$cleanLabel ($cleanLang)"
        cleanLabel != null -> cleanLabel
        cleanLang != null -> cleanLang
        else -> fallback
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

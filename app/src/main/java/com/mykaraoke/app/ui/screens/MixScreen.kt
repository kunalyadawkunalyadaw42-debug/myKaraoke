package com.mykaraoke.app.ui.screens

import android.content.Context
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.dotmelo.music.R
import com.dotmelo.music.music.MusicPlayerController
import com.dotmelo.music.music.MusicRepeatMode
import com.dotmelo.music.music.YouTubeChunkedDataSource
import com.dotmelo.music.music.YouTubeNewPipeSource
import com.dotmelo.music.utils.NetClient
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.DotMeloTrackRow
import com.mykaraoke.app.ui.components.EarphoneWarningBanner
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.PasteLyricsDialog
import com.mykaraoke.app.ui.components.SyncedLyricsPanel
import com.mykaraoke.app.ui.components.formatDurationMs
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerStageMode(val label: String) {
    ARTWORK("Art"),
    LYRICS("Lyrics"),
    VIDEO("Video"),
    KARAOKE("Karaoke")
}

@Composable
fun MixScreen(
    viewModel: KaraokeViewModel,
    onPickLocalTrack: () -> Unit,
    onRequestMicRecording: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playback by viewModel.playbackState.collectAsState()
    val currentTrack = playback.currentTrack
    val isPlaying = playback.isPlaying
    val isBuffering = playback.isBuffering
    val posMs = playback.positionMs
    val durMs = playback.durationMs
    val speed = playback.playbackSpeed
    val shuffleOn = playback.shuffleEnabled
    val repeatMode = playback.repeatMode
    val isLiked = currentTrack != null && playback.likedIds.contains(currentTrack.id)
    val videoOptions = playback.videoOptions
    val isVideoSearching = playback.isVideoSearching

    val parsedLyrics by viewModel.mixLyrics.collectAsState()
    val rawLyrics by viewModel.mixRawLyrics.collectAsState()
    val lyricsOffsetMs by viewModel.mixLyricsOffsetMs.collectAsState()
    val isFetchingLyrics by viewModel.isFetchingLyrics.collectAsState()
    val lyricsNote by viewModel.lyricsNote.collectAsState()
    val fontSize by viewModel.lyricsFontSize.collectAsState()
    val autoScrollSpeed by viewModel.autoScrollSpeed.collectAsState()

    val vocalCutEnabled by viewModel.vocalCutEnabled.collectAsState()
    val pitchSemitones by viewModel.pitchSemitones.collectAsState()
    val musicVolume by viewModel.musicVolume.collectAsState()
    val stereoWidth by viewModel.stereoWidth.collectAsState()

    val earphoneStatus by viewModel.earphoneStatus.collectAsState()
    val isRecording by viewModel.recorderMixer.isRecording.collectAsState()
    val recordingDurationMs by viewModel.recorderMixer.recordingDurationMs.collectAsState()
    val micGain by viewModel.recorderMixer.micGain.collectAsState()
    val echoAmount by viewModel.recorderMixer.echoAmount.collectAsState()
    val liveMonitor by viewModel.recorderMixer.liveMonitorEnabled.collectAsState()

    var stageMode by remember { mutableStateOf(PlayerStageMode.ARTWORK) }
    var showVideoBackdrop by remember { mutableStateOf(false) }
    var showPasteLyricsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }

    // Fetch video streams when user opens Video mode or enables Video Backdrop
    LaunchedEffect(currentTrack?.id, stageMode, showVideoBackdrop) {
        if (currentTrack != null && currentTrack.localUri.isBlank() &&
            (stageMode == PlayerStageMode.VIDEO || showVideoBackdrop) &&
            videoOptions.isEmpty()
        ) {
            MusicPlayerController.ensureVideoOptions(context)
        }
    }

    val isVideoLayerActive = currentTrack != null &&
        currentTrack.localUri.isBlank() &&
        (stageMode == PlayerStageMode.VIDEO || showVideoBackdrop)

    val activeVideoUrl = remember(videoOptions, stageMode) {
        if (videoOptions.isEmpty()) ""
        else {
            val preferred = if (stageMode == PlayerStageMode.VIDEO) {
                videoOptions.firstOrNull { it.height in 480..1080 } ?: videoOptions.first()
            } else {
                videoOptions.firstOrNull { it.height in 360..720 } ?: videoOptions.first()
            }
            preferred.videoUrl
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
    ) {
        // Optional DotMelo full-bleed muted HD video backdrop behind Lyrics / Artwork / Controls
        if (isVideoLayerActive && activeVideoUrl.isNotBlank()) {
            MutedVideoBackdrop(
                videoUrl = activeVideoUrl,
                isPlaying = isPlaying,
                positionMs = posMs,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x990E0E12),
                                if (stageMode == PlayerStageMode.VIDEO) Color(0x330E0E12) else Color(0xAA0E0E12),
                                Color(0xEA0E0E12)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Segmented Mode Switcher: Art | Lyrics | Video | Karaoke
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = if (isVideoLayerActive) Color(0xAA181822) else MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    PlayerStageMode.entries.forEach { mode ->
                        val selected = stageMode == mode
                        val label = if (mode == PlayerStageMode.KARAOKE && vocalCutEnabled) "Karaoke ●" else mode.label
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(19.dp))
                                .background(if (selected) MyKaraokeColors.NeonGreen else Color.Transparent)
                                .clickable { stageMode = mode },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) MyKaraokeColors.BgDark else MyKaraokeColors.ChipTextUnselected,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (!playback.errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x33FF4D4D)
                ) {
                    Text(
                        text = playback.errorMessage!!,
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // MAIN STAGE AREA (takes full available vertical space — zero cramping!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (currentTrack == null) {
                    EmptyPlayerStage(
                        onGoHome = { viewModel.selectTab(AppTab.HOME) },
                        onPickFile = onPickLocalTrack
                    )
                } else {
                    when (stageMode) {
                        PlayerStageMode.ARTWORK -> {
                            ArtworkStage(
                                artworkUrl = currentTrack.imageUrl,
                                title = currentTrack.title,
                                qualityBadge = currentTrack.displayQualityBadge(),
                                isBuffering = isBuffering,
                                videoBgEnabled = showVideoBackdrop,
                                onToggleVideoBg = { showVideoBackdrop = !showVideoBackdrop },
                                onOpenLyrics = { stageMode = PlayerStageMode.LYRICS },
                                onOpenKaraoke = { stageMode = PlayerStageMode.KARAOKE }
                            )
                        }

                        PlayerStageMode.LYRICS -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (showVideoBackdrop) MyKaraokeColors.NeonCyan.copy(alpha = 0.22f) else MyKaraokeColors.CardDark,
                                        border = BorderStroke(1.dp, if (showVideoBackdrop) MyKaraokeColors.NeonCyan else MyKaraokeColors.CardBorder),
                                        modifier = Modifier.clickable { showVideoBackdrop = !showVideoBackdrop }
                                    ) {
                                        Text(
                                            text = if (showVideoBackdrop) "BG Video: ON" else "BG Video: OFF",
                                            color = if (showVideoBackdrop) MyKaraokeColors.NeonCyan else MyKaraokeColors.ChipTextUnselected,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                SyncedLyricsPanel(
                                    parsedLyrics = parsedLyrics,
                                    positionMs = posMs,
                                    isPlaying = isPlaying,
                                    lyricsOffsetMs = lyricsOffsetMs,
                                    fontSize = fontSize,
                                    autoScrollSpeed = autoScrollSpeed,
                                    isFetching = isFetchingLyrics,
                                    statusNote = lyricsNote,
                                    onFetchLyrics = viewModel::fetchLyricsForCurrentTrack,
                                    onPasteLyrics = { showPasteLyricsDialog = true },
                                    onCycleFontSize = viewModel::cycleLyricsFontSize,
                                    onAdjustOffsetMs = viewModel::adjustLyricsOffset,
                                    onAutoScrollSpeedChange = viewModel::setAutoScrollSpeed,
                                    onSeekToMs = { target -> MusicPlayerController.seekTo(target) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            }
                        }

                        PlayerStageMode.VIDEO -> {
                            VideoStageOverlay(
                                trackIsLocal = currentTrack.localUri.isNotBlank(),
                                isSearching = isVideoSearching,
                                hasVideo = activeVideoUrl.isNotBlank(),
                                onOpenFullscreenHd = { viewModel.openFullscreenVideo(context, currentTrack) },
                                onOpenReels = { viewModel.openVideoReels(context) },
                                onRetry = { MusicPlayerController.ensureVideoOptions(context) }
                            )
                        }

                        PlayerStageMode.KARAOKE -> {
                            KaraokeMixerStage(
                                earphoneStatus = earphoneStatus,
                                onRefreshEarphones = viewModel::refreshEarphoneStatus,
                                vocalCutEnabled = vocalCutEnabled,
                                onVocalCutChange = viewModel::setVocalCut,
                                liveMonitor = liveMonitor,
                                onLiveMonitorChange = viewModel.recorderMixer::setLiveMonitorEnabled,
                                isRecording = isRecording,
                                recordingDurationMs = recordingDurationMs,
                                onRecordToggle = {
                                    if (isRecording) viewModel.stopRecording()
                                    else onRequestMicRecording { viewModel.startMixOrSoloRecording() }
                                },
                                pitchSemitones = pitchSemitones,
                                onPitchChange = viewModel::setPitchSemitones,
                                speed = speed,
                                onSpeedChange = viewModel::setPlaybackSpeed,
                                musicVolume = musicVolume,
                                onMusicVolumeChange = viewModel::setMusicVolume,
                                micGain = micGain,
                                onMicGainChange = viewModel.recorderMixer::setMicGain,
                                echoAmount = echoAmount,
                                onEchoChange = viewModel.recorderMixer::setEchoAmount,
                                stereoWidth = stereoWidth,
                                onStereoWidthChange = viewModel::setStereoWidth,
                                onOpenAudioFx = { viewModel.openAudioFxSheet(context) },
                                onOpenLyrics = { stageMode = PlayerStageMode.LYRICS }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // CLEAN PLAYER DECK — EXACTLY MATCHING USER'S REFERENCE SCREENSHOT
            // Row 1: Title / Artist   |   History  Download  Heart  Lyrics  More
            // Row 2: Thin Neon Green Seekbar w/ Circular Thumb + elapsed / duration
            // Row 3: Shuffle  |  Prev  |  Big Neon Green Play/Pause  |  Next  |  Repeat
            // =========================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Title/Artist + Action Icons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = currentTrack != null) {
                                currentTrack?.let { viewModel.loadSongDna(it) }
                            }
                    ) {
                        Text(
                            text = currentTrack?.title ?: "No song playing",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack?.artist ?: "Pick any song to start",
                            color = MyKaraokeColors.ChipTextUnselected,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = currentTrack != null) {
                                currentTrack?.let {
                                    viewModel.openArtistByName(
                                        context,
                                        it.artist.substringBefore(",").trim(),
                                        it.imageUrl
                                    )
                                }
                            }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showQueueDialog = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_history),
                                contentDescription = "Queue & Recent",
                                tint = MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { currentTrack?.let { viewModel.showDownloadPicker(context, it) } },
                            enabled = currentTrack != null,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_download),
                                contentDescription = "Download",
                                tint = MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { currentTrack?.let { viewModel.toggleFavorite(it) } },
                            enabled = currentTrack != null,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline),
                                contentDescription = "Favorite",
                                tint = if (isLiked) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                stageMode = if (stageMode == PlayerStageMode.LYRICS) PlayerStageMode.ARTWORK
                                else PlayerStageMode.LYRICS
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lyrics),
                                contentDescription = "Lyrics",
                                tint = if (stageMode == PlayerStageMode.LYRICS) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { showMoreDialog = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = "More options",
                                tint = MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Row 2: Sleek Thin Neon-Green Seekbar with Circular Thumb + Timestamps
                Column(modifier = Modifier.fillMaxWidth()) {
                    NeonSeekBar(
                        progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        enabled = durMs > 0L,
                        onSeek = { frac ->
                            if (durMs > 0L) {
                                MusicPlayerController.seekTo((frac * durMs).toLong())
                            }
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(posMs),
                            color = MyKaraokeColors.ChipTextUnselected,
                            fontSize = 12.sp
                        )
                        Text(
                            text = formatDurationMs(durMs),
                            color = MyKaraokeColors.ChipTextUnselected,
                            fontSize = 12.sp
                        )
                    }
                }

                // Row 3: Shuffle | Previous | Big Neon-Green Play/Pause | Next | Repeat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { MusicPlayerController.toggleShuffle() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle),
                            contentDescription = "Shuffle",
                            tint = if (shuffleOn) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    IconButton(
                        onClick = { MusicPlayerController.skipPrevious() },
                        enabled = currentTrack != null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Surface(
                        onClick = viewModel::togglePlayPause,
                        enabled = currentTrack != null,
                        shape = CircleShape,
                        color = MyKaraokeColors.NeonGreen,
                        modifier = Modifier.size(66.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp,
                                    color = MyKaraokeColors.BgDark
                                )
                            } else {
                                Icon(
                                    painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = MyKaraokeColors.BgDark,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { MusicPlayerController.skipNext() },
                        enabled = currentTrack != null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = { MusicPlayerController.cycleRepeatMode() },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_repeat),
                                contentDescription = "Repeat",
                                tint = if (repeatMode != MusicRepeatMode.OFF) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        if (repeatMode == MusicRepeatMode.ONE) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MyKaraokeColors.NeonGreen)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPasteLyricsDialog) {
        PasteLyricsDialog(
            initialText = rawLyrics,
            onDismiss = { showPasteLyricsDialog = false },
            onSave = { raw ->
                viewModel.saveManualLyrics(raw)
                showPasteLyricsDialog = false
            }
        )
    }

    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = { Text("Sleep Timer", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MyKaraokeColors.ChipUnselected,
                            modifier = Modifier.clickable {
                                viewModel.setSleepTimer(mins)
                                showSleepTimerDialog = false
                            }
                        ) {
                            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) { Text("Close") }
            }
        )
    }

    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = { Text("Playing Queue (${playback.queue.size})", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (playback.queue.isEmpty()) {
                    Text("Queue is empty.", color = MyKaraokeColors.ChipTextUnselected)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, tr ->
                            DotMeloTrackRow(
                                track = tr,
                                isLiked = playback.likedIds.contains(tr.id),
                                onClick = {
                                    viewModel.playQueueAndOpenMix(playback.queue, idx, openMix = true)
                                    showQueueDialog = false
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(tr) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) { Text("Close", color = MyKaraokeColors.NeonGreen) }
            }
        )
    }

    if (showMoreDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = { Text("Player & Studio Options", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoreOptionRow("Karaoke Studio (Vocal Cut / Mic / Echo)") { showMoreDialog = false; stageMode = PlayerStageMode.KARAOKE }
                    MoreOptionRow("EQ / 8D Audio Lab") { showMoreDialog = false; viewModel.openAudioFxSheet(context) }
                    MoreOptionRow("Video Reels (1080p HD)") { showMoreDialog = false; viewModel.openVideoReels(context) }
                    currentTrack?.let { tr ->
                        MoreOptionRow("Fullscreen HD Video (PiP)") { showMoreDialog = false; viewModel.openFullscreenVideo(context, tr) }
                        MoreOptionRow("Song DNA (Story & Bio)") { showMoreDialog = false; viewModel.loadSongDna(tr) }
                        MoreOptionRow("Add to Playlist") { showMoreDialog = false; viewModel.promptAddToPlaylist(tr) }
                    }
                    MoreOptionRow("Sleep Timer") { showMoreDialog = false; showSleepTimerDialog = true }
                    MoreOptionRow("Open Local Audio File") { showMoreDialog = false; onPickLocalTrack() }
                    MoreOptionRow("Open DotMelo Full Player") { showMoreDialog = false; viewModel.openFullDotMeloPlayer(context) }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreDialog = false }) { Text("Close", color = MyKaraokeColors.NeonGreen) }
            }
        )
    }
}

@Composable
private fun NeonSeekBar(
    progress: Float,
    enabled: Boolean,
    onSeek: (Float) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }
    val displayFraction = if (dragging) dragFraction else progress.coerceIn(0f, 1f)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragging = false
                        onSeek(dragFraction)
                    },
                    onDragCancel = { dragging = false }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbSizeDp = 14.dp
        val thumbPx = with(density) { thumbSizeDp.toPx() }

        // Background track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF4B4F56))
        )
        // Filled active track
        Box(
            modifier = Modifier
                .fillMaxWidth(displayFraction)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MyKaraokeColors.NeonGreen)
        )
        // Glowing circular thumb
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = ((widthPx - thumbPx) * displayFraction).roundToInt().coerceAtLeast(0),
                        y = 0
                    )
                }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(MyKaraokeColors.NeonGreen)
        )
    }
}

@Composable
private fun ArtworkStage(
    artworkUrl: String,
    title: String,
    qualityBadge: String,
    isBuffering: Boolean,
    videoBgEnabled: Boolean,
    onToggleVideoBg: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenKaraoke: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MyKaraokeColors.AccentPurple.copy(alpha = 0.35f), MyKaraokeColors.CardDark)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (artworkUrl.isNotBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = MyKaraokeColors.NeonGreen,
                    modifier = Modifier.size(72.dp)
                )
            }
            if (isBuffering) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x55000000)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
            ) {
                Text(qualityBadge, color = MyKaraokeColors.NeonCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (videoBgEnabled) MyKaraokeColors.AccentPink.copy(alpha = 0.24f) else MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, if (videoBgEnabled) MyKaraokeColors.AccentPink else MyKaraokeColors.CardBorder),
                modifier = Modifier.clickable(onClick = onToggleVideoBg)
            ) {
                Text(if (videoBgEnabled) "BG Video ON" else "BG Video", color = if (videoBgEnabled) Color.White else MyKaraokeColors.ChipTextUnselected, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                modifier = Modifier.clickable(onClick = onOpenLyrics)
            ) {
                Text("Lyrics", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, MyKaraokeColors.NeonGreen.copy(alpha = 0.5f)),
                modifier = Modifier.clickable(onClick = onOpenKaraoke)
            ) {
                Text("Sing / Mix", color = MyKaraokeColors.NeonGreen, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun VideoStageOverlay(
    trackIsLocal: Boolean,
    isSearching: Boolean,
    hasVideo: Boolean,
    onOpenFullscreenHd: () -> Unit,
    onOpenReels: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        if (trackIsLocal) {
            Text("Music Video is available for online songs.", color = MyKaraokeColors.ChipTextUnselected, textAlign = TextAlign.Center)
        } else if (isSearching && !hasVideo) {
            CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
            Spacer(Modifier.height(10.dp))
            Text("Loading HD Music Video...", color = Color.White, fontSize = 13.sp)
        } else if (!hasVideo) {
            Text("Video stream not ready yet.", color = MyKaraokeColors.ChipTextUnselected, fontSize = 12.5.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onRetry) { Text("Retry Video") }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = onOpenReels,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xCC1C1C24), contentColor = MyKaraokeColors.NeonCyan)
            ) { Text("HD Reels", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            Button(
                onClick = onOpenFullscreenHd,
                enabled = !trackIsLocal,
                colors = ButtonDefaults.buttonColors(containerColor = MyKaraokeColors.NeonGreen, contentColor = MyKaraokeColors.BgDark)
            ) { Text("Fullscreen HD", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun KaraokeMixerStage(
    earphoneStatus: com.mykaraoke.app.audio.EarphoneStatus,
    onRefreshEarphones: () -> Unit,
    vocalCutEnabled: Boolean,
    onVocalCutChange: (Boolean) -> Unit,
    liveMonitor: Boolean,
    onLiveMonitorChange: (Boolean) -> Unit,
    isRecording: Boolean,
    recordingDurationMs: Long,
    onRecordToggle: () -> Unit,
    pitchSemitones: Float,
    onPitchChange: (Float) -> Unit,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    musicVolume: Float,
    onMusicVolumeChange: (Float) -> Unit,
    micGain: Float,
    onMicGainChange: (Float) -> Unit,
    echoAmount: Float,
    onEchoChange: (Float) -> Unit,
    stereoWidth: Float,
    onStereoWidthChange: (Float) -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenLyrics: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EarphoneWarningBanner(earphoneStatus = earphoneStatus, onRefresh = onRefreshEarphones)

            // Vocal Remover Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan.copy(alpha = 0.14f) else MyKaraokeColors.BgDarkSecondary,
                border = BorderStroke(1.dp, if (vocalCutEnabled) MyKaraokeColors.NeonCyan else MyKaraokeColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Vocal Remover (Vocal Cut)", color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Stereo center-channel cancellation (L − R)", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                    }
                    Switch(
                        checked = vocalCutEnabled,
                        onCheckedChange = onVocalCutChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = MyKaraokeColors.BgDark, checkedTrackColor = MyKaraokeColors.NeonCyan)
                    )
                }
            }

            // Record & Mix + Ear Monitor
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = liveMonitor, onCheckedChange = onLiveMonitorChange)
                    Spacer(Modifier.width(6.dp))
                    Text("Ear Monitor", color = Color.White, fontSize = 12.sp)
                }
                Button(
                    onClick = onRecordToggle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) Color(0xFFFF4D4D) else MyKaraokeColors.NeonGreen,
                        contentColor = if (isRecording) Color.White else MyKaraokeColors.BgDark
                    )
                ) {
                    Icon(painterResource(if (isRecording) R.drawable.ic_mic_off else R.drawable.ic_mic_on), null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRecording) "Stop (${formatDurationMs(recordingDurationMs)})" else "Record & Mix (.m4a)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // Pitch & Speed
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    val st = pitchSemitones.roundToInt()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pitch: ${if (st > 0) "+$st" else "$st"} st", color = Color.White, fontSize = 11.5.sp)
                        if (st != 0) Text("Reset", color = MyKaraokeColors.NeonCyan, fontSize = 10.5.sp, modifier = Modifier.clickable { onPitchChange(0f) })
                    }
                    Slider(value = pitchSemitones, onValueChange = { onPitchChange(it.roundToInt().toFloat()) }, valueRange = -6f..6f, steps = 11)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Speed: ${String.format(Locale.US, "%.2fx", speed)}", color = Color.White, fontSize = 11.5.sp)
                        if (abs(speed - 1.0f) > 0.01f) Text("1.0x", color = MyKaraokeColors.NeonCyan, fontSize = 10.5.sp, modifier = Modifier.clickable { onSpeedChange(1.0f) })
                    }
                    Slider(value = speed.coerceIn(0.75f, 1.25f), onValueChange = { onSpeedChange((it * 20f).roundToInt() / 20f) }, valueRange = 0.75f..1.25f)
                }
            }

            // Music / Mic / Echo
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Music ${(musicVolume * 100).toInt()}%", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                    Slider(value = musicVolume, onValueChange = onMusicVolumeChange, valueRange = 0f..1f)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mic ${String.format(Locale.US, "%.1fx", micGain)}", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                    Slider(value = micGain, onValueChange = onMicGainChange, valueRange = 0f..2.5f)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Echo ${(echoAmount * 100).toInt()}%", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                    Slider(value = echoAmount, onValueChange = onEchoChange, valueRange = 0f..1f)
                }
            }

            // 8D Spatial Stereo Width
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("8D Spatial Width: ${String.format(Locale.US, "%.1fx", stereoWidth)}", color = MyKaraokeColors.NeonCyan, fontSize = 11.5.sp)
                    if (stereoWidth > 1.05f) Text("Flat", color = MyKaraokeColors.ChipTextUnselected, fontSize = 10.5.sp, modifier = Modifier.clickable { onStereoWidthChange(1.0f) })
                }
                Slider(value = stereoWidth, onValueChange = onStereoWidthChange, valueRange = 1.0f..2.0f)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenLyrics, modifier = Modifier.weight(1f)) { Text("Open Synced Lyrics", fontSize = 11.5.sp) }
                OutlinedButton(onClick = onOpenAudioFx, modifier = Modifier.weight(1f)) { Text("EQ / Bass Boost", fontSize = 11.5.sp) }
            }
        }
    }
}

@Composable
private fun EmptyPlayerStage(onGoHome: () -> Unit, onPickFile: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(R.drawable.ic_music_note), null, tint = MyKaraokeColors.NeonGreen, modifier = Modifier.size(58.dp))
        Text("Karaoke Studio Ready", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("Play any song from Home/Search or open a local file.", color = MyKaraokeColors.ChipTextUnselected, fontSize = 12.5.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onGoHome) { Text("Explore Home") }
            Button(
                onClick = onPickFile,
                colors = ButtonDefaults.buttonColors(containerColor = MyKaraokeColors.NeonGreen, contentColor = MyKaraokeColors.BgDark)
            ) { Text("Open Local File", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun MoreOptionRow(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MyKaraokeColors.BgDarkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MutedVideoBackdrop(
    videoUrl: String,
    isPlaying: Boolean,
    positionMs: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember(context) { buildDotMeloMutedVideoPlayer(context) }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    LaunchedEffect(videoUrl) {
        player.setMediaItem(MediaItem.fromUri(videoUrl))
        player.prepare()
        if (positionMs > 2000L) player.seekTo(positionMs)
        player.playWhenReady = isPlaying
    }

    LaunchedEffect(isPlaying) {
        player.playWhenReady = isPlaying
    }

    LaunchedEffect(positionMs / 1000L) {
        val videoPos = player.currentPosition
        if (player.playbackState == Player.STATE_READY && kotlin.math.abs(videoPos - positionMs) > 2500L) {
            player.seekTo(positionMs)
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
        },
        modifier = modifier
    )
}

@OptIn(UnstableApi::class)
private fun buildDotMeloMutedVideoPlayer(context: Context): ExoPlayer {
    val okFactory = OkHttpDataSource.Factory(NetClient.videoClient)
    val resolving = ResolvingDataSource.Factory(okFactory) { spec ->
        val hdrs = YouTubeNewPipeSource.mediaHeadersForUrl(spec.uri.toString())
        spec.buildUpon().setHttpRequestHeaders(spec.httpRequestHeaders + hdrs).build()
    }
    val chunked = YouTubeChunkedDataSource.Factory(resolving, 2L * 1024L * 1024L)
    val msFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, chunked))
        .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(3))
    val trackSelector = DefaultTrackSelector(context).apply {
        setParameters(
            buildUponParameters()
                .setMaxVideoSize(1920, 1080)
                .setMaxVideoBitrate(24_000_000)
                .setForceHighestSupportedBitrate(true)
        )
    }
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(6_000, 18_000, 200, 600)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()
    return ExoPlayer.Builder(context)
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(msFactory)
        .setLoadControl(loadControl)
        .build()
        .apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ALL
        }
}

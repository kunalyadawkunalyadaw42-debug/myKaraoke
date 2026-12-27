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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.dotmelo.music.music.MusicAudioFx
import com.dotmelo.music.music.MusicPlayerController
import com.dotmelo.music.music.MusicRepeatMode
import com.dotmelo.music.music.YouTubeChunkedDataSource
import com.dotmelo.music.music.YouTubeNewPipeSource
import com.dotmelo.music.utils.NetClient
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.DotMeloTrackRow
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
    AUDIO_FX("8D & Bass")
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

    val bassBoost by viewModel.bassBoost.collectAsState()
    val loudnessBoost by viewModel.loudnessBoost.collectAsState()
    val eqPresetId by viewModel.eqPresetId.collectAsState()
    val stereoWidth by viewModel.stereoWidth.collectAsState()
    val musicVolume by viewModel.musicVolume.collectAsState()
    val endlessSmartQueue by viewModel.endlessSmartQueue.collectAsState()
    val sleepTimerOption by viewModel.sleepTimerOption.collectAsState()
    val liveMicActive by viewModel.liveMic.isActive.collectAsState()
    val liveMicGain by viewModel.liveMic.micGain.collectAsState()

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
                                text = mode.label,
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
                                onOpenKaraoke = { stageMode = PlayerStageMode.AUDIO_FX }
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

                        PlayerStageMode.AUDIO_FX -> {
                            AudioFxStage(
                                bassBoost = bassBoost,
                                onBassBoostChange = viewModel::setBassBoost,
                                loudnessBoost = loudnessBoost,
                                onLoudnessBoostChange = viewModel::setLoudnessBoost,
                                stereoWidth = stereoWidth,
                                onStereoWidthChange = viewModel::setStereoWidth,
                                musicVolume = musicVolume,
                                onMusicVolumeChange = viewModel::setMusicVolume,
                                speed = speed,
                                onApplyVibe = viewModel::applyAudioVibe,
                                eqPresetId = eqPresetId,
                                onSelectEqPreset = viewModel::selectEqPreset,
                                liveMicActive = liveMicActive,
                                liveMicGain = liveMicGain,
                                onToggleLiveMic = {
                                    viewModel.toggleRecordingOrMicFromTopBar(onRequestMicRecording)
                                },
                                onLiveMicGainChange = viewModel.liveMic::setMicGain,
                                endlessSmartQueue = endlessSmartQueue,
                                onEndlessSmartQueueChange = viewModel::setEndlessSmartQueue,
                                sleepTimerOption = sleepTimerOption,
                                onSelectSleepTimer = viewModel::applySleepTimerOption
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
        val options = listOf(
            "off" to "Off",
            "15" to "15 min",
            "30" to "30 min",
            "60" to "60 min",
            "end" to "End of Current Song"
        )
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_timer),
                        contentDescription = null,
                        tint = MyKaraokeColors.NeonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Sleep Timer", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    options.forEach { (key, label) ->
                        val selected = sleepTimerOption == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MyKaraokeColors.NeonGreen.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable {
                                    viewModel.applySleepTimerOption(key)
                                    showSleepTimerDialog = false
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    viewModel.applySleepTimerOption(key)
                                    showSleepTimerDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MyKaraokeColors.NeonGreen,
                                    unselectedColor = MyKaraokeColors.ChipTextUnselected
                                )
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = label,
                                color = if (selected) MyKaraokeColors.NeonGreen else Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = MyKaraokeColors.NeonGreen)
                }
            }
        )
    }

    if (showQueueDialog) {
        val sleepLabel = when (sleepTimerOption) {
            "15" -> "15 min"
            "30" -> "30 min"
            "60" -> "60 min"
            "end" -> "End of Song"
            else -> "Off"
        }
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = {
                Text(
                    "UP NEXT (${playback.queue.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sleep Timer quick bar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MyKaraokeColors.BgDarkSecondary,
                        border = BorderStroke(
                            1.dp,
                            if (sleepTimerOption != "off") MyKaraokeColors.NeonGreen.copy(alpha = 0.5f)
                            else MyKaraokeColors.CardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQueueDialog = false
                                showSleepTimerDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_timer),
                                    contentDescription = null,
                                    tint = if (sleepTimerOption != "off") MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Sleep Timer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            Text(
                                text = sleepLabel,
                                color = if (sleepTimerOption != "off") MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Endless Smart Queue toggle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MyKaraokeColors.BgDarkSecondary,
                        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Endless Smart Queue", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("Keep similar songs lined up", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                            }
                            Switch(
                                checked = endlessSmartQueue,
                                onCheckedChange = viewModel::setEndlessSmartQueue,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MyKaraokeColors.BgDark,
                                    checkedTrackColor = MyKaraokeColors.NeonGreen
                                )
                            )
                        }
                    }

                    if (playback.queue.isEmpty()) {
                        Text(
                            "Queue is empty.",
                            color = MyKaraokeColors.ChipTextUnselected,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueueDialog = false }) { Text("Close", color = MyKaraokeColors.NeonGreen) }
            }
        )
    }

    if (showMoreDialog) {
        val tr = currentTrack
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MyKaraokeColors.BgDarkSecondary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (tr != null && tr.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = tr.imageUrl,
                                contentDescription = tr.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_music_note),
                                contentDescription = null,
                                tint = MyKaraokeColors.NeonGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr?.title ?: "Track Options",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tr?.artist ?: "No song playing",
                            color = MyKaraokeColors.ChipTextUnselected,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            text = {
                if (tr == null) {
                    Text("Play a song to see options.", color = MyKaraokeColors.ChipTextUnselected)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MoreOptionRow(
                            iconRes = R.drawable.ic_play_arrow_solid,
                            label = "Play Next"
                        ) {
                            showMoreDialog = false
                            viewModel.playTrackNext(tr)
                        }
                        MoreOptionRow(
                            iconRes = R.drawable.ic_queue_music,
                            label = "Add to Play Queue"
                        ) {
                            showMoreDialog = false
                            viewModel.addTrackToQueue(tr)
                        }
                        MoreOptionRow(
                            iconRes = if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline,
                            label = if (isLiked) "Remove from Favorites" else "Add to Favorites",
                            tint = if (isLiked) MyKaraokeColors.NeonGreen else Color.White
                        ) {
                            showMoreDialog = false
                            viewModel.toggleFavorite(tr)
                        }
                        MoreOptionRow(
                            iconRes = R.drawable.ic_download,
                            label = "Download Song"
                        ) {
                            showMoreDialog = false
                            viewModel.showDownloadPicker(context, tr)
                        }
                        MoreOptionRow(
                            iconRes = R.drawable.ic_share,
                            label = "Share"
                        ) {
                            showMoreDialog = false
                            viewModel.shareTrack(context, tr)
                        }
                        MoreOptionRow(
                            iconRes = R.drawable.ic_close,
                            label = "Not Interested",
                            tint = Color(0xFFFF7A7A)
                        ) {
                            showMoreDialog = false
                            viewModel.markNotInterested(tr)
                        }
                    }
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
                Text("8D & Bass", color = MyKaraokeColors.NeonGreen, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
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
private fun CompactNeonSliderRow(
    label: String,
    valueText: String,
    fraction: Float,
    accentColor: Color,
    onFractionChange: (Float) -> Unit,
    onLabelClick: (() -> Unit)? = null,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val density = LocalDensity.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onLabelClick != null) Modifier.clickable(onClick = onLabelClick) else Modifier
                )
                trailingBadge?.invoke()
            }
            Text(
                text = valueText,
                color = accentColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = if (onLabelClick != null) Modifier.clickable(onClick = onLabelClick) else Modifier
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onFractionChange(frac)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onFractionChange(frac)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onFractionChange(frac)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val thumbSizeDp = 13.dp
            val thumbPx = with(density) { thumbSizeDp.toPx() }

            // Thin inactive track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF4B4F56))
            )
            // Active neon track
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            // Circular glowing neon thumb
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = ((widthPx - thumbPx) * clamped).roundToInt().coerceAtLeast(0),
                            y = 0
                        )
                    }
                    .size(thumbSizeDp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Composable
private fun AudioFxStage(
    bassBoost: Int,
    onBassBoostChange: (Int) -> Unit,
    loudnessBoost: Int,
    onLoudnessBoostChange: (Int) -> Unit,
    stereoWidth: Float,
    onStereoWidthChange: (Float) -> Unit,
    musicVolume: Float,
    onMusicVolumeChange: (Float) -> Unit,
    speed: Float,
    onApplyVibe: (speed: Float, pitch: Float) -> Unit,
    eqPresetId: Int,
    onSelectEqPreset: (Int) -> Unit,
    liveMicActive: Boolean,
    liveMicGain: Float,
    onToggleLiveMic: () -> Unit,
    onLiveMicGainChange: (Float) -> Unit,
    endlessSmartQueue: Boolean,
    onEndlessSmartQueueChange: (Boolean) -> Unit,
    sleepTimerOption: String,
    onSelectSleepTimer: (String) -> Unit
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact sleek sliders matching user's screenshot style
            val bassPct = (bassBoost / 10f).roundToInt().coerceIn(0, 100)
            CompactNeonSliderRow(
                label = "Sub-Bass Boost",
                valueText = "$bassPct%",
                fraction = bassBoost / 1000f,
                accentColor = MyKaraokeColors.NeonGreen,
                onFractionChange = { onBassBoostChange((it * 1000f).roundToInt()) },
                onLabelClick = { onBassBoostChange(0) }
            )

            val loudPct = (loudnessBoost / 10f).roundToInt().coerceIn(0, 100)
            CompactNeonSliderRow(
                label = "Loudness & Vocal Clarity",
                valueText = "$loudPct%",
                fraction = loudnessBoost / 1000f,
                accentColor = MyKaraokeColors.NeonCyan,
                onFractionChange = { onLoudnessBoostChange((it * 1000f).roundToInt()) },
                onLabelClick = { onLoudnessBoostChange(0) }
            )

            val spatialPct = ((stereoWidth - 1.0f) * 100f).roundToInt().coerceIn(0, 100)
            CompactNeonSliderRow(
                label = "8D Spatial Stereo",
                valueText = "$spatialPct%",
                fraction = (stereoWidth - 1.0f).coerceIn(0f, 1f),
                accentColor = MyKaraokeColors.NeonGreen,
                onFractionChange = { onStereoWidthChange(1.0f + it) },
                onLabelClick = { onStereoWidthChange(1.0f) }
            )

            val songVolPct = (musicVolume * 100f).roundToInt().coerceIn(0, 100)
            CompactNeonSliderRow(
                label = "Song Volume",
                valueText = "$songVolPct%",
                fraction = musicVolume,
                accentColor = MyKaraokeColors.NeonCyan,
                onFractionChange = { onMusicVolumeChange(it) },
                onLabelClick = { onMusicVolumeChange(1.0f) }
            )

            val micPct = ((liveMicGain / 3.0f) * 100f).roundToInt().coerceIn(0, 100)
            CompactNeonSliderRow(
                label = "Live Mic Gain",
                valueText = "$micPct%",
                fraction = ((liveMicGain - 0.2f) / 2.8f).coerceIn(0f, 1f),
                accentColor = MyKaraokeColors.NeonGreen,
                onFractionChange = { onLiveMicGainChange(0.2f + it * 2.8f) },
                trailingBadge = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (liveMicActive) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                        modifier = Modifier.clickable(onClick = onToggleLiveMic)
                    ) {
                        Text(
                            text = if (liveMicActive) "ON" else "OFF",
                            color = if (liveMicActive) MyKaraokeColors.BgDark else Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            )

            // Compact Audio Vibe & Speed Presets
            val vibes = listOf(
                Triple("Normal", 1.0f, 1.0f),
                Triple("Slowed", 0.86f, 0.90f),
                Triple("Nightcore", 1.18f, 1.12f),
                Triple("Crisp 1.05x", 1.05f, 1.02f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                vibes.forEach { (label, vibeSpeed, vibePitch) ->
                    val selected = abs(speed - vibeSpeed) < 0.02f
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.BgDarkSecondary,
                        border = BorderStroke(1.dp, if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onApplyVibe(vibeSpeed, vibePitch) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MyKaraokeColors.BgDark else Color.White,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Compact EQ Presets (3 x 2 Grid so all 6 fit super neatly!)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("EQ Presets", color = MyKaraokeColors.ChipTextUnselected, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                MusicAudioFx.presets.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = eqPresetId == preset.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MyKaraokeColors.NeonGreen.copy(alpha = 0.16f) else MyKaraokeColors.BgDarkSecondary,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectEqPreset(preset.id) }
                            ) {
                                Text(
                                    text = preset.name,
                                    color = if (selected) MyKaraokeColors.NeonGreen else Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Endless Smart Queue + Sleep Timer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Endless Smart Queue",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = endlessSmartQueue,
                    onCheckedChange = onEndlessSmartQueueChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MyKaraokeColors.BgDark,
                        checkedTrackColor = MyKaraokeColors.NeonGreen
                    )
                )
            }

            // Compact Sleep Timer chips
            val timerOptions = listOf(
                "off" to "Off",
                "15" to "15m",
                "30" to "30m",
                "60" to "60m",
                "end" to "End of Song"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                timerOptions.forEach { (key, label) ->
                    val selected = sleepTimerOption == key
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.BgDarkSecondary,
                        border = BorderStroke(1.dp, if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder),
                        modifier = Modifier
                            .weight(if (key == "end") 1.5f else 1f)
                            .clickable { onSelectSleepTimer(key) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MyKaraokeColors.BgDark else Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPlayerStage(onGoHome: () -> Unit, onPickFile: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(R.drawable.ic_music_note), null, tint = MyKaraokeColors.NeonGreen, modifier = Modifier.size(58.dp))
        Text("myKaraoke Ready", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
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
private fun MoreOptionRow(
    iconRes: Int,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MyKaraokeColors.BgDarkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = tint,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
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

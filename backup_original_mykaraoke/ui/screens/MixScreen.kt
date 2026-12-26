package com.mykaraoke.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mykaraoke.app.R
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.EarphoneWarningBanner
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.PasteLyricsDialog
import com.mykaraoke.app.ui.components.SyncedLyricsPanel
import com.mykaraoke.app.ui.components.formatDurationMs
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MixScreen(
    viewModel: KaraokeViewModel,
    onPickLocalTrack: () -> Unit,
    onRequestMicRecording: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isResolvingTrack by viewModel.isResolvingTrack.collectAsState()
    val parsedLyrics by viewModel.mixLyrics.collectAsState()
    val rawLyrics by viewModel.mixRawLyrics.collectAsState()
    val lyricsOffsetMs by viewModel.mixLyricsOffsetMs.collectAsState()
    val isFetchingLyrics by viewModel.isFetchingLyrics.collectAsState()
    val lyricsNote by viewModel.lyricsNote.collectAsState()
    val fontSize by viewModel.lyricsFontSize.collectAsState()
    val autoScrollSpeed by viewModel.autoScrollSpeed.collectAsState()

    val isExoPlaying by viewModel.studioPlayer.isPlaying.collectAsState()
    val exoPosMs by viewModel.studioPlayer.positionMs.collectAsState()
    val exoDurMs by viewModel.studioPlayer.durationMs.collectAsState()
    val vocalCutEnabled by viewModel.studioPlayer.vocalCutEnabled.collectAsState()
    val pitchSemitones by viewModel.studioPlayer.pitchSemitones.collectAsState()
    val playbackSpeed by viewModel.studioPlayer.speed.collectAsState()
    val musicVolume by viewModel.studioPlayer.musicVolume.collectAsState()
    val playerError by viewModel.studioPlayer.errorMessage.collectAsState()

    val ytPosMs by viewModel.ytPositionMs.collectAsState()
    val ytIsPlaying by viewModel.ytIsPlaying.collectAsState()

    val earphoneStatus by viewModel.earphoneStatus.collectAsState()
    val isRecording by viewModel.recorderMixer.isRecording.collectAsState()
    val recordingDurationMs by viewModel.recorderMixer.recordingDurationMs.collectAsState()
    val micGain by viewModel.recorderMixer.micGain.collectAsState()
    val echoAmount by viewModel.recorderMixer.echoAmount.collectAsState()
    val liveMonitor by viewModel.recorderMixer.liveMonitorEnabled.collectAsState()

    var showPasteLyricsDialog by remember { mutableStateOf(false) }

    val useYouTubeEmbed = currentTrack != null &&
        currentTrack!!.streamUrl.isBlank() &&
        !currentTrack!!.youtubeVideoId.isNullOrBlank()

    var activeYtPlayer by remember { mutableStateOf<YouTubePlayer?>(null) }
    val ytVideoId = currentTrack?.youtubeVideoId

    val youTubePlayerView = remember(context, useYouTubeEmbed) {
        if (!useYouTubeEmbed) null
        else YouTubePlayerView(context).apply {
            enableAutomaticInitialization = false
            val options = IFramePlayerOptions.Builder(context)
                .controls(1)
                .rel(0)
                .build()
            initialize(object : AbstractYouTubePlayerListener() {
                override fun onReady(youTubePlayer: YouTubePlayer) {
                    activeYtPlayer = youTubePlayer
                    ytVideoId?.let { youTubePlayer.loadVideo(it, 0f) }
                }

                override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                    viewModel.updateYouTubePlayback(second, true)
                }

                override fun onStateChange(
                    youTubePlayer: YouTubePlayer,
                    state: PlayerConstants.PlayerState
                ) {
                    viewModel.updateYouTubePlayback(
                        ytPosMs / 1000f,
                        state == PlayerConstants.PlayerState.PLAYING
                    )
                }
            }, true, options)
        }
    }

    if (youTubePlayerView != null) {
        DisposableEffect(lifecycleOwner, youTubePlayerView) {
            lifecycleOwner.lifecycle.addObserver(youTubePlayerView)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(youTubePlayerView)
                youTubePlayerView.release()
            }
        }
        LaunchedEffect(ytVideoId, activeYtPlayer) {
            if (ytVideoId != null && activeYtPlayer != null) {
                activeYtPlayer?.loadVideo(ytVideoId, 0f)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Track Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MyKaraokeColors.CardDark,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            if (currentTrack == null) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Karaoke Mix Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Pick a song from Home, Search, or local audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MyKaraokeColors.ChipTextUnselected
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.selectTab(AppTab.HOME) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("Home", fontSize = 12.sp) }
                        FilledTonalButton(
                            onClick = onPickLocalTrack,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("Open File", fontSize = 12.sp) }
                    }
                }
            } else {
                val track = currentTrack!!
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${track.source.badge}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MyKaraokeColors.NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isResolvingTrack) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MyKaraokeColors.NeonGreen
                        )
                    }
                    IconButton(onClick = { viewModel.toggleTrackFavorite(track) }) {
                        Icon(
                            painter = painterResource(
                                if (track.isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                            ),
                            contentDescription = "Favorite",
                            tint = if (track.isFavorite) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onPickLocalTrack,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Local", fontSize = 11.sp)
                    }
                }
            }
        }

        if (!playerError.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = Color(0x2EFF4D4D)
            ) {
                Text(
                    text = playerError!!,
                    color = Color(0xFFFF4D4D),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        // Embedded YouTube player fallback when streaming a YouTube track without direct audio URL
        if (youTubePlayerView != null) {
            AndroidView(
                factory = { youTubePlayerView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .testTag("yt_player_view")
            )
        }

        EarphoneWarningBanner(
            earphoneStatus = earphoneStatus,
            onRefresh = viewModel::refreshEarphoneStatus
        )

        // Synced Lyrics Panel
        SyncedLyricsPanel(
            parsedLyrics = parsedLyrics,
            positionMs = if (useYouTubeEmbed) ytPosMs else exoPosMs,
            isPlaying = if (useYouTubeEmbed) ytIsPlaying else isExoPlaying,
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
            onSeekToMs = { target ->
                if (useYouTubeEmbed) activeYtPlayer?.seekTo(target / 1000f)
                else viewModel.studioPlayer.seekTo(target)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Studio Mixing Console (compact 204.dp deck with pinned Play/Record row)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(204.dp),
            shape = RoundedCornerShape(16.dp),
            color = MyKaraokeColors.CardDark,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!useYouTubeEmbed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { viewModel.studioPlayer.togglePlayPause() },
                            enabled = currentTrack != null && currentTrack!!.streamUrl.isNotBlank(),
                            shape = CircleShape,
                            color = if (currentTrack != null) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(if (isExoPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = if (isExoPlaying) "Pause" else "Play",
                                    tint = MyKaraokeColors.BgDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val maxDur = exoDurMs.coerceAtLeast(1L).toFloat()
                            Slider(
                                value = exoPosMs.coerceIn(0L, exoDurMs.coerceAtLeast(0L)).toFloat(),
                                onValueChange = { viewModel.studioPlayer.seekTo(it.toLong()) },
                                valueRange = 0f..maxDur,
                                enabled = exoDurMs > 0L,
                                modifier = Modifier.height(22.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatDurationMs(exoPosMs), style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                                Text(formatDurationMs(exoDurMs), style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                            }
                        }
                    }
                }

                // Pinned Ear Monitor + Record & Mix CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = liveMonitor,
                            onCheckedChange = viewModel.recorderMixer::setLiveMonitorEnabled
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Ear Monitor", fontSize = 12.sp, color = MyKaraokeColors.ChipTextUnselected)
                    }

                    Button(
                        onClick = {
                            if (isRecording) {
                                viewModel.stopRecording()
                            } else {
                                onRequestMicRecording {
                                    viewModel.startMixOrSoloRecording()
                                }
                            }
                        },
                        enabled = currentTrack != null || isRecording,
                        modifier = Modifier.testTag("record_mix_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color(0xFFFF4D4D) else MyKaraokeColors.NeonGreen,
                            contentColor = if (isRecording) Color.White else MyKaraokeColors.BgDark
                        )
                    ) {
                        Icon(
                            painter = painterResource(if (isRecording) R.drawable.ic_mic_off else R.drawable.ic_mic_on),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) {
                                "Stop & Save (${formatDurationMs(recordingDurationMs)})"
                            } else {
                                "Record & Mix (.m4a)"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                // Vocal Remover (Vocal Cut)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan.copy(alpha = 0.12f) else MyKaraokeColors.BgDarkSecondary,
                    border = BorderStroke(
                        1.dp,
                        if (vocalCutEnabled) MyKaraokeColors.NeonCyan.copy(alpha = 0.4f) else MyKaraokeColors.CardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vocal Remover (Vocal Cut)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan else Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Stereo center-channel cancellation (L − R)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MyKaraokeColors.ChipTextUnselected
                            )
                        }
                        Switch(
                            checked = vocalCutEnabled,
                            onCheckedChange = viewModel.studioPlayer::setVocalCut,
                            modifier = Modifier.testTag("vocal_cut_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MyKaraokeColors.BgDark,
                                checkedTrackColor = MyKaraokeColors.NeonCyan
                            )
                        )
                    }
                }

                // Pitch & Speed Sliders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val st = pitchSemitones.roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Pitch: ${if (st > 0) "+$st" else "$st"} st", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            if (st != 0) {
                                TextButton(
                                    onClick = { viewModel.studioPlayer.setPitchSemitones(0f) },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.height(18.dp)
                                ) { Text("Reset", fontSize = 10.sp) }
                            }
                        }
                        Slider(
                            value = pitchSemitones,
                            onValueChange = { viewModel.studioPlayer.setPitchSemitones(it.roundToInt().toFloat()) },
                            valueRange = -6f..6f,
                            steps = 11,
                            modifier = Modifier.height(22.dp).testTag("pitch_slider")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Speed: ${String.format(Locale.US, "%.2fx", playbackSpeed)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            if (kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f) {
                                TextButton(
                                    onClick = { viewModel.studioPlayer.setPlaybackSpeed(1.0f) },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.height(18.dp)
                                ) { Text("1.0x", fontSize = 10.sp) }
                            }
                        }
                        Slider(
                            value = playbackSpeed,
                            onValueChange = { viewModel.studioPlayer.setPlaybackSpeed((it * 20f).roundToInt() / 20f) },
                            valueRange = 0.75f..1.25f,
                            modifier = Modifier.height(22.dp).testTag("speed_slider")
                        )
                    }
                }

                // Music Volume, Mic Gain, Echo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Music ${(musicVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(
                            value = musicVolume,
                            onValueChange = viewModel.studioPlayer::setMusicVolume,
                            valueRange = 0f..1f,
                            modifier = Modifier.height(22.dp).testTag("music_vol_slider")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mic ${String.format(Locale.US, "%.1fx", micGain)}", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(
                            value = micGain,
                            onValueChange = viewModel.recorderMixer::setMicGain,
                            valueRange = 0f..2.5f,
                            modifier = Modifier.height(22.dp).testTag("mic_gain_slider")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Echo ${(echoAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(
                            value = echoAmount,
                            onValueChange = viewModel.recorderMixer::setEchoAmount,
                            valueRange = 0f..1f,
                            modifier = Modifier.height(22.dp).testTag("echo_slider")
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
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
}

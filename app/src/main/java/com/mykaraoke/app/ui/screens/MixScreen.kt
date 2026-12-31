package com.mykaraoke.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.EarphoneWarningBanner
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.NowPlayingCallbacks
import com.mykaraoke.app.ui.components.PasteLyricsDialog
import com.mykaraoke.app.ui.components.PremiumNowPlayingStage
import com.mykaraoke.app.ui.components.SyncedLyricsPanel
import com.mykaraoke.app.ui.components.formatDurationMs
import java.util.Locale
import kotlin.math.roundToInt

private enum class MixSubTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    MIXER("Mixer"),
    QUEUE("Queue")
}

@Composable
fun MixScreen(
    viewModel: KaraokeViewModel,
    onPickLocalTrack: () -> Unit,
    onRequestMicRecording: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isResolvingTrack by viewModel.isResolvingTrack.collectAsState()
    val parsedLyrics by viewModel.mixLyrics.collectAsState()
    val rawLyrics by viewModel.mixRawLyrics.collectAsState()
    val lyricsOffsetMs by viewModel.mixLyricsOffsetMs.collectAsState()
    val isFetchingLyrics by viewModel.isFetchingLyrics.collectAsState()
    val lyricsNote by viewModel.lyricsNote.collectAsState()
    val fontSize by viewModel.lyricsFontSize.collectAsState()
    val autoScrollSpeed by viewModel.autoScrollSpeed.collectAsState()

    val playerStyle by viewModel.playerStyle.collectAsState()
    val playbackQueue by viewModel.playbackQueue.collectAsState()
    val queueIndex by viewModel.queueIndex.collectAsState()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()

    val isExoPlaying by viewModel.studioPlayer.isPlaying.collectAsState()
    val exoPosMs by viewModel.studioPlayer.positionMs.collectAsState()
    val exoDurMs by viewModel.studioPlayer.durationMs.collectAsState()
    val vocalCutEnabled by viewModel.studioPlayer.vocalCutEnabled.collectAsState()
    val bassBoost by viewModel.studioPlayer.bassBoost.collectAsState()
    val spatial8dEnabled by viewModel.studioPlayer.spatial8dEnabled.collectAsState()
    val pitchSemitones by viewModel.studioPlayer.pitchSemitones.collectAsState()
    val playbackSpeed by viewModel.studioPlayer.speed.collectAsState()
    val musicVolume by viewModel.studioPlayer.musicVolume.collectAsState()
    val playerError by viewModel.studioPlayer.errorMessage.collectAsState()

    val earphoneStatus by viewModel.earphoneStatus.collectAsState()
    val isRecording by viewModel.recorderMixer.isRecording.collectAsState()
    val recordingDurationMs by viewModel.recorderMixer.recordingDurationMs.collectAsState()
    val micGain by viewModel.recorderMixer.micGain.collectAsState()
    val echoAmount by viewModel.recorderMixer.echoAmount.collectAsState()
    val liveMonitor by viewModel.recorderMixer.liveMonitorEnabled.collectAsState()

    var activeSubTab by remember { mutableStateOf(MixSubTab.PLAYER) }
    var showPasteLyricsDialog by remember { mutableStateOf(false) }

    val callbacks = remember(viewModel) {
        NowPlayingCallbacks(
            onTogglePlayPause = { viewModel.studioPlayer.togglePlayPause() },
            onSkipNext = viewModel::skipNext,
            onSkipPrevious = viewModel::skipPrevious,
            onSeekTo = { target -> viewModel.studioPlayer.seekTo(target) },
            onToggleFavorite = { viewModel.currentTrack.value?.let { viewModel.toggleTrackFavorite(it) } },
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeatMode,
            onOpenLyrics = { activeSubTab = MixSubTab.LYRICS },
            onOpenMixer = { activeSubTab = MixSubTab.MIXER },
            onOpenQueue = { activeSubTab = MixSubTab.QUEUE },
            onCycleStyle = viewModel::cyclePlayerStyle
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 4-tab Studio Pill Switcher: Player | Lyrics | Mixer | Queue
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MyKaraokeColors.CardDark,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MixSubTab.entries.forEach { tab ->
                    val selected = activeSubTab == tab
                    Surface(
                        onClick = { activeSubTab = tab },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MyKaraokeColors.NeonGreen else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mix_tab_${tab.name.lowercase(Locale.US)}")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tab == MixSubTab.QUEUE && playbackQueue.isNotEmpty()) {
                                    "Queue (${playbackQueue.size})"
                                } else {
                                    tab.label
                                },
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MyKaraokeColors.BgDark else MyKaraokeColors.ChipTextUnselected,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Compact track banner on Lyrics / Mixer / Queue or when empty on Player
        if (activeSubTab != MixSubTab.PLAYER || currentTrack == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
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
                                text = "myKaraoke Studio",
                                style = MaterialTheme.typography.titleSmall,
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
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("Home", fontSize = 11.sp) }
                            FilledTonalButton(
                                onClick = onPickLocalTrack,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("Open File", fontSize = 11.sp) }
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

        when (activeSubTab) {
            MixSubTab.PLAYER -> {
                PremiumNowPlayingStage(
                    style = playerStyle,
                    track = currentTrack,
                    isPlaying = isExoPlaying,
                    isResolving = isResolvingTrack,
                    positionMs = exoPosMs,
                    durationMs = exoDurMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    vocalCutEnabled = vocalCutEnabled,
                    spatial8dEnabled = spatial8dEnabled,
                    callbacks = callbacks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            MixSubTab.LYRICS -> {
                EarphoneWarningBanner(
                    earphoneStatus = earphoneStatus,
                    onRefresh = viewModel::refreshEarphoneStatus
                )
                SyncedLyricsPanel(
                    parsedLyrics = parsedLyrics,
                    positionMs = exoPosMs,
                    isPlaying = isExoPlaying,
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
                    onSeekToMs = { target -> viewModel.studioPlayer.seekTo(target) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            MixSubTab.MIXER -> {
                EarphoneWarningBanner(
                    earphoneStatus = earphoneStatus,
                    onRefresh = viewModel::refreshEarphoneStatus
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MyKaraokeColors.CardDark,
                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Transport + Seek
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { viewModel.studioPlayer.togglePlayPause() },
                                enabled = currentTrack != null && currentTrack!!.streamUrl.isNotBlank(),
                                shape = CircleShape,
                                color = if (currentTrack != null) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(if (isExoPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                        contentDescription = if (isExoPlaying) "Pause" else "Play",
                                        tint = MyKaraokeColors.BgDark,
                                        modifier = Modifier.size(20.dp)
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
                                    colors = SliderDefaults.colors(
                                        thumbColor = MyKaraokeColors.NeonGreen,
                                        activeTrackColor = MyKaraokeColors.NeonGreen
                                    ),
                                    modifier = Modifier.height(24.dp)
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

                        // Ear Monitor + Record & Mix CTA
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = liveMonitor,
                                    onCheckedChange = viewModel.recorderMixer::setLiveMonitorEnabled,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MyKaraokeColors.BgDark,
                                        checkedTrackColor = MyKaraokeColors.NeonGreen
                                    )
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Ear Monitor", fontSize = 12.sp, color = Color.White)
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
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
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

                        // 8D Spatial Audio Toggle
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (spatial8dEnabled) MyKaraokeColors.AccentPink.copy(alpha = 0.12f) else MyKaraokeColors.BgDarkSecondary,
                            border = BorderStroke(
                                1.dp,
                                if (spatial8dEnabled) MyKaraokeColors.AccentPink.copy(alpha = 0.45f) else MyKaraokeColors.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "8D Spatial Audio",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (spatial8dEnabled) MyKaraokeColors.AccentPink else Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Smooth left-right rotating surround pan (best with earphones)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MyKaraokeColors.ChipTextUnselected
                                    )
                                }
                                Switch(
                                    checked = spatial8dEnabled,
                                    onCheckedChange = viewModel.studioPlayer::setSpatial8d,
                                    modifier = Modifier.testTag("spatial_8d_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = MyKaraokeColors.AccentPink
                                    )
                                )
                            }
                        }

                        // Bass Boost Slider
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MyKaraokeColors.BgDarkSecondary,
                            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bass Boost",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (bassBoost > 0.01f) MyKaraokeColors.NeonGreen else Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${(bassBoost * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MyKaraokeColors.NeonGreen
                                        )
                                        if (bassBoost > 0.01f) {
                                            TextButton(
                                                onClick = { viewModel.studioPlayer.setBassBoost(0f) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier.height(20.dp)
                                            ) { Text("Reset", fontSize = 10.sp) }
                                        }
                                    }
                                }
                                Slider(
                                    value = bassBoost,
                                    onValueChange = viewModel.studioPlayer::setBassBoost,
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MyKaraokeColors.NeonGreen,
                                        activeTrackColor = MyKaraokeColors.NeonGreen
                                    ),
                                    modifier = Modifier
                                        .height(24.dp)
                                        .testTag("bass_boost_slider")
                                )
                            }
                        }

                        // Pitch & Speed Sliders
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val st = pitchSemitones.roundToInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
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
                                    modifier = Modifier.height(24.dp).testTag("pitch_slider")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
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
                                    modifier = Modifier.height(24.dp).testTag("speed_slider")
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
                                    modifier = Modifier.height(24.dp).testTag("music_vol_slider")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mic ${String.format(Locale.US, "%.1fx", micGain)}", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                                Slider(
                                    value = micGain,
                                    onValueChange = viewModel.recorderMixer::setMicGain,
                                    valueRange = 0f..2.5f,
                                    modifier = Modifier.height(24.dp).testTag("mic_gain_slider")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Echo ${(echoAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                                Slider(
                                    value = echoAmount,
                                    onValueChange = viewModel.recorderMixer::setEchoAmount,
                                    valueRange = 0f..1f,
                                    modifier = Modifier.height(24.dp).testTag("echo_slider")
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            MixSubTab.QUEUE -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MyKaraokeColors.CardDark,
                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Up Next (${playbackQueue.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = viewModel::toggleShuffle,
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (shuffleEnabled) MyKaraokeColors.NeonGreen.copy(alpha = 0.2f) else MyKaraokeColors.ChipUnselected,
                                    border = BorderStroke(
                                        1.dp,
                                        if (shuffleEnabled) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder
                                    )
                                ) {
                                    Text(
                                        text = if (shuffleEnabled) "Shuffle ON" else "Shuffle",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (shuffleEnabled) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    onClick = viewModel::cycleRepeatMode,
                                    shape = RoundedCornerShape(16.dp),
                                    color = MyKaraokeColors.ChipUnselected,
                                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                                ) {
                                    Text(
                                        text = "Repeat: ${repeatMode.name}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (playbackQueue.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Queue is empty. Play any song from Home, Search, or Library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MyKaraokeColors.ChipTextUnselected
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(
                                    items = playbackQueue,
                                    key = { idx, item -> "${item.id}_$idx" }
                                ) { idx, item ->
                                    val isCurrent = idx == queueIndex
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.openTrackInMix(item, openMixTab = false) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isCurrent) MyKaraokeColors.NeonGreen.copy(alpha = 0.14f) else MyKaraokeColors.BgDarkSecondary,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) MyKaraokeColors.NeonGreen.copy(alpha = 0.6f) else MyKaraokeColors.CardBorder
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isCurrent) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardElevated
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isCurrent) {
                                                    Icon(
                                                        painter = painterResource(if (isExoPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                                        contentDescription = null,
                                                        tint = MyKaraokeColors.BgDark,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MyKaraokeColors.ChipTextUnselected
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) MyKaraokeColors.NeonGreen else Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.artist} • ${item.source.badge}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MyKaraokeColors.ChipTextUnselected,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeFromQueue(idx) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_close),
                                                    contentDescription = "Remove from queue",
                                                    tint = MyKaraokeColors.IcGrey,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
}

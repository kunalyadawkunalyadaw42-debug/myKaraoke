package com.mykaraoke.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dotmelo.music.R
import com.dotmelo.music.music.MusicPlayerController
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.EarphoneWarningBanner
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.PasteLyricsDialog
import com.mykaraoke.app.ui.components.SyncedLyricsPanel
import com.mykaraoke.app.ui.components.formatDurationMs
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val isLiked = currentTrack != null && playback.likedIds.contains(currentTrack.id)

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

    var showPasteLyricsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        Text("Karaoke Mix Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Pick a song from Home, Search, or local audio.", style = MaterialTheme.typography.bodySmall, color = MyKaraokeColors.ChipTextUnselected)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewModel.selectTab(AppTab.HOME) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Home", fontSize = 11.5.sp)
                        }
                        FilledTonalButton(onClick = onPickLocalTrack, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("File", fontSize = 11.5.sp)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentTrack.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = currentTrack.imageUrl,
                            contentDescription = currentTrack.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentTrack.artist} • ${currentTrack.displayQualityBadge()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MyKaraokeColors.NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                viewModel.openArtistByName(context, currentTrack.artist.substringBefore(",").trim(), currentTrack.imageUrl)
                            }
                        )
                    }
                    if (isBuffering) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MyKaraokeColors.NeonGreen)
                    }
                    IconButton(onClick = { viewModel.toggleFavorite(currentTrack) }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            painter = painterResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline),
                            contentDescription = "Favorite",
                            tint = if (isLiked) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.promptAddToPlaylist(currentTrack) }, modifier = Modifier.size(34.dp)) {
                        Icon(painterResource(R.drawable.ic_add), "Playlist", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }

        // DotMelo Feature Quick Bar
        if (currentTrack != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickActionPill("Reels", MyKaraokeColors.NeonCyan) { viewModel.openVideoReels(context) }
                QuickActionPill("HD Video", MyKaraokeColors.AccentPink) { viewModel.openFullscreenVideo(context, currentTrack) }
                QuickActionPill("EQ / 8D", MyKaraokeColors.NeonGreen) { viewModel.openAudioFxSheet(context) }
                QuickActionPill("Song DNA", Color.White) { viewModel.loadSongDna(currentTrack) }
                QuickActionPill("Download", MyKaraokeColors.NeonCyan) { viewModel.showDownloadPicker(context, currentTrack) }
                QuickActionPill("Sleep", Color.White) { showSleepTimerDialog = true }
                QuickActionPill("Full Player", MyKaraokeColors.NeonGreen) { viewModel.openFullDotMeloPlayer(context) }
            }
        }

        if (!playback.errorMessage.isNullOrBlank()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = Color(0x2EFF4D4D)) {
                Text(playback.errorMessage!!, color = Color(0xFFFF4D4D), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
            }
        }

        EarphoneWarningBanner(
            earphoneStatus = earphoneStatus,
            onRefresh = viewModel::refreshEarphoneStatus
        )

        // Synced Lyrics Panel (powered by DotMelo's 5-provider lyrics!)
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

        // Studio Mixing Console
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            shape = RoundedCornerShape(16.dp),
            color = MyKaraokeColors.CardDark,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Play / Seek Row
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = viewModel::togglePlayPause,
                        enabled = currentTrack != null,
                        shape = CircleShape,
                        color = if (currentTrack != null) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MyKaraokeColors.BgDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val maxDur = durMs.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = posMs.coerceIn(0L, durMs.coerceAtLeast(0L)).toFloat(),
                            onValueChange = { MusicPlayerController.seekTo(it.toLong()) },
                            valueRange = 0f..maxDur,
                            enabled = durMs > 0L,
                            modifier = Modifier.height(20.dp)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatDurationMs(posMs), style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                            Text(formatDurationMs(durMs), style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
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
                        Switch(checked = liveMonitor, onCheckedChange = viewModel.recorderMixer::setLiveMonitorEnabled)
                        Spacer(Modifier.width(6.dp))
                        Text("Ear Monitor", fontSize = 11.5.sp, color = MyKaraokeColors.ChipTextUnselected)
                    }
                    Button(
                        onClick = {
                            if (isRecording) viewModel.stopRecording()
                            else onRequestMicRecording { viewModel.startMixOrSoloRecording() }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color(0xFFFF4D4D) else MyKaraokeColors.NeonGreen,
                            contentColor = if (isRecording) Color.White else MyKaraokeColors.BgDark
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(painterResource(if (isRecording) R.drawable.ic_mic_off else R.drawable.ic_mic_on), null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) "Stop (${formatDurationMs(recordingDurationMs)})" else "Record & Mix (.m4a)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    }
                }

                // Vocal Cut Switch
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan.copy(alpha = 0.12f) else MyKaraokeColors.BgDarkSecondary,
                    border = BorderStroke(1.dp, if (vocalCutEnabled) MyKaraokeColors.NeonCyan.copy(alpha = 0.4f) else MyKaraokeColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Vocal Remover (Vocal Cut)", style = MaterialTheme.typography.labelLarge, color = if (vocalCutEnabled) MyKaraokeColors.NeonCyan else Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Stereo center-channel cancellation (L − R)", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        }
                        Switch(
                            checked = vocalCutEnabled,
                            onCheckedChange = viewModel::setVocalCut,
                            colors = SwitchDefaults.colors(checkedThumbColor = MyKaraokeColors.BgDark, checkedTrackColor = MyKaraokeColors.NeonCyan)
                        )
                    }
                }

                // Pitch & Speed & 8D Width
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        val st = pitchSemitones.roundToInt()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pitch: ${if (st > 0) "+$st" else "$st"} st", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            if (st != 0) Text("Reset", color = MyKaraokeColors.NeonCyan, fontSize = 10.sp, modifier = Modifier.clickable { viewModel.setPitchSemitones(0f) })
                        }
                        Slider(
                            value = pitchSemitones,
                            onValueChange = { viewModel.setPitchSemitones(it.roundToInt().toFloat()) },
                            valueRange = -6f..6f,
                            steps = 11,
                            modifier = Modifier.height(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Speed: ${String.format(Locale.US, "%.2fx", speed)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            if (abs(speed - 1.0f) > 0.01f) Text("1.0x", color = MyKaraokeColors.NeonCyan, fontSize = 10.sp, modifier = Modifier.clickable { viewModel.setPlaybackSpeed(1.0f) })
                        }
                        Slider(
                            value = speed.coerceIn(0.75f, 1.25f),
                            onValueChange = { viewModel.setPlaybackSpeed((it * 20f).roundToInt() / 20f) },
                            valueRange = 0.75f..1.25f,
                            modifier = Modifier.height(20.dp)
                        )
                    }
                }

                // Music Vol, Mic Gain, Echo
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Music ${(musicVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(value = musicVolume, onValueChange = viewModel::setMusicVolume, valueRange = 0f..1f, modifier = Modifier.height(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mic ${String.format(Locale.US, "%.1fx", micGain)}", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(value = micGain, onValueChange = viewModel.recorderMixer::setMicGain, valueRange = 0f..2.5f, modifier = Modifier.height(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Echo ${(echoAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.ChipTextUnselected)
                        Slider(value = echoAmount, onValueChange = viewModel.recorderMixer::setEchoAmount, valueRange = 0f..1f, modifier = Modifier.height(20.dp))
                    }
                }

                // 8D Spatial Stereo Width (DotMelo Audio Lab)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("8D Spatial Width: ${String.format(Locale.US, "%.1fx", stereoWidth)}", style = MaterialTheme.typography.labelSmall, color = MyKaraokeColors.NeonCyan)
                        if (stereoWidth > 1.05f) Text("Flat", color = MyKaraokeColors.ChipTextUnselected, fontSize = 10.sp, modifier = Modifier.clickable { viewModel.setStereoWidth(1.0f) })
                    }
                    Slider(value = stereoWidth, onValueChange = viewModel::setStereoWidth, valueRange = 1.0f..2.0f, modifier = Modifier.height(20.dp))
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
}

@Composable
private fun QuickActionPill(label: String, tint: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

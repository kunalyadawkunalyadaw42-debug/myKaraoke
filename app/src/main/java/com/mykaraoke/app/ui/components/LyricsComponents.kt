package com.mykaraoke.app.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.audio.EarphoneStatus
import com.mykaraoke.app.data.lyrics.LrcParser
import com.mykaraoke.app.data.lyrics.ParsedLyrics
import com.mykaraoke.app.ui.LyricsFontSize
import com.mykaraoke.app.ui.theme.StudioColors
import kotlinx.coroutines.delay

@Composable
fun EarphoneWarningBanner(
    earphoneStatus: EarphoneStatus,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (earphoneStatus.isConnected) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = StudioColors.NeonGreen.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, StudioColors.NeonGreen.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic_on),
                    contentDescription = null,
                    tint = StudioColors.NeonGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Earphones ready${earphoneStatus.deviceLabel?.let { " ($it)" } ?: ""} — feedback-safe recording",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.NeonGreen,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = StudioColors.WarningAmber.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, StudioColors.WarningAmber.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic_off),
                    contentDescription = null,
                    tint = StudioColors.WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Wear wired or Bluetooth earphones before recording to avoid mic feedback.",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioColors.WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Check", color = StudioColors.WarningAmber, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SyncedLyricsPanel(
    parsedLyrics: ParsedLyrics,
    positionMs: Long,
    isPlaying: Boolean,
    lyricsOffsetMs: Long,
    fontSize: LyricsFontSize,
    autoScrollSpeed: Float,
    isFetching: Boolean,
    statusNote: String?,
    onFetchLyrics: () -> Unit,
    onPasteLyrics: () -> Unit,
    onCycleFontSize: () -> Unit,
    onAdjustOffsetMs: (Long) -> Unit,
    onAutoScrollSpeedChange: (Float) -> Unit,
    onSeekToMs: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val totalOffset = lyricsOffsetMs + parsedLyrics.offsetMs

    // For plain untimed lyrics, advance line index automatically when playing
    var plainElapsedMs by remember(parsedLyrics) { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, parsedLyrics, autoScrollSpeed) {
        if (!parsedLyrics.isSynced && parsedLyrics.lines.isNotEmpty() && isPlaying) {
            while (true) {
                delay(150L)
                plainElapsedMs += 150f * autoScrollSpeed
            }
        }
    }

    val activeIndex = remember(parsedLyrics, positionMs, totalOffset, plainElapsedMs) {
        if (parsedLyrics.lines.isEmpty()) {
            -1
        } else if (parsedLyrics.isSynced) {
            LrcParser.findActiveLineIndex(parsedLyrics.lines, positionMs, totalOffset)
        } else {
            LrcParser.findActiveLineIndex(parsedLyrics.lines, plainElapsedMs.toLong(), 0L)
        }
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < parsedLyrics.lines.size) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.CardDark,
        border = BorderStroke(1.dp, StudioColors.CardBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            // Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lyrics),
                    contentDescription = null,
                    tint = StudioColors.NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (parsedLyrics.isSynced) "Synced Lyrics" else "Lyrics",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = onCycleFontSize,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Size: ${fontSize.label}", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onPasteLyrics,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Paste", fontSize = 11.sp)
                }

                FilledTonalButton(
                    onClick = onFetchLyrics,
                    enabled = !isFetching,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Fetch Lyrics", fontSize = 11.sp)
                    }
                }
            }

            // Timing / Scroll Speed sub-bar
            if (parsedLyrics.lines.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                if (parsedLyrics.isSynced) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sync offset: ${if (lyricsOffsetMs >= 0) "+" else ""}${lyricsOffsetMs / 1000f}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { onAdjustOffsetMs(-500L) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("-0.5s", fontSize = 11.sp) }
                            TextButton(
                                onClick = { onAdjustOffsetMs(500L) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("+0.5s", fontSize = 11.sp) }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-scroll ${String.format(java.util.Locale.US, "%.1fx", autoScrollSpeed)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary
                        )
                        Slider(
                            value = autoScrollSpeed,
                            onValueChange = onAutoScrollSpeedChange,
                            valueRange = 0.5f..2.0f,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                                .height(24.dp)
                        )
                    }
                }
            }

            if (!statusNote.isNullOrBlank()) {
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.NeonCyan,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            if (parsedLyrics.lines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StudioColors.BgSurface, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No lyrics loaded yet.\nTap \"Fetch Lyrics\" for synced .lrc from LRCLIB or \"Paste\" to add your own.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.BgSurface)
                        .padding(horizontal = 12.dp)
                        .testTag("lyrics_list"),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(parsedLyrics.lines) { index, line ->
                        val isActive = index == activeIndex
                        val textColor by animateColorAsState(
                            targetValue = if (isActive) StudioColors.NeonGreen else StudioColors.TextSecondary,
                            label = "lyricColor"
                        )
                        Text(
                            text = line.text,
                            fontSize = if (isActive) (fontSize.sp + 2).sp else fontSize.sp.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (isActive) {
                                        Modifier.background(StudioColors.NeonGreen.copy(alpha = 0.10f))
                                    } else Modifier
                                )
                                .clickable(enabled = parsedLyrics.isSynced && onSeekToMs != null) {
                                    onSeekToMs?.invoke((line.timeMs - totalOffset).coerceAtLeast(0L))
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PasteLyricsDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.CardDark,
        title = { Text("Paste Lyrics (.lrc or Plain)") },
        text = {
            Column {
                Text(
                    text = "Supports [mm:ss.xx] synced timestamps or plain text lines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("[00:12.50] Sing along...") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth().testTag("paste_lyrics_input")
                )
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = { onSave(text) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

package com.mykaraoke.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.data.db.PlaylistWithSongs
import com.mykaraoke.app.data.repository.SavedRecording
import com.mykaraoke.app.data.repository.toUnifiedTrack
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.LibrarySection
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.UnifiedTrackRow
import com.mykaraoke.app.ui.components.formatDurationMs
import com.mykaraoke.app.ui.components.formatEpochSeconds
import com.mykaraoke.app.ui.components.formatFileSize

@Composable
fun LibraryScreen(
    viewModel: KaraokeViewModel,
    onPickLocalAudioFiles: () -> Unit,
    onRequestScanAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allSongs by viewModel.allSongs.collectAsState()
    val favoriteSongs by viewModel.favoriteSongs.collectAsState()
    val recentSongs by viewModel.recentSongs.collectAsState()
    val playlists by viewModel.playlistsWithSongs.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val playingRecordingUri by viewModel.playingRecordingUri.collectAsState()
    val isRecordingPlaying by viewModel.isRecordingPlaying.collectAsState()
    val selectedSection by viewModel.selectedLibrarySection.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val isScanning by viewModel.isScanningDevice.collectAsState()

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamePlaylistTarget by remember { mutableStateOf<PlaylistWithSongs?>(null) }
    var renameRecordingTarget by remember { mutableStateOf<SavedRecording?>(null) }
    var deleteRecordingTarget by remember { mutableStateOf<SavedRecording?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 16.dp)
    ) {
        if (selectedSection == null) {
            // Top Library Header + Local Audio actions
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Your Library",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onPickLocalAudioFiles,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Pick Audio", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onRequestScanAudio,
                        enabled = !isScanning,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Scan", fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 2x2 Library Grid Cards (Favorites, Recently Played, Downloaded, My Playlists)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibraryGridCard(
                        title = "Favorites",
                        subtitle = "${favoriteSongs.size} songs",
                        iconRes = R.drawable.ic_heart_filled,
                        gradientColors = listOf(Color(0xFF7B2CBF), Color(0xFF10002B)),
                        onClick = { viewModel.selectLibrarySection(LibrarySection.FAVORITES) },
                        modifier = Modifier.weight(1f).testTag("grid_favorites")
                    )
                    LibraryGridCard(
                        title = "Recently Played",
                        subtitle = "${recentSongs.size} songs",
                        iconRes = R.drawable.ic_history,
                        gradientColors = listOf(Color(0xFFFF2A85), Color(0xFF3A001E)),
                        onClick = { viewModel.selectLibrarySection(LibrarySection.RECENT) },
                        modifier = Modifier.weight(1f).testTag("grid_recent")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val downloadedTotal = allSongs.count { it.isLocal && it.uriString.isNotBlank() } + recordings.size
                    LibraryGridCard(
                        title = "Downloaded",
                        subtitle = "$downloadedTotal items",
                        iconRes = R.drawable.ic_download_done,
                        gradientColors = listOf(Color(0xFF00F5D4), Color(0xFF003530)),
                        onClick = { viewModel.selectLibrarySection(LibrarySection.DOWNLOADED) },
                        modifier = Modifier.weight(1f).testTag("grid_downloaded")
                    )
                    LibraryGridCard(
                        title = "My Playlists",
                        subtitle = "${playlists.size} playlists",
                        iconRes = R.drawable.ic_queue_music,
                        gradientColors = listOf(Color(0xFFFF9E00), Color(0xFF4A1800)),
                        onClick = { viewModel.selectLibrarySection(LibrarySection.PLAYLISTS) },
                        modifier = Modifier.weight(1f).testTag("grid_playlists")
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Quick Local Tracks & Recordings preview below 2x2 grid
            val localTracks = remember(allSongs) {
                allSongs.filter { it.isLocal && it.uriString.isNotBlank() }
            }
            Text(
                text = "Local Tracks & Recordings",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))

            if (localTracks.isEmpty() && recordings.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Tap \"Pick Audio\" or \"Scan\" to load MP3/M4A/WAV tracks from your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MyKaraokeColors.ChipTextUnselected
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(localTracks, key = { "song_${it.id}" }) { song ->
                        val track = song.toUnifiedTrack()
                        UnifiedTrackRow(
                            track = track,
                            onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = localTracks.map { it.toUnifiedTrack() }) },
                            onToggleFavorite = { viewModel.toggleSongEntityFavorite(song) }
                        )
                    }
                    items(recordings, key = { "rec_${it.uri}" }) { rec ->
                        RecordingRowCard(
                            recording = rec,
                            isCurrent = rec.uri == playingRecordingUri,
                            isPlaying = isRecordingPlaying,
                            onPlayPause = { viewModel.togglePlayRecording(rec) },
                            onRename = { renameRecordingTarget = rec },
                            onShare = {
                                val intent = viewModel.recordingsRepository.buildShareIntent(rec)
                                context.startActivity(Intent.createChooser(intent, "Share Karaoke Recording"))
                            },
                            onDelete = { deleteRecordingTarget = rec }
                        )
                    }
                }
            }
        } else {
            // Sub-section view (Favorites, Recently Played, Downloaded, My Playlists)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (selectedSection == LibrarySection.PLAYLISTS && selectedPlaylistId != null) {
                            viewModel.selectPlaylist(null)
                        } else {
                            viewModel.selectLibrarySection(null)
                        }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = selectedSection!!.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                if (selectedSection == LibrarySection.PLAYLISTS && selectedPlaylistId == null) {
                    FilledTonalButton(
                        onClick = { showCreatePlaylistDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("+ New", fontSize = 12.sp)
                    }
                } else if (selectedSection == LibrarySection.DOWNLOADED) {
                    OutlinedButton(
                        onClick = viewModel::refreshRecordings,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Refresh", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            when (selectedSection) {
                LibrarySection.FAVORITES -> {
                    if (favoriteSongs.isEmpty()) {
                        EmptySectionPlaceholder("No favorite songs yet.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(favoriteSongs, key = { it.id }) { song ->
                                val track = song.toUnifiedTrack()
                                UnifiedTrackRow(
                                    track = track,
                                    onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = favoriteSongs.map { it.toUnifiedTrack() }) },
                                    onToggleFavorite = { viewModel.toggleSongEntityFavorite(song) }
                                )
                            }
                        }
                    }
                }

                LibrarySection.RECENT -> {
                    if (recentSongs.isEmpty()) {
                        EmptySectionPlaceholder("No recently played songs yet.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(recentSongs, key = { it.id }) { song ->
                                val track = song.toUnifiedTrack()
                                UnifiedTrackRow(
                                    track = track,
                                    onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = recentSongs.map { it.toUnifiedTrack() }) },
                                    onToggleFavorite = { viewModel.toggleSongEntityFavorite(song) }
                                )
                            }
                        }
                    }
                }

                LibrarySection.DOWNLOADED -> {
                    val localAudio = remember(allSongs) {
                        allSongs.filter { it.isLocal && it.uriString.isNotBlank() }
                    }
                    if (recordings.isEmpty() && localAudio.isEmpty()) {
                        EmptySectionPlaceholder("No downloaded tracks or saved karaoke recordings yet.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            if (recordings.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Karaoke Recordings (Music/MyKaraoke/)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MyKaraokeColors.NeonGreen
                                    )
                                }
                                items(recordings, key = { "rec_${it.uri}" }) { rec ->
                                    RecordingRowCard(
                                        recording = rec,
                                        isCurrent = rec.uri == playingRecordingUri,
                                        isPlaying = isRecordingPlaying,
                                        onPlayPause = { viewModel.togglePlayRecording(rec) },
                                        onRename = { renameRecordingTarget = rec },
                                        onShare = {
                                            val intent = viewModel.recordingsRepository.buildShareIntent(rec)
                                            context.startActivity(Intent.createChooser(intent, "Share Karaoke Recording"))
                                        },
                                        onDelete = { deleteRecordingTarget = rec }
                                    )
                                }
                            }
                            if (localAudio.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Local Audio Files",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MyKaraokeColors.NeonCyan,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                items(localAudio, key = { "loc_${it.id}" }) { song ->
                                    val track = song.toUnifiedTrack()
                                    UnifiedTrackRow(
                                        track = track,
                                        onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = localAudio.map { it.toUnifiedTrack() }) },
                                        onToggleFavorite = { viewModel.toggleSongEntityFavorite(song) }
                                    )
                                }
                            }
                        }
                    }
                }

                LibrarySection.PLAYLISTS -> {
                    val activePlaylist = playlists.firstOrNull { it.playlist.id == selectedPlaylistId }
                    if (activePlaylist != null) {
                        if (activePlaylist.songs.isEmpty()) {
                            EmptySectionPlaceholder("Playlist \"${activePlaylist.playlist.name}\" is empty.")
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                items(activePlaylist.songs, key = { it.id }) { song ->
                                    val track = song.toUnifiedTrack()
                                    UnifiedTrackRow(
                                        track = track,
                                        onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = activePlaylist.songs.map { it.toUnifiedTrack() }) },
                                        onToggleFavorite = { viewModel.toggleSongEntityFavorite(song) }
                                    )
                                }
                            }
                        }
                    } else if (playlists.isEmpty()) {
                        EmptySectionPlaceholder("No playlists yet. Tap \"+ New\" or import a Spotify/JioSaavn playlist.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(playlists, key = { it.playlist.id }) { item ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectPlaylist(item.playlist.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MyKaraokeColors.CardDark,
                                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_queue_music),
                                            contentDescription = null,
                                            tint = MyKaraokeColors.NeonCyan,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.playlist.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text("${item.songs.size} song(s)", style = MaterialTheme.typography.bodySmall, color = MyKaraokeColors.ChipTextUnselected)
                                        }
                                        IconButton(onClick = { renamePlaylistTarget = item }) {
                                            Icon(painterResource(R.drawable.ic_edit), "Rename", tint = MyKaraokeColors.ChipTextUnselected, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { viewModel.deletePlaylist(item.playlist.id) }) {
                                            Icon(painterResource(R.drawable.ic_delete), "Delete", tint = Color(0xFFFF4D4D), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                null -> {}
            }
        }
    }

    if (showCreatePlaylistDialog) {
        SimpleInputDialog(
            title = "Create Playlist",
            initialValue = "",
            confirmLabel = "Create",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    renamePlaylistTarget?.let { target ->
        SimpleInputDialog(
            title = "Rename Playlist",
            initialValue = target.playlist.name,
            confirmLabel = "Save",
            onDismiss = { renamePlaylistTarget = null },
            onConfirm = { name ->
                viewModel.renamePlaylist(target.playlist.id, name)
                renamePlaylistTarget = null
            }
        )
    }

    renameRecordingTarget?.let { target ->
        SimpleInputDialog(
            title = "Rename Recording",
            initialValue = target.title,
            confirmLabel = "Rename",
            inputTag = "rename_recording_input",
            onDismiss = { renameRecordingTarget = null },
            onConfirm = { name ->
                viewModel.renameRecording(target, name)
                renameRecordingTarget = null
            }
        )
    }

    deleteRecordingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteRecordingTarget = null },
            containerColor = MyKaraokeColors.CardDark,
            title = { Text("Delete Recording?", color = Color.White) },
            text = { Text("Permanently delete \"${target.fileName}\"?", color = MyKaraokeColors.ChipTextUnselected) },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        viewModel.deleteRecording(target)
                        deleteRecordingTarget = null
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0x33FF4D4D),
                        contentColor = Color(0xFFFF4D4D)
                    )
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteRecordingTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LibraryGridCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    gradientColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(106.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(colors = gradientColors))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RecordingRowCard(
    recording: SavedRecording,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(
            1.dp,
            if (isCurrent) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = if (isCurrent) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardElevated,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(if (isCurrent && isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = "Play/Pause",
                        tint = if (isCurrent) MyKaraokeColors.BgDark else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recording.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(
                    formatDurationMs(recording.durationMs),
                    formatFileSize(recording.sizeBytes),
                    formatEpochSeconds(recording.dateModifiedSec)
                ).filter { it.isNotBlank() }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected,
                    maxLines = 1
                )
            }
            IconButton(onClick = onRename) {
                Icon(painterResource(R.drawable.ic_edit), "Rename", tint = MyKaraokeColors.ChipTextUnselected, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onShare) {
                Icon(painterResource(R.drawable.ic_share), "Share", tint = MyKaraokeColors.NeonCyan, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), "Delete", tint = Color(0xFFFF4D4D), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptySectionPlaceholder(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MyKaraokeColors.ChipTextUnselected)
    }
}

@Composable
private fun SimpleInputDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    inputTag: String = "simple_input",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = { Text(title, color = Color.White) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(inputTag)
            )
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onConfirm(value) },
                enabled = value.isNotBlank()
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

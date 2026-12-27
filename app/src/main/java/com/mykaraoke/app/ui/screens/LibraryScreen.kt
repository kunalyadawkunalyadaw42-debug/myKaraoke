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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dotmelo.music.R
import com.dotmelo.music.download.OfflineMediaItem
import com.dotmelo.music.music.MusicUserPlaylist
import com.mykaraoke.app.data.CrossPlatformLikeEntry
import com.mykaraoke.app.data.LinkedSource
import com.mykaraoke.app.data.PlatformLikeStatus
import com.mykaraoke.app.data.repository.SavedRecording
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.LibrarySection
import com.mykaraoke.app.ui.components.AccountWebLoginDialog
import com.mykaraoke.app.ui.components.DotMeloTrackRow
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.formatDurationMs
import com.mykaraoke.app.ui.components.formatEpochSeconds
import com.mykaraoke.app.ui.components.formatFileSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: KaraokeViewModel,
    onPickLocalAudioFiles: () -> Unit,
    onRequestScanAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val likedTracks by viewModel.likedTracks.collectAsState()
    val recentTracks by viewModel.recentTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val localTracks by viewModel.localTracks.collectAsState()
    val offlineDownloads by viewModel.offlineDownloads.collectAsState()
    val stats by viewModel.listeningStats.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val playingRecordingUri by viewModel.playingRecordingUri.collectAsState()
    val isRecordingPlaying by viewModel.isRecordingPlaying.collectAsState()
    val selectedSection by viewModel.selectedLibrarySection.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val isScanning by viewModel.isScanningDevice.collectAsState()
    val isRefreshingLibrary by viewModel.isRefreshingLibrary.collectAsState()
    val platformLikeEntries by viewModel.platformLikeEntries.collectAsState()
    val linkedAccounts by viewModel.linkedAccounts.collectAsState()
    val likedIds = viewModel.playbackState.collectAsState().value.likedIds

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showPlatformLikeDialog by remember { mutableStateOf(false) }
    var webLikeTarget by remember { mutableStateOf<Pair<CrossPlatformLikeEntry, LinkedSource>?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<MusicUserPlaylist?>(null) }
    var renameRecordingTarget by remember { mutableStateOf<SavedRecording?>(null) }
    var deleteRecordingTarget by remember { mutableStateOf<SavedRecording?>(null) }

    val syncedAccountPlaylists = remember(playlists) {
        playlists.filter { it.name.contains("•") }
    }
    val connectedCount = linkedAccounts.values.count { it.isConnected }
    val pendingPlatformLikes = platformLikeEntries.sumOf { e ->
        e.statuses.values.count { it == PlatformLikeStatus.QUEUED }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshingLibrary || isScanning,
        onRefresh = { viewModel.refreshAllLibraryData() },
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            if (selectedSection == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Your Library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onPickLocalAudioFiles, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(32.dp)) {
                        Text("Pick Audio", fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onRequestScanAudio, enabled = !isScanning, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(32.dp)) {
                        if (isScanning) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                        else Text("Scan", fontSize = 11.sp)
                    }
                }
            }

            // 2x2 Gradient Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryGridCard("Favorites", "${likedTracks.size} songs", R.drawable.ic_heart_filled, listOf(Color(0xFF7B2CBF), Color(0xFF10002B)), { viewModel.selectLibrarySection(LibrarySection.FAVORITES) }, Modifier.weight(1f))
                    LibraryGridCard("Recently Played", "${recentTracks.size} songs", R.drawable.ic_history, listOf(Color(0xFFFF2A85), Color(0xFF3A001E)), { viewModel.selectLibrarySection(LibrarySection.RECENT) }, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val totalOffline = offlineDownloads.size + localTracks.size + recordings.size
                    LibraryGridCard("Downloaded", "$totalOffline items", R.drawable.ic_download_done, listOf(Color(0xFF00F5D4), Color(0xFF003530)), { viewModel.selectLibrarySection(LibrarySection.DOWNLOADED) }, Modifier.weight(1f))
                    LibraryGridCard("My Playlists", "${playlists.size} playlists", R.drawable.ic_queue_music, listOf(Color(0xFFFF9E00), Color(0xFF4A1800)), { viewModel.selectLibrarySection(LibrarySection.PLAYLISTS) }, Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Linked Accounts & Cross-Platform Like Sync Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MyKaraokeColors.CardDark,
                border = BorderStroke(1.dp, MyKaraokeColors.NeonGreen.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showPlatformLikeDialog = true }
                    ) {
                        Text(
                            text = "Account Sync & 6-Platform Likes",
                            color = MyKaraokeColors.NeonGreen,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$connectedCount linked • ${syncedAccountPlaylists.size} synced playlists • $pendingPlatformLikes pending likes",
                            color = MyKaraokeColors.ChipTextUnselected,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (platformLikeEntries.isNotEmpty()) {
                            TextButton(
                                onClick = { showPlatformLikeDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Likes", color = MyKaraokeColors.NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = viewModel::openLinkedAccounts,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Link", color = MyKaraokeColors.NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Show Synced Account Playlists directly on main Library page
            if (syncedAccountPlaylists.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    syncedAccountPlaylists.forEach { pl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MyKaraokeColors.BgDarkSecondary,
                            border = BorderStroke(1.dp, MyKaraokeColors.NeonCyan.copy(alpha = 0.4f)),
                            modifier = Modifier.clickable {
                                viewModel.selectPlaylist(pl.id)
                                viewModel.selectLibrarySection(LibrarySection.PLAYLISTS)
                            }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                Text(pl.name, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("${pl.tracks.size} songs", color = MyKaraokeColors.NeonCyan, fontSize = 9.5.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // DotMelo On-Device Listening Stats Card
            if (stats.totalPlays > 0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MyKaraokeColors.CardDark,
                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Listening Stats", color = MyKaraokeColors.NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("${stats.totalPlays} plays • ${stats.totalMinutes} mins", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            val topArtist = stats.topArtists.firstOrNull()?.first
                            if (!topArtist.isNullOrBlank()) {
                                Text("Top Artist: $topArtist", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                            }
                        }
                        if (stats.topArtists.isNotEmpty()) {
                            TextButton(onClick = { viewModel.openArtistByName(context, stats.topArtists.first().first) }) {
                                Text("Profile →", color = MyKaraokeColors.NeonCyan, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Text("Recordings, Vault & Local Tracks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))

            if (recordings.isEmpty() && offlineDownloads.isEmpty() && localTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Record in Mix Studio, download songs, or tap \"Pick Audio\" / \"Scan\".",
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
                    items(offlineDownloads, key = { "off_${it.id}" }) { item ->
                        OfflineItemRowCard(
                            item = item,
                            onPlay = { viewModel.playOfflineItem(item) },
                            onExport = { viewModel.exportOfflineItem(item) },
                            onDelete = { viewModel.deleteOfflineItem(item) }
                        )
                    }
                    items(localTracks, key = { "loc_${it.id}" }) { track ->
                        DotMeloTrackRow(
                            track = track,
                            isLiked = likedIds.contains(track.id),
                            onClick = { viewModel.playTrackInMix(track, openMix = true) },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onAddToPlaylist = { viewModel.promptAddToPlaylist(track) }
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (selectedSection == LibrarySection.PLAYLISTS && selectedPlaylistId != null) viewModel.selectPlaylist(null)
                        else viewModel.selectLibrarySection(null)
                    }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = Color.White)
                    }
                    Text(selectedSection!!.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                }
                if (selectedSection == LibrarySection.PLAYLISTS && selectedPlaylistId == null) {
                    FilledTonalButton(onClick = { showCreatePlaylistDialog = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("+ New", fontSize = 12.sp)
                    }
                } else if (selectedSection == LibrarySection.DOWNLOADED) {
                    OutlinedButton(onClick = { viewModel.refreshRecordings(); viewModel.refreshLibrarySnapshots() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Refresh", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            when (selectedSection) {
                LibrarySection.FAVORITES -> {
                    if (likedTracks.isEmpty()) EmptySectionPlaceholder("No favorite songs yet.")
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                        items(likedTracks, key = { it.id }) { tr ->
                            DotMeloTrackRow(tr, likedIds.contains(tr.id), { viewModel.playQueueAndOpenMix(likedTracks, likedTracks.indexOf(tr)) }, { viewModel.toggleFavorite(tr) }, { viewModel.promptAddToPlaylist(tr) })
                        }
                    }
                }
                LibrarySection.RECENT -> {
                    if (recentTracks.isEmpty()) EmptySectionPlaceholder("No recently played songs yet.")
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                        items(recentTracks, key = { it.id }) { tr ->
                            DotMeloTrackRow(tr, likedIds.contains(tr.id), { viewModel.playQueueAndOpenMix(recentTracks, recentTracks.indexOf(tr)) }, { viewModel.toggleFavorite(tr) }, { viewModel.promptAddToPlaylist(tr) })
                        }
                    }
                }
                LibrarySection.DOWNLOADED -> {
                    if (recordings.isEmpty() && offlineDownloads.isEmpty() && localTracks.isEmpty()) {
                        EmptySectionPlaceholder("No downloads, local audio, or saved karaoke recordings yet.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                            if (recordings.isNotEmpty()) {
                                item { Text("Karaoke Recordings (Music/MyKaraoke/)", style = MaterialTheme.typography.labelLarge, color = MyKaraokeColors.NeonGreen) }
                                items(recordings, key = { "rec_${it.uri}" }) { rec ->
                                    RecordingRowCard(rec, rec.uri == playingRecordingUri, isRecordingPlaying, { viewModel.togglePlayRecording(rec) }, { renameRecordingTarget = rec }, {
                                        context.startActivity(Intent.createChooser(viewModel.recordingsRepository.buildShareIntent(rec), "Share Karaoke Recording"))
                                    }, { deleteRecordingTarget = rec })
                                }
                            }
                            if (offlineDownloads.isNotEmpty()) {
                                item { Text("Offline Music Vault", style = MaterialTheme.typography.labelLarge, color = MyKaraokeColors.NeonCyan, modifier = Modifier.padding(top = 6.dp)) }
                                items(offlineDownloads, key = { "off_${it.id}" }) { item ->
                                    OfflineItemRowCard(item, { viewModel.playOfflineItem(item) }, { viewModel.exportOfflineItem(item) }, { viewModel.deleteOfflineItem(item) })
                                }
                            }
                            if (localTracks.isNotEmpty()) {
                                item { Text("Local Audio Files", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(top = 6.dp)) }
                                items(localTracks, key = { "loc_${it.id}" }) { tr ->
                                    DotMeloTrackRow(tr, likedIds.contains(tr.id), { viewModel.playTrackInMix(tr) }, { viewModel.toggleFavorite(tr) }, { viewModel.promptAddToPlaylist(tr) })
                                }
                            }
                        }
                    }
                }
                LibrarySection.PLAYLISTS -> {
                    val active = playlists.firstOrNull { it.id == selectedPlaylistId }
                    if (active != null) {
                        if (active.tracks.isEmpty()) EmptySectionPlaceholder("Playlist \"${active.name}\" is empty.")
                        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                            items(active.tracks, key = { it.id }) { tr ->
                                DotMeloTrackRow(tr, likedIds.contains(tr.id), { viewModel.playQueueAndOpenMix(active.tracks, active.tracks.indexOf(tr)) }, { viewModel.toggleFavorite(tr) })
                            }
                        }
                    } else if (playlists.isEmpty()) {
                        EmptySectionPlaceholder("No playlists yet. Tap \"+ New\" or import a Spotify playlist.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                            items(playlists, key = { it.id }) { pl ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectPlaylist(pl.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MyKaraokeColors.CardDark,
                                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(R.drawable.ic_queue_music), null, tint = MyKaraokeColors.NeonCyan, modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text("${pl.tracks.size} song(s)", style = MaterialTheme.typography.bodySmall, color = MyKaraokeColors.ChipTextUnselected)
                                        }
                                        IconButton(onClick = { renamePlaylistTarget = pl }) {
                                            Icon(painterResource(R.drawable.ic_edit), "Rename", tint = MyKaraokeColors.ChipTextUnselected, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) {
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
    }

    if (showCreatePlaylistDialog) {
        SimpleInputDialog("Create Playlist", "", "Create", { showCreatePlaylistDialog = false }) { name ->
            viewModel.createPlaylist(name)
            showCreatePlaylistDialog = false
        }
    }
    renamePlaylistTarget?.let { target ->
        SimpleInputDialog("Rename Playlist", target.name, "Save", { renamePlaylistTarget = null }) { name ->
            viewModel.renamePlaylist(target.id, name)
            renamePlaylistTarget = null
        }
    }
    renameRecordingTarget?.let { target ->
        SimpleInputDialog("Rename Recording", target.title, "Rename", { renameRecordingTarget = null }) { name ->
            viewModel.renameRecording(target, name)
            renameRecordingTarget = null
        }
    }
    deleteRecordingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteRecordingTarget = null },
            containerColor = MyKaraokeColors.CardDark,
            title = { Text("Delete Recording?", color = Color.White) },
            text = { Text("Permanently delete \"${target.fileName}\"?", color = MyKaraokeColors.ChipTextUnselected) },
            confirmButton = {
                FilledTonalButton(
                    onClick = { viewModel.deleteRecording(target); deleteRecordingTarget = null },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0x33FF4D4D), contentColor = Color(0xFFFF4D4D))
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteRecordingTarget = null }) { Text("Cancel") } }
        )
    }

    if (showPlatformLikeDialog) {
        AlertDialog(
            onDismissRequest = { showPlatformLikeDialog = false },
            containerColor = MyKaraokeColors.CardDark,
            title = {
                Text(
                    "6-Platform Like Sync",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "YouTube auto-likes in background when signed in. Tap any other platform pill below to open the song inside your logged-in session and finish liking in 1 tap.",
                        color = MyKaraokeColors.ChipTextUnselected,
                        fontSize = 10.5.sp
                    )
                    if (platformLikeEntries.isEmpty()) {
                        Text(
                            text = "Like any song with the heart icon to sync it across all 6 platforms.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        platformLikeEntries.take(25).forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MyKaraokeColors.BgDarkSecondary,
                                border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = entry.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.artist,
                                        color = MyKaraokeColors.ChipTextUnselected,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        LinkedSource.entries.forEach { src ->
                                            val st = entry.statuses[src] ?: PlatformLikeStatus.NEEDS_LOGIN
                                            val short = when (src) {
                                                LinkedSource.YOUTUBE -> "YT"
                                                LinkedSource.SPOTIFY -> "Spotify"
                                                LinkedSource.JIOSAAVN -> "Saavn"
                                                LinkedSource.APPLE_MUSIC -> "Apple"
                                                LinkedSource.AUDIUS -> "Audius"
                                                LinkedSource.AMAZON -> "Amazon"
                                            }
                                            val bg = when (st) {
                                                PlatformLikeStatus.LIKED -> MyKaraokeColors.NeonGreen.copy(alpha = 0.22f)
                                                PlatformLikeStatus.QUEUED -> MyKaraokeColors.NeonCyan.copy(alpha = 0.16f)
                                                PlatformLikeStatus.NEEDS_LOGIN -> MyKaraokeColors.CardDark
                                            }
                                            val fg = when (st) {
                                                PlatformLikeStatus.LIKED -> MyKaraokeColors.NeonGreen
                                                PlatformLikeStatus.QUEUED -> MyKaraokeColors.NeonCyan
                                                PlatformLikeStatus.NEEDS_LOGIN -> MyKaraokeColors.ChipTextUnselected
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = bg,
                                                border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
                                                modifier = Modifier.clickable {
                                                    showPlatformLikeDialog = false
                                                    webLikeTarget = entry to src
                                                }
                                            ) {
                                                Text(
                                                    text = if (st == PlatformLikeStatus.LIKED) "✓ $short" else short,
                                                    color = fg,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlatformLikeDialog = false }) {
                    Text("Close", color = MyKaraokeColors.NeonGreen)
                }
            }
        )
    }

    webLikeTarget?.let { (entry, src) ->
        AccountWebLoginDialog(
            source = src,
            initialUrl = entry.urlFor(src),
            actionLabel = "Mark Liked",
            onDismiss = { webLikeTarget = null },
            onCheckAndFinish = { _, _, _ ->
                viewModel.markPlatformLikeSynced(entry.trackId, src)
                webLikeTarget = null
            }
        )
    }
}

@Composable
private fun LibraryGridCard(title: String, subtitle: String, iconRes: Int, gradientColors: List<Color>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(100.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(colors = gradientColors))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(painterResource(iconRes), title, tint = Color.White, modifier = Modifier.size(22.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun OfflineItemRowCard(item: OfflineMediaItem, onPlay: () -> Unit, onExport: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(14.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_download_done), null, tint = MyKaraokeColors.NeonCyan, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val statusText = if (item.progress in 1..99) "Downloading ${item.progress}%" else "${item.showTitle.ifBlank { "Offline" }} • ${item.status.name}"
                Text(statusText, color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp, maxLines = 1)
            }
            if (item.localPath.isNotBlank()) {
                IconButton(onClick = onExport, modifier = Modifier.size(34.dp)) {
                    Icon(painterResource(R.drawable.ic_share), "Export", tint = MyKaraokeColors.NeonCyan, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(painterResource(R.drawable.ic_delete), "Delete", tint = Color(0xFFFF4D4D), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RecordingRowCard(recording: SavedRecording, isCurrent: Boolean, isPlaying: Boolean, onPlayPause: () -> Unit, onRename: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, if (isCurrent) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onPlayPause, shape = CircleShape, color = if (isCurrent) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardElevated, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (isCurrent && isPlaying) R.drawable.ic_pause else R.drawable.ic_play), "Play/Pause", tint = if (isCurrent) MyKaraokeColors.BgDark else Color.White, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(recording.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = listOf(formatDurationMs(recording.durationMs), formatFileSize(recording.sizeBytes), formatEpochSeconds(recording.dateModifiedSec)).filter { it.isNotBlank() }.joinToString(" • ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MyKaraokeColors.ChipTextUnselected, maxLines = 1)
            }
            IconButton(onClick = onRename, modifier = Modifier.size(34.dp)) { Icon(painterResource(R.drawable.ic_edit), "Rename", tint = MyKaraokeColors.ChipTextUnselected, modifier = Modifier.size(17.dp)) }
            IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) { Icon(painterResource(R.drawable.ic_share), "Share", tint = MyKaraokeColors.NeonCyan, modifier = Modifier.size(17.dp)) }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) { Icon(painterResource(R.drawable.ic_delete), "Delete", tint = Color(0xFFFF4D4D), modifier = Modifier.size(17.dp)) }
        }
    }
}

@Composable
private fun EmptySectionPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MyKaraokeColors.ChipTextUnselected)
    }
}

@Composable
private fun SimpleInputDialog(title: String, initialValue: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = { Text(title, color = Color.White) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { FilledTonalButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

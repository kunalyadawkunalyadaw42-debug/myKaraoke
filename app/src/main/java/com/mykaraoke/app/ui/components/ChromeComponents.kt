package com.mykaraoke.app.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dotmelo.music.R
import com.dotmelo.music.music.MusicCollection
import com.dotmelo.music.music.MusicTrack
import com.dotmelo.music.music.MusicUserPlaylist
import com.dotmelo.music.music.SongDnaInfo
import com.mykaraoke.app.ui.AppTab

object MyKaraokeColors {
    val BgDark = Color(0xFF0E0E12)
    val BgDarkSecondary = Color(0xFF14141A)
    val CardDark = Color(0xFF1C1C24)
    val CardElevated = Color(0xFF252532)
    val CardBorder = Color(0xFF2E2E3D)
    val NeonGreen = Color(0xFF00FF87)
    val NeonCyan = Color(0xFF00F5D4)
    val AccentPink = Color(0xFFFF2A85)
    val AccentPurple = Color(0xFF7B2CBF)
    val ChipUnselected = Color(0xFF24242F)
    val ChipTextUnselected = Color(0xFFA0A0AB)
    val NavPillBg = Color(0xFF181822)
    val NavPillBorder = Color(0xFF2A2A38)
    val IcGrey = Color(0xFF8E8E93)
}

@Composable
fun MyKaraokeTopBar(
    isConnected: Boolean,
    isMicOn: Boolean,
    recordingDurationMs: Long,
    onToggleMic: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "myKaraoke",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) MyKaraokeColors.NeonGreen else MyKaraokeColors.IcGrey)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isConnected) "CONNECTED" else "OFFLINE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    color = if (isConnected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onToggleMic,
                shape = RoundedCornerShape(24.dp),
                color = if (isMicOn) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                border = if (isMicOn) null else BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                modifier = Modifier.testTag("top_mic_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(if (isMicOn) R.drawable.ic_mic_on else R.drawable.ic_mic_off),
                        contentDescription = if (isMicOn) "Mic On" else "Mic Off",
                        tint = if (isMicOn) MyKaraokeColors.BgDark else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isMicOn && recordingDurationMs > 0L -> "MIC ON ${formatDurationMs(recordingDurationMs)}"
                            isMicOn -> "MIC ON"
                            else -> "MIC OFF"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isMicOn) MyKaraokeColors.BgDark else Color.White
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(38.dp)
                    .testTag("top_settings_btn")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Settings",
                    tint = MyKaraokeColors.ChipTextUnselected,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun PersistentMiniPlayerBar(
    currentTrack: MusicTrack?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLiked: Boolean,
    onOpenMix: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenMix,
        shape = RoundedCornerShape(18.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(MyKaraokeColors.AccentPurple, MyKaraokeColors.CardElevated)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (currentTrack != null && currentTrack.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = currentTrack.imageUrl,
                        contentDescription = currentTrack.title,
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

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentTrack?.title ?: "No song playing",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = if (currentTrack != null) {
                    "${currentTrack.artist} • ${currentTrack.displayQualityBadge()}"
                } else {
                    "Tap any track to sing in Mix"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MyKaraokeColors.ChipTextUnselected,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(20.dp)
                        .padding(end = 4.dp),
                    strokeWidth = 2.dp,
                    color = MyKaraokeColors.NeonGreen
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                enabled = currentTrack != null,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                    ),
                    contentDescription = "Favorite",
                    tint = if (isLiked) MyKaraokeColors.AccentPink else MyKaraokeColors.ChipTextUnselected,
                    modifier = Modifier.size(20.dp)
                )
            }

            Surface(
                onClick = onTogglePlayPause,
                enabled = currentTrack != null,
                shape = CircleShape,
                color = if (currentTrack != null) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = if (currentTrack != null) MyKaraokeColors.BgDark else MyKaraokeColors.IcGrey,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingBottomNavBar(
    currentTab: AppTab,
    isSearchOpen: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(58.dp),
            shape = RoundedCornerShape(28.dp),
            color = MyKaraokeColors.NavPillBg,
            border = BorderStroke(1.dp, MyKaraokeColors.NavPillBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = !isSearchOpen && currentTab == tab
                    val iconRes = when (tab) {
                        AppTab.HOME -> R.drawable.ic_home
                        AppTab.MIX -> R.drawable.ic_mix
                        AppTab.LIBRARY -> R.drawable.ic_library
                    }
                    val tint = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.IcGrey
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onOpenSearch,
            shape = CircleShape,
            color = if (isSearchOpen) MyKaraokeColors.NeonGreen else MyKaraokeColors.NavPillBg,
            border = BorderStroke(1.dp, MyKaraokeColors.NavPillBorder),
            modifier = Modifier
                .size(58.dp)
                .testTag("floating_search_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = "Search",
                    tint = if (isSearchOpen) MyKaraokeColors.BgDark else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun DotMeloTrackRow(
    track: MusicTrack,
    isLiked: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MyKaraokeColors.CardDark,
        border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeColor = when {
                track.localUri.isNotBlank() -> MyKaraokeColors.NeonGreen
                track.youtubeUrl.isNotBlank() -> MyKaraokeColors.AccentPink
                track.sourceTag.contains("Audius", true) -> MyKaraokeColors.AccentPurple
                track.sourceTag.contains("Spotify", true) -> MyKaraokeColors.NeonGreen
                else -> MyKaraokeColors.NeonCyan
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (track.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.imageUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (track.youtubeUrl.isNotBlank()) R.drawable.ic_youtube else R.drawable.ic_music_note
                        ),
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = buildList {
                    add(track.artist)
                    if (track.durationSec > 0) add(track.formattedDuration())
                    add(track.displayQualityBadge())
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onAddToPlaylist != null) {
                IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = "Add to playlist",
                        tint = MyKaraokeColors.IcGrey,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    painter = painterResource(
                        if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                    ),
                    contentDescription = "Favorite",
                    tint = if (isLiked) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun ImportLinkDialog(
    isImporting: Boolean,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var link by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = { Text("Import Link", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    text = "Paste a Spotify, YouTube, or JioSaavn track/playlist link. Full 320kbps playback + 5-provider synced lyrics load automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = { Text("https://open.spotify.com/...") },
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_link_input")
                )
                if (isImporting) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MyKaraokeColors.NeonGreen
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Importing tracks...", fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(link) },
                enabled = link.isNotBlank() && !isImporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MyKaraokeColors.NeonGreen,
                    contentColor = MyKaraokeColors.BgDark
                )
            ) {
                Text("IMPORT", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isImporting) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CollectionTracksDialog(
    collection: MusicCollection,
    tracks: List<MusicTrack>,
    likedIds: Set<String>,
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleFavorite: (MusicTrack) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (collection.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = collection.imageUrl,
                        contentDescription = collection.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(collection.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp)
                    Text("${tracks.size} tracks • ${collection.subtitle}", color = MyKaraokeColors.NeonCyan, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    DotMeloTrackRow(
                        track = track,
                        isLiked = likedIds.contains(track.id),
                        onClick = { onSelectTrack(idx) },
                        onToggleFavorite = { onToggleFavorite(track) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPlayAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MyKaraokeColors.NeonGreen,
                    contentColor = MyKaraokeColors.BgDark
                )
            ) { Text("Play All", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun SongDnaDialog(
    info: SongDnaInfo,
    onDismiss: () -> Unit,
    onOpenArtist: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = {
            Column {
                Text("Song DNA", color = MyKaraokeColors.NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(info.trackTitle, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2)
                Text("${info.artistName}${if (info.releaseYear.isNotBlank()) " • ${info.releaseYear}" else ""}", color = MyKaraokeColors.ChipTextUnselected, fontSize = 12.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (info.songStory.isNotBlank()) {
                    Text(info.songStoryTitle, color = MyKaraokeColors.NeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(info.songStory, color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
                }
                if (info.artistBio.isNotBlank()) {
                    Text("About ${info.artistName}", color = MyKaraokeColors.NeonCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(info.artistBio, color = MyKaraokeColors.ChipTextUnselected, fontSize = 12.sp)
                }
                if (info.songStory.isBlank() && info.artistBio.isBlank()) {
                    Text("No story available for this track yet.", color = MyKaraokeColors.ChipTextUnselected, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenArtist) { Text("Artist Profile", color = MyKaraokeColors.NeonGreen) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    track: MusicTrack,
    playlists: List<MusicUserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = { Text("Add to Playlist", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, color = MyKaraokeColors.NeonCyan, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                playlists.forEach { pl ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MyKaraokeColors.BgDarkSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPlaylist(pl.id) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${pl.tracks.size} songs", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                        }
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Or new playlist name...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                Button(
                    onClick = { onCreateAndAdd(newName.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = MyKaraokeColors.NeonGreen, contentColor = MyKaraokeColors.BgDark)
                ) { Text("Create & Add") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun SettingsDialog(
    audioQuality: String,
    crossfadeSec: Int,
    sponsorBlockEnabled: Boolean,
    linkedAccountsCount: Int = 0,
    onOpenLinkedAccounts: () -> Unit = {},
    onSelectQuality: (String) -> Unit,
    onSelectCrossfade: (Int) -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenFullDotMeloPlayer: () -> Unit,
    onOpenClassicDotMeloUi: () -> Unit,
    onScanLocalAudio: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = { Text("myKaraoke Settings", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Streaming, 8D Audio, Bass Boost & Live Mic Studio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.NeonCyan
                )

                // Linked Music Accounts & Taste Sync entry
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MyKaraokeColors.NeonGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MyKaraokeColors.NeonGreen.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLinkedAccounts() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Linked Accounts & Taste Sync",
                                color = MyKaraokeColors.NeonGreen,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (linkedAccountsCount > 0) {
                                    "$linkedAccountsCount / 6 sources linked • Tap to manage"
                                } else {
                                    "Link YouTube, Spotify, JioSaavn & more"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.5.sp
                            )
                        }
                        Text(
                            text = "Open →",
                            color = MyKaraokeColors.NeonGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("Streaming Quality", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("auto" to "Auto", "320" to "320k", "160" to "160k", "96" to "96k").forEach { (key, label) ->
                        val active = audioQuality == key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                            modifier = Modifier.clickable { onSelectQuality(key) }
                        ) {
                            Text(
                                text = label,
                                color = if (active) MyKaraokeColors.BgDark else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Text("Crossfade (sec)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 3, 5, 8).forEach { sec ->
                        val active = crossfadeSec == sec
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MyKaraokeColors.NeonCyan else MyKaraokeColors.ChipUnselected,
                            modifier = Modifier.clickable { onSelectCrossfade(sec) }
                        ) {
                            Text(
                                text = if (sec == 0) "Off" else "${sec}s",
                                color = if (active) MyKaraokeColors.BgDark else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("SponsorBlock Auto-Skip", color = Color.White, fontSize = 12.sp)
                    Switch(checked = sponsorBlockEnabled, onCheckedChange = onToggleSponsorBlock)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDismiss(); onPickLocalAudio() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
                        Text("Pick Audio", fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { onDismiss(); onScanLocalAudio() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
                        Text("Scan Device", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = MyKaraokeColors.NeonGreen) }
        }
    )
}

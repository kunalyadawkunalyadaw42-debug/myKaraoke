package com.mykaraoke.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.data.sources.MusicSourceType
import com.mykaraoke.app.data.sources.UnifiedTrack
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.theme.StudioColors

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MyKaraokeColors.CardElevated),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "myKaraoke logo",
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "myKaraoke",
                    fontSize = 21.sp,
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
                        text = if (isMicOn) "MIC ON ${formatDurationMs(recordingDurationMs)}" else "MIC OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isMicOn) MyKaraokeColors.BgDark else Color.White
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(38.dp).testTag("top_settings_btn")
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
    currentTrack: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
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
            // Song art badge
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
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "myKaraoke",
                    modifier = Modifier.size(36.dp)
                )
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
                    "${currentTrack.artist} • ${currentTrack.source.badge}"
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

            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).padding(end = 4.dp),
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
                        if (currentTrack?.isFavorite == true) R.drawable.ic_heart_filled
                        else R.drawable.ic_heart_outline
                    ),
                    contentDescription = "Favorite",
                    tint = if (currentTrack?.isFavorite == true) MyKaraokeColors.AccentPink
                    else MyKaraokeColors.ChipTextUnselected,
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
        // Floating pill nav: Home, Mix, Library
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(58.dp),
            shape = RoundedCornerShape(28.dp),
            color = MyKaraokeColors.NavPillBg,
            border = BorderStroke(1.dp, MyKaraokeColors.NavPillBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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

        // Separate circular Search button on the right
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
fun UnifiedTrackRow(
    track: UnifiedTrack,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeColor = when (track.source) {
                MusicSourceType.LOCAL -> MyKaraokeColors.NeonGreen
                MusicSourceType.JIOSAAVN -> MyKaraokeColors.NeonCyan
                MusicSourceType.AUDIUS -> MyKaraokeColors.AccentPurple
                MusicSourceType.YOUTUBE -> MyKaraokeColors.AccentPink
                MusicSourceType.SPOTIFY -> MyKaraokeColors.NeonGreen
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (track.source == MusicSourceType.YOUTUBE) R.drawable.ic_youtube
                        else R.drawable.ic_music_note
                    ),
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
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
                    if (track.durationMs > 0L) add(formatDurationMs(track.durationMs))
                    add(track.source.badge)
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    painter = painterResource(
                        if (track.isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                    ),
                    contentDescription = "Favorite",
                    tint = if (track.isFavorite) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                    modifier = Modifier.size(20.dp)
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
                    text = "Paste a Spotify, YouTube, or JioSaavn track/playlist link. Synced lyrics from LRCLIB will be fetched automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = { Text("https://open.spotify.com/track/...") },
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier.fillMaxWidth().testTag("import_link_input")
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
                        Text("Importing track & synced lyrics...", fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(link) },
                enabled = link.isNotBlank() && !isImporting,
                modifier = Modifier.testTag("dialog_import_confirm_btn"),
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
fun SettingsDialog(
    playerStyle: PlayerStyle,
    onSelectPlayerStyle: (PlayerStyle) -> Unit,
    ytLoggedIn: Boolean,
    onOpenYouTubeLogin: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onScanLocalAudio: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyKaraokeColors.CardDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "myKaraoke",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("myKaraoke Settings", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Account / Login Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MyKaraokeColors.BgDarkSecondary,
                    border = BorderStroke(
                        1.dp,
                        if (ytLoggedIn) MyKaraokeColors.NeonGreen.copy(alpha = 0.5f) else MyKaraokeColors.CardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Account Login (Optional)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (ytLoggedIn) {
                                        "YouTube Music session connected"
                                    } else {
                                        "Sign in for personalized playlists & history"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ytLoggedIn) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenYouTubeLogin()
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MyKaraokeColors.NeonGreen,
                                    contentColor = MyKaraokeColors.BgDark
                                )
                            ) {
                                Text(
                                    text = if (ytLoggedIn) "Reconnect" else "Sign In",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (ytLoggedIn) {
                                OutlinedButton(
                                    onClick = onSignOutYouTube,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("Sign Out", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // 4 Player Style Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Now Playing Style",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    val styleRows = PlayerStyle.entries.chunked(2)
                    styleRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { style ->
                                val selected = playerStyle == style
                                Surface(
                                    onClick = { onSelectPlayerStyle(style) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MyKaraokeColors.NeonGreen.copy(alpha = 0.14f) else MyKaraokeColors.BgDarkSecondary,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.CardBorder
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = style.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) MyKaraokeColors.NeonGreen else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = style.subtitle,
                                            fontSize = 10.sp,
                                            color = MyKaraokeColors.ChipTextUnselected,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sources & Device Storage
                Text(
                    text = "Sources active: YouTube Music • JioSaavn • Audius • Local Audio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.NeonCyan
                )
                Text(
                    text = "Recordings folder: Music/MyKaraoke/ (44.1 kHz AAC .m4a)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MyKaraokeColors.ChipTextUnselected
                )
                Text(
                    text = "Low-RAM audio buffer mode enabled (safe for 2GB RAM / Android 8.1+).",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.NeonGreen
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onPickLocalAudio()
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) { Text("Pick Audio", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onScanLocalAudio()
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) { Text("Scan Device", fontSize = 12.sp) }
                }

                // About / Open-Source Credits (GPLv3 Section 7)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MyKaraokeColors.BgDarkSecondary,
                    border = BorderStroke(1.dp, MyKaraokeColors.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "About / Open-Source Credits",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Based on SimpMusic by maxrave-dev - https://github.com/maxrave-dev/SimpMusic",
                            style = MaterialTheme.typography.labelSmall,
                            color = MyKaraokeColors.ChipTextUnselected
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = MyKaraokeColors.NeonGreen) }
        }
    )
}

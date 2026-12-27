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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dotmelo.music.R
import com.mykaraoke.app.ui.HomeFeedFilter
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.DotMeloTrackRow
import com.mykaraoke.app.ui.components.MyKaraokeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: KaraokeViewModel,
    onOpenImportDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val homeFilter by viewModel.homeFilter.collectAsState()
    val homeTracks by viewModel.homeTracks.collectAsState()
    val homeCollections by viewModel.homeCollections.collectAsState()
    val homeArtists by viewModel.homeArtists.collectAsState()
    val tasteArtists by viewModel.tasteArtists.collectAsState()
    val isLoadingHome by viewModel.isLoadingHome.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val likedIds = playbackState.likedIds

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 16.dp)
    ) {
        // Filter Chips: All, Mood, Karaoke, Videos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeFeedFilter.entries.forEach { filter ->
                val selected = homeFilter == filter
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.setHomeFilter(filter) }
                ) {
                    Text(
                        text = filter.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MyKaraokeColors.BgDark else MyKaraokeColors.ChipTextUnselected,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isLoadingHome && homeTracks.isNotEmpty(),
            onRefresh = { viewModel.refreshHomeFeed(forceRefresh = true) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (isLoadingHome && homeTracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Loading JioSaavn, Spotify, Apple, YouTube & Audius...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MyKaraokeColors.ChipTextUnselected
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp)
                ) {
                    // Import Link Hero Card
                    item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0x3300FF87)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0x1A00FF87),
                                        MyKaraokeColors.CardElevated,
                                        MyKaraokeColors.CardDark
                                    )
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sparkle),
                                        contentDescription = null,
                                        tint = MyKaraokeColors.NeonGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Import Link",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Spotify • YouTube • JioSaavn • HD Reels",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MyKaraokeColors.ChipTextUnselected
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { viewModel.openVideoReels(context) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MyKaraokeColors.CardElevated,
                                        contentColor = MyKaraokeColors.NeonCyan
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("REELS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = onOpenImportDialog,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MyKaraokeColors.NeonGreen,
                                        contentColor = MyKaraokeColors.BgDark
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("home_import_btn")
                                ) {
                                    Text("IMPORT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // DotMelo Featured Playlists & Charts carousel
                if (homeFilter == HomeFeedFilter.ALL && homeCollections.isNotEmpty()) {
                    item {
                        Text(
                            text = "Featured Charts & Playlists",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(homeCollections, key = { it.id }) { col ->
                                Column(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .clickable { viewModel.openCollection(col) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MyKaraokeColors.CardElevated)
                                    ) {
                                        if (col.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = col.imageUrl,
                                                contentDescription = col.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = col.title,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = col.subtitle,
                                        color = MyKaraokeColors.ChipTextUnselected,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // DotMelo Popular Artists carousel -> opens ArtistProfileActivity
                if (homeFilter == HomeFeedFilter.ALL && homeArtists.isNotEmpty()) {
                    item {
                        Text(
                            text = "Popular Artists",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(homeArtists, key = { it.id }) { artist ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clickable { viewModel.openArtistProfile(context, artist) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(66.dp)
                                            .clip(CircleShape)
                                            .background(MyKaraokeColors.CardElevated)
                                    ) {
                                        if (artist.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = artist.imageUrl,
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = artist.name,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = when (homeFilter) {
                                    HomeFeedFilter.ALL -> if (tasteArtists.isNotEmpty()) "For You • Multi-Source Hits" else "Discover • Multi-Source Hits"
                                    HomeFeedFilter.MOOD -> "Mood & Acoustic Vibes"
                                    HomeFeedFilter.KARAOKE -> "Karaoke & Instrumentals"
                                    HomeFeedFilter.VIDEOS -> "HD Music Videos & Reels"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (homeFilter == HomeFeedFilter.ALL && tasteArtists.isNotEmpty()) {
                                    "Tuned to: ${tasteArtists.take(3).joinToString(", ")}"
                                } else {
                                    "JioSaavn 320k • Spotify • Apple • YouTube • Audius"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (homeFilter == HomeFeedFilter.ALL && tasteArtists.isNotEmpty()) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipTextUnselected,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshHomeFeed(forceRefresh = true) },
                            enabled = !isLoadingHome
                        ) {
                            if (isLoadingHome) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MyKaraokeColors.NeonGreen
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_refresh),
                                    contentDescription = "Refresh",
                                    tint = MyKaraokeColors.ChipTextUnselected,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (homeTracks.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pull down to refresh or pick local audio in Library.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MyKaraokeColors.ChipTextUnselected
                            )
                        }
                    }
                } else {
                    itemsIndexed(homeTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                        DotMeloTrackRow(
                            track = track,
                            isLiked = likedIds.contains(track.id),
                            onClick = {
                                if (homeFilter == HomeFeedFilter.VIDEOS) {
                                    viewModel.openVideoReels(context, homeTracks, idx)
                                } else {
                                    viewModel.playTrackInMix(track, openMix = true)
                                }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onAddToPlaylist = { viewModel.promptAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
        }
    }
}

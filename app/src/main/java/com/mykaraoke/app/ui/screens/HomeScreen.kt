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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.data.repository.HomeFeedFilter
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.UnifiedTrackRow

@Composable
fun HomeScreen(
    viewModel: KaraokeViewModel,
    onOpenImportDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val homeFilter by viewModel.homeFilter.collectAsState()
    val homeTracks by viewModel.homeTracks.collectAsState()
    val isLoadingHome by viewModel.isLoadingHome.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 16.dp)
    ) {
        // Filter Chips: All, Mood, Karaoke (exact original pill styling)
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

        Spacer(Modifier.height(8.dp))

        // Import Link Hero Card (Spotify • YouTube • JioSaavn) with IMPORT button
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
                        text = "Spotify • YouTube • JioSaavn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MyKaraokeColors.ChipTextUnselected
                    )
                }

                Spacer(Modifier.width(10.dp))

                Button(
                    onClick = onOpenImportDialog,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MyKaraokeColors.NeonGreen,
                        contentColor = MyKaraokeColors.BgDark
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("home_import_btn")
                ) {
                    Text(
                        text = "IMPORT",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Multi-source catalog section header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = when (homeFilter) {
                        HomeFeedFilter.ALL -> "Discover • Multi-Source Hits"
                        HomeFeedFilter.MOOD -> "Mood & Acoustic Vibes"
                        HomeFeedFilter.KARAOKE -> "Karaoke & Instrumentals"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "YouTube • JioSaavn • Audius • Local",
                    style = MaterialTheme.typography.labelSmall,
                    color = MyKaraokeColors.ChipTextUnselected
                )
            }
            IconButton(
                onClick = { viewModel.refreshHomeFeed() },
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

        Spacer(Modifier.height(6.dp))

        if (isLoadingHome && homeTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Loading tracks from JioSaavn, Audius & YouTube...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MyKaraokeColors.ChipTextUnselected
                    )
                }
            }
        } else if (homeTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No tracks loaded yet. Tap Refresh or pick local audio in Library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MyKaraokeColors.ChipTextUnselected
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(homeTracks, key = { it.id }) { track ->
                    UnifiedTrackRow(
                        track = track,
                        onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = homeTracks) },
                        onToggleFavorite = { viewModel.toggleTrackFavorite(track) }
                    )
                }
            }
        }
    }
}

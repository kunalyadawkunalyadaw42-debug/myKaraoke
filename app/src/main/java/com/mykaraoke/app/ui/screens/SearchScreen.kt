package com.mykaraoke.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dotmelo.music.R
import com.dotmelo.music.music.MusicSourceFilter
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.DotMeloTrackRow
import com.mykaraoke.app.ui.components.MyKaraokeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: KaraokeViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val query by viewModel.searchQuery.collectAsState()
    val filter by viewModel.searchFilter.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val artists by viewModel.searchArtists.collectAsState()
    val history by viewModel.searchHistory.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val likedIds = viewModel.playbackState.collectAsState().value.likedIds

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = viewModel::closeSearch) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                text = "Search All Music Libraries",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text("JioSaavn, YouTube, Spotify, Apple, Audius...", fontSize = 12.5.sp) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(painterResource(R.drawable.ic_close), "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.performMultiSourceSearch() }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("multi_search_input")
            )
            Button(
                onClick = { viewModel.performMultiSourceSearch() },
                enabled = query.isNotBlank() && !isSearching,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MyKaraokeColors.NeonGreen,
                    contentColor = MyKaraokeColors.BgDark
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MyKaraokeColors.BgDark)
                } else {
                    Text("Go", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // ALL DotMelo source filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicSourceFilter.entries.forEach { sf ->
                val selected = filter == sf
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { viewModel.setSearchFilter(sf) }
                ) {
                    Text(
                        text = sf.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MyKaraokeColors.BgDark else MyKaraokeColors.ChipTextUnselected,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PullToRefreshBox(
            isRefreshing = isSearching && results.isNotEmpty(),
            onRefresh = {
                if (query.isNotBlank()) viewModel.performMultiSourceSearch(query, forceFresh = true)
                else viewModel.refreshHomeFeed(forceRefresh = true)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (isSearching && results.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Searching ${filter.label}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MyKaraokeColors.ChipTextUnselected
                        )
                    }
                }
            } else if (results.isEmpty()) {
                if (history.isNotEmpty() && query.isBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Recent Searches", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            TextButton(onClick = viewModel::clearSearchHistory) {
                                Text("Clear", color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            history.take(10).forEach { term ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MyKaraokeColors.CardDark,
                                    modifier = Modifier.clickable {
                                        viewModel.setSearchQuery(term)
                                        viewModel.performMultiSourceSearch(term)
                                    }
                                ) {
                                    Text(
                                        text = term,
                                        color = MyKaraokeColors.NeonCyan,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (query.isBlank()) "Type any song, artist, or \"karaoke\" and tap Go."
                            else "No results found. Try another source tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MyKaraokeColors.ChipTextUnselected
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                if (artists.isNotEmpty()) {
                    item {
                        Text("Artists", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(artists, key = { it.id }) { artist ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { viewModel.openArtistProfile(context, artist) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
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
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = artist.name,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                items(results, key = { it.id }) { track ->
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
        }
    }
}

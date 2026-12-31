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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.data.sources.MusicSourceType
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.UnifiedTrackRow

@Composable
fun SearchScreen(
    viewModel: KaraokeViewModel,
    modifier: Modifier = Modifier
) {
    val query by viewModel.searchQuery.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    var selectedSource by remember { mutableStateOf<MusicSourceType?>(null) }

    val visibleResults = remember(results, selectedSource) {
        if (selectedSource == null) results
        else results.filter { it.source == selectedSource }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MyKaraokeColors.BgDark)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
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
                placeholder = { Text("Search YouTube, JioSaavn, Audius & Local...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_search), null, modifier = Modifier.size(18.dp))
                },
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
                modifier = Modifier.weight(1f).testTag("multi_search_input")
            )
            Button(
                onClick = { viewModel.performMultiSourceSearch() },
                enabled = query.isNotBlank() && !isSearching,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MyKaraokeColors.NeonGreen,
                    contentColor = MyKaraokeColors.BgDark
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier.testTag("multi_search_go_btn")
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MyKaraokeColors.BgDark
                    )
                } else {
                    Text("Go", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Source filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf<Pair<String, MusicSourceType?>>(
                "All" to null,
                "JioSaavn" to MusicSourceType.JIOSAAVN,
                "YouTube" to MusicSourceType.YOUTUBE,
                "Audius" to MusicSourceType.AUDIUS,
                "Local" to MusicSourceType.LOCAL
            )
            chips.forEach { (label, sourceType) ->
                val selected = selectedSource == sourceType
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MyKaraokeColors.NeonGreen else MyKaraokeColors.ChipUnselected,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { selectedSource = sourceType }
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MyKaraokeColors.BgDark else MyKaraokeColors.ChipTextUnselected,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isSearching && results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Searching YouTube, JioSaavn, Audius & Local...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MyKaraokeColors.ChipTextUnselected
                    )
                }
            }
        } else if (visibleResults.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (query.isBlank()) {
                        "Type any song, artist, or \"karaoke\" query and tap Go."
                    } else {
                        "No results in this source filter."
                    },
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
                items(visibleResults, key = { it.id }) { track ->
                    UnifiedTrackRow(
                        track = track,
                        onClick = { viewModel.openTrackInMix(track, openMixTab = true, queue = visibleResults) },
                        onToggleFavorite = { viewModel.toggleTrackFavorite(track) },
                        modifier = Modifier.testTag("search_result_row")
                    )
                }
            }
        }
    }
}

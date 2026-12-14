package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.NorthWest
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.SearchPayload
import com.example.domain.model.FeedLoadState
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.MoodGenreTile
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.SearchFilter
import com.example.ui.components.MetroArtworkImage
import com.example.ui.components.MetroMediaCard
import com.example.ui.components.MetroPillChip
import com.example.ui.components.MetroStatusBanner
import com.example.ui.components.MetroTrackRow
import com.example.ui.components.ShelfHeader
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroGreen
import com.example.ui.theme.MetroMintBright
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SearchScreen(
    query: String,
    searchFilter: SearchFilter,
    suggestions: List<String>,
    searchState: FeedLoadState<SearchPayload>?,
    recentSearchTracks: List<MetroTrack>,
    moodsAndGenres: List<MoodGenreTile>,
    playbackState: PlaybackUiState,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    bottomContentPadding: Dp,
    fabBottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>?) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onOpenMoodTile: (MoodGenreTile) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onRetryMoods: () -> Unit,
    onClearRecentSearches: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var voiceNotice by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                voiceNotice = null
                onSubmitSearch(spoken)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song, artist, or podcast")
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            voiceNotice = "Voice input isn't available on this device — type to search."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceVoid)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pill Search Input Bar matching Metrolist Search screenshot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = SurfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(start = 18.dp, end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search songs, artists, podcasts",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = {
                                    voiceNotice = null
                                    onQueryChange(it)
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                cursorBrush = SolidColor(MetroEmerald),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        onSubmitSearch(null)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = launchVoiceSearch,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("search_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Voice search",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                if (query.isNotBlank() || searchState != null) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("search_filter_row")
                    ) {
                        items(SearchFilter.entries) { filter ->
                            MetroPillChip(
                                label = filter.label,
                                selected = searchFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding + 68.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (!voiceNotice.isNullOrBlank()) {
                    item(key = "voice_notice") {
                        Surface(
                            color = SurfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = voiceNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { voiceNotice = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (suggestions.isNotEmpty() && query.isNotBlank()) {
                    item(key = "suggestions_block") {
                        Surface(
                            color = SurfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                suggestions.forEach { suggestion ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                keyboard?.hide()
                                                onSubmitSearch(suggestion)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                            .testTag("suggestion_row_$suggestion")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = TextTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.NorthWest,
                                            contentDescription = "Search suggestion",
                                            tint = TextTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (searchState) {
                    null -> {
                        if (recentSearchTracks.isNotEmpty()) {
                            item(key = "recent_searches_header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Text(
                                        text = "From recent searches",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 23.sp
                                        ),
                                        color = MetroEmerald,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearRecentSearches,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("clear_recent_searches_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear recent searches",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            item(key = "recent_searches_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recentSearchTracks, key = { "recent_${it.id}" }) { track ->
                                        RecentSearchTrackCard(
                                            track = track,
                                            onClick = { onPlayTrack(track, recentSearchTracks) }
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "moods_header") {
                            ShelfHeader(
                                title = "Moods & Genres",
                                subtitle = "Explore by vibe",
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        if (moodsAndGenres.isEmpty()) {
                            item(key = "moods_empty") {
                                MetroStatusBanner(
                                    message = "Connect to the internet to load live YouTube Music moods & genres.",
                                    isLive = false,
                                    onRetry = onRetryMoods,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(moodsAndGenres.chunked(2)) { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    pair.forEach { tile ->
                                        MoodTileCard(
                                            tile = tile,
                                            onClick = { onOpenMoodTile(tile) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    is FeedLoadState.Loading -> {
                        item(key = "search_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MetroEmerald)
                            }
                        }
                    }

                    is FeedLoadState.Error -> {
                        item(key = "search_error") {
                            MetroStatusBanner(
                                message = searchState.message,
                                isLive = false,
                                onRetry = { onSubmitSearch(null) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    is FeedLoadState.Ready -> {
                        val payload = searchState.data
                        val notice = searchState.notice
                        if (!notice.isNullOrBlank()) {
                            item(key = "search_notice") {
                                MetroStatusBanner(
                                    message = notice,
                                    isLive = searchState.isFromLiveApi,
                                    onRetry = { onSubmitSearch(null) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        if (payload.cards.isNotEmpty()) {
                            item(key = "search_cards_header") {
                                ShelfHeader(
                                    title = "Artists, Albums & Playlists",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            item(key = "search_cards_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(payload.cards, key = { it.id }) { card ->
                                        MetroMediaCard(
                                            card = card,
                                            onClick = { onOpenCard(card) }
                                        )
                                    }
                                }
                            }
                        }

                        if (payload.tracks.isNotEmpty()) {
                            item(key = "search_tracks_header") {
                                ShelfHeader(
                                    title = "Tracks & Episodes",
                                    actionLabel = "Play all",
                                    onActionClick = { onPlayTrack(payload.tracks.first(), payload.tracks) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            items(payload.tracks, key = { it.id }) { track ->
                                MetroTrackRow(
                                    track = track,
                                    isCurrent = track.id == playbackState.currentTrack?.id,
                                    isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                                    onClick = { onPlayTrack(track, payload.tracks) },
                                    onToggleLike = { onToggleLike(track) },
                                    onStartRadio = { onStartRadio(track) },
                                    onPlayNext = { onPlayNext(track) },
                                    isDownloaded = track.id in downloadedIds,
                                    isDownloading = track.id in downloadingIds,
                                    onDownloadToggle = { onDownloadToggle(track) },
                                    onAddToPlaylist = { onAddToPlaylist(track) },
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = launchVoiceSearch,
            containerColor = MetroGreen,
            contentColor = MetroMintBright,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
                .testTag("search_sound_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = "Sound search"
            )
        }
    }
}

@Composable
private fun RecentSearchTrackCard(
    track: MetroTrack,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("recent_search_card_${track.id}")
    ) {
        MetroArtworkImage(
            url = track.artworkUrl,
            contentDescription = track.title,
            cornerRadius = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val meta = if (!track.isLive && track.durationText.isNotBlank()) {
            "${track.artist} • ${track.durationText}"
        } else {
            track.artist
        }
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoodTileCard(
    tile: MoodGenreTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stripe = Color(tile.accentHex).copy(alpha = 1f)
    Surface(
        onClick = onClick,
        color = SurfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier
            .height(64.dp)
            .testTag("mood_tile_${tile.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxSize()
                    .background(stripe)
            )
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }
    }
}

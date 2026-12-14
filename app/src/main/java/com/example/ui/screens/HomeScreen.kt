package com.example.ui.screens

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.HomeFeedPayload
import com.example.domain.model.AccountSession
import com.example.domain.model.FeedLoadState
import com.example.domain.model.HomeFilter
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.ShelfKind
import com.example.domain.model.WrappedSummary
import com.example.ui.components.MetroArtworkImage
import com.example.ui.components.MetroMediaCard
import com.example.ui.components.MetroPillChip
import com.example.ui.components.MetroStatusBanner
import com.example.ui.components.MetroTrackRow
import com.example.ui.components.MetrolistTopBar
import com.example.ui.components.ShelfHeader
import com.example.ui.components.SurpriseDiceTile
import com.example.ui.components.WrappedScallopedBadge
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroGreen
import com.example.ui.theme.MetroMintBright
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHighest
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private sealed class SpeedDialEntry {
    data class TrackEntry(val track: MetroTrack) : SpeedDialEntry()
    data class CardEntry(val card: MetroCardItem) : SpeedDialEntry()
    data object RandomDice : SpeedDialEntry()
}

@Composable
fun HomeScreen(
    homeFilter: HomeFilter,
    selectedChipLabel: String?,
    homeState: FeedLoadState<HomeFeedPayload>,
    playbackState: PlaybackUiState,
    accountSession: AccountSession,
    wrappedSummary: WrappedSummary,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    bottomContentPadding: Dp,
    fabBottomPadding: Dp,
    onSelectFilter: (HomeFilter) -> Unit,
    onSelectChip: (String, HomeFilter, String?) -> Unit,
    onRetryHome: () -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>?) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onShuffleHome: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenSessionSheet: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceVoid)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding + 68.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "home_header") {
                MetrolistTopBar(
                    title = "Home",
                    accountSession = accountSession,
                    onOpenHistory = onOpenHistory,
                    onOpenLive = onOpenLive,
                    onOpenSessionSheet = onOpenSessionSheet
                )
            }

            item(key = "home_filters") {
                val dynamicChips = (homeState as? FeedLoadState.Ready)?.data?.chips.orEmpty()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("home_filter_row")
                ) {
                    val quickMoods = dynamicChips.ifEmpty { emptyList() }
                    items(quickMoods, key = { "chip_${it.label}" }) { chip ->
                        MetroPillChip(
                            label = chip.label,
                            selected = selectedChipLabel == chip.label,
                            onClick = { onSelectChip(chip.label, chip.filter, chip.params) }
                        )
                    }
                    items(
                        HomeFilter.entries.filter { filter ->
                            filter != HomeFilter.ALL &&
                                quickMoods.none { it.label.equals(filter.label, ignoreCase = true) }
                        },
                        key = { "filter_${it.name}" }
                    ) { filter ->
                        MetroPillChip(
                            label = filter.label,
                            selected = selectedChipLabel == null && homeFilter == filter,
                            onClick = {
                                if (homeFilter == filter) onSelectFilter(HomeFilter.ALL)
                                else onSelectFilter(filter)
                            },
                            modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (wrappedSummary.totalPlays > 0 && wrappedSummary.topTracks.isNotEmpty()) {
                item(key = "wrapped_banner") {
                    Surface(
                        onClick = onOpenWrapped,
                        color = MetroGreen,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("wrapped_banner_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp)
                        ) {
                            WrappedScallopedBadge(yearShort = (wrappedSummary.year % 100).toString())
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your ${wrappedSummary.year} Listening Recap",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    ),
                                    color = MetroMintBright,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${wrappedSummary.totalPlays} plays • Top artist: ${wrappedSummary.topArtist}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary.copy(alpha = 0.92f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Listening Recap",
                                tint = MetroMintBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            when (homeState) {
                is FeedLoadState.Loading -> {
                    item(key = "home_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MetroEmerald)
                                Text(
                                    text = "Loading your music…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                is FeedLoadState.Error -> {
                    item(key = "home_error") {
                        MetroStatusBanner(
                            message = homeState.message,
                            isLive = false,
                            onRetry = onRetryHome,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                is FeedLoadState.Ready -> {
                    val payload = homeState.data
                    val notice = homeState.notice
                    if (!notice.isNullOrBlank()) {
                        item(key = "home_notice") {
                            MetroStatusBanner(
                                message = notice,
                                isLive = homeState.isFromLiveApi,
                                onRetry = onRetryHome,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    val allHomeTracks = payload.shelves
                        .flatMap { shelf -> shelf.items.mapNotNull { (it as? MetroShelfItem.TrackItem)?.track } }
                        .distinctBy { it.id }
                    val allHomeCards = payload.shelves
                        .flatMap { shelf -> shelf.items.mapNotNull { (it as? MetroShelfItem.CardItem)?.card } }
                        .distinctBy { it.id }

                    val speedDialPool = buildList<SpeedDialEntry> {
                        allHomeTracks.take(14).forEach { add(SpeedDialEntry.TrackEntry(it)) }
                        allHomeCards.take(12).forEach { add(SpeedDialEntry.CardEntry(it)) }
                    }

                    if (speedDialPool.isNotEmpty()) {
                        item(key = "speed_dial_section") {
                            SpeedDialSection(
                                entries = speedDialPool,
                                allTracks = allHomeTracks,
                                onPlayTrack = onPlayTrack,
                                onOpenCard = onOpenCard,
                                onShufflePlay = onShuffleHome
                            )
                        }
                    }

                    val remainingShelves = if (payload.shelves.firstOrNull()?.kind == ShelfKind.QUICK_PICKS) {
                        payload.shelves.drop(1)
                    } else {
                        payload.shelves
                    }

                    items(remainingShelves, key = { it.id }) { shelf ->
                        val tracksInShelf = shelf.items.mapNotNull { (it as? MetroShelfItem.TrackItem)?.track }
                        val cardsInShelf = shelf.items.mapNotNull { (it as? MetroShelfItem.CardItem)?.card }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShelfHeader(
                                title = shelf.title,
                                subtitle = shelf.subtitle,
                                actionLabel = if (tracksInShelf.isNotEmpty()) "Play all" else null,
                                onActionClick = if (tracksInShelf.isNotEmpty()) {
                                    { onPlayTrack(tracksInShelf.first(), tracksInShelf) }
                                } else null,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            if (cardsInShelf.isNotEmpty()) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(cardsInShelf, key = { it.id }) { card ->
                                        MetroMediaCard(
                                            card = card,
                                            onClick = { onOpenCard(card) }
                                        )
                                    }
                                }
                            }
                            if (tracksInShelf.isNotEmpty()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    tracksInShelf.take(6).forEach { track ->
                                        MetroTrackRow(
                                            track = track,
                                            isCurrent = track.id == playbackState.currentTrack?.id,
                                            isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                                            onClick = { onPlayTrack(track, tracksInShelf) },
                                            onToggleLike = { onToggleLike(track) },
                                            onStartRadio = { onStartRadio(track) },
                                            onPlayNext = { onPlayNext(track) },
                                            isDownloaded = track.id in downloadedIds,
                                            isDownloading = track.id in downloadingIds,
                                            onDownloadToggle = { onDownloadToggle(track) },
                                            onAddToPlaylist = { onAddToPlaylist(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (payload.shelves.isEmpty()) {
                        item(key = "home_empty") {
                            Surface(
                                color = SurfaceContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Text(
                                        text = "Nothing here for this filter",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Select another mood or tap Retry to refresh.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onShuffleHome,
            containerColor = MetroGreen,
            contentColor = MetroMintBright,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
                .testTag("home_shuffle_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = "Shuffle play"
            )
        }
    }
}

@Composable
private fun SpeedDialSection(
    entries: List<SpeedDialEntry>,
    allTracks: List<MetroTrack>,
    onPlayTrack: (MetroTrack, List<MetroTrack>?) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onShufflePlay: () -> Unit
) {
    // Build up to 3 pages of 3x3 tiles; Page 0 ends with the signature 5-dot randomizer tile.
    val page0Head = entries.take(8)
    val page0 = if (page0Head.size == 8) page0Head + SpeedDialEntry.RandomDice else page0Head
    val restPages = entries.drop(8).chunked(9).take(2)
    val pages = (listOf(page0) + restPages).filter { it.isNotEmpty() }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Speed dial",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp
                ),
                color = MetroEmerald,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = {
                    if (allTracks.isNotEmpty()) {
                        onPlayTrack(allTracks.first(), allTracks)
                    } else {
                        onShufflePlay()
                    }
                },
                color = MetroEmerald,
                shape = CircleShape,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("speed_dial_play_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Play Speed Dial",
                        tint = MetroOnEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { pageIdx ->
            val pageEntries = pages[pageIdx]
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pageEntries.chunked(3).forEach { rowEntries ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowEntries.forEach { entry ->
                            when (entry) {
                                is SpeedDialEntry.TrackEntry -> {
                                    SpeedDialSquareTile(
                                        title = entry.track.title,
                                        artworkUrl = entry.track.artworkUrl,
                                        showCollectionIcon = false,
                                        onClick = { onPlayTrack(entry.track, allTracks) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is SpeedDialEntry.CardEntry -> {
                                    SpeedDialSquareTile(
                                        title = entry.card.title,
                                        artworkUrl = entry.card.artworkUrl,
                                        showCollectionIcon = true,
                                        onClick = { onOpenCard(entry.card) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                SpeedDialEntry.RandomDice -> {
                                    SurpriseDiceTile(
                                        onClick = onShufflePlay,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        repeat(3 - rowEntries.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(pages.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(if (active) 7.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) MetroEmerald else SurfaceContainerHighest)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedDialSquareTile(
    title: String,
    artworkUrl: String?,
    showCollectionIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        MetroArtworkImage(
            url = artworkUrl,
            contentDescription = title,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.78f)
                        )
                    )
                )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            if (showCollectionIcon) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

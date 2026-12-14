package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.LibraryPayload
import com.example.domain.model.AccountSession
import com.example.domain.model.FeedLoadState
import com.example.domain.model.LibraryFilter
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.LibraryViewMode
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.SmartLibraryKind
import com.example.ui.components.MetroArtworkImage
import com.example.ui.components.MetroPillChip
import com.example.ui.components.MetroStatusBanner
import com.example.ui.components.MetroTrackRow
import com.example.ui.components.MetrolistTopBar
import com.example.ui.components.SmartLibraryTileArtwork
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroEmeraldContainer
import com.example.ui.theme.MetroGreen
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private data class SmartBucketItem(
    val kind: SmartLibraryKind,
    val title: String,
    val subtitle: String
)

@Composable
fun LibraryScreen(
    libraryFilter: LibraryFilter,
    librarySortOrder: LibrarySortOrder,
    libraryViewMode: LibraryViewMode,
    librarySearchQuery: String,
    libraryState: FeedLoadState<LibraryPayload>,
    playbackState: PlaybackUiState,
    accountSession: AccountSession,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    bottomContentPadding: Dp,
    fabBottomPadding: Dp,
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectSortOrder: (LibrarySortOrder) -> Unit,
    onSetViewMode: (LibraryViewMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenSmartLibrary: (SmartLibraryKind) -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>?) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenSessionSheet: () -> Unit,
    onGoogleSignIn: () -> Unit
) {
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showInlineSearch by remember { mutableStateOf(false) }

    val readyPayload = (libraryState as? FeedLoadState.Ready)?.data
    val smartBuckets = remember(readyPayload, accountSession.isSignedIn) {
        val likedCount = readyPayload?.likedTracks?.size ?: 0
        val downloadedCount = readyPayload?.downloadedTracks?.size ?: 0
        val topCount = readyPayload?.topTracks?.size ?: 0
        val cachedCount = readyPayload?.cachedTracks?.size ?: 0
        val uploadedCount = readyPayload?.uploadedTracks?.size ?: 0
        listOf(
            SmartBucketItem(SmartLibraryKind.LIKED, "Liked", "$likedCount favorite songs"),
            SmartBucketItem(SmartLibraryKind.DOWNLOADED, "Downloaded", "$downloadedCount offline songs"),
            SmartBucketItem(SmartLibraryKind.TOP_100, "My top 100", "$topCount most played"),
            SmartBucketItem(SmartLibraryKind.CACHED, "History", "$cachedCount recent songs"),
            SmartBucketItem(
                SmartLibraryKind.UPLOADED,
                "Uploaded",
                if (accountSession.isSignedIn) "$uploadedCount synced uploads" else "Sign in to sync"
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceVoid)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding + 76.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "lib_header") {
                MetrolistTopBar(
                    title = "Library",
                    accountSession = accountSession,
                    onOpenHistory = onOpenHistory,
                    onOpenLive = onOpenLive,
                    onOpenSessionSheet = onOpenSessionSheet
                )
            }

            if (!accountSession.isSignedIn) {
                item(key = "lib_google_signin_prompt") {
                    Surface(
                        color = SurfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("library_google_signin_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Connect YouTube Music",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Sign in with Google to sync Likes, playlists, albums, artists & uploads.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Button(
                                onClick = onGoogleSignIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MetroEmerald,
                                    contentColor = MetroOnEmerald
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("library_signin_button")
                            ) {
                                Text("Sign in")
                            }
                        }
                    }
                }
            }

            item(key = "lib_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryFilter.entries) { filter ->
                        MetroPillChip(
                            label = filter.label,
                            selected = libraryFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            item(key = "lib_controls_bar") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Segmented "Date added" + dropdown arrow pill matching Metrolist screenshot
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Surface(
                                    onClick = { showSortMenu = true },
                                    color = MetroEmeraldContainer,
                                    shape = RoundedCornerShape(
                                        topStart = 50.dp,
                                        bottomStart = 50.dp,
                                        topEnd = 6.dp,
                                        bottomEnd = 6.dp
                                    ),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("library_sort_button")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = librarySortOrder.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showSortMenu = true },
                                    color = MetroEmeraldContainer,
                                    shape = RoundedCornerShape(
                                        topStart = 6.dp,
                                        bottomStart = 6.dp,
                                        topEnd = 50.dp,
                                        bottomEnd = 50.dp
                                    ),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Sort options",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = SurfaceContainerHigh
                            ) {
                                LibrarySortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = order.label,
                                                color = if (order == librarySortOrder) MetroEmerald else TextPrimary
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSelectSortOrder(order)
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Circular inline library search button
                        Surface(
                            onClick = {
                                showInlineSearch = !showInlineSearch
                                if (!showInlineSearch) onSearchQueryChange("")
                            },
                            color = if (showInlineSearch) MetroEmerald else MetroEmeraldContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("library_search_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Filter library",
                                    tint = if (showInlineSearch) MetroOnEmerald else TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // List / Grid view toggle matching Metrolist screenshot
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val listSelected = libraryViewMode == LibraryViewMode.LIST
                            val gridSelected = libraryViewMode == LibraryViewMode.GRID

                            Surface(
                                onClick = { onSetViewMode(LibraryViewMode.LIST) },
                                color = if (listSelected) MetroEmerald else SurfaceContainerHigh,
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    bottomStart = 12.dp,
                                    topEnd = 4.dp,
                                    bottomEnd = 4.dp
                                ),
                                modifier = Modifier
                                    .size(width = 40.dp, height = 38.dp)
                                    .testTag("library_view_list")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                        contentDescription = "List view",
                                        tint = if (listSelected) MetroOnEmerald else TextPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { onSetViewMode(LibraryViewMode.GRID) },
                                color = if (gridSelected) MetroEmerald else SurfaceContainerHigh,
                                shape = RoundedCornerShape(
                                    topStart = 4.dp,
                                    bottomStart = 4.dp,
                                    topEnd = 12.dp,
                                    bottomEnd = 12.dp
                                ),
                                modifier = Modifier
                                    .size(width = 40.dp, height = 38.dp)
                                    .testTag("library_view_grid")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.GridView,
                                        contentDescription = "Grid view",
                                        tint = if (gridSelected) MetroOnEmerald else TextPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showInlineSearch) {
                        Surface(
                            color = SurfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MetroEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (librarySearchQuery.isEmpty()) {
                                        Text(
                                            text = "Filter your library…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextTertiary
                                        )
                                    }
                                    BasicTextField(
                                        value = librarySearchQuery,
                                        onValueChange = onSearchQueryChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                        cursorBrush = SolidColor(MetroEmerald),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("library_filter_input")
                                    )
                                }
                                if (librarySearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear filter",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (libraryState) {
                is FeedLoadState.Loading -> {
                    item(key = "lib_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MetroEmerald)
                        }
                    }
                }

                is FeedLoadState.Error -> {
                    item(key = "lib_error") {
                        MetroStatusBanner(
                            message = libraryState.message,
                            isLive = false,
                            onRetry = onRefreshLibrary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                is FeedLoadState.Ready -> {
                    val payload = libraryState.data
                    val notice = libraryState.notice
                    if (!notice.isNullOrBlank()) {
                        item(key = "lib_notice") {
                            MetroStatusBanner(
                                message = notice,
                                isLive = libraryState.isFromLiveApi,
                                onRetry = onRefreshLibrary,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    val q = librarySearchQuery.trim().lowercase()

                    when (libraryFilter) {
                        LibraryFilter.TRACKS -> {
                            val filteredBuckets = smartBuckets.filter {
                                q.isEmpty() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                            }

                            if (libraryViewMode == LibraryViewMode.GRID) {
                                items(filteredBuckets.chunked(3), key = { row -> row.joinToString("_") { it.kind.name } }) { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        row.forEach { bucket ->
                                            SmartBucketGridCard(
                                                bucket = bucket,
                                                onClick = { onOpenSmartLibrary(bucket.kind) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(3 - row.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                items(filteredBuckets, key = { "list_${it.kind.name}" }) { bucket ->
                                    SmartBucketListRow(
                                        bucket = bucket,
                                        onClick = { onOpenSmartLibrary(bucket.kind) },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }

                            val sortedLiked = sortTracks(
                                payload.likedTracks.filter {
                                    q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                                },
                                librarySortOrder
                            )
                            if (sortedLiked.isNotEmpty()) {
                                item(key = "liked_tracks_subhead") {
                                    Text(
                                        text = "Liked tracks (${sortedLiked.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MetroEmerald,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    )
                                }
                                items(sortedLiked, key = { "liked_${it.id}" }) { track ->
                                    MetroTrackRow(
                                        track = track,
                                        isCurrent = track.id == playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                                        onClick = { onPlayTrack(track, sortedLiked) },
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

                        LibraryFilter.PLAYLISTS -> {
                            val cards = sortCards(
                                payload.playlists.filter {
                                    q.isEmpty() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                                },
                                librarySortOrder
                            )
                            if (cards.isEmpty()) {
                                item(key = "empty_playlists") {
                                    EmptyLibraryNote("Tap \"New playlist\" below to create your first playlist.")
                                }
                            } else if (libraryViewMode == LibraryViewMode.GRID) {
                                items(cards.chunked(3), key = { row -> row.joinToString("_") { it.id } }) { row ->
                                    LibraryCardGridRow(row = row, onOpenCard = onOpenCard)
                                }
                            } else {
                                items(cards, key = { "pl_list_${it.id}" }) { card ->
                                    LibraryCardListRow(card = card, onClick = { onOpenCard(card) })
                                }
                            }
                        }

                        LibraryFilter.ARTISTS -> {
                            val cards = sortCards(
                                payload.artists.filter {
                                    q.isEmpty() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                                },
                                librarySortOrder
                            )
                            if (cards.isEmpty()) {
                                item(key = "empty_artists") {
                                    EmptyLibraryNote("Open an artist from Home or Search and save them to see them here.")
                                }
                            } else if (libraryViewMode == LibraryViewMode.GRID) {
                                items(cards.chunked(3), key = { row -> row.joinToString("_") { it.id } }) { row ->
                                    LibraryCardGridRow(row = row, onOpenCard = onOpenCard)
                                }
                            } else {
                                items(cards, key = { "art_list_${it.id}" }) { card ->
                                    LibraryCardListRow(card = card, onClick = { onOpenCard(card) })
                                }
                            }
                        }

                        LibraryFilter.ALBUMS -> {
                            val cards = sortCards(
                                payload.albums.filter {
                                    q.isEmpty() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                                },
                                librarySortOrder
                            )
                            if (cards.isEmpty()) {
                                item(key = "empty_albums") {
                                    EmptyLibraryNote("Save an album from Home or Search to see it here.")
                                }
                            } else if (libraryViewMode == LibraryViewMode.GRID) {
                                items(cards.chunked(3), key = { row -> row.joinToString("_") { it.id } }) { row ->
                                    LibraryCardGridRow(row = row, onOpenCard = onOpenCard)
                                }
                            } else {
                                items(cards, key = { "alb_list_${it.id}" }) { card ->
                                    LibraryCardListRow(card = card, onClick = { onOpenCard(card) })
                                }
                            }
                        }

                        LibraryFilter.PODCASTS -> {
                            val pods = sortTracks(
                                payload.podcastTracks.filter {
                                    q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                                },
                                librarySortOrder
                            )
                            if (pods.isEmpty()) {
                                item(key = "empty_podcasts") {
                                    EmptyLibraryNote("Played or saved podcast episodes will appear here.")
                                }
                            } else {
                                items(pods, key = { "pod_${it.id}" }) { track ->
                                    MetroTrackRow(
                                        track = track,
                                        isCurrent = track.id == playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                                        onClick = { onPlayTrack(track, pods) },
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
        }

        ExtendedFloatingActionButton(
            onClick = { showNewPlaylistDialog = true },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null
                )
            },
            text = {
                Text(
                    text = "New playlist",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            containerColor = MetroGreen,
            contentColor = TextPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
                .testTag("new_playlist_button")
        )
    }

    if (showNewPlaylistDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            containerColor = SurfaceContainerHigh,
            title = {
                Text(
                    text = "New playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Late Night Vibes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreatePlaylist(title)
                            showNewPlaylistDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetroEmerald,
                        contentColor = MetroOnEmerald
                    )
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SmartBucketGridCard(
    bucket: SmartBucketItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("smart_bucket_${bucket.kind.name.lowercase()}")
    ) {
        SmartLibraryTileArtwork(
            kind = bucket.kind,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = bucket.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bucket.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartBucketListRow(
    bucket: SmartBucketItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("smart_bucket_${bucket.kind.name.lowercase()}")
    ) {
        SmartLibraryTileArtwork(
            kind = bucket.kind,
            modifier = Modifier.size(54.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bucket.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Text(
                text = bucket.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun LibraryCardGridRow(
    row: List<MetroCardItem>,
    onOpenCard: (MetroCardItem) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        row.forEach { card ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenCard(card) }
                    .testTag("library_grid_card_${card.id}")
            ) {
                MetroArtworkImage(
                    url = card.artworkUrl,
                    contentDescription = card.title,
                    cornerRadius = 12.dp,
                    isCircular = card.isRoundAvatar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        repeat(3 - row.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LibraryCardListRow(
    card: MetroCardItem,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        MetroArtworkImage(
            url = card.artworkUrl,
            contentDescription = card.title,
            cornerRadius = 10.dp,
            isCircular = card.isRoundAvatar,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyLibraryNote(text: String) {
    Surface(
        color = SurfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextTertiary,
            modifier = Modifier.padding(20.dp)
        )
    }
}

internal fun sortTracks(tracks: List<MetroTrack>, order: LibrarySortOrder): List<MetroTrack> {
    return when (order) {
        LibrarySortOrder.DATE_ADDED -> tracks
        LibrarySortOrder.TITLE_AZ -> tracks.sortedBy { it.title.lowercase() }
        LibrarySortOrder.ARTIST_AZ -> tracks.sortedBy { it.artist.lowercase() }
    }
}

internal fun sortCards(cards: List<MetroCardItem>, order: LibrarySortOrder): List<MetroCardItem> {
    return when (order) {
        LibrarySortOrder.DATE_ADDED -> cards
        LibrarySortOrder.TITLE_AZ -> cards.sortedBy { it.title.lowercase() }
        LibrarySortOrder.ARTIST_AZ -> cards.sortedBy { it.subtitle.lowercase() }
    }
}

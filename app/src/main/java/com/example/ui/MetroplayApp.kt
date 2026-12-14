package com.example.ui

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.AccountSessionSheet
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CollectionDetailSheet
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.GoogleLoginWebViewDialog
import com.example.ui.components.ListeningHistorySheet
import com.example.ui.components.NowPlayingModal
import com.example.ui.components.WrappedSummarySheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.MetroMintBright
import com.example.ui.theme.MetroNavIndicator
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceNavBar
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object SearchRoute

@Serializable
data object LibraryRoute

@Serializable
data object LiveRoute

private data class MetroTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val METRO_TABS = listOf(
    MetroTab(HomeRoute, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    MetroTab(SearchRoute, "Search", Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    MetroTab(LibraryRoute, "Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library")
)

@Composable
fun MetroplayApp(viewModel: MetroplayViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val homeFilter by viewModel.homeFilter.collectAsStateWithLifecycle()
    val selectedChipLabel by viewModel.selectedChipLabel.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val recentSearchTracks by viewModel.recentSearchTracks.collectAsStateWithLifecycle()
    val moodsAndGenres by viewModel.moodsAndGenres.collectAsStateWithLifecycle()

    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val librarySortOrder by viewModel.librarySortOrder.collectAsStateWithLifecycle()
    val libraryViewMode by viewModel.libraryViewMode.collectAsStateWithLifecycle()
    val librarySearchQuery by viewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val accountSession by viewModel.accountSession.collectAsStateWithLifecycle()
    val historyTracks by viewModel.historyTracks.collectAsStateWithLifecycle()
    val wrappedSummary by viewModel.wrappedSummary.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedIds.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingIds.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()

    val showNowPlaying by viewModel.showNowPlaying.collectAsStateWithLifecycle()
    val nowPlayingTab by viewModel.nowPlayingTab.collectAsStateWithLifecycle()
    val activeCollection by viewModel.activeCollection.collectAsStateWithLifecycle()
    val isLoadingCollection by viewModel.isLoadingCollection.collectAsStateWithLifecycle()
    val pendingPlaylistTrack by viewModel.pendingPlaylistTrack.collectAsStateWithLifecycle()
    val showSessionSheet by viewModel.showSessionSheet.collectAsStateWithLifecycle()
    val showGoogleLogin by viewModel.showGoogleLogin.collectAsStateWithLifecycle()
    val showHistorySheet by viewModel.showHistorySheet.collectAsStateWithLifecycle()
    val showWrappedSheet by viewModel.showWrappedSheet.collectAsStateWithLifecycle()
    val sessionFeedback by viewModel.sessionFeedback.collectAsStateWithLifecycle()
    val isConnectingSession by viewModel.isConnectingSession.collectAsStateWithLifecycle()

    val navigateToTab: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openLiveScreen: () -> Unit = {
        navController.navigate(LiveRoute) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = SurfaceVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SurfaceNavBar,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        METRO_TABS.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MetroMintBright,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = MetroNavIndicator,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            val hasMiniPlayer = playbackState.currentTrack != null
            val miniPlayerBottomClearance = if (hasMiniPlayer) 88.dp else 16.dp
            val contentBottomPadding = innerPadding.calculateBottomPadding() + miniPlayerBottomClearance
            val fabBottomPadding = innerPadding.calculateBottomPadding() + if (hasMiniPlayer) 92.dp else 16.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SurfaceContainer,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        METRO_TABS.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MetroMintBright,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = MetroNavIndicator,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                homeFilter = homeFilter,
                                selectedChipLabel = selectedChipLabel,
                                homeState = homeState,
                                playbackState = playbackState,
                                accountSession = accountSession,
                                wrappedSummary = wrappedSummary,
                                downloadedIds = downloadedIds,
                                downloadingIds = downloadingIds,
                                bottomContentPadding = contentBottomPadding,
                                fabBottomPadding = fabBottomPadding,
                                onSelectFilter = viewModel::selectHomeFilter,
                                onSelectChip = viewModel::selectHomeChip,
                                onRetryHome = { viewModel.loadHome(forceRefresh = true) },
                                onPlayTrack = viewModel::playTrack,
                                onStartRadio = viewModel::startRadio,
                                onPlayNext = viewModel::playNext,
                                onOpenCard = viewModel::openCollection,
                                onToggleLike = viewModel::toggleLike,
                                onDownloadToggle = viewModel::toggleDownload,
                                onAddToPlaylist = viewModel::openAddToPlaylist,
                                onShuffleHome = viewModel::shuffleHomeMusic,
                                onOpenWrapped = viewModel::openWrappedSheet,
                                onOpenHistory = viewModel::openHistorySheet,
                                onOpenLive = openLiveScreen,
                                onOpenSessionSheet = viewModel::openSessionSheet
                            )
                        }

                        composable<SearchRoute> {
                            SearchScreen(
                                query = searchQuery,
                                searchFilter = searchFilter,
                                suggestions = searchSuggestions,
                                searchState = searchState,
                                recentSearchTracks = recentSearchTracks,
                                moodsAndGenres = moodsAndGenres,
                                playbackState = playbackState,
                                downloadedIds = downloadedIds,
                                downloadingIds = downloadingIds,
                                bottomContentPadding = contentBottomPadding,
                                fabBottomPadding = fabBottomPadding,
                                onQueryChange = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onSelectFilter = viewModel::selectSearchFilter,
                                onPlayTrack = viewModel::playFromSearch,
                                onStartRadio = viewModel::startRadio,
                                onPlayNext = viewModel::playNext,
                                onOpenCard = viewModel::openCollection,
                                onOpenMoodTile = viewModel::openMoodTile,
                                onToggleLike = viewModel::toggleLike,
                                onDownloadToggle = viewModel::toggleDownload,
                                onAddToPlaylist = viewModel::openAddToPlaylist,
                                onRetryMoods = viewModel::loadMoods,
                                onClearRecentSearches = viewModel::clearRecentSearches
                            )
                        }

                        composable<LibraryRoute> {
                            LibraryScreen(
                                libraryFilter = libraryFilter,
                                librarySortOrder = librarySortOrder,
                                libraryViewMode = libraryViewMode,
                                librarySearchQuery = librarySearchQuery,
                                libraryState = libraryState,
                                playbackState = playbackState,
                                accountSession = accountSession,
                                downloadedIds = downloadedIds,
                                downloadingIds = downloadingIds,
                                bottomContentPadding = contentBottomPadding,
                                fabBottomPadding = fabBottomPadding,
                                onSelectFilter = viewModel::selectLibraryFilter,
                                onSelectSortOrder = viewModel::selectLibrarySortOrder,
                                onSetViewMode = viewModel::setLibraryViewMode,
                                onSearchQueryChange = viewModel::onLibrarySearchQueryChanged,
                                onRefreshLibrary = viewModel::loadLibrary,
                                onOpenSmartLibrary = viewModel::openSmartLibrary,
                                onPlayTrack = viewModel::playTrack,
                                onStartRadio = viewModel::startRadio,
                                onPlayNext = viewModel::playNext,
                                onOpenCard = viewModel::openCollection,
                                onToggleLike = viewModel::toggleLike,
                                onDownloadToggle = viewModel::toggleDownload,
                                onAddToPlaylist = viewModel::openAddToPlaylist,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onOpenHistory = viewModel::openHistorySheet,
                                onOpenLive = openLiveScreen,
                                onOpenSessionSheet = viewModel::openSessionSheet,
                                onGoogleSignIn = viewModel::openGoogleLogin
                            )
                        }

                        composable<LiveRoute> {
                            LiveScreen(
                                liveState = liveState,
                                playbackState = playbackState,
                                bottomContentPadding = contentBottomPadding,
                                onRetryLive = viewModel::loadLive,
                                onPlayTrack = viewModel::playTrack,
                                onStartRadio = viewModel::startRadio,
                                onPlayNext = viewModel::playNext,
                                onOpenCard = viewModel::openCollection,
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = viewModel::openAddToPlaylist,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    // Persistent Floating Mini Player hovering cleanly above NavigationBar
                    androidx.compose.animation.AnimatedVisibility(
                        visible = playbackState.currentTrack != null && !showNowPlaying,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(
                                start = 12.dp,
                                end = 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 10.dp
                            )
                    ) {
                        FloatingMiniPlayer(
                            state = playbackState,
                            onExpand = { viewModel.openNowPlaying(NowPlayingTab.PLAYER) },
                            onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                            onSkipNext = { viewModel.playbackController.skipNext() },
                            onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                            onToggleLike = {
                                playbackState.currentTrack?.let(viewModel::toggleLike)
                            }
                        )
                    }
                }
            }
        }

        // Full-Screen Now Playing & Synced Lyrics Modal
        androidx.compose.animation.AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingModal(
                state = playbackState,
                lyricsState = lyricsState,
                activeTab = nowPlayingTab,
                downloadedIds = downloadedIds,
                downloadingIds = downloadingIds,
                onSelectTab = viewModel::selectNowPlayingTab,
                onDismiss = viewModel::closeNowPlaying,
                onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                onSeekTo = { viewModel.playbackController.seekTo(it) },
                onSkipNext = { viewModel.playbackController.skipNext() },
                onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                onToggleLike = viewModel::toggleLike,
                onStartRadio = viewModel::startRadio,
                onToggleDownload = viewModel::toggleDownload,
                onAddToPlaylist = viewModel::openAddToPlaylist,
                onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
                onSetSleepTimer = viewModel::setSleepTimer,
                onOpenGoogleSignIn = viewModel::openGoogleLogin,
                onSelectQueueIndex = { viewModel.playbackController.playQueueItemAt(it) },
                onRetryStream = { viewModel.playbackController.retryCurrentTrack() }
            )
        }

        // Collection Detail Bottom Sheet
        activeCollection?.let { detail ->
            CollectionDetailSheet(
                detail = detail,
                isLoading = isLoadingCollection,
                playbackState = playbackState,
                downloadedIds = downloadedIds,
                downloadingIds = downloadingIds,
                onDismiss = viewModel::closeCollection,
                onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                onStartRadio = viewModel::startRadio,
                onPlayNext = viewModel::playNext,
                onOpenCard = viewModel::openCollection,
                onToggleLike = viewModel::toggleLike,
                onDownloadToggle = viewModel::toggleDownload,
                onAddToPlaylist = viewModel::openAddToPlaylist,
                onSaveCollection = viewModel::saveCollectionToLibrary,
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist
            )
        }

        // Add to Playlist Picker Sheet
        pendingPlaylistTrack?.let { track ->
            AddToPlaylistSheet(
                track = track,
                playlists = userPlaylists,
                onDismiss = viewModel::closeAddToPlaylist,
                onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl, track) },
                onCreatePlaylistAndAdd = { title -> viewModel.createPlaylistAndAddTrack(title, track) }
            )
        }

        // Listening History Sheet
        if (showHistorySheet) {
            ListeningHistorySheet(
                tracks = historyTracks,
                playbackState = playbackState,
                downloadedIds = downloadedIds,
                downloadingIds = downloadingIds,
                onDismiss = viewModel::closeHistorySheet,
                onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                onStartRadio = viewModel::startRadio,
                onPlayNext = viewModel::playNext,
                onToggleLike = viewModel::toggleLike,
                onDownloadToggle = viewModel::toggleDownload,
                onAddToPlaylist = viewModel::openAddToPlaylist,
                onClearHistory = viewModel::clearPlaybackHistory
            )
        }

        // Listening Recap Sheet
        if (showWrappedSheet) {
            WrappedSummarySheet(
                summary = wrappedSummary,
                playbackState = playbackState,
                downloadedIds = downloadedIds,
                downloadingIds = downloadingIds,
                onDismiss = viewModel::closeWrappedSheet,
                onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                onStartRadio = viewModel::startRadio,
                onPlayNext = viewModel::playNext,
                onToggleLike = viewModel::toggleLike,
                onDownloadToggle = viewModel::toggleDownload,
                onAddToPlaylist = viewModel::openAddToPlaylist
            )
        }

        // Account Session Bottom Sheet
        if (showSessionSheet) {
            AccountSessionSheet(
                session = accountSession,
                isConnecting = isConnectingSession,
                feedback = sessionFeedback,
                onDismiss = viewModel::closeSessionSheet,
                onGoogleSignIn = viewModel::openGoogleLogin,
                onSyncLibrary = {
                    viewModel.loadHome(forceRefresh = true)
                    viewModel.loadLibrary()
                    viewModel.loadMoods()
                },
                onConnectCookie = viewModel::connectSession,
                onSignOut = viewModel::signOut
            )
        }

        // Full-Screen Google Login WebView Dialog for YouTube Music OAuth
        if (showGoogleLogin) {
            GoogleLoginWebViewDialog(
                onDismiss = viewModel::closeGoogleLogin,
                onAuthCaptured = viewModel::connectGoogleAuth
            )
        }
    }
}

package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.HomeFeedPayload
import com.example.data.repository.LibraryPayload
import com.example.data.repository.SearchPayload
import com.example.data.repository.YouTubeMusicRepository
import com.example.domain.model.AccountSession
import com.example.domain.model.BrowseCollectionDetail
import com.example.domain.model.FeedLoadState
import com.example.domain.model.HomeFilter
import com.example.domain.model.LibraryFilter
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.LibraryViewMode
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroShelf
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.MoodGenreTile
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.SearchFilter
import com.example.domain.model.SleepTimerOption
import com.example.domain.model.SmartLibraryKind
import com.example.domain.model.WrappedSummary
import com.example.playback.PlaybackController
import com.example.ui.components.CapturedYouTubeAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Up Next")
}

class MetroplayViewModel(
    private val repository: YouTubeMusicRepository,
    val playbackController: PlaybackController
) : ViewModel() {

    val playbackState: StateFlow<PlaybackUiState> = playbackController.playbackState
    val lyricsState: StateFlow<LyricsState> = playbackController.lyricsState

    val accountSession: StateFlow<AccountSession> = repository.accountSessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountSession())

    val likedIds: StateFlow<Set<String>> = repository.likedIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val downloadedIds: StateFlow<Set<String>> = repository.downloadedIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val downloadingIds: StateFlow<Set<String>> = repository.downloadingIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val userPlaylists: StateFlow<List<MetroCardItem>> = repository.userPlaylistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyTracks: StateFlow<List<MetroTrack>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearchTracks: StateFlow<List<MetroTrack>> = repository.recentSearchTracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wrappedSummary: StateFlow<WrappedSummary> = repository.wrappedSummaryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WrappedSummary())

    // Home state
    private val _homeFilter = MutableStateFlow(HomeFilter.ALL)
    val homeFilter: StateFlow<HomeFilter> = _homeFilter.asStateFlow()

    private val _selectedChipLabel = MutableStateFlow<String?>(null)
    val selectedChipLabel: StateFlow<String?> = _selectedChipLabel.asStateFlow()

    private val _homeState = MutableStateFlow<FeedLoadState<HomeFeedPayload>>(FeedLoadState.Loading)
    val homeState: StateFlow<FeedLoadState<HomeFeedPayload>> = _homeState.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

    private val _searchState = MutableStateFlow<FeedLoadState<SearchPayload>?>(null)
    val searchState: StateFlow<FeedLoadState<SearchPayload>?> = _searchState.asStateFlow()

    private val _moodsAndGenres = MutableStateFlow<List<MoodGenreTile>>(emptyList())
    val moodsAndGenres: StateFlow<List<MoodGenreTile>> = _moodsAndGenres.asStateFlow()

    // Library state
    private val _libraryFilter = MutableStateFlow(LibraryFilter.TRACKS)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _librarySortOrder = MutableStateFlow(LibrarySortOrder.DATE_ADDED)
    val librarySortOrder: StateFlow<LibrarySortOrder> = _librarySortOrder.asStateFlow()

    private val _libraryViewMode = MutableStateFlow(LibraryViewMode.GRID)
    val libraryViewMode: StateFlow<LibraryViewMode> = _libraryViewMode.asStateFlow()

    private val _librarySearchQuery = MutableStateFlow("")
    val librarySearchQuery: StateFlow<String> = _librarySearchQuery.asStateFlow()

    private val _libraryState = MutableStateFlow<FeedLoadState<LibraryPayload>>(FeedLoadState.Loading)
    val libraryState: StateFlow<FeedLoadState<LibraryPayload>> = _libraryState.asStateFlow()

    // Live state
    private val _liveState = MutableStateFlow<FeedLoadState<List<MetroShelf>>>(FeedLoadState.Loading)
    val liveState: StateFlow<FeedLoadState<List<MetroShelf>>> = _liveState.asStateFlow()

    // Modals & sheets
    private val _showNowPlaying = MutableStateFlow(false)
    val showNowPlaying: StateFlow<Boolean> = _showNowPlaying.asStateFlow()

    private val _nowPlayingTab = MutableStateFlow(NowPlayingTab.PLAYER)
    val nowPlayingTab: StateFlow<NowPlayingTab> = _nowPlayingTab.asStateFlow()

    private val _activeCollection = MutableStateFlow<BrowseCollectionDetail?>(null)
    val activeCollection: StateFlow<BrowseCollectionDetail?> = _activeCollection.asStateFlow()

    private val _isLoadingCollection = MutableStateFlow(false)
    val isLoadingCollection: StateFlow<Boolean> = _isLoadingCollection.asStateFlow()

    private val _pendingPlaylistTrack = MutableStateFlow<MetroTrack?>(null)
    val pendingPlaylistTrack: StateFlow<MetroTrack?> = _pendingPlaylistTrack.asStateFlow()

    private val _showSessionSheet = MutableStateFlow(false)
    val showSessionSheet: StateFlow<Boolean> = _showSessionSheet.asStateFlow()

    private val _showGoogleLogin = MutableStateFlow(false)
    val showGoogleLogin: StateFlow<Boolean> = _showGoogleLogin.asStateFlow()

    private val _showHistorySheet = MutableStateFlow(false)
    val showHistorySheet: StateFlow<Boolean> = _showHistorySheet.asStateFlow()

    private val _showWrappedSheet = MutableStateFlow(false)
    val showWrappedSheet: StateFlow<Boolean> = _showWrappedSheet.asStateFlow()

    private val _sessionFeedback = MutableStateFlow<String?>(null)
    val sessionFeedback: StateFlow<String?> = _sessionFeedback.asStateFlow()

    private val _isConnectingSession = MutableStateFlow(false)
    val isConnectingSession: StateFlow<Boolean> = _isConnectingSession.asStateFlow()

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    init {
        playbackController.connect()
        loadHome(forceRefresh = false)
        loadMoods()
        loadLibrary()
        loadLive()

        viewModelScope.launch {
            likedIds.collect { ids ->
                playbackController.syncLikedTrackIds(ids)
                syncLikedInFeeds(ids)
            }
        }
    }

    fun selectHomeFilter(filter: HomeFilter) {
        _homeFilter.value = filter
        _selectedChipLabel.value = null
        loadHome(chipParams = null, forceRefresh = false)
    }

    fun selectHomeChip(label: String, filter: HomeFilter, params: String?) {
        val togglingOff = _selectedChipLabel.value == label
        if (togglingOff) {
            _selectedChipLabel.value = null
            _homeFilter.value = HomeFilter.ALL
            loadHome(chipParams = null, forceRefresh = false)
        } else {
            _selectedChipLabel.value = label
            _homeFilter.value = filter
            loadHome(chipParams = params, forceRefresh = false)
        }
    }

    fun loadHome(chipParams: String? = null, forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _homeState.value = FeedLoadState.Loading
            _homeState.value = repository.loadHomeFeed(
                filter = _homeFilter.value,
                chipParams = chipParams,
                chipLabel = _selectedChipLabel.value,
                forceRefresh = forceRefresh
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        suggestionJob?.cancel()
        if (query.isBlank()) {
            _searchSuggestions.value = emptyList()
            _searchState.value = null
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(220L)
            _searchSuggestions.value = repository.fetchSearchSuggestions(query)
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val q = (queryOverride ?: _searchQuery.value).trim()
        if (queryOverride != null) {
            _searchQuery.value = q
        }
        if (q.isBlank()) {
            _searchState.value = null
            return
        }
        _searchSuggestions.value = emptyList()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _searchState.value = FeedLoadState.Loading
            val res = repository.search(q, _searchFilter.value)
            _searchState.value = FeedLoadState.Ready(
                data = res,
                isFromLiveApi = res.isFromLiveApi,
                notice = res.notice
            )
        }
    }

    fun selectSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
        if (_searchQuery.value.isNotBlank()) {
            submitSearch()
        }
    }

    fun loadMoods() {
        viewModelScope.launch {
            _moodsAndGenres.value = repository.loadMoodsAndGenres()
        }
    }

    fun selectLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun selectLibrarySortOrder(order: LibrarySortOrder) {
        _librarySortOrder.value = order
    }

    fun setLibraryViewMode(mode: LibraryViewMode) {
        _libraryViewMode.value = mode
    }

    fun onLibrarySearchQueryChanged(query: String) {
        _librarySearchQuery.value = query
    }

    fun playFromSearch(track: MetroTrack, queue: List<MetroTrack>? = null) {
        viewModelScope.launch {
            repository.recordRecentSearchTrack(track)
        }
        playbackController.playTrack(track, queue)
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearchTracks()
        }
    }

    fun openSmartLibrary(kind: SmartLibraryKind) {
        viewModelScope.launch {
            _isLoadingCollection.value = true
            _activeCollection.value = repository.loadSmartCollectionDetail(kind)
            _isLoadingCollection.value = false
        }
    }

    fun shuffleHomeMusic() {
        val ready = _homeState.value as? FeedLoadState.Ready
        val allTracks = ready?.data?.shelves
            ?.flatMap { shelf -> shelf.items.mapNotNull { (it as? MetroShelfItem.TrackItem)?.track } }
            .orEmpty()
        if (allTracks.isNotEmpty()) {
            val shuffled = allTracks.shuffled()
            playbackController.playTrack(shuffled.first(), shuffled)
            return
        }
        val firstCard = ready?.data?.shelves
            ?.flatMap { shelf -> shelf.items.mapNotNull { (it as? MetroShelfItem.CardItem)?.card } }
            ?.firstOrNull { !it.browseId.isNullOrBlank() || !it.playlistId.isNullOrBlank() }
        viewModelScope.launch {
            val resolved = if (firstCard != null) {
                val targetBrowseId = firstCard.browseId ?: "VL${firstCard.playlistId}"
                repository.loadCollectionDetail(
                    browseId = targetBrowseId,
                    params = firstCard.params,
                    fallbackTitle = firstCard.title,
                    fallbackSubtitle = firstCard.subtitle,
                    fallbackArt = firstCard.artworkUrl
                ).tracks
            } else {
                emptyList()
            }
            if (resolved.isNotEmpty()) {
                val shuffled = resolved.shuffled()
                playbackController.playTrack(shuffled.first(), shuffled)
            }
        }
    }

    fun openHistorySheet() {
        _showHistorySheet.value = true
    }

    fun closeHistorySheet() {
        _showHistorySheet.value = false
    }

    fun clearPlaybackHistory() {
        viewModelScope.launch {
            repository.clearPlaybackHistory()
        }
    }

    fun openWrappedSheet() {
        _showWrappedSheet.value = true
    }

    fun closeWrappedSheet() {
        _showWrappedSheet.value = false
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _libraryState.value = FeedLoadState.Loading
            val payload = repository.loadLibrary(_libraryFilter.value)
            _libraryState.value = FeedLoadState.Ready(
                data = payload,
                isFromLiveApi = payload.isSyncedAccount,
                notice = payload.notice
            )
        }
    }

    fun loadLive() {
        viewModelScope.launch {
            _liveState.value = FeedLoadState.Loading
            _liveState.value = repository.loadLiveFeed()
        }
    }

    fun openCollection(card: MetroCardItem) {
        val browseId = card.browseId ?: card.playlistId?.let { if (it.startsWith("VL")) it else "VL$it" }
        if (browseId.isNullOrBlank()) {
            card.videoId?.let { vid ->
                playTrack(
                    MetroTrack(
                        id = vid,
                        title = card.title,
                        artist = card.subtitle,
                        artworkUrl = card.artworkUrl,
                        isLive = card.isLive,
                        watchPlaylistId = card.playlistId
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _isLoadingCollection.value = true
            _activeCollection.value = BrowseCollectionDetail(
                id = browseId,
                title = card.title,
                subtitle = card.subtitle,
                artworkUrl = card.artworkUrl,
                isLive = card.isLive
            )
            _activeCollection.value = repository.loadCollectionDetail(
                browseId = browseId,
                params = card.params,
                fallbackTitle = card.title,
                fallbackSubtitle = card.subtitle,
                fallbackArt = card.artworkUrl
            )
            _isLoadingCollection.value = false
        }
    }

    fun openMoodTile(tile: MoodGenreTile) {
        viewModelScope.launch {
            _isLoadingCollection.value = true
            _activeCollection.value = BrowseCollectionDetail(
                id = tile.id,
                title = tile.title,
                subtitle = "Mood & Genre Mix"
            )
            _activeCollection.value = repository.loadCollectionDetail(
                browseId = tile.browseId,
                params = tile.params,
                fallbackTitle = tile.title,
                fallbackSubtitle = "Mood & Genre Mix",
                fallbackArt = null
            )
            _isLoadingCollection.value = false
        }
    }

    fun closeCollection() {
        _activeCollection.value = null
        _isLoadingCollection.value = false
    }

    fun playTrack(track: MetroTrack, queue: List<MetroTrack>? = null) {
        playbackController.playTrack(track, queue)
    }

    fun startRadio(track: MetroTrack) {
        playbackController.startRadioFromTrack(track)
    }

    fun playNext(track: MetroTrack) {
        playbackController.enqueueNext(track)
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeed(speed)
    }

    fun setSleepTimer(option: SleepTimerOption) {
        playbackController.setSleepTimer(option)
    }

    fun toggleLike(track: MetroTrack) {
        viewModelScope.launch {
            repository.toggleLike(track)
            loadLibrary()
        }
    }

    fun toggleDownload(track: MetroTrack) {
        viewModelScope.launch {
            if (track.id in downloadedIds.value) {
                repository.removeDownload(track.id)
                loadLibrary()
                if (_activeCollection.value?.id == "smart_downloaded") {
                    openSmartLibrary(SmartLibraryKind.DOWNLOADED)
                }
            } else {
                repository.downloadTrack(track)
                loadLibrary()
            }
        }
    }

    fun openAddToPlaylist(track: MetroTrack) {
        _pendingPlaylistTrack.value = track
    }

    fun closeAddToPlaylist() {
        _pendingPlaylistTrack.value = null
    }

    fun addTrackToPlaylist(playlist: MetroCardItem, track: MetroTrack) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlist, track)
            _pendingPlaylistTrack.value = null
            loadLibrary()
            val currentCol = _activeCollection.value
            if (currentCol != null && (currentCol.id == playlist.id || currentCol.id == playlist.browseId)) {
                _activeCollection.value = repository.loadCollectionDetail(
                    browseId = currentCol.id,
                    fallbackTitle = currentCol.title,
                    fallbackSubtitle = currentCol.subtitle,
                    fallbackArt = currentCol.artworkUrl
                )
            }
        }
    }

    fun createPlaylistAndAddTrack(title: String, track: MetroTrack) {
        viewModelScope.launch {
            val created = repository.createPlaylist(title).getOrNull()
            if (created != null) {
                repository.addTrackToPlaylist(created, track)
            }
            _pendingPlaylistTrack.value = null
            loadLibrary()
        }
    }

    fun removeTrackFromPlaylist(collectionId: String, track: MetroTrack) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(collectionId, track)
            _activeCollection.value = _activeCollection.value?.let { current ->
                if (current.id == collectionId) {
                    current.copy(tracks = current.tracks.filterNot { it.id == track.id })
                } else current
            }
            loadLibrary()
        }
    }

    fun deletePlaylist(collectionId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(collectionId)
            if (_activeCollection.value?.id == collectionId) {
                _activeCollection.value = null
            }
            loadLibrary()
        }
    }

    fun saveCollectionToLibrary(detail: BrowseCollectionDetail) {
        viewModelScope.launch {
            val kind = when {
                detail.id.startsWith("UC") -> "ARTIST"
                detail.id.startsWith("MPRE") -> "ALBUM"
                else -> "PLAYLIST"
            }
            repository.saveCollection(
                MetroCardItem(
                    id = detail.id,
                    title = detail.title,
                    subtitle = detail.subtitle,
                    artworkUrl = detail.artworkUrl,
                    browseId = detail.id
                ),
                kind = kind
            )
            loadLibrary()
        }
    }

    fun createPlaylist(title: String) {
        viewModelScope.launch {
            repository.createPlaylist(title)
            loadLibrary()
        }
    }

    fun openNowPlaying(tab: NowPlayingTab = NowPlayingTab.PLAYER) {
        _nowPlayingTab.value = tab
        _showNowPlaying.value = true
    }

    fun closeNowPlaying() {
        _showNowPlaying.value = false
    }

    fun selectNowPlayingTab(tab: NowPlayingTab) {
        _nowPlayingTab.value = tab
    }

    fun openSessionSheet() {
        _sessionFeedback.value = null
        _showSessionSheet.value = true
    }

    fun closeSessionSheet() {
        _showSessionSheet.value = false
    }

    fun openGoogleLogin() {
        _sessionFeedback.value = null
        _showGoogleLogin.value = true
    }

    fun closeGoogleLogin() {
        _showGoogleLogin.value = false
    }

    fun connectGoogleAuth(auth: CapturedYouTubeAuth) {
        _showGoogleLogin.value = false
        viewModelScope.launch {
            _isConnectingSession.value = true
            _sessionFeedback.value = null
            val res = repository.connectAuthenticatedSession(
                rawCookie = auth.cookie,
                displayNameOverride = "",
                visitorDataOverride = auth.visitorData,
                dataSyncIdOverride = auth.dataSyncId,
                authUserOverride = auth.authUser
            )
            _isConnectingSession.value = false
            res.onSuccess {
                _sessionFeedback.value = "Connected as ${it.accountName}"
                loadHome(forceRefresh = true)
                loadLibrary()
                loadMoods()
                loadLive()
            }.onFailure { err ->
                _sessionFeedback.value = err.message ?: "Failed to connect Google account"
            }
        }
    }

    fun connectSession(cookie: String, displayName: String) {
        viewModelScope.launch {
            _isConnectingSession.value = true
            _sessionFeedback.value = null
            val res = repository.connectAuthenticatedSession(
                rawCookie = cookie,
                displayNameOverride = displayName
            )
            _isConnectingSession.value = false
            res.onSuccess {
                _sessionFeedback.value = "Connected as ${it.accountName}"
                loadHome(forceRefresh = true)
                loadLibrary()
                loadMoods()
                loadLive()
            }.onFailure { err ->
                _sessionFeedback.value = err.message ?: "Failed to connect session"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOutSession()
            _sessionFeedback.value = "Signed out — using local library"
            loadHome(forceRefresh = true)
            loadLibrary()
        }
    }

    private fun syncLikedInFeeds(ids: Set<String>) {
        val currentHome = _homeState.value
        if (currentHome is FeedLoadState.Ready) {
            val updatedShelves = currentHome.data.shelves.map { shelf ->
                shelf.copy(
                    items = shelf.items.map { item ->
                        when (item) {
                            is MetroShelfItem.TrackItem -> MetroShelfItem.TrackItem(
                                item.track.copy(isLiked = item.track.id in ids)
                            )
                            is MetroShelfItem.CardItem -> item
                        }
                    }
                )
            }
            _homeState.value = currentHome.copy(data = currentHome.data.copy(shelves = updatedShelves))
        }
    }

    class Factory(
        private val repository: YouTubeMusicRepository,
        private val playbackController: PlaybackController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MetroplayViewModel(repository, playbackController) as T
        }
    }
}

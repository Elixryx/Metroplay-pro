package com.example.data.repository

import android.webkit.CookieManager
import com.example.data.innertube.InnerTubeClientManager
import com.example.data.innertube.InnerTubeJsonParser
import com.example.data.local.MetroplayDatabase
import com.example.data.local.OfflineDownloadManager
import com.example.data.local.SavedCollectionEntity
import com.example.data.local.toDomain
import com.example.data.local.toHistoryEntity
import com.example.data.local.toLikedEntity
import com.example.data.local.toPlaylistEntity
import com.example.data.local.toRecentSearchEntity
import com.example.data.security.SecureSessionStore
import com.example.data.security.StoredSessionCredentials
import com.example.domain.model.AccountSession
import com.example.domain.model.BrowseCollectionDetail
import com.example.domain.model.FeedLoadState
import com.example.domain.model.HomeChip
import com.example.domain.model.HomeFilter
import com.example.domain.model.LibraryFilter
import com.example.domain.model.LyricLine
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroShelf
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.MoodGenreTile
import com.example.domain.model.SearchFilter
import com.example.domain.model.ShelfKind
import com.example.domain.model.SmartLibraryKind
import com.example.domain.model.WrappedSummary
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.innertubex.TranscriptCue
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.transcriptCues
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

sealed class StreamResolutionResult {
    data class LocalFile(val file: File, val mimeType: String) : StreamResolutionResult()
    data class Success(val stream: ExtractedStream) : StreamResolutionResult()
    data class Failure(
        val message: String,
        val isRecoverable: Boolean,
        val requiresSignIn: Boolean = false
    ) : StreamResolutionResult()
}

data class HomeFeedPayload(
    val chips: List<HomeChip>,
    val shelves: List<MetroShelf>
)

data class SearchPayload(
    val tracks: List<MetroTrack>,
    val cards: List<MetroCardItem>,
    val isFromLiveApi: Boolean,
    val notice: String? = null
)

data class LibraryPayload(
    val likedTracks: List<MetroTrack>,
    val downloadedTracks: List<MetroTrack> = emptyList(),
    val topTracks: List<MetroTrack> = emptyList(),
    val cachedTracks: List<MetroTrack> = emptyList(),
    val uploadedTracks: List<MetroTrack> = emptyList(),
    val podcastTracks: List<MetroTrack> = emptyList(),
    val playlists: List<MetroCardItem>,
    val albums: List<MetroCardItem>,
    val artists: List<MetroCardItem>,
    val isSyncedAccount: Boolean,
    val notice: String? = null
)

class YouTubeMusicRepository(
    val clientManager: InnerTubeClientManager,
    private val database: MetroplayDatabase,
    private val sessionStore: SecureSessionStore,
    private val downloadManager: OfflineDownloadManager
) {
    private val dao = database.dao()

    private val homeCache = mutableMapOf<String, Pair<Long, HomeFeedPayload>>()
    private val moodsCache = mutableListOf<MoodGenreTile>()

    val accountSessionFlow: Flow<AccountSession> = sessionStore.sessionFlow.map { creds ->
        AccountSession(
            isSignedIn = creds.isSignedIn,
            accountName = creds.accountName,
            accountHandle = creds.accountHandle,
            avatarUrl = creds.avatarUrl,
            hasSapisid = creds.isSignedIn,
            visitorDataPresent = !creds.visitorData.isNullOrBlank()
        )
    }

    val likedIdsFlow: Flow<Set<String>> = dao.observeLikedIds().map { it.toSet() }

    val downloadedIdsFlow: Flow<Set<String>> = dao.observeDownloadedIds().map { it.toSet() }

    val downloadingIdsFlow: StateFlow<Set<String>> = downloadManager.downloadingIds

    val userPlaylistsFlow: Flow<List<MetroCardItem>> = dao.observeSavedCollections().map { list ->
        list.filter { it.kind == "PLAYLIST" }.map { it.toDomain() }
    }

    val historyFlow: Flow<List<MetroTrack>> = combine(
        dao.observeHistory(),
        likedIdsFlow
    ) { list, liked ->
        list.map { it.toDomain(isLiked = it.id in liked) }
    }

    val recentSearchTracksFlow: Flow<List<MetroTrack>> = combine(
        dao.observeRecentSearchTracks(),
        likedIdsFlow
    ) { list, liked ->
        list.map { it.toDomain(isLiked = it.id in liked) }
    }

    val wrappedSummaryFlow: Flow<WrappedSummary> = combine(
        dao.observeTopPlayed(),
        likedIdsFlow,
        dao.observeSavedCollections()
    ) { topEntities, likedIds, saved ->
        val totalPlays = topEntities.sumOf { it.playCount }
        val topArtist = topEntities
            .groupBy { it.artist }
            .maxByOrNull { (_, tracks) -> tracks.sumOf { it.playCount } }
            ?.key ?: "Start listening"
        val topTracks = topEntities.take(10).map { it.toDomain(isLiked = it.id in likedIds) }
        WrappedSummary(
            year = 2026,
            totalPlays = totalPlays,
            likedCount = likedIds.size,
            savedCount = saved.size,
            topArtist = topArtist,
            topTracks = topTracks
        )
    }

    suspend fun loadHomeFeed(
        filter: HomeFilter,
        chipParams: String? = null,
        chipLabel: String? = null,
        forceRefresh: Boolean = false
    ): FeedLoadState<HomeFeedPayload> = withContext(Dispatchers.IO) {
        val cacheKey = "${filter.name}_${chipParams ?: chipLabel ?: "default"}"
        val now = System.currentTimeMillis()
        val cached = homeCache[cacheKey]
        if (!forceRefresh && cached != null && now - cached.first < 5 * 60_000L) {
            val likedIdsNow = dao.observeLikedIds().first().toSet()
            val refreshedShelves = cached.second.shelves.map { shelf ->
                shelf.copy(
                    items = shelf.items.map { item ->
                        when (item) {
                            is MetroShelfItem.TrackItem -> MetroShelfItem.TrackItem(
                                item.track.copy(isLiked = item.track.id in likedIdsNow)
                            )
                            is MetroShelfItem.CardItem -> item
                        }
                    }
                )
            }
            return@withContext FeedLoadState.Ready(
                cached.second.copy(shelves = refreshedShelves),
                isFromLiveApi = true
            )
        }

        val likedIds = dao.observeLikedIds().first().toSet()
        val history = dao.observeHistory().first().map { it.toDomain(it.id in likedIds) }
        val downloaded = dao.observeDownloadedTracks().first().map { it.toDomain(it.id in likedIds) }

        if (chipParams == null && filter == HomeFilter.LIVE_RADIO) {
            return@withContext when (val liveResult = loadLiveFeed()) {
                is FeedLoadState.Ready -> FeedLoadState.Ready(
                    data = HomeFeedPayload(
                        chips = homeCache["ALL_default"]?.second?.chips.orEmpty(),
                        shelves = liveResult.data
                    ),
                    isFromLiveApi = liveResult.isFromLiveApi,
                    notice = liveResult.notice
                )
                is FeedLoadState.Error -> FeedLoadState.Error(liveResult.message)
                FeedLoadState.Loading -> FeedLoadState.Loading
            }
        }

        return@withContext try {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val cachedChips = homeCache["ALL_default"]?.second?.chips.orEmpty()
            val knownPodcastParams = cachedChips.firstOrNull { it.filter == HomeFilter.PODCASTS }?.params
            val matchedLabelParams = chipLabel?.let { label ->
                cachedChips.firstOrNull { it.label.equals(label, ignoreCase = true) }?.params
            }
            val effectiveParams = chipParams ?: matchedLabelParams ?: when (filter) {
                HomeFilter.PODCASTS -> knownPodcastParams
                else -> null
            }

            val resp = itx.browse(
                client = YouTubeClient.WEB_REMIX,
                browseId = "FEmusic_home",
                params = effectiveParams
            )
            var parsed = InnerTubeJsonParser.parseHomeBrowse(resp.bodyAsText(), likedIds)

            val hasTracks = parsed.shelves.any { shelf ->
                shelf.items.any { it is MetroShelfItem.TrackItem }
            }
            val contToken = parsed.continuation
            if (contToken != null && (!hasTracks || parsed.shelves.size < 4)) {
                runCatching {
                    val contResp = itx.browse(
                        client = YouTubeClient.WEB_REMIX,
                        continuation = contToken
                    )
                    val contParsed = InnerTubeJsonParser.parseHomeBrowse(contResp.bodyAsText(), likedIds)
                    if (contParsed.shelves.isNotEmpty()) {
                        parsed = parsed.copy(
                            shelves = (parsed.shelves + contParsed.shelves).distinctBy { it.title }
                        )
                    }
                }
            }

            val filteredShelves = filterHomeShelves(parsed.shelves, filter).toMutableList()
            if (filteredShelves.isEmpty() && filter == HomeFilter.PODCASTS && chipParams == null) {
                val podcastSearch = itx.search(
                    client = YouTubeClient.WEB_REMIX,
                    query = "music podcast episodes"
                )
                val (podTracks, podCards) = InnerTubeJsonParser.parseSearchResults(podcastSearch.bodyAsText(), likedIds)
                if (podTracks.isNotEmpty()) {
                    filteredShelves.add(
                        MetroShelf(
                            id = "live_podcasts_tracks",
                            title = "Podcasts & Episodes",
                            subtitle = "Trending music talks & shows",
                            kind = ShelfKind.PODCASTS,
                            items = podTracks.take(10).map { MetroShelfItem.TrackItem(it.copy(isPodcast = true)) }
                        )
                    )
                }
                if (podCards.isNotEmpty()) {
                    filteredShelves.add(
                        MetroShelf(
                            id = "live_podcasts_shows",
                            title = "Featured Shows",
                            kind = ShelfKind.PODCASTS,
                            items = podCards.take(8).map { MetroShelfItem.CardItem(it.copy(isPodcast = true)) }
                        )
                    )
                }
            }

            if (history.isNotEmpty() && filter in listOf(HomeFilter.ALL, HomeFilter.MUSIC)) {
                val hasJumpBack = filteredShelves.any { it.title.contains("Jump back", ignoreCase = true) }
                if (!hasJumpBack) {
                    filteredShelves.add(
                        MetroShelf(
                            id = "local_jump_back",
                            title = "Jump back in",
                            subtitle = "Recently played",
                            kind = ShelfKind.CAROUSEL,
                            items = history.take(10).map { MetroShelfItem.TrackItem(it) }
                        )
                    )
                }
            }

            val payload = HomeFeedPayload(
                chips = parsed.chips,
                shelves = filteredShelves
            )
            if (filteredShelves.isNotEmpty()) {
                homeCache[cacheKey] = now to payload
            }
            FeedLoadState.Ready(payload, isFromLiveApi = true)
        } catch (_: Exception) {
            val offlineShelves = mutableListOf<MetroShelf>()
            if (downloaded.isNotEmpty()) {
                offlineShelves.add(
                    MetroShelf(
                        id = "offline_downloaded",
                        title = "Downloaded for offline playback",
                        subtitle = "${downloaded.size} songs ready without internet",
                        kind = ShelfKind.CAROUSEL,
                        items = downloaded.map { MetroShelfItem.TrackItem(it) }
                    )
                )
            }
            if (history.isNotEmpty()) {
                offlineShelves.add(
                    MetroShelf(
                        id = "local_jump_back",
                        title = "Jump back in",
                        subtitle = "Recently played on this device",
                        kind = ShelfKind.CAROUSEL,
                        items = history.take(10).map { MetroShelfItem.TrackItem(it) }
                    )
                )
            }
            if (offlineShelves.isNotEmpty()) {
                FeedLoadState.Ready(
                    data = HomeFeedPayload(
                        chips = emptyList(),
                        shelves = offlineShelves
                    ),
                    isFromLiveApi = false,
                    notice = "You are offline — showing your downloaded & recent tracks. Tap Retry to reconnect."
                )
            } else {
                FeedLoadState.Error("Unable to load YouTube Music feed. Check your internet connection and tap Retry.")
            }
        }
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val resp = itx.getSearchSuggestions(YouTubeClient.WEB_REMIX, input = query)
            InnerTubeJsonParser.parseSearchSuggestions(resp.bodyAsText())
        }.getOrDefault(emptyList())
    }

    suspend fun search(query: String, filter: SearchFilter): SearchPayload = withContext(Dispatchers.IO) {
        val likedIds = dao.observeLikedIds().first().toSet()
        return@withContext try {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val resp = runCatching {
                itx.search(
                    client = YouTubeClient.WEB_REMIX,
                    query = query,
                    params = filter.params
                )
            }.getOrNull()

            var (tracks, cards) = if (resp != null) {
                InnerTubeJsonParser.parseSearchResults(resp.bodyAsText(), likedIds)
            } else {
                emptyList<MetroTrack>() to emptyList()
            }

            if (tracks.isEmpty() && cards.isEmpty() && filter.params != null) {
                val unfilteredResp = itx.search(
                    client = YouTubeClient.WEB_REMIX,
                    query = query,
                    params = null
                )
                val (allTracks, allCards) = InnerTubeJsonParser.parseSearchResults(unfilteredResp.bodyAsText(), likedIds)
                when (filter) {
                    SearchFilter.SONGS -> {
                        tracks = allTracks
                        cards = emptyList()
                    }
                    SearchFilter.ALBUMS -> {
                        tracks = emptyList()
                        cards = allCards.filter { it.browseId?.startsWith("MPRE") == true || it.badgeText == "Album" }
                    }
                    SearchFilter.ARTISTS -> {
                        tracks = emptyList()
                        cards = allCards.filter { it.isRoundAvatar || it.browseId?.startsWith("UC") == true }
                    }
                    SearchFilter.PLAYLISTS -> {
                        tracks = emptyList()
                        cards = allCards.filter { it.browseId?.startsWith("VL") == true || it.badgeText == "Playlist" }
                    }
                    SearchFilter.PODCASTS -> {
                        tracks = allTracks.filter { it.isPodcast }.ifEmpty { allTracks.take(6) }
                        cards = allCards.filter { it.isPodcast }
                    }
                    SearchFilter.ALL -> {
                        tracks = allTracks
                        cards = allCards
                    }
                }
            }

            if (tracks.isEmpty() && cards.isEmpty()) {
                SearchPayload(
                    tracks = emptyList(),
                    cards = emptyList(),
                    isFromLiveApi = true,
                    notice = "No results found on YouTube Music for \"$query\""
                )
            } else {
                SearchPayload(tracks = tracks, cards = cards, isFromLiveApi = true)
            }
        } catch (_: Exception) {
            val q = query.lowercase()
            val offlineTracks = (
                dao.observeDownloadedTracks().first().map { it.toDomain(it.id in likedIds) } +
                    dao.observeLikedTracks().first().map { it.toDomain() } +
                    dao.observeHistory().first().map { it.toDomain(it.id in likedIds) }
                )
                .distinctBy { it.id }
                .filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }

            val offlineCards = dao.observeSavedCollections().first().map { it.toDomain() }
                .filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) }

            SearchPayload(
                tracks = offlineTracks,
                cards = offlineCards,
                isFromLiveApi = false,
                notice = if (offlineTracks.isEmpty() && offlineCards.isEmpty()) {
                    "Search unavailable offline — connect to internet and tap Retry."
                } else {
                    "Offline mode — showing matches from your local library."
                }
            )
        }
    }

    suspend fun loadMoodsAndGenres(): List<MoodGenreTile> = withContext(Dispatchers.IO) {
        if (moodsCache.isNotEmpty()) return@withContext moodsCache.toList()
        val live = runCatching {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_moods_and_genres")
            InnerTubeJsonParser.parseMoodsAndGenres(resp.bodyAsText())
        }.getOrDefault(emptyList())

        if (live.isNotEmpty()) {
            moodsCache.clear()
            moodsCache.addAll(live)
        }
        live
    }

    suspend fun loadLibrary(filter: LibraryFilter): LibraryPayload = withContext(Dispatchers.IO) {
        val localLiked = dao.observeLikedTracks().first().map { it.toDomain() }
        val likedIdSet = localLiked.map { it.id }.toSet()
        val downloaded = dao.observeDownloadedTracks().first().map { it.toDomain(isLiked = it.id in likedIdSet) }
        val topPlayed = dao.observeTopPlayed().first().map { it.toDomain(isLiked = it.id in likedIdSet) }
        val recentPlayed = dao.observeHistory().first().map { it.toDomain(isLiked = it.id in likedIdSet) }
        val localCollections = dao.observeSavedCollections().first().map { it.toDomain() }
        val localPlaylists = localCollections.filter { it.badgeText == "Playlist" }
        val localAlbums = localCollections.filter { it.badgeText == "Album" }
        val localArtists = localCollections.filter { it.badgeText == "Artist" }
        val localPodcasts = (recentPlayed + localLiked)
            .filter { it.isPodcast }
            .distinctBy { it.id }

        val itx = clientManager.getInnerTube()
        val isSignedIn = itx.hasSapCookieAuth()

        if (!isSignedIn) {
            return@withContext LibraryPayload(
                likedTracks = localLiked,
                downloadedTracks = downloaded,
                topTracks = topPlayed,
                cachedTracks = recentPlayed,
                uploadedTracks = emptyList(),
                podcastTracks = localPodcasts,
                playlists = localPlaylists,
                albums = localAlbums,
                artists = localArtists,
                isSyncedAccount = false
            )
        }

        return@withContext try {
            val likedDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_liked_videos")
                    InnerTubeJsonParser.parseCollectionBrowse(
                        rawJson = resp.bodyAsText(),
                        collectionId = "LM",
                        fallbackTitle = "Liked Songs",
                        fallbackSubtitle = "YouTube Music",
                        fallbackArt = null,
                        likedIds = likedIdSet
                    ).tracks
                }.getOrNull()
            }
            val playlistsDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_liked_playlists")
                    extractCardsFromBrowse(resp.bodyAsText(), likedIdSet)
                }.getOrNull()
            }
            val albumsDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_liked_albums")
                    extractCardsFromBrowse(resp.bodyAsText(), likedIdSet)
                }.getOrNull()
            }
            val artistsDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_library_corpus_track_artists")
                    extractCardsFromBrowse(resp.bodyAsText(), likedIdSet)
                        .map { it.copy(isRoundAvatar = true, badgeText = "Artist") }
                }.getOrNull()
            }
            val historyDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_history")
                    InnerTubeJsonParser.parseCollectionBrowse(
                        rawJson = resp.bodyAsText(),
                        collectionId = "FEmusic_history",
                        fallbackTitle = "History",
                        fallbackSubtitle = "YouTube Music",
                        fallbackArt = null,
                        likedIds = likedIdSet
                    ).tracks
                }.getOrNull()
            }
            val uploadedDeferred = async {
                runCatching {
                    val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_library_privately_owned_tracks")
                    InnerTubeJsonParser.parseCollectionBrowse(
                        rawJson = resp.bodyAsText(),
                        collectionId = "FEmusic_library_privately_owned_tracks",
                        fallbackTitle = "Uploaded",
                        fallbackSubtitle = "Your uploaded songs",
                        fallbackArt = null,
                        likedIds = likedIdSet
                    ).tracks
                }.getOrNull()
            }

            val remoteLiked = likedDeferred.await().orEmpty()
            val remotePlaylists = playlistsDeferred.await().orEmpty()
            val remoteAlbums = albumsDeferred.await().orEmpty()
            val remoteArtists = artistsDeferred.await().orEmpty()
            val remoteHistory = historyDeferred.await().orEmpty()
            val remoteUploaded = uploadedDeferred.await().orEmpty()

            val mergedLiked = (remoteLiked.map { it.copy(isLiked = true) } + localLiked)
                .distinctBy { it.id }
            val mergedRecent = (recentPlayed + remoteHistory).distinctBy { it.id }
            val mergedPodcasts = (mergedRecent + mergedLiked).filter { it.isPodcast }.distinctBy { it.id }

            LibraryPayload(
                likedTracks = mergedLiked,
                downloadedTracks = downloaded,
                topTracks = topPlayed,
                cachedTracks = mergedRecent,
                uploadedTracks = remoteUploaded,
                podcastTracks = mergedPodcasts,
                playlists = (remotePlaylists + localPlaylists).distinctBy { it.playlistId ?: it.browseId ?: it.id },
                albums = (remoteAlbums + localAlbums).distinctBy { it.browseId ?: it.id },
                artists = (remoteArtists + localArtists).distinctBy { it.browseId ?: it.id },
                isSyncedAccount = true
            )
        } catch (_: Exception) {
            LibraryPayload(
                likedTracks = localLiked,
                downloadedTracks = downloaded,
                topTracks = topPlayed,
                cachedTracks = recentPlayed,
                uploadedTracks = emptyList(),
                podcastTracks = localPodcasts,
                playlists = localPlaylists,
                albums = localAlbums,
                artists = localArtists,
                isSyncedAccount = true,
                notice = "Sync paused — showing local library. Tap Retry to refresh."
            )
        }
    }

    private fun extractCardsFromBrowse(rawJson: String, likedIds: Set<String>): List<MetroCardItem> {
        val homeParsed = InnerTubeJsonParser.parseHomeBrowse(rawJson, likedIds)
        val fromHome = homeParsed.shelves.flatMap { shelf ->
            shelf.items.mapNotNull { (it as? MetroShelfItem.CardItem)?.card }
        }
        val fromCol = InnerTubeJsonParser.parseCollectionBrowse(
            rawJson = rawJson,
            collectionId = "browse",
            fallbackTitle = "",
            fallbackSubtitle = "",
            fallbackArt = null,
            likedIds = likedIds
        ).subCollections
        return (fromHome + fromCol).distinctBy { it.id }
    }

    suspend fun loadSmartCollectionDetail(kind: SmartLibraryKind): BrowseCollectionDetail = withContext(Dispatchers.IO) {
        val likedTracks = dao.observeLikedTracks().first().map { it.toDomain() }
        val likedIdSet = likedTracks.map { it.id }.toSet()
        val downloadedTracks = dao.observeDownloadedTracks().first().map { it.toDomain(isLiked = it.id in likedIdSet) }
        val historyTracks = dao.observeHistory().first().map { it.toDomain(isLiked = it.id in likedIdSet) }
        val topPlayed = dao.observeTopPlayed().first().map { it.toDomain(isLiked = it.id in likedIdSet) }

        when (kind) {
            SmartLibraryKind.LIKED -> BrowseCollectionDetail(
                id = "smart_liked",
                title = "Liked",
                subtitle = "${likedTracks.size} favorite songs",
                description = "Songs you've liked across Metroplay & YouTube Music.",
                artworkUrl = likedTracks.firstOrNull()?.artworkUrl,
                tracks = likedTracks
            )
            SmartLibraryKind.DOWNLOADED -> BrowseCollectionDetail(
                id = "smart_downloaded",
                title = "Downloaded",
                subtitle = "${downloadedTracks.size} offline songs",
                description = "Audio saved on your device for instant offline playback.",
                artworkUrl = downloadedTracks.firstOrNull()?.artworkUrl,
                tracks = downloadedTracks
            )
            SmartLibraryKind.TOP_100 -> BrowseCollectionDetail(
                id = "smart_top_100",
                title = "My top 100",
                subtitle = "${topPlayed.size} most played songs",
                description = "Ranked by your actual listening counts on this device.",
                artworkUrl = topPlayed.firstOrNull()?.artworkUrl,
                tracks = topPlayed
            )
            SmartLibraryKind.CACHED -> BrowseCollectionDetail(
                id = "smart_cached",
                title = "History & Recent",
                subtitle = "${historyTracks.size} recently played songs",
                description = "Tracks you played recently.",
                artworkUrl = historyTracks.firstOrNull()?.artworkUrl,
                tracks = historyTracks
            )
            SmartLibraryKind.UPLOADED -> {
                val itx = clientManager.getInnerTube()
                if (!itx.hasSapCookieAuth()) {
                    BrowseCollectionDetail(
                        id = "smart_uploaded",
                        title = "Uploaded",
                        subtitle = "Sign in with Google to view your uploads",
                        description = "Connect your YouTube Music account to access privately uploaded tracks.",
                        errorMessage = "Sign in with Google in Account settings to sync your uploaded YouTube Music tracks.",
                        tracks = emptyList()
                    )
                } else {
                    val uploadedResult = runCatching {
                        val resp = itx.browse(
                            YouTubeClient.WEB_REMIX,
                            browseId = "FEmusic_library_privately_owned_tracks"
                        )
                        InnerTubeJsonParser.parseCollectionBrowse(
                            rawJson = resp.bodyAsText(),
                            collectionId = "FEmusic_library_privately_owned_tracks",
                            fallbackTitle = "Uploaded",
                            fallbackSubtitle = "Your uploaded songs",
                            fallbackArt = null,
                            likedIds = likedIdSet
                        )
                    }
                    uploadedResult.getOrElse {
                        BrowseCollectionDetail(
                            id = "smart_uploaded",
                            title = "Uploaded",
                            subtitle = "Your uploaded songs",
                            errorMessage = "Could not load uploaded songs right now. Check your connection.",
                            tracks = emptyList()
                        )
                    }
                }
            }
        }
    }

    suspend fun loadLiveFeed(): FeedLoadState<List<MetroShelf>> = withContext(Dispatchers.IO) {
        val likedIds = dao.observeLikedIds().first().toSet()
        return@withContext try {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val resp = itx.search(
                client = YouTubeClient.WEB_REMIX,
                query = "lofi chill live radio 24/7"
            )
            val (tracks, cards) = InnerTubeJsonParser.parseSearchResults(resp.bodyAsText(), likedIds)
            val liveTracks = tracks.filter { it.isLive || it.durationSec == 0 }.ifEmpty { tracks.take(8) }
            val shelves = mutableListOf<MetroShelf>()
            if (liveTracks.isNotEmpty()) {
                shelves.add(
                    MetroShelf(
                        id = "live_streams_now",
                        title = "Live Broadcasts & 24/7 Radio",
                        subtitle = "Active YouTube Music streams",
                        kind = ShelfKind.LIVE,
                        items = liveTracks.map { MetroShelfItem.TrackItem(it.copy(isLive = true, badgeText = "LIVE")) }
                    )
                )
            }
            if (cards.isNotEmpty()) {
                shelves.add(
                    MetroShelf(
                        id = "live_mix_queues",
                        title = "Continuous Radio Mixes",
                        subtitle = "Endless radio stations",
                        kind = ShelfKind.MIXES,
                        items = cards.take(8).map { MetroShelfItem.CardItem(it) }
                    )
                )
            }
            if (shelves.isEmpty()) {
                FeedLoadState.Error("No active live radio streams returned. Tap Retry to refresh.")
            } else {
                FeedLoadState.Ready(shelves, isFromLiveApi = true)
            }
        } catch (_: Exception) {
            FeedLoadState.Error("Unable to load live radio streams. Check your connection and tap Retry.")
        }
    }

    suspend fun loadCollectionDetail(
        browseId: String,
        params: String? = null,
        fallbackTitle: String,
        fallbackSubtitle: String,
        fallbackArt: String?
    ): BrowseCollectionDetail = withContext(Dispatchers.IO) {
        val likedIds = dao.observeLikedIds().first().toSet()
        val localTracks = dao.getPlaylistTracks(browseId).map { it.toDomain(isLiked = it.videoId in likedIds) }
        val isLocalOnly = browseId.startsWith("local_pl_")
        val isSavedPlaylist = dao.observeSavedCollections().first().any {
            (it.id == browseId || it.browseId == browseId) && it.kind == "PLAYLIST"
        }

        if (isLocalOnly) {
            return@withContext BrowseCollectionDetail(
                id = browseId,
                title = fallbackTitle,
                subtitle = "${localTracks.size} songs • Local playlist",
                artworkUrl = localTracks.firstOrNull()?.artworkUrl ?: fallbackArt,
                isOwnedPlaylist = true,
                tracks = localTracks
            )
        }

        return@withContext try {
            clientManager.ensureVisitorData()
            val itx = clientManager.getInnerTube()
            val resp = itx.browse(
                client = YouTubeClient.WEB_REMIX,
                browseId = browseId,
                params = params
            )
            val parsed = InnerTubeJsonParser.parseCollectionBrowse(
                rawJson = resp.bodyAsText(),
                collectionId = browseId,
                fallbackTitle = fallbackTitle,
                fallbackSubtitle = fallbackSubtitle,
                fallbackArt = fallbackArt,
                likedIds = likedIds
            )
            val mergedTracks = (parsed.tracks + localTracks).distinctBy { it.id }
            parsed.copy(
                isOwnedPlaylist = isSavedPlaylist,
                tracks = mergedTracks
            )
        } catch (_: Exception) {
            BrowseCollectionDetail(
                id = browseId,
                title = fallbackTitle,
                subtitle = fallbackSubtitle,
                artworkUrl = localTracks.firstOrNull()?.artworkUrl ?: fallbackArt,
                isOwnedPlaylist = isSavedPlaylist,
                errorMessage = if (localTracks.isEmpty()) {
                    "Couldn't load this collection. Check your connection and try again."
                } else null,
                tracks = localTracks
            )
        }
    }

    suspend fun loadUpNextRadio(
        videoId: String,
        playlistId: String? = null
    ): Pair<List<MetroTrack>, String?> = withContext(Dispatchers.IO) {
        val likedIds = dao.observeLikedIds().first().toSet()
        return@withContext runCatching {
            val itx = clientManager.getInnerTube()
            val targetPlaylist = playlistId ?: "RDAMVM$videoId"
            val resp = itx.next(
                client = YouTubeClient.WEB_REMIX,
                videoId = videoId,
                playlistId = targetPlaylist
            )
            val parsed = InnerTubeJsonParser.parseNextResponse(resp.bodyAsText(), likedIds)
            parsed.queue to parsed.lyricsBrowseId
        }.getOrDefault(emptyList<MetroTrack>() to null)
    }

    suspend fun loadLyrics(track: MetroTrack, lyricsBrowseId: String?): LyricsState = withContext(Dispatchers.IO) {
        return@withContext try {
            val itx = clientManager.getInnerTube()
            val browseId = lyricsBrowseId ?: loadUpNextRadio(track.id, track.watchPlaylistId).second
            if (!browseId.isNullOrBlank()) {
                val resp = itx.browse(YouTubeClient.WEB_REMIX, browseId = browseId)
                val state = InnerTubeJsonParser.parseLyricsBrowse(resp.bodyAsText())
                if (state !is LyricsState.Unavailable) return@withContext state
            }

            val cues: List<TranscriptCue> = runCatching {
                itx.transcriptCues(YouTubeClient.WEB_REMIX, track.id)
            }.getOrDefault(emptyList())

            if (cues.isNotEmpty()) {
                val lines = cues.map { cue ->
                    LyricLine(
                        startMs = cue.startMs,
                        endMs = cue.startMs + cue.durationMs.coerceAtLeast(2500L),
                        text = cue.text.trim()
                    )
                }
                LyricsState.Synced(lines = lines, source = "Transcript Cues")
            } else {
                LyricsState.Unavailable("No lyrics or timed transcript available for \"${track.title}\"")
            }
        } catch (_: Exception) {
            LyricsState.Unavailable("Lyrics couldn't be loaded right now")
        }
    }

    suspend fun resolveAudioStream(
        track: MetroTrack,
        excludedClients: Set<String> = emptySet()
    ): StreamResolutionResult = withContext(Dispatchers.IO) {
        // 1. Check downloaded offline audio first so downloaded songs work offline instantaneously
        val localFile = downloadManager.getLocalAudioFile(track.id)
        if (localFile != null) {
            val mime = dao.getDownloadedTrack(track.id)?.mimeType ?: "audio/mp4"
            return@withContext StreamResolutionResult.LocalFile(file = localFile, mimeType = mime)
        }

        // 2. Otherwise extract live stream via InnerTubeX
        try {
            clientManager.ensureVisitorData()
            val extracted = clientManager.extractStream(
                videoId = track.id,
                isLive = track.isLive,
                excludedClients = excludedClients
            ) ?: return@withContext StreamResolutionResult.Failure(
                message = "No playable audio format returned for this track.",
                isRecoverable = true
            )
            val hasPlayableUrl = extracted.audioUrl.isNotBlank()
            val hasSabr = extracted.sabrBootstrap != null
            if (!hasPlayableUrl && !hasSabr) {
                StreamResolutionResult.Failure(
                    message = "No playable audio format returned for this track.",
                    isRecoverable = true
                )
            } else {
                StreamResolutionResult.Success(extracted)
            }
        } catch (e: StreamResolveException) {
            val rawDetail = e.message.orEmpty()
            val isBotOrLogin = e.reason == StreamResolveException.Reason.AGE_RESTRICTED ||
                rawDetail.contains("sign in", ignoreCase = true) ||
                rawDetail.contains("not a bot", ignoreCase = true) ||
                rawDetail.contains("LOGIN_REQUIRED", ignoreCase = true)

            val msg = when {
                isBotOrLogin -> "YouTube Music requires Google Sign-In to verify playback for this stream."
                e.reason == StreamResolveException.Reason.UNAVAILABLE -> "This track is unavailable in your region."
                e.reason == StreamResolveException.Reason.EXPLICIT_UNSUPPORTED -> "Playback format not supported — try another track."
                e.reason == StreamResolveException.Reason.NO_PLAYABLE_STREAM -> "No playable audio available for this track."
                e.reason == StreamResolveException.Reason.NETWORK -> "Connection issue while loading track. Tap Retry."
                else -> "Couldn't play this track. Tap Retry or skip."
            }
            StreamResolutionResult.Failure(
                message = msg,
                isRecoverable = e.reason == StreamResolveException.Reason.NETWORK || isBotOrLogin,
                requiresSignIn = isBotOrLogin
            )
        } catch (_: InnerTubeHttpException) {
            StreamResolutionResult.Failure(
                message = "Unable to load track right now. Tap Retry.",
                isRecoverable = true
            )
        } catch (_: Exception) {
            StreamResolutionResult.Failure(
                message = "Playback unavailable right now. Tap Retry.",
                isRecoverable = true
            )
        }
    }

    suspend fun downloadTrack(track: MetroTrack): Result<Unit> = withContext(Dispatchers.IO) {
        downloadManager.downloadTrack(track).map { }
    }

    suspend fun removeDownload(trackId: String) = withContext(Dispatchers.IO) {
        downloadManager.removeDownload(trackId)
    }

    suspend fun recordPlaybackHistory(track: MetroTrack) = withContext(Dispatchers.IO) {
        val currentCount = dao.getPlayCount(track.id) ?: 0
        dao.insertHistory(track.toHistoryEntity(playCount = currentCount + 1))
    }

    suspend fun clearPlaybackHistory() = withContext(Dispatchers.IO) {
        dao.clearHistory()
    }

    suspend fun recordRecentSearchTrack(track: MetroTrack) = withContext(Dispatchers.IO) {
        dao.insertRecentSearchTrack(track.toRecentSearchEntity())
    }

    suspend fun clearRecentSearchTracks() = withContext(Dispatchers.IO) {
        dao.clearRecentSearchTracks()
    }

    suspend fun toggleLike(track: MetroTrack): Boolean = withContext(Dispatchers.IO) {
        val currentlyLiked = dao.isLiked(track.id)
        val nextLiked = !currentlyLiked
        if (nextLiked) {
            dao.insertLiked(track.toLikedEntity())
        } else {
            dao.deleteLiked(track.id)
        }

        val itx = clientManager.getInnerTube()
        if (itx.hasSapCookieAuth()) {
            runCatching {
                if (nextLiked) itx.likeVideo(YouTubeClient.WEB_REMIX, track.id)
                else itx.unlikeVideo(YouTubeClient.WEB_REMIX, track.id)
            }
        }
        nextLiked
    }

    suspend fun saveCollection(card: MetroCardItem, kind: String) = withContext(Dispatchers.IO) {
        dao.insertCollection(
            SavedCollectionEntity(
                id = card.id,
                title = card.title,
                subtitle = card.subtitle,
                artworkUrl = card.artworkUrl,
                browseId = card.browseId,
                playlistId = card.playlistId,
                kind = kind,
                savedAtMs = System.currentTimeMillis()
            )
        )
        val itx = clientManager.getInnerTube()
        if (itx.hasSapCookieAuth()) {
            runCatching {
                when (kind) {
                    "ARTIST" -> itx.subscribeChannel(YouTubeClient.WEB_REMIX, card.browseId ?: card.id)
                    "PLAYLIST", "ALBUM" -> {
                        val plId = (card.playlistId ?: card.browseId ?: card.id).removePrefix("VL")
                        itx.likePlaylist(YouTubeClient.WEB_REMIX, plId)
                    }
                }
            }
        }
    }

    suspend fun createPlaylist(title: String): Result<MetroCardItem> = withContext(Dispatchers.IO) {
        val clean = title.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        }
        val itx = clientManager.getInnerTube()
        var remotePlaylistId: String? = null
        if (itx.hasSapCookieAuth()) {
            remotePlaylistId = runCatching {
                val resp = itx.createPlaylist(YouTubeClient.WEB_REMIX, title = clean)
                InnerTubeJsonParser.parseCreatedPlaylistId(resp.bodyAsText())
            }.getOrNull()
        }

        val browseId = remotePlaylistId?.let { if (it.startsWith("VL")) it else "VL$it" }
            ?: "local_pl_${System.currentTimeMillis()}"
        val subtitle = if (remotePlaylistId != null) "Playlist • YouTube Music" else "Playlist • On this device"

        val entity = SavedCollectionEntity(
            id = browseId,
            title = clean,
            subtitle = subtitle,
            artworkUrl = null,
            browseId = browseId,
            playlistId = remotePlaylistId,
            kind = "PLAYLIST",
            savedAtMs = System.currentTimeMillis()
        )
        dao.insertCollection(entity)
        Result.success(entity.toDomain())
    }

    suspend fun addTrackToPlaylist(playlist: MetroCardItem, track: MetroTrack): Result<Unit> = withContext(Dispatchers.IO) {
        val collectionId = playlist.browseId ?: playlist.id
        dao.insertPlaylistTrack(track.toPlaylistEntity(collectionId))

        // Update artwork on playlist if it currently has none
        if (playlist.artworkUrl == null && track.artworkUrl != null) {
            dao.insertCollection(
                SavedCollectionEntity(
                    id = playlist.id,
                    title = playlist.title,
                    subtitle = playlist.subtitle,
                    artworkUrl = track.artworkUrl,
                    browseId = playlist.browseId,
                    playlistId = playlist.playlistId,
                    kind = "PLAYLIST",
                    savedAtMs = System.currentTimeMillis()
                )
            )
        }

        val itx = clientManager.getInnerTube()
        val remotePlaylistId = playlist.playlistId
            ?: playlist.browseId?.takeUnless { it.startsWith("local_pl_") }?.removePrefix("VL")
        if (itx.hasSapCookieAuth() && !remotePlaylistId.isNullOrBlank()) {
            runCatching {
                itx.addToPlaylist(YouTubeClient.WEB_REMIX, playlistId = remotePlaylistId, videoId = track.id)
            }
        }
        Result.success(Unit)
    }

    suspend fun removeTrackFromPlaylist(collectionId: String, track: MetroTrack) = withContext(Dispatchers.IO) {
        dao.deletePlaylistTrack(collectionId, track.id)
        val itx = clientManager.getInnerTube()
        val remotePlaylistId = collectionId.takeUnless { it.startsWith("local_pl_") }?.removePrefix("VL")
        val setVideoId = track.setVideoId
        if (itx.hasSapCookieAuth() && !remotePlaylistId.isNullOrBlank() && !setVideoId.isNullOrBlank()) {
            runCatching {
                itx.removePlaylistSong(
                    client = YouTubeClient.WEB_REMIX,
                    playlistId = remotePlaylistId,
                    videoId = track.id,
                    setVideoId = setVideoId
                )
            }
        }
    }

    suspend fun deletePlaylist(collectionId: String) = withContext(Dispatchers.IO) {
        dao.deleteAllPlaylistTracks(collectionId)
        dao.deleteCollection(collectionId)
        val itx = clientManager.getInnerTube()
        val remotePlaylistId = collectionId.takeUnless { it.startsWith("local_pl_") }?.removePrefix("VL")
        if (itx.hasSapCookieAuth() && !remotePlaylistId.isNullOrBlank()) {
            runCatching {
                itx.deletePlaylist(YouTubeClient.WEB_REMIX, playlistId = remotePlaylistId)
            }
        }
    }

    suspend fun connectAuthenticatedSession(
        rawCookie: String,
        displayNameOverride: String = "",
        visitorDataOverride: String? = null,
        dataSyncIdOverride: String? = null,
        authUserOverride: String? = null
    ): Result<AccountSession> = withContext(Dispatchers.IO) {
        val trimmed = rawCookie.trim()
        val hasSapisid = trimmed.contains("SAPISID", ignoreCase = true) ||
            trimmed.contains("__Secure-3PAPISID", ignoreCase = true)
        if (!hasSapisid) {
            return@withContext Result.failure(
                IllegalArgumentException("Sign-in cookie must contain a valid Google SAPISID token.")
            )
        }

        val existing = sessionStore.getCredentials()
        val candidateCreds = StoredSessionCredentials(
            cookie = trimmed,
            visitorData = visitorDataOverride?.takeIf { it.isNotBlank() } ?: existing.visitorData,
            dataSyncId = dataSyncIdOverride?.takeIf { it.isNotBlank() } ?: existing.dataSyncId,
            authUser = authUserOverride?.takeIf { it.isNotBlank() } ?: existing.authUser ?: "0",
            accountName = displayNameOverride.ifBlank { "YouTube Music User" },
            accountHandle = "@youtube.music"
        )
        clientManager.applySession(candidateCreds)

        val verified = runCatching {
            val itx = clientManager.getInnerTube()
            val resp = itx.accountMenu(YouTubeClient.WEB_REMIX)
            InnerTubeJsonParser.parseAccountMenu(resp.bodyAsText())
        }.getOrNull() ?: runCatching {
            val itx = clientManager.getInnerTube()
            val resp = itx.accountsList(YouTubeClient.WEB_REMIX)
            InnerTubeJsonParser.parseAccountsList(resp.bodyAsText())
        }.getOrNull()

        val finalCreds = candidateCreds.copy(
            accountName = verified?.accountName ?: candidateCreds.accountName,
            accountHandle = verified?.accountHandle ?: candidateCreds.accountHandle,
            avatarUrl = verified?.avatarUrl
        )
        sessionStore.saveCredentials(finalCreds)
        homeCache.clear()

        Result.success(
            AccountSession(
                isSignedIn = true,
                accountName = finalCreds.accountName,
                accountHandle = finalCreds.accountHandle,
                avatarUrl = finalCreds.avatarUrl,
                hasSapisid = true,
                visitorDataPresent = !finalCreds.visitorData.isNullOrBlank()
            )
        )
    }

    suspend fun signOutSession() = withContext(Dispatchers.IO) {
        sessionStore.clearAuthSession()
        val creds = sessionStore.getCredentials()
        clientManager.applySession(creds)
        homeCache.clear()
        withContext(Dispatchers.Main) {
            runCatching {
                CookieManager.getInstance().apply {
                    removeAllCookies(null)
                    flush()
                }
            }
        }
    }

    private fun filterHomeShelves(shelves: List<MetroShelf>, filter: HomeFilter): List<MetroShelf> {
        return when (filter) {
            HomeFilter.ALL -> shelves
            HomeFilter.MUSIC -> shelves.filter { it.kind != ShelfKind.PODCASTS && it.kind != ShelfKind.LIVE }
            HomeFilter.PODCASTS -> shelves.filter { it.kind == ShelfKind.PODCASTS }
            HomeFilter.LIVE_RADIO -> shelves.filter { it.kind == ShelfKind.LIVE }
        }
    }
}

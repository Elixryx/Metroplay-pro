package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class MetroTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationSec: Int = 0,
    val durationText: String = "",
    val artworkUrl: String? = null,
    val isLive: Boolean = false,
    val isPodcast: Boolean = false,
    val isExplicit: Boolean = false,
    val isAvailable: Boolean = true,
    val isLiked: Boolean = false,
    val watchPlaylistId: String? = null,
    val watchParams: String? = null,
    val badgeText: String? = null,
    val setVideoId: String? = null
)

@Serializable
data class MetroCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String? = null,
    val browseId: String? = null,
    val playlistId: String? = null,
    val videoId: String? = null,
    val params: String? = null,
    val isLive: Boolean = false,
    val isPodcast: Boolean = false,
    val isRoundAvatar: Boolean = false,
    val badgeText: String? = null
)

sealed class MetroShelfItem {
    data class TrackItem(val track: MetroTrack) : MetroShelfItem()
    data class CardItem(val card: MetroCardItem) : MetroShelfItem()
}

enum class ShelfKind {
    QUICK_PICKS,
    CAROUSEL,
    MIXES,
    PODCASTS,
    LIVE
}

data class MetroShelf(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val kind: ShelfKind,
    val items: List<MetroShelfItem>
)

data class HomeChip(
    val label: String,
    val filter: HomeFilter,
    val params: String? = null
)

enum class HomeFilter(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    PODCASTS("Podcasts"),
    LIVE_RADIO("Live Radio")
}

enum class SearchFilter(val label: String, val params: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"),
    ALBUMS("Albums", "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D"),
    ARTISTS("Artists", "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"),
    PLAYLISTS("Playlists", "EgWKAQIoAWoKEAMQBBAJEAoQBQ%3D%3D"),
    PODCASTS("Podcasts", "EgWKAQJQAWoKEAMQBBAJEAoQBQ%3D%3D")
}

enum class LibraryFilter(val label: String) {
    TRACKS("Tracks"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PODCASTS("Podcasts")
}

enum class LibrarySortOrder(val label: String) {
    DATE_ADDED("Date added"),
    TITLE_AZ("Name"),
    ARTIST_AZ("Artist")
}

enum class LibraryViewMode {
    GRID,
    LIST
}

enum class SmartLibraryKind {
    LIKED,
    DOWNLOADED,
    TOP_100,
    CACHED,
    UPLOADED
}

data class WrappedSummary(
    val year: Int = 2026,
    val totalPlays: Int = 0,
    val likedCount: Int = 0,
    val savedCount: Int = 0,
    val topArtist: String = "Various Artists",
    val topTracks: List<MetroTrack> = emptyList()
)

data class MoodGenreTile(
    val id: String,
    val title: String,
    val browseId: String,
    val params: String?,
    val accentHex: Long
)

data class SearchResultGroup(
    val title: String,
    val tracks: List<MetroTrack> = emptyList(),
    val cards: List<MetroCardItem> = emptyList()
)

data class BrowseCollectionDetail(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String? = null,
    val artworkUrl: String? = null,
    val isLive: Boolean = false,
    val isOwnedPlaylist: Boolean = false,
    val errorMessage: String? = null,
    val tracks: List<MetroTrack> = emptyList(),
    val subCollections: List<MetroCardItem> = emptyList()
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

sealed class LyricsState {
    data object Idle : LyricsState()
    data object Loading : LyricsState()
    data class Synced(val lines: List<LyricLine>, val source: String = "YouTube Music") : LyricsState()
    data class Plain(val text: String, val source: String = "YouTube Music") : LyricsState()
    data class Unavailable(val message: String) : LyricsState()
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60)
}

data class PlaybackError(
    val trackId: String,
    val trackTitle: String,
    val message: String,
    val isRecoverable: Boolean = true,
    val requiresSignIn: Boolean = false
)

data class PlaybackUiState(
    val currentTrack: MetroTrack? = null,
    val queue: List<MetroTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val streamQualityLabel: String? = null,
    val error: PlaybackError? = null
)

data class AccountSession(
    val isSignedIn: Boolean = false,
    val accountName: String = "Guest",
    val accountHandle: String = "Not signed in",
    val avatarUrl: String? = null,
    val hasSapisid: Boolean = false,
    val visitorDataPresent: Boolean = false
)

sealed class FeedLoadState<out T> {
    data object Loading : FeedLoadState<Nothing>()
    data class Ready<T>(
        val data: T,
        val isFromLiveApi: Boolean = true,
        val notice: String? = null
    ) : FeedLoadState<T>()
    data class Error(val message: String) : FeedLoadState<Nothing>()
}

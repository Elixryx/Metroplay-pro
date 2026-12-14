package com.example

import com.example.data.innertube.InnerTubeJsonParser
import com.example.data.local.DownloadedTrackEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SavedCollectionEntity
import com.example.data.local.toDomain
import com.example.data.local.toHistoryEntity
import com.example.data.local.toLikedEntity
import com.example.data.local.toPlaylistEntity
import com.example.data.local.toRecentSearchEntity
import com.example.data.security.StoredSessionCredentials
import com.example.domain.model.AccountSession
import com.example.domain.model.LibraryFilter
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackError
import com.example.domain.model.SleepTimerOption
import com.example.domain.model.SmartLibraryKind
import com.example.domain.model.WrappedSummary
import com.example.ui.screens.sortCards
import com.example.ui.screens.sortTracks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroplayFeaturesTest {

    @Test
    fun accountSessionAndCredentials_defaultToGuestAndSupportSapisidVariants() {
        val defaultSession = AccountSession()
        assertFalse(defaultSession.isSignedIn)
        assertEquals("Guest", defaultSession.accountName)
        assertEquals("Not signed in", defaultSession.accountHandle)

        val defaultCreds = StoredSessionCredentials()
        assertFalse(defaultCreds.isSignedIn)

        val legacyCookieCreds = StoredSessionCredentials(cookie = "SID=abc; SAPISID=xyz; HSID=123")
        assertTrue(legacyCookieCreds.isSignedIn)

        val secureCookieCreds = StoredSessionCredentials(cookie = "__Secure-3PAPISID=token123; SID=abc")
        assertTrue(secureCookieCreds.isSignedIn)
    }

    @Test
    fun innerTubeParsers_extractCreatedPlaylistIdAndAccountsList() {
        val playlistJson = """{"status":"STATUS_SUCCEEDED","playlistId":"PLRealCreated12345"}"""
        assertEquals("PLRealCreated12345", InnerTubeJsonParser.parseCreatedPlaylistId(playlistJson))

        val accountsJson = """
            {
              "actions": [{
                "getMultiPageMenuAction": {
                  "menu": {
                    "multiPageMenuRenderer": {
                      "sections": [{
                        "multiPageMenuSectionRenderer": {
                          "items": [{
                            "accountItemRenderer": {
                              "accountName": { "runs": [{ "text": "Alex Rivera" }] },
                              "accountByline": { "simpleText": "@alex.music" },
                              "accountPhoto": { "thumbnails": [{ "url": "https://lh3.googleusercontent.com/a/photo=s96-c" }] }
                            }
                          }]
                        }
                      }]
                    }
                  }
                }
              }]
            }
        """.trimIndent()

        val parsed = InnerTubeJsonParser.parseAccountsList(accountsJson)
        assertTrue(parsed != null)
        assertEquals("Alex Rivera", parsed?.accountName)
        assertEquals("@alex.music", parsed?.accountHandle)
        assertTrue(parsed?.isSignedIn == true)
    }

    @Test
    fun sleepTimerAndPlaybackError_coverRealStates() {
        assertEquals(listOf(null, 15, 30, 45, 60), SleepTimerOption.entries.map { it.minutes })
        val wrapped = WrappedSummary()
        assertEquals(0, wrapped.totalPlays)
        assertTrue(wrapped.topTracks.isEmpty())

        val authErr = PlaybackError(
            trackId = "vid1",
            trackTitle = "Track",
            message = "Sign in required",
            requiresSignIn = true
        )
        assertTrue(authErr.requiresSignIn)
    }

    @Test
    fun librarySorting_sortsTracksAndCardsAcrossAllModes() {
        val t1 = MetroTrack(id = "1", title = "Zebra", artist = "Beta", durationSec = 180)
        val t2 = MetroTrack(id = "2", title = "Alpha", artist = "Gamma", durationSec = 200)
        val t3 = MetroTrack(id = "3", title = "Middle", artist = "AlphaArtist", durationSec = 220)
        val input = listOf(t1, t2, t3)

        assertEquals(listOf("1", "2", "3"), sortTracks(input, LibrarySortOrder.DATE_ADDED).map { it.id })
        assertEquals(listOf("2", "3", "1"), sortTracks(input, LibrarySortOrder.TITLE_AZ).map { it.id })
        assertEquals(listOf("3", "1", "2"), sortTracks(input, LibrarySortOrder.ARTIST_AZ).map { it.id })

        val c1 = MetroCardItem(id = "c1", title = "Sunset Mix", subtitle = "Zed")
        val c2 = MetroCardItem(id = "c2", title = "Ambient Drift", subtitle = "Aether")
        val cards = listOf(c1, c2)

        assertEquals(listOf("c1", "c2"), sortCards(cards, LibrarySortOrder.DATE_ADDED).map { it.id })
        assertEquals(listOf("c2", "c1"), sortCards(cards, LibrarySortOrder.TITLE_AZ).map { it.id })
        assertEquals(listOf("c2", "c1"), sortCards(cards, LibrarySortOrder.ARTIST_AZ).map { it.id })
    }

    @Test
    fun libraryFiltersAndSmartBuckets_coverExpectedTabs() {
        assertEquals(
            listOf("Tracks", "Playlists", "Artists", "Albums", "Podcasts"),
            LibraryFilter.entries.map { it.label }
        )
        assertEquals(5, SmartLibraryKind.entries.size)
    }

    @Test
    fun roomEntityMappers_preserveTrackPlaylistAndDownloadMetadata() {
        val track = MetroTrack(
            id = "vid_42",
            title = "Midnight Signals",
            artist = "ChilledCow",
            album = "After Hours",
            durationSec = 214,
            durationText = "3:34",
            artworkUrl = "https://i.ytimg.com/vi/5qap5aO4i9A/hqdefault.jpg",
            isLive = false,
            isPodcast = false
        )

        val historyEntity = track.toHistoryEntity(nowMs = 1000L, playCount = 7)
        assertEquals(7, historyEntity.playCount)
        assertEquals("Midnight Signals", historyEntity.toDomain(isLiked = true).title)
        assertTrue(historyEntity.toDomain(isLiked = true).isLiked)

        val recentSearch = track.toRecentSearchEntity(nowMs = 2000L)
        assertEquals("vid_42", recentSearch.toDomain().id)
        assertEquals("3:34", recentSearch.toDomain().durationText)

        val likedEntity = track.toLikedEntity(nowMs = 3000L)
        assertTrue(likedEntity.toDomain().isLiked)

        val playlistEntity: PlaylistTrackEntity = track.toPlaylistEntity("local_pl_1", nowMs = 3500L)
        assertEquals("local_pl_1", playlistEntity.playlistId)
        assertEquals("Midnight Signals", playlistEntity.toDomain().title)

        val downloadedEntity = DownloadedTrackEntity(
            id = "vid_42",
            title = "Midnight Signals",
            artist = "ChilledCow",
            artistId = null,
            album = "After Hours",
            albumId = null,
            durationSec = 214,
            durationText = "3:34",
            artworkUrl = null,
            filePath = "/tmp/vid_42.m4a",
            mimeType = "audio/mp4",
            fileSizeBytes = 1024L,
            downloadedAtMs = 3600L
        )
        assertEquals("Offline", downloadedEntity.toDomain(isLiked = true).badgeText)
        assertTrue(downloadedEntity.toDomain(isLiked = true).isLiked)

        val artistCard = SavedCollectionEntity(
            id = "UC123",
            title = "Bonobo",
            subtitle = "Artist",
            artworkUrl = null,
            browseId = "UC123",
            playlistId = null,
            kind = "ARTIST",
            savedAtMs = 4000L
        ).toDomain()
        assertTrue(artistCard.isRoundAvatar)
        assertEquals("Artist", artistCard.badgeText)
    }
}

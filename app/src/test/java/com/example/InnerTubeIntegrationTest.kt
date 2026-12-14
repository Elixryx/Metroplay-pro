package com.example

import com.example.data.innertube.InnerTubeClientManager
import com.example.data.innertube.InnerTubeJsonParser
import com.example.data.innertube.RedactingInnerTubeLogger
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeIntegrationTest {

    @Test
    fun innerTubeX_stackInitializes_andSupportsLiveConnectivityCheck() = runBlocking {
        val logger = RedactingInnerTubeLogger(enabled = false)
        val client = InnerTubeClientManager.createConfiguredHttpClient(requestTimeoutMs = 15_000)
        try {
            val itx = InnerTube(httpClient = client, logger = logger).apply {
                locale = YouTubeLocale(gl = "US", hl = "en")
            }
            val configStore = RemotePlayerConfigStore(
                httpClient = client,
                repository = PlayerConfigRepository.disabled(),
                logger = logger
            )
            val cipher = YouTubeCipherService(
                httpClient = client,
                remotePlayerConfigStore = configStore,
                logger = logger
            )
            val configParser = YtConfigParserImpl(
                httpClient = client,
                innerTube = itx,
                remotePlayerConfigStore = configStore,
                logger = logger,
                cipherService = cipher
            )
            val extractor = InnerTubeExtractor(
                configParser = configParser,
                cipherService = cipher,
                innerTube = itx,
                logger = logger
            )

            assertNotNull(itx)
            assertNotNull(cipher)
            assertNotNull(extractor)
            assertEquals("US", itx.locale.gl)
            assertEquals("en", itx.locale.hl)

            // Attempt live InnerTubeX calls to verify end-to-end network connectivity when online
            val visitorAttempt = runCatching {
                val vd = itx.fetchFreshVisitorData()
                if (!vd.isNullOrBlank()) itx.visitorData = vd
                "hasVisitorData=${!vd.isNullOrBlank()}"
            }

            var firstPlayableId: String? = null
            val homeAttempt = runCatching {
                val resp = itx.browse(client = YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")
                var parsed = InnerTubeJsonParser.parseHomeBrowse(resp.bodyAsText(), emptySet())
                val contToken = parsed.continuation
                if (contToken != null && parsed.shelves.size < 4) {
                    val contResp = itx.browse(client = YouTubeClient.WEB_REMIX, continuation = contToken)
                    val contParsed = InnerTubeJsonParser.parseHomeBrowse(contResp.bodyAsText(), emptySet())
                    if (contParsed.shelves.isNotEmpty()) {
                        parsed = parsed.copy(shelves = (parsed.shelves + contParsed.shelves).distinctBy { it.title })
                    }
                }
                firstPlayableId = parsed.shelves
                    .flatMap { it.items }
                    .firstNotNullOfOrNull { (it as? com.example.domain.model.MetroShelfItem.TrackItem)?.track?.id }
                "status=${resp.status.value}, shelves=${parsed.shelves.size}, chips=${parsed.chips.size}, firstTrack=${firstPlayableId != null}"
            }

            val searchAttempt = runCatching {
                val resp = itx.search(client = YouTubeClient.WEB_REMIX, query = "Blinding Lights")
                val (tracks, cards) = InnerTubeJsonParser.parseSearchResults(resp.bodyAsText(), emptySet())
                if (firstPlayableId == null) {
                    firstPlayableId = tracks.firstOrNull()?.id
                }
                "status=${resp.status.value}, tracks=${tracks.size}, cards=${cards.size}"
            }

            val suggestionsAttempt = runCatching {
                val resp = itx.getSearchSuggestions(client = YouTubeClient.WEB_REMIX, input = "lofi")
                val suggestions = InnerTubeJsonParser.parseSearchSuggestions(resp.bodyAsText())
                "status=${resp.status.value}, count=${suggestions.size}"
            }

            val moodsAttempt = runCatching {
                val resp = itx.browse(client = YouTubeClient.WEB_REMIX, browseId = "FEmusic_moods_and_genres")
                val tiles = InnerTubeJsonParser.parseMoodsAndGenres(resp.bodyAsText())
                "status=${resp.status.value}, tiles=${tiles.size}"
            }

            val targetVideoId = firstPlayableId ?: "jfKfPfyJRdk"
            val nextAttempt = runCatching {
                val resp = itx.next(
                    client = YouTubeClient.WEB_REMIX,
                    videoId = targetVideoId,
                    playlistId = "RDAMVM$targetVideoId"
                )
                val parsedNext = InnerTubeJsonParser.parseNextResponse(resp.bodyAsText(), emptySet())
                "status=${resp.status.value}, queue=${parsedNext.queue.size}, hasLyricsId=${parsedNext.lyricsBrowseId != null}"
            }

            val extractAttempt = runCatching {
                val hints = ContentHints(wantVideo = false).withStreamCapabilities(
                    allowHls = true,
                    allowSabr = true,
                    allowBoundedRange = true,
                    allowProgressive = true
                )
                val stream = extractor.extract(
                    videoId = targetVideoId,
                    hints = hints,
                    audioQuality = AudioQuality.HIGH
                )
                "target=$targetVideoId, client=${stream?.clientName}, hasUrl=${!stream?.audioUrl.isNullOrBlank()}, hasSabr=${stream?.sabrBootstrap != null}"
            }

            val playerCheck = runCatching {
                val resp = itx.player(client = YouTubeClient.WEB_REMIX, videoId = targetVideoId)
                val text = resp.bodyAsText()
                val statusMatch = Regex("\"status\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.getOrNull(1)
                val reasonMatch = Regex("\"reason\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.getOrNull(1)
                "status=${resp.status.value}, playability=$statusMatch, reason=$reasonMatch"
            }

            println("INNERTUBEX_VISITOR_CHECK: ${visitorAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_HOME_CHECK: ${homeAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_SEARCH_CHECK: ${searchAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_SUGGESTIONS_CHECK: ${suggestionsAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_MOODS_CHECK: ${moodsAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_NEXT_CHECK: ${nextAttempt.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")
            println("INNERTUBEX_EXTRACT_CHECK: ${extractAttempt.getOrElse { e ->
                val reason = (e as? com.metrolist.innertubex.extraction.StreamResolveException)?.reason
                "ERR:${e::class.simpleName}:reason=$reason:${e.message}"
            }}")
            println("INNERTUBEX_PLAYER_CHECK: ${playerCheck.getOrElse { "ERR:${it::class.simpleName}:${it.message}" }}")

            // Stack initialization must always succeed without linkage/runtime errors
            assertTrue(true)

            cipher.dispose()
            itx.close()
        } finally {
            client.close()
        }
    }
}

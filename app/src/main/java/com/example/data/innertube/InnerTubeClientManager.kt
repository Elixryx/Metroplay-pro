package com.example.data.innertube

import com.example.data.security.SecureSessionStore
import com.example.data.security.StoredSessionCredentials
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Manages the lifecycle of Ktor [HttpClient], [InnerTube], [YouTubeCipherService],
 * and [InnerTubeExtractor], keeping session state and HTTP pools cleanly isolated from UI/playback.
 */
class InnerTubeClientManager(
    private val sessionStore: SecureSessionStore
) {
    private val lifecycleMutex = Mutex()
    private val logger = RedactingInnerTubeLogger(enabled = false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var httpClient: HttpClient? = null

    @Volatile
    private var innerTube: InnerTube? = null

    @Volatile
    private var cipherService: YouTubeCipherService? = null

    @Volatile
    private var extractor: InnerTubeExtractor? = null

    private val playerConfigRepo = object : PlayerConfigRepository {
        @Volatile private var cachedJsonValue: String = ""
        @Volatile private var cachedAtMsValue: Long = 0L
        @Volatile private var cachedSourceUrlValue: String = ""
        @Volatile private var cachedEtagValue: String = ""

        @Volatile private var loadedFromStore = false

        suspend fun ensureLoaded() {
            if (loadedFromStore) return
            runCatching {
                val (json, atMs, pair) = sessionStore.loadPlayerConfigCache()
                if (!loadedFromStore) {
                    cachedJsonValue = json
                    cachedAtMsValue = atMs
                    cachedSourceUrlValue = pair.first
                    cachedEtagValue = pair.second
                    loadedFromStore = true
                }
            }
        }

        override val enabled: Boolean = true
        override val defaultSourceUrl: String = PlayerConfigRepository.disabled().defaultSourceUrl
        override val sourceUrl: String = defaultSourceUrl

        override var cachedJson: String
            get() = cachedJsonValue
            set(value) {
                cachedJsonValue = value
                persistAsync()
            }

        override var cachedAtMs: Long
            get() = cachedAtMsValue
            set(value) {
                cachedAtMsValue = value
                persistAsync()
            }

        override var cachedSourceUrl: String
            get() = cachedSourceUrlValue
            set(value) {
                cachedSourceUrlValue = value
                persistAsync()
            }

        override var cachedEtag: String
            get() = cachedEtagValue
            set(value) {
                cachedEtagValue = value
                persistAsync()
            }

        private fun persistAsync() {
            val j = cachedJsonValue
            val ts = cachedAtMsValue
            val url = cachedSourceUrlValue
            val etag = cachedEtagValue
            scope.launch {
                runCatching {
                    sessionStore.savePlayerConfigCache(j, ts, url, etag)
                }
            }
        }
    }

    suspend fun getInnerTube(): InnerTube = lifecycleMutex.withLock {
        ensureInitializedLocked()
        innerTube!!
    }

    suspend fun getHttpClient(): HttpClient = lifecycleMutex.withLock {
        ensureInitializedLocked()
        httpClient!!
    }

    suspend fun extractStream(
        videoId: String,
        isLive: Boolean = false,
        excludedClients: Set<String> = emptySet()
    ): ExtractedStream? {
        val ext = lifecycleMutex.withLock {
            ensureInitializedLocked()
            extractor!!
        }
        val hints = ContentHints(
            isLive = if (isLive) true else null,
            wantVideo = false
        ).withStreamCapabilities(
            allowHls = true,
            allowSabr = true,
            allowBoundedRange = true,
            allowProgressive = true
        )
        return ext.extract(
            videoId = videoId,
            hints = hints,
            excludedClients = excludedClients,
            audioQuality = AudioQuality.HIGH
        )
    }

    suspend fun applySession(credentials: StoredSessionCredentials) = lifecycleMutex.withLock {
        val current = innerTube
        if (current == null) {
            ensureInitializedLocked(credentials)
        } else {
            val hasCookie = credentials.isSignedIn
            if (hasCookie) {
                current.replaceSession(
                    cookie = credentials.cookie,
                    visitorData = credentials.visitorData,
                    dataSyncId = credentials.dataSyncId,
                    authUser = credentials.authUser?.takeIf { it.isNotBlank() } ?: current.authUser,
                    useLoginForBrowse = true
                )
            } else {
                current.replaceSession(
                    cookie = null,
                    visitorData = credentials.visitorData,
                    dataSyncId = null,
                    authUser = "0",
                    useLoginForBrowse = false
                )
            }
        }
    }

    suspend fun ensureVisitorData(): String? {
        val client = getInnerTube()
        val existing = client.visitorData
        if (!existing.isNullOrBlank()) return existing
        return runCatching {
            val fresh = client.fetchFreshVisitorData()
            if (!fresh.isNullOrBlank()) {
                client.visitorData = fresh
                sessionStore.updateVisitorData(fresh)
            }
            fresh
        }.getOrNull()
    }

    suspend fun resetAndClose() = lifecycleMutex.withLock {
        closeLocked()
    }

    fun closeBlocking() {
        runBlocking {
            lifecycleMutex.withLock {
                closeLocked()
            }
        }
    }

    private suspend fun ensureInitializedLocked(
        initialCredentials: StoredSessionCredentials? = null
    ) {
        if (innerTube != null && httpClient != null && extractor != null) return

        playerConfigRepo.ensureLoaded()
        val creds = initialCredentials ?: runCatching { sessionStore.getCredentials() }
            .getOrDefault(StoredSessionCredentials())

        val client = createConfiguredHttpClient(requestTimeoutMs = 20_000)

        val locale = currentYouTubeLocale()
        val itx = InnerTube(httpClient = client, logger = logger).apply {
            this.locale = locale
            this.visitorData = creds.visitorData
            this.cookie = creds.cookie
            this.dataSyncId = creds.dataSyncId
            creds.authUser?.takeIf { it.isNotBlank() }?.let { this.authUser = it }
            this.useLoginForBrowse = creds.isSignedIn
        }

        val configStore = RemotePlayerConfigStore(
            httpClient = client,
            repository = playerConfigRepo,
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
        val streamExtractor = InnerTubeExtractor(
            configParser = configParser,
            cipherService = cipher,
            innerTube = itx,
            logger = logger
        )

        httpClient = client
        innerTube = itx
        cipherService = cipher
        extractor = streamExtractor
    }

    private suspend fun closeLocked() {
        runCatching { cipherService?.dispose() }
        runCatching { innerTube?.close() }
        runCatching { httpClient?.close() }
        cipherService = null
        extractor = null
        innerTube = null
        httpClient = null
    }

    private fun currentYouTubeLocale(): YouTubeLocale {
        val sys = Locale.getDefault()
        val country = sys.country.takeIf { it.length == 2 } ?: "US"
        val lang = sys.language.takeIf { it.length in 2..3 } ?: "en"
        return YouTubeLocale(gl = country, hl = lang)
    }

    companion object {
        fun createConfiguredHttpClient(requestTimeoutMs: Long = 20_000): HttpClient {
            return HttpClient(CIO) {
                expectSuccess = false
                install(HttpTimeout) {
                    requestTimeoutMillis = requestTimeoutMs
                    connectTimeoutMillis = 15_000
                    socketTimeoutMillis = requestTimeoutMs
                }
                install(ContentNegotiation) {
                    json(
                        Json {
                            ignoreUnknownKeys = true
                            explicitNulls = false
                            encodeDefaults = true
                        }
                    )
                }
                engine {
                    requestTimeout = requestTimeoutMs
                }
            }
        }
    }
}

package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.innertube.InnerTubeClientManager
import com.example.data.local.MetroplayDatabase
import com.example.data.local.OfflineDownloadManager
import com.example.data.repository.YouTubeMusicRepository
import com.example.data.security.SecureSessionStore
import com.example.playback.PlaybackController
import com.example.playback.StreamSessionRegistry

class MetroplayApplication : Application(), ImageLoaderFactory {

    lateinit var sessionStore: SecureSessionStore
        private set

    lateinit var database: MetroplayDatabase
        private set

    lateinit var clientManager: InnerTubeClientManager
        private set

    lateinit var downloadManager: OfflineDownloadManager
        private set

    lateinit var repository: YouTubeMusicRepository
        private set

    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SecureSessionStore(this)
        database = MetroplayDatabase.getInstance(this)
        clientManager = InnerTubeClientManager(sessionStore)
        downloadManager = OfflineDownloadManager(
            context = this,
            clientManager = clientManager,
            dao = database.dao()
        )
        repository = YouTubeMusicRepository(
            clientManager = clientManager,
            database = database,
            sessionStore = sessionStore,
            downloadManager = downloadManager
        )
        playbackController = PlaybackController(this, repository)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("artwork_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTerminate() {
        playbackController.disconnect()
        StreamSessionRegistry.clearAll()
        clientManager.closeBlocking()
        super.onTerminate()
    }
}

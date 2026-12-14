package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.MetroplayApplication
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class MetroplayPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as MetroplayApplication
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
        val sabrFactory = SabrAudioDataSource.Factory {
            app.repository.clientManager.getHttpClient()
        }

        val routingFactory = DataSource.Factory {
            val defaultLocal = DefaultDataSource.Factory(this, okHttpFactory).createDataSource()
            val boundedHttp = BoundedRangeHttpDataSource(okHttpFactory.createDataSource())
            val sabr = sabrFactory.createDataSource()
            SchemeRoutingDataSource(
                localSource = defaultLocal,
                httpSource = boundedHttp,
                sabrSource = sabr
            )
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(routingFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
private class SchemeRoutingDataSource(
    private val localSource: DataSource,
    private val httpSource: DataSource,
    private val sabrSource: DataSource
) : DataSource {
    private var activeSource: DataSource = httpSource

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        localSource.addTransferListener(transferListener)
        httpSource.addTransferListener(transferListener)
        sabrSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val scheme = dataSpec.uri.scheme?.lowercase()
        activeSource = when (scheme) {
            "sabr" -> sabrSource
            "http", "https" -> httpSource
            else -> localSource
        }
        return activeSource.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeSource.read(buffer, offset, length)
    }

    override fun getUri(): Uri? = activeSource.uri

    override fun getResponseHeaders(): Map<String, List<String>> = activeSource.responseHeaders

    override fun close() {
        activeSource.close()
    }
}

/**
 * Injects stream HTTP headers and automatically slices unbounded DASH audio requests into
 * bounded byte-range requests when required by YouTube CDN (`useRangeChunks`), preventing
 * 403 rejections and throttling while preserving seamless seeking.
 */
@OptIn(UnstableApi::class)
private class BoundedRangeHttpDataSource(
    private val delegate: HttpDataSource
) : BaseDataSource(/* isNetwork = */ true) {

    private var baseSpec: DataSpec? = null
    private var totalKnownLength: Long = C.LENGTH_UNSET.toLong()
    private var nextReadPosition: Long = 0L
    private var remainingInTotalRequest: Long = C.LENGTH_UNSET.toLong()
    private var remainingInActiveChunk: Long = 0L
    private var useChunkedRange: Boolean = false
    private var chunkSize: Long = 512L * 1024L
    private var delegateOpened: Boolean = false
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        val transport = StreamSessionRegistry.getTransport(dataSpec.key)
        val headers = transport?.headers.orEmpty()
        val enrichedSpec = if (headers.isNotEmpty()) {
            dataSpec.withAdditionalHeaders(headers)
        } else {
            dataSpec
        }

        baseSpec = enrichedSpec
        nextReadPosition = enrichedSpec.position
        remainingInTotalRequest = enrichedSpec.length

        val shouldChunk = transport != null &&
            transport.useRangeChunks &&
            !transport.isHls &&
            enrichedSpec.length == C.LENGTH_UNSET.toLong()

        useChunkedRange = shouldChunk
        chunkSize = (transport?.chunkSizeBytes ?: (512L * 1024L))
            .coerceIn(256L * 1024L, 1024L * 1024L)
        totalKnownLength = transport?.contentLengthBytes ?: C.LENGTH_UNSET.toLong()

        transferInitializing(enrichedSpec)

        if (!useChunkedRange) {
            val len = delegate.open(enrichedSpec)
            delegateOpened = true
            opened = true
            transferStarted(enrichedSpec)
            return len
        }

        val firstChunkLen = openNextChunk(enrichedSpec)
        opened = true
        transferStarted(enrichedSpec)
        if (firstChunkLen == 0L) {
            return 0L
        }

        return if (totalKnownLength > 0L) {
            (totalKnownLength - enrichedSpec.position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!useChunkedRange) {
            val read = delegate.read(buffer, offset, length)
            if (read > 0) bytesTransferred(read)
            return read
        }

        if (totalKnownLength > 0L && nextReadPosition >= totalKnownLength) {
            return C.RESULT_END_OF_INPUT
        }

        while (true) {
            if (!delegateOpened || remainingInActiveChunk == 0L) {
                val spec = baseSpec ?: return C.RESULT_END_OF_INPUT
                val nextLen = openNextChunk(spec)
                if (nextLen == 0L) {
                    return C.RESULT_END_OF_INPUT
                }
            }

            val read = delegate.read(buffer, offset, length)
            if (read == C.RESULT_END_OF_INPUT) {
                closeDelegateQuietly()
                if (totalKnownLength > 0L && nextReadPosition < totalKnownLength) {
                    continue
                }
                return C.RESULT_END_OF_INPUT
            }
            if (read > 0) {
                nextReadPosition += read
                if (remainingInActiveChunk > 0L) {
                    remainingInActiveChunk = (remainingInActiveChunk - read).coerceAtLeast(0L)
                }
                bytesTransferred(read)
            }
            return read
        }
    }

    override fun getUri(): Uri? = delegate.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun close() {
        closeDelegateQuietly()
        baseSpec = null
        totalKnownLength = C.LENGTH_UNSET.toLong()
        nextReadPosition = 0L
        remainingInActiveChunk = 0L
        useChunkedRange = false
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    private fun openNextChunk(template: DataSpec): Long {
        closeDelegateQuietly()

        val bytesRemaining = if (totalKnownLength > 0L) {
            (totalKnownLength - nextReadPosition).coerceAtLeast(0L)
        } else {
            chunkSize
        }
        if (bytesRemaining <= 0L) return 0L

        val reqLength = minOf(chunkSize, bytesRemaining)
        val chunkSpec = template.buildUpon()
            .setPosition(nextReadPosition)
            .setLength(reqLength)
            .build()

        val openedLen = try {
            delegate.open(chunkSpec)
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416) {
                return 0L
            }
            throw e
        } catch (e: IOException) {
            throw e
        }

        delegateOpened = true
        if (totalKnownLength <= 0L) {
            extractTotalLengthFromContentRange(delegate.responseHeaders)?.let { total ->
                totalKnownLength = total
            }
        }
        remainingInActiveChunk = if (openedLen != C.LENGTH_UNSET.toLong()) openedLen else reqLength
        return remainingInActiveChunk
    }

    private fun extractTotalLengthFromContentRange(headers: Map<String, List<String>>): Long? {
        val value = headers.entries.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value?.firstOrNull() ?: return null
        val slashIndex = value.lastIndexOf('/')
        if (slashIndex < 0 || slashIndex == value.lastIndex) return null
        return value.substring(slashIndex + 1).trim().toLongOrNull()
    }

    private fun closeDelegateQuietly() {
        if (delegateOpened) {
            delegateOpened = false
            runCatching { delegate.close() }
        }
    }
}

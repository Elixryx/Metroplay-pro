package com.example.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

data class StreamTransportSpec(
    val headers: Map<String, String> = emptyMap(),
    val useRangeChunks: Boolean = false,
    val chunkSizeBytes: Long = 512L * 1024L,
    val contentLengthBytes: Long? = null,
    val isHls: Boolean = false
)

/**
 * In-memory registry associating a trackId with transient stream HTTP headers, chunking hints,
 * or SABR bootstrap without logging or persisting raw stream URLs.
 */
object StreamSessionRegistry {
    private val transportByTrackId = ConcurrentHashMap<String, StreamTransportSpec>()
    private val sabrByTrackId = ConcurrentHashMap<String, SabrBootstrap>()
    @Volatile
    private var lastActiveHeaders: Map<String, String> = emptyMap()

    fun registerTransport(trackId: String, spec: StreamTransportSpec) {
        transportByTrackId[trackId] = spec
        if (spec.headers.isNotEmpty()) {
            lastActiveHeaders = spec.headers
        }
    }

    fun getTransport(trackId: String?): StreamTransportSpec? {
        if (trackId != null) {
            transportByTrackId[trackId]?.let { return it }
        }
        return if (lastActiveHeaders.isNotEmpty()) {
            StreamTransportSpec(headers = lastActiveHeaders)
        } else {
            null
        }
    }

    fun registerSabr(trackId: String, bootstrap: SabrBootstrap) {
        sabrByTrackId[trackId] = bootstrap
    }

    fun getSabr(trackId: String): SabrBootstrap? = sabrByTrackId[trackId]

    fun clearTrack(trackId: String) {
        transportByTrackId.remove(trackId)
        sabrByTrackId.remove(trackId)
    }

    fun clearAll() {
        transportByTrackId.clear()
        sabrByTrackId.clear()
        lastActiveHeaders = emptyMap()
    }
}

/**
 * Media3 [DataSource] that streams audio chunks from [SabrAudioStream]
 * when a track resolves via SABR/UMP transport (`sabr://<trackId>`).
 */
@OptIn(UnstableApi::class)
class SabrAudioDataSource(
    private val httpClientProvider: suspend () -> HttpClient
) : BaseDataSource(/* isNetwork = */ true) {

    private var activeScope: CoroutineScope? = null
    private var collectorJob: Job? = null
    private var chunkChannel: Channel<ByteArray>? = null
    private var currentBuffer: ByteArray? = null
    private var currentOffset: Int = 0
    private var bytesToSkipOnOpen: Long = 0L
    private var openedUri: Uri? = null
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        openedUri = uri
        val trackId = uri.host ?: uri.lastPathSegment
            ?: throw IOException("Missing track identifier")
        val bootstrap = StreamSessionRegistry.getSabr(trackId)
            ?: throw IOException("Stream session expired")

        transferInitializing(dataSpec)

        val channel = Channel<ByteArray>(capacity = 32)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        chunkChannel = channel
        activeScope = scope
        currentBuffer = null
        currentOffset = 0
        bytesToSkipOnOpen = dataSpec.position.coerceAtLeast(0L)

        collectorJob = scope.launch {
            try {
                val client = httpClientProvider()
                val sabrStream = SabrAudioStream(
                    httpClient = client,
                    bootstrap = bootstrap
                )
                sabrStream.bytes().collect { chunk ->
                    if (chunk.isNotEmpty()) {
                        channel.send(chunk)
                    }
                }
                channel.close()
            } catch (t: Throwable) {
                channel.close(IOException("Unable to stream audio", t))
            }
        }

        opened = true
        transferStarted(dataSpec)

        val knownLength = bootstrap.contentLengthBytes
        return if (knownLength != null && knownLength > 0L) {
            if (dataSpec.position >= knownLength) 0L else knownLength - dataSpec.position
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        val chan = chunkChannel ?: return C.RESULT_END_OF_INPUT

        while (true) {
            while (currentBuffer == null || currentOffset >= (currentBuffer?.size ?: 0)) {
                val result = runBlocking { chan.receiveCatching() }
                val next = result.getOrNull()
                if (next == null) {
                    val err = result.exceptionOrNull()
                    if (err != null) throw (err as? IOException ?: IOException("Stream read failed", err))
                    return C.RESULT_END_OF_INPUT
                }
                currentBuffer = next
                currentOffset = 0
            }

            val src = currentBuffer ?: return C.RESULT_END_OF_INPUT
            val available = src.size - currentOffset
            if (bytesToSkipOnOpen > 0L) {
                val skip = minOf(bytesToSkipOnOpen, available.toLong()).toInt()
                currentOffset += skip
                bytesToSkipOnOpen -= skip
                continue
            }

            val bytesToCopy = minOf(available, length)
            System.arraycopy(src, currentOffset, buffer, offset, bytesToCopy)
            currentOffset += bytesToCopy
            bytesTransferred(bytesToCopy)
            return bytesToCopy
        }
    }

    override fun getUri(): Uri? = openedUri

    override fun close() {
        openedUri = null
        collectorJob?.cancel()
        collectorJob = null
        chunkChannel?.close()
        chunkChannel = null
        activeScope?.cancel()
        activeScope = null
        currentBuffer = null
        currentOffset = 0
        bytesToSkipOnOpen = 0L
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val httpClientProvider: suspend () -> HttpClient
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = SabrAudioDataSource(httpClientProvider)
    }
}
